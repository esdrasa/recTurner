package com.afinador.vintage.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.afinador.vintage.audio.AudioCaptureManager
import com.afinador.vintage.audio.MetronomeEngine
import com.afinador.vintage.audio.NoteMatcher
import com.afinador.vintage.audio.ReferenceTonePlayer
import com.afinador.vintage.model.AppMode
import com.afinador.vintage.model.TunerReading
import com.afinador.vintage.model.TuningPresets
import com.afinador.vintage.model.TuningStatus
import com.afinador.vintage.ui.components.CalibrationInfoDialog
import com.afinador.vintage.ui.components.MinimalMetronomeCornerButton
import com.afinador.vintage.ui.components.TeOledDisplay
import com.afinador.vintage.ui.components.TuningSelectorDialog
import com.afinador.vintage.ui.components.VintageGlossyBottomBar
import com.afinador.vintage.ui.components.VintageStringPegRow
import com.afinador.vintage.ui.components.VintageTunerDial
import com.afinador.vintage.ui.components.VintageWoodBackground
import com.afinador.vintage.ui.theme.VintageColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TunerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasAudioPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    var appMode by remember { mutableStateOf(AppMode.TUNER) }
    var currentPreset by remember { mutableStateOf(TuningPresets.Standard) }
    var a4ReferenceHz by remember { mutableIntStateOf(440) }
    var lockedStringIndex by remember { mutableStateOf<Int?>(null) }
    var showTuningDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showMetronome by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(TunerReading()) }

    val audioCapture = remember { AudioCaptureManager() }
    val tonePlayer = remember { ReferenceTonePlayer() }
    val metronomeEngine = remember { MetronomeEngine(context) }
    val metronomeState by metronomeEngine.state.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            tonePlayer.stop()
            metronomeEngine.release()
        }
    }

    // Só captura microfone para o afinador quando estiver no modo TUNER
    LaunchedEffect(appMode, hasAudioPermission, currentPreset, a4ReferenceHz, lockedStringIndex) {
        if (appMode != AppMode.TUNER || !hasAudioPermission) {
            reading = TunerReading()
            return@LaunchedEffect
        }
        audioCapture.pitchFlow().collect { sample ->
            val pitch = sample.pitch
            reading = if (pitch != null) {
                NoteMatcher.match(
                    detectedHz = pitch.frequencyHz,
                    confidence = pitch.confidence,
                    signalLevel = sample.signalLevel,
                    preset = currentPreset,
                    a4ReferenceHz = a4ReferenceHz.toDouble(),
                    lockedStringIndex = lockedStringIndex
                )
            } else {
                TunerReading(isActive = false, signalLevel = sample.signalLevel)
            }
        }
    }

    val metronomeMorph by animateFloatAsState(
        targetValue = if (showMetronome) 1f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "metronome_morph"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Chassi de alumínio anodizado fosco estilo Teenage Engineering
        VintageWoodBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Recuo sutil do fundo durante o morph para o metrônomo
                    val bgScale = 1f - 0.06f * metronomeMorph
                    scaleX = bgScale
                    scaleY = bgScale
                    alpha = 1f - 0.35f * metronomeMorph
                }
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Cabeçalho técnico recTurner + chave seletora física TUNER / REC
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "recTurner",
                    color = VintageColors.InkDark,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.5.sp
                )

                Spacer(modifier = Modifier.width(12.dp))

                // Chave seletora de modo estilo hardware TE
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(VintageColors.OledBackground)
                        .border(1.dp, VintageColors.OledBorder, RoundedCornerShape(8.dp))
                        .padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppMode.entries.forEach { mode ->
                        val selected = appMode == mode
                        val pillColor = when {
                            selected && mode == AppMode.RECORDER -> VintageColors.TeOrange
                            selected -> VintageColors.KeycapTop
                            else -> Color.Transparent
                        }
                        val textColor = when {
                            selected && mode == AppMode.RECORDER -> Color.White
                            selected -> VintageColors.InkDark
                            else -> VintageColors.TextMutedOnOled
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(pillColor)
                                .clickable {
                                    tonePlayer.stop()
                                    appMode = mode
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                color = textColor,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            // Transição com slide lateral entre TUNER e REC
            AnimatedContent(
                targetState = appMode,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    val toRecorder = targetState == AppMode.RECORDER
                    val duration = 320
                    if (toRecorder) {
                        (slideInHorizontally(tween(duration, easing = FastOutSlowInEasing)) { it } +
                            fadeIn(tween(duration))) togetherWith
                            (slideOutHorizontally(tween(duration, easing = FastOutSlowInEasing)) { -it / 2 } +
                                fadeOut(tween(duration / 2)))
                    } else {
                        (slideInHorizontally(tween(duration, easing = FastOutSlowInEasing)) { -it } +
                            fadeIn(tween(duration))) togetherWith
                            (slideOutHorizontally(tween(duration, easing = FastOutSlowInEasing)) { it / 2 } +
                                fadeOut(tween(duration / 2)))
                    }
                },
                label = "tuner_rec_slide"
            ) { mode ->
                if (mode == AppMode.RECORDER) {
                    RecorderSection(
                        hasAudioPermission = hasAudioPermission,
                        onRequestPermission = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        metronomeEngine = metronomeEngine,
                        onOpenMetronome = { showMetronome = true },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // MODO AFINADOR
                        val noteText = remember(reading, lockedStringIndex, currentPreset) {
                            when {
                                reading.isActive && reading.targetNote != null -> reading.targetNote!!.fullName
                                lockedStringIndex != null && lockedStringIndex!! in currentPreset.strings.indices ->
                                    currentPreset.strings[lockedStringIndex!!].note.fullName
                                else -> "--"
                            }
                        }

                        val centsText = remember(reading) {
                            if (reading.isActive) {
                                val centsInt = reading.cents.roundToInt()
                                when {
                                    centsInt > 0 -> "+${centsInt}¢"
                                    centsInt < 0 -> "${centsInt}¢"
                                    else -> "0¢"
                                }
                            } else {
                                "0¢"
                            }
                        }

                        val freqText = remember(reading, lockedStringIndex, currentPreset, a4ReferenceHz) {
                            when {
                                reading.isActive -> String.format(Locale.US, "%.1f HZ", reading.detectedFrequencyHz)
                                lockedStringIndex != null && lockedStringIndex!! in currentPreset.strings.indices -> {
                                    val targetHz = currentPreset.strings[lockedStringIndex!!].note.frequencyHz(a4ReferenceHz.toDouble())
                                    String.format(Locale.US, "%.1f HZ", targetHz)
                                }
                                else -> "A4=${a4ReferenceHz} HZ"
                            }
                        }

                        val statusLabel = remember(reading, hasAudioPermission) {
                            when {
                                !hasAudioPermission -> "MIC OFF"
                                !reading.isActive -> "READY"
                                reading.status == TuningStatus.IN_TUNE -> "IN TUNE"
                                reading.status == TuningStatus.FLAT -> "FLAT ♭"
                                reading.status == TuningStatus.SHARP -> "SHARP ♯"
                                else -> "READY"
                            }
                        }

                        TeOledDisplay(
                            noteText = noteText,
                            centsText = centsText,
                            frequencyText = freqText,
                            statusLabel = statusLabel,
                            clampedCents = reading.clampedCents,
                            isActive = reading.isActive,
                            status = reading.status
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            VintageTunerDial(
                                clampedCents = reading.clampedCents,
                                isActive = reading.isActive,
                                status = reading.status,
                                a4ReferenceHz = a4ReferenceHz
                            )

                            // Botão minimalista de metrônomo no canto superior direito ao círculo central
                            MinimalMetronomeCornerButton(
                                isRunning = metronomeState.isRunning,
                                isAccentBeat = metronomeState.currentBeat == 1,
                                onClick = { showMetronome = true },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 2.dp)
                            )
                        }

                        if (!hasAudioPermission) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 24.dp, vertical = 12.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(VintageColors.TeOrange)
                                    .clickable { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                                    .padding(horizontal = 22.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "ATIVAR MICROFONE",
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        } else if (!currentPreset.isChromatic && currentPreset.strings.isNotEmpty()) {
                            VintageStringPegRow(
                                strings = currentPreset.strings,
                                activeStringNumber = reading.targetStringNumber,
                                lockedStringIndex = lockedStringIndex,
                                isInTune = reading.isActive && reading.status == TuningStatus.IN_TUNE,
                                onStringClick = { index ->
                                    val clickedString = currentPreset.strings[index]
                                    if (lockedStringIndex == index) {
                                        lockedStringIndex = null
                                    } else {
                                        lockedStringIndex = index
                                        tonePlayer.playNote(
                                            scope = scope,
                                            frequencyHz = clickedString.note.frequencyHz(a4ReferenceHz.toDouble())
                                        )
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = if (lockedStringIndex != null) {
                                    "LOCKED // TOQUE NA TECLA PARA AUTO"
                                } else {
                                    "TOQUE NA CORDA PARA TRAVAR + OUVIR TOM"
                                },
                                color = VintageColors.InkMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        } else {
                            Text(
                                text = "CHROMATIC // DETECÇÃO LIVRE C1–B6",
                                color = VintageColors.InkMuted,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(vertical = 14.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        VintageGlossyBottomBar(
                            preset = currentPreset,
                            a4ReferenceHz = a4ReferenceHz,
                            isAutoMode = lockedStringIndex == null,
                            onReferenceToneClick = {
                                val freqToPlay = when {
                                    lockedStringIndex != null && lockedStringIndex!! in currentPreset.strings.indices ->
                                        currentPreset.strings[lockedStringIndex!!].note.frequencyHz(a4ReferenceHz.toDouble())
                                    reading.isActive && reading.targetFrequencyHz > 0.0 ->
                                        reading.targetFrequencyHz
                                    currentPreset.strings.isNotEmpty() ->
                                        currentPreset.strings.first().note.frequencyHz(a4ReferenceHz.toDouble())
                                    else -> a4ReferenceHz.toDouble()
                                }
                                tonePlayer.playNote(scope = scope, frequencyHz = freqToPlay)
                            },
                            onTuningSelectorClick = { showTuningDialog = true },
                            onInfoClick = { showInfoDialog = true }
                        )
                    }
                }
            }
        }

        // Transição de Morph saindo/voltando do botão do metrônomo no canto superior direito do círculo central
        if (metronomeMorph > 0.01f) {
            val morphCornerDp = ((1f - metronomeMorph) * 140f).dp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.86f, 0.30f)
                        val s = 0.14f + 0.86f * metronomeMorph
                        scaleX = s
                        scaleY = s
                        alpha = (metronomeMorph * 1.35f).coerceIn(0f, 1f)
                        shape = RoundedCornerShape(morphCornerDp)
                        clip = true
                    }
            ) {
                MetronomeOverlay(
                    engine = metronomeEngine,
                    onClose = { showMetronome = false }
                )
            }
        }
    }

    if (showTuningDialog) {
        TuningSelectorDialog(
            currentPreset = currentPreset,
            onSelect = { preset ->
                currentPreset = preset
                lockedStringIndex = null
                showTuningDialog = false
            },
            onDismiss = { showTuningDialog = false }
        )
    }

    if (showInfoDialog) {
        CalibrationInfoDialog(
            a4ReferenceHz = a4ReferenceHz,
            onA4Change = { a4ReferenceHz = it },
            onDismiss = { showInfoDialog = false }
        )
    }
}
