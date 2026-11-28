package com.afinador.vintage.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import com.afinador.vintage.model.AudioEffect
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Núcleo matemático puro de reprodução com velocidade variável e DJ Scratch
 * (suporta avanço, retrocesso/reverse, parada com o dedo e interpolação linear suave).
 * Separado do AudioTrack para facilitar testes unitários determinísticos.
 */
object ScratchResampler {
    /**
     * Preenche [output] lendo de [source] a partir de [startPosition] com taxa [playbackRate]
     * (1.0 = normal, 0.0 = parado, -1.0 = reverso 1x, ±2.5 = scratch rápido).
     * Retorna a nova posição do playhead em amostras.
     */
    fun renderChunk(
        source: ShortArray,
        startPosition: Double,
        playbackRate: Double,
        output: ShortArray
    ): Double {
        if (source.isEmpty()) {
            output.fill(0)
            return 0.0
        }

        val maxIndex = (source.size - 1).toDouble()
        var pos = startPosition.coerceIn(0.0, maxIndex)

        if (abs(playbackRate) < 0.015) {
            output.fill(0)
            return pos
        }

        for (i in output.indices) {
            val idx0 = floor(pos).toInt().coerceIn(0, source.size - 1)
            val idx1 = (idx0 + 1).coerceIn(0, source.size - 1)
            val frac = (pos - idx0).coerceIn(0.0, 1.0)

            val s0 = source[idx0].toDouble()
            val s1 = source[idx1].toDouble()
            val interpolated = s0 + (s1 - s0) * frac

            output[i] = interpolated.toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()

            pos += playbackRate
            if (pos < 0.0) {
                pos = 0.0
            } else if (pos > maxIndex) {
                pos = maxIndex
            }
        }
        return pos
    }
}

/**
 * Decodifica arquivos AAC (.m4a) para PCM 16-bit em memória e reproduz via AudioTrack
 * com suporte em tempo real a DJ Scratch (avanço, reverso, velocidade variável e freio com o dedo).
 */
class ScratchAudioPlayer {

    @Volatile
    private var pcmSamples: ShortArray = ShortArray(0)

    @Volatile
    private var sampleRate: Int = 44100

    @Volatile
    private var playheadSample: Double = 0.0

    @Volatile
    private var isPlayingFlag: Boolean = false

    @Volatile
    private var isScratchingFlag: Boolean = false

    @Volatile
    private var targetScratchRate: Double = 0.0

    @Volatile
    private var currentRate: Double = 0.0

    @Volatile
    private var running: Boolean = false

    @Volatile
    private var currentLevel: Float = 0f

    private val effectProcessor = AudioEffectProcessor()

    private var audioThread: Thread? = null

    val currentEffect: AudioEffect
        get() = effectProcessor.currentEffect

    fun setEffect(effect: AudioEffect) {
        effectProcessor.setEffect(effect)
    }

    val hasAudio: Boolean
        get() = pcmSamples.isNotEmpty()

    val isPlaying: Boolean
        get() = isPlayingFlag

    val isScratching: Boolean
        get() = isScratchingFlag

    val durationMs: Long
        get() = if (sampleRate > 0) (pcmSamples.size * 1000L) / sampleRate else 0L

    val positionMs: Long
        get() = if (sampleRate > 0) (playheadSample * 1000.0 / sampleRate).toLong() else 0L

    val progressFraction: Float
        get() = if (pcmSamples.size > 1) {
            (playheadSample / (pcmSamples.size - 1)).toFloat().coerceIn(0f, 1f)
        } else 0f

    val outputLevel: Float
        get() = currentLevel

    fun loadFile(file: File): Boolean {
        stop()
        val decoded = decodeToMonoPcm(file) ?: return false
        pcmSamples = decoded.first
        sampleRate = decoded.second
        playheadSample = 0.0
        currentRate = 0.0
        return pcmSamples.isNotEmpty()
    }

    fun play() {
        if (pcmSamples.isEmpty()) return
        if (playheadSample >= pcmSamples.size - 2) {
            playheadSample = 0.0
        }
        if (!isScratchingFlag) {
            currentRate = 1.0
        }
        isPlayingFlag = true
        ensureAudioThread()
    }

    fun pause() {
        isPlayingFlag = false
        if (!isScratchingFlag) {
            targetScratchRate = 0.0
        }
    }

    fun stop() {
        isPlayingFlag = false
        isScratchingFlag = false
        targetScratchRate = 0.0
        currentRate = 0.0
        playheadSample = 0.0
        currentLevel = 0f
        effectProcessor.requestReset()
    }

    /**
     * Inicia o modo DJ Scratch quando o usuário encosta o dedo na roda central.
     */
    fun beginScratch() {
        if (pcmSamples.isEmpty()) return
        isScratchingFlag = true
        targetScratchRate = 0.0
        ensureAudioThread()
    }

    /**
     * Atualiza a velocidade de scratch conforme o giro angular do dedo na roda.
     * [deltaDegrees] positivo = sentido horário (forward), negativo = anti-horário (reverse).
     * [deltaSeconds] tempo decorrido desde o último evento de toque.
     */
    fun applyScratchDelta(deltaDegrees: Float, deltaSeconds: Float) {
        if (!isScratchingFlag || pcmSamples.isEmpty()) return
        val dt = deltaSeconds.coerceIn(0.008f, 0.1f)
        // Uma volta completa (360°) a cada ~1.8s (33.3 RPM estilo vinil/TP-7) equivale a 1.0x
        val degreesPerSecond = deltaDegrees / dt
        val rate = (degreesPerSecond / 200.0).coerceIn(-3.5, 3.5)
        targetScratchRate = rate
    }

    fun endScratch() {
        isScratchingFlag = false
        targetScratchRate = 0.0
    }

    private fun ensureAudioThread() {
        if (running && audioThread?.isAlive == true) return
        running = true

        val thread = Thread {
            val sr = sampleRate.coerceAtLeast(8000)
            val chunkSize = 512 // ~11.6ms de latência para scratch bem responsivo
            val minBuf = AudioTrack.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSize * 4)

            val trackBuilder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                trackBuilder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }
            val track = trackBuilder.build()

            val outBuf = ShortArray(chunkSize)
            var wowPhase = 0.0

            try {
                track.play()
                while (running) {
                    val samples = pcmSamples
                    if (samples.isEmpty() || (!isPlayingFlag && !isScratchingFlag)) {
                        currentLevel = 0f
                        Thread.sleep(15)
                        continue
                    }

                    val desiredRate = if (isScratchingFlag) {
                        // Decai suavemente para 0 se o dedo parar parado em cima da roda (freio)
                        val r = targetScratchRate
                        targetScratchRate *= 0.72
                        r
                    } else if (isPlayingFlag) {
                        if (effectProcessor.currentEffect == AudioEffect.LOFI_VINYL) {
                            // Leve wow & flutter característico de toca-discos vinil
                            wowPhase = (wowPhase + 2.0 * PI * 0.55 * chunkSize / sr) % (2.0 * PI)
                            1.0 + 0.004 * sin(wowPhase)
                        } else {
                            1.0
                        }
                    } else {
                        0.0
                    }

                    // Suavização apenas no DJ Scratch; no PLAY normal inicia instantaneamente em 1.0x
                    currentRate = if (isScratchingFlag) {
                        currentRate * 0.45 + desiredRate * 0.55
                    } else {
                        desiredRate
                    }

                    val newPos = ScratchResampler.renderChunk(
                        source = samples,
                        startPosition = playheadSample,
                        playbackRate = currentRate,
                        output = outBuf
                    )
                    playheadSample = newPos

                    // Aplica o filtro de voz/áudio ativo em tempo real
                    effectProcessor.process(outBuf, sr)

                    // Calcula nível de saída para o VU meter do OLED
                    var peak = 0
                    for (s in outBuf) {
                        val a = abs(s.toInt())
                        if (a > peak) peak = a
                    }
                    currentLevel = (peak / 32767f).coerceIn(0f, 1f)

                    track.write(outBuf, 0, outBuf.size)

                    // Chegou ao fim na reprodução normal
                    if (!isScratchingFlag && isPlayingFlag && playheadSample >= samples.size - 2) {
                        isPlayingFlag = false
                        playheadSample = 0.0
                        currentRate = 0.0
                        currentLevel = 0f
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                track.release()
            }
        }
        thread.name = "recTurner-ScratchAudio"
        thread.start()
        audioThread = thread
    }

    fun release() {
        running = false
        isPlayingFlag = false
        isScratchingFlag = false
        audioThread?.interrupt()
        audioThread = null
        pcmSamples = ShortArray(0)
    }

    /**
     * Decodifica um arquivo .m4a (AAC) para PCM 16-bit mono via MediaExtractor + MediaCodec.
     */
    private fun decodeToMonoPcm(file: File): Pair<ShortArray, Int>? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(file.absolutePath)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return null

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sr = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val pcmBytes = ByteArrayOutputStream()
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuf: ByteBuffer? = codec.getInputBuffer(inIndex)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIndex, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(
                                    inIndex, 0, sampleSize, extractor.sampleTime, 0
                                )
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                if (outIndex >= 0) {
                    val outBuf = codec.getOutputBuffer(outIndex)
                    if (outBuf != null && bufferInfo.size > 0) {
                        val chunk = ByteArray(bufferInfo.size)
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        outBuf.get(chunk)
                        pcmBytes.write(chunk)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            val raw = pcmBytes.toByteArray()
            val totalShorts = raw.size / 2
            val allShorts = ShortArray(totalShorts)
            ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(allShorts)

            val mono = if (channels <= 1) {
                allShorts
            } else {
                val monoLen = totalShorts / channels
                ShortArray(monoLen) { i ->
                    var sum = 0
                    for (c in 0 until channels) {
                        sum += allShorts[i * channels + c].toInt()
                    }
                    (sum / channels).toShort()
                }
            }
            mono to sr
        } catch (_: Exception) {
            null
        } finally {
            try {
                codec?.stop()
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }
}
