package com.afinador.vintage.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.os.Build
import com.afinador.vintage.model.AudioBitrate
import com.afinador.vintage.model.RecordingItem
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Gerencia gravações de áudio em AAC (.m4a) respeitando o bitrate escolhido pelo usuário
 * (64, 128, 192, 256 ou 320 kbps), além de listar e excluir gravações salvas.
 */
class AudioRecorderEngine(private val context: Context) {

    private var mediaRecorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var recordingStartMs: Long = 0L

    private val recordingsDir: File
        get() = File(context.filesDir, "recordings").apply { if (!exists()) mkdirs() }

    val isRecording: Boolean
        get() = mediaRecorder != null

    fun startRecording(bitrate: AudioBitrate): File? {
        stopRecording()

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(recordingsDir, "REC_${stamp}_${bitrate.kbps}k.m4a")

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        return try {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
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
            file
        } catch (_: Exception) {
            try {
                recorder.release()
            } catch (_: Exception) {
            }
            if (file.exists()) file.delete()
            null
        }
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

    /**
     * Retorna a amplitude normalizada (0f..1f) do microfone durante a gravação
     * para animar o VU meter no visor OLED.
     */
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
                val kbps = Regex("_(\\d+)k\\.m4a$").find(file.name)?.groupValues?.get(1)?.toIntOrNull() ?: 128
                val durationMs = extractDurationMs(file)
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

    fun deleteRecording(item: RecordingItem): Boolean {
        return item.file.delete()
    }

    private fun extractDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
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
