package com.afinador.vintage.audio

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.os.Build
import androidx.core.content.FileProvider
import com.afinador.vintage.model.AudioBitrate
import com.afinador.vintage.model.RecordingItem
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class RenameResult {
    data class Success(val updatedFile: File) : RenameResult()
    data class Error(val message: String) : RenameResult()
}

object RecordingFileUtils {
    private val INVALID_CHARS_REGEX = Regex("[\\\\/:*?\"<>|\\r\\n\\t]")

    fun sanitizeFileName(rawName: String): String {
        return rawName
            .trim()
            .removeSuffix(".m4a")
            .removeSuffix(".M4A")
            .replace(INVALID_CHARS_REGEX, "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
    }

    fun renameAudioFile(sourceFile: File, rawNewName: String): RenameResult {
        if (!sourceFile.exists()) {
            return RenameResult.Error("Arquivo original não encontrado.")
        }
        val cleanName = sanitizeFileName(rawNewName)
        if (cleanName.isBlank()) {
            return RenameResult.Error("Digite um nome válido.")
        }

        val parentDir = sourceFile.parentFile ?: return RenameResult.Error("Diretório inválido.")
        val targetFile = File(parentDir, "$cleanName.m4a")

        if (targetFile.absolutePath.equals(sourceFile.absolutePath, ignoreCase = true)) {
            return RenameResult.Success(sourceFile)
        }
        if (targetFile.exists()) {
            return RenameResult.Error("Já existe uma gravação com esse nome.")
        }

        return if (sourceFile.renameTo(targetFile)) {
            RenameResult.Success(targetFile)
        } else {
            RenameResult.Error("Não foi possível renomear o arquivo.")
        }
    }
}

/**
 * Gerencia gravações de áudio em AAC (.m4a) respeitando o bitrate escolhido pelo usuário
 * (64, 128, 192, 256 ou 320 kbps), além de listar, renomear, compartilhar e excluir gravações.
 */
class AudioRecorderEngine(private val context: Context) {

    private var mediaRecorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var recordingStartMs: Long = 0L

    private val recordingsDir: File
        get() = File(context.filesDir, "recordings").apply { if (!exists()) mkdirs() }

    val isRecording: Boolean
        get() = mediaRecorder != null

    private fun preferredAudioSources(): List<Int> {
        val sources = mutableListOf<Int>()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val supportsUnprocessed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
            audioManager?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"

        if (supportsUnprocessed) {
            sources.add(MediaRecorder.AudioSource.UNPROCESSED)
        }
        // VOICE_RECOGNITION desativa AGC/supressão agressiva na maioria dos Androids, evitando o fade-in inicial
        sources.add(MediaRecorder.AudioSource.VOICE_RECOGNITION)
        sources.add(MediaRecorder.AudioSource.MIC)
        return sources
    }

    fun startRecording(bitrate: AudioBitrate): File? {
        stopRecording()

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(recordingsDir, "REC_${stamp}_${bitrate.kbps}k.m4a")

        for (audioSource in preferredAudioSources()) {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            try {
                recorder.apply {
                    setAudioSource(audioSource)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioChannels(1)
                    setAudioSamplingRate(44100)
                    setAudioEncodingBitRate(bitrate.bps)
                    setOutputFile(file.absolutePath)
                    prepare()
                    start()
                }
                mediaRecorder = recorder
                currentFile = file
                recordingStartMs = System.currentTimeMillis()
                return file
            } catch (_: Exception) {
                try {
                    recorder.release()
                } catch (_: Exception) {
                }
                if (file.exists()) file.delete()
            }
        }
        return null
    }

    fun stopRecording(): File? {
        val recorder = mediaRecorder ?: return null
        val file = currentFile
        mediaRecorder = null
        currentFile = null
        return try {
            recorder.stop()
            recorder.release()
            file?.takeIf { it.exists() && it.length() > 0L }
        } catch (_: Exception) {
            try {
                recorder.release()
            } catch (_: Exception) {
            }
            file?.delete()
            null
        }
    }

    fun getNormalizedAmplitude(): Float {
        val recorder = mediaRecorder ?: return 0f
        return try {
            (recorder.maxAmplitude / 32767f).coerceIn(0f, 1f)
        } catch (_: Exception) {
            0f
        }
    }

    fun getElapsedRecordingMs(): Long {
        if (mediaRecorder == null) return 0L
        return (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L)
    }

    fun listRecordings(): List<RecordingItem> {
        val files = recordingsDir.listFiles { f -> f.isFile && f.extension.equals("m4a", true) }
            ?: return emptyList()

        return files
            .sortedByDescending { it.lastModified() }
            .map { file ->
                val (durationMs, metaKbps) = extractAudioMetadata(file)
                val nameKbps = Regex("_(\\d+)k\\.m4a$", RegexOption.IGNORE_CASE)
                    .find(file.name)?.groupValues?.get(1)?.toIntOrNull()
                val kbps = nameKbps ?: metaKbps ?: 128

                RecordingItem(
                    file = file,
                    name = file.nameWithoutExtension,
                    bitrateKbps = kbps,
                    durationMs = durationMs,
                    sizeBytes = file.length(),
                    createdAtMs = file.lastModified()
                )
            }
    }

    fun renameRecording(item: RecordingItem, newName: String): RenameResult {
        return RecordingFileUtils.renameAudioFile(item.file, newName)
    }

    fun shareRecording(item: RecordingItem): Boolean {
        if (!item.file.exists()) return false
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                item.file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, item.name)
                putExtra(Intent.EXTRA_TITLE, item.file.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Compartilhar ${item.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun deleteRecording(item: RecordingItem): Boolean {
        return item.file.delete()
    }

    private fun extractAudioMetadata(file: File): Pair<Long, Int?> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()
            val kbps = bitrateBps?.takeIf { it > 0 }?.let { (it + 500) / 1000 }
            duration to kbps
        } catch (_: Exception) {
            0L to null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    fun release() {
        stopRecording()
    }
}
