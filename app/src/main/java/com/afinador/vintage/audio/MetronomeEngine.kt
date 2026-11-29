package com.afinador.vintage.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.afinador.vintage.model.MetronomeFeedbackMode
import com.afinador.vintage.model.MetronomePhysics
import com.afinador.vintage.model.MetronomeState
import com.afinador.vintage.model.TimeSignature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Motor de metrônomo de alta precisão com:
 * - Síntese de clique mecânico vintage (madeira/taktell + sino/acento no tempo 1) via AudioTrack;
 * - Feedback háptico por vibração (Modo Bolso ou Som + Vibração) distinguindo tempo forte e fraco;
 * - Detecção de fones de ouvido para gravação simultânea segura no modo REC;
 * - Simulação contínua da fase do pêndulo (60fps).
 */
class MetronomeEngine(private val context: Context) {

    private val _state = MutableStateFlow(
        MetronomeState(headphonesConnected = areHeadphonesConnected())
    )
    val state: StateFlow<MetronomeState> = _state.asStateFlow()

    private val sampleRate = 44100
    private val accentClickPcm: ShortArray = synthesizeClick(isAccent = true)
    private val normalClickPcm: ShortArray = synthesizeClick(isAccent = false)

    private var loopJob: Job? = null
    @Volatile
    private var recordingInProgress: Boolean = false

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun areHeadphonesConnected(): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.any { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> true
                else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
            }
        }
    }

    fun refreshHeadphoneStatus() {
        val connected = areHeadphonesConnected()
        _state.update {
            it.copy(
                headphonesConnected = connected,
                mutedForMicSafety = recordingInProgress && !connected && it.feedbackMode != MetronomeFeedbackMode.POCKET_VIBRATION
            )
        }
    }

    fun setRecordingActive(active: Boolean) {
        recordingInProgress = active
        refreshHeadphoneStatus()
    }

    fun setBpm(bpm: Int) {
        val clamped = MetronomePhysics.clampBpm(bpm)
        _state.update { it.copy(bpm = clamped) }
    }

    fun adjustBpm(delta: Int) {
        setBpm(_state.value.bpm + delta)
    }

    fun setTimeSignature(signature: TimeSignature) {
        _state.update { it.copy(timeSignature = signature) }
    }

    fun setFeedbackMode(mode: MetronomeFeedbackMode) {
        _state.update { it.copy(feedbackMode = mode) }
        refreshHeadphoneStatus()
    }

    fun toggle(scope: CoroutineScope) {
        if (_state.value.isRunning) {
            stop()
        } else {
            start(scope)
        }
    }

    /**
     * Inicia o pêndulo a partir do ângulo exato onde o usuário soltou (física contínua sem saltos),
     * permitindo auto-play imediato ao empurrar ou puxar o pêndulo.
     */
    fun startFromAngle(scope: CoroutineScope, initialAngleDegrees: Float) {
        val clampedRatio = (initialAngleDegrees / MetronomePhysics.MAX_SWING_DEGREES).coerceIn(-1f, 1f)
        val initialPhase = kotlin.math.acos(clampedRatio.toDouble()) / Math.PI
        startInternal(scope = scope, initialBeatPhase = initialPhase)
    }

    /**
     * Inicia o pêndulo (opcionalmente a partir de um lado empurrado pelo usuário: direita ou esquerda).
     */
    fun start(scope: CoroutineScope, startRightSide: Boolean = true) {
        startInternal(scope = scope, initialBeatPhase = if (startRightSide) 0.0 else 1.0)
    }

    private fun startInternal(scope: CoroutineScope, initialBeatPhase: Double) {
        loopJob?.cancel()
        refreshHeadphoneStatus()

        val initialAngle = MetronomePhysics.pendulumAngleForBeatPhase(initialBeatPhase)
        _state.update {
            it.copy(
                isRunning = true,
                currentBeat = 1,
                pendulumAngleDegrees = initialAngle
            )
        }

        loopJob = scope.launch(Dispatchers.Default) {
            var beatPhase = initialBeatPhase
            var lastTickIndex = kotlin.math.floor(beatPhase).toLong()
            var beatInBar = 1
            var lastNano = SystemClock.elapsedRealtimeNanos()

            // Dispara o primeiro pulso imediatamente ao iniciar
            triggerBeatFeedback(isAccent = true)

            while (isActive && _state.value.isRunning) {
                delay(16L) // ~60fps para física fluida do pêndulo
                val nowNano = SystemClock.elapsedRealtimeNanos()
                val dtSec = ((nowNano - lastNano) / 1_000_000_000.0).coerceIn(0.001, 0.1)
                lastNano = nowNano

                val snapshot = _state.value
                val beatsPerSec = snapshot.bpm / 60.0
                beatPhase += beatsPerSec * dtSec

                val tickIndex = kotlin.math.floor(beatPhase).toLong()
                if (tickIndex > lastTickIndex) {
                    lastTickIndex = tickIndex
                    val bars = snapshot.timeSignature.beatsPerBar
                    beatInBar = if (bars <= 1) 1 else (beatInBar % bars) + 1
                    val isAccent = bars > 1 && beatInBar == 1
                    triggerBeatFeedback(isAccent = isAccent)
                }

                val angle = MetronomePhysics.pendulumAngleForBeatPhase(beatPhase)
                _state.update {
                    it.copy(
                        currentBeat = beatInBar,
                        pendulumAngleDegrees = angle
                    )
                }
            }
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
        _state.update {
            it.copy(
                isRunning = false,
                currentBeat = 0,
                pendulumAngleDegrees = 0f
            )
        }
    }

    private fun triggerBeatFeedback(isAccent: Boolean) {
        val snap = _state.value
        val headphones = areHeadphonesConnected()
        val muteAudioForMic = recordingInProgress && !headphones

        if (snap.headphonesConnected != headphones || snap.mutedForMicSafety != (muteAudioForMic && snap.feedbackMode != MetronomeFeedbackMode.POCKET_VIBRATION)) {
            _state.update {
                it.copy(
                    headphonesConnected = headphones,
                    mutedForMicSafety = muteAudioForMic && snap.feedbackMode != MetronomeFeedbackMode.POCKET_VIBRATION
                )
            }
        }

        val shouldPlayAudio = snap.feedbackMode != MetronomeFeedbackMode.POCKET_VIBRATION && !muteAudioForMic
        val shouldVibrate = snap.feedbackMode == MetronomeFeedbackMode.POCKET_VIBRATION ||
            snap.feedbackMode == MetronomeFeedbackMode.AUDIO_AND_VIBRATION

        if (shouldPlayAudio) {
            playClickPcm(if (isAccent) accentClickPcm else normalClickPcm)
        }
        if (shouldVibrate) {
            triggerVibration(isAccent)
        }
    }

    private fun triggerVibration(isAccent: Boolean) {
        val vib = vibrator ?: return
        try {
            val durationMs = if (isAccent) 48L else 24L
            val amplitude = if (isAccent) 255 else 145
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun playClickPcm(pcm: ShortArray) {
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(pcm.size * 2)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            // Libera o track curto após tocar (~60ms)
            Thread {
                try {
                    Thread.sleep(75L)
                    track.stop()
                } catch (_: Exception) {
                } finally {
                    try {
                        track.release()
                    } catch (_: Exception) {
                    }
                }
            }.start()
        } catch (_: Exception) {
        }
    }

    /**
     * Sintetiza o clique seco de um metrônomo mecânico vintage (madeira/taktell)
     * e o toque de sino/acento característico no tempo 1 do compasso.
     */
    private fun synthesizeClick(isAccent: Boolean): ShortArray {
        val durationSec = if (isAccent) 0.055 else 0.038
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val f1 = if (isAccent) 1680.0 else 980.0
        val f2 = if (isAccent) 3320.0 else 2100.0
        val decayRate = if (isAccent) 65.0 else 110.0

        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-decayRate * t)
            val body = 0.72 * sin(2.0 * PI * f1 * t) + 0.28 * sin(2.0 * PI * f2 * t)
            val sample = (body * env * 0.9 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    fun release() {
        stop()
    }
}
