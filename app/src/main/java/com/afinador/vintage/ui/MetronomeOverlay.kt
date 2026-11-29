package com.afinador.vintage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.afinador.vintage.audio.MetronomeEngine
import com.afinador.vintage.model.MetronomeFeedbackMode
import com.afinador.vintage.model.MetronomePhysics
import com.afinador.vintage.model.TimeSignature
import com.afinador.vintage.ui.components.AnalogMetronomeView
import com.afinador.vintage.ui.components.VintageWoodBackground
import com.afinador.vintage.ui.theme.VintageColors
import kotlin.math.roundToInt

/**
 * Tela do Metrônomo Vintage + Teenage Engineering:
 * - Pêndulo analógico interativo com peso deslizante (arraste vertical = BPM, empurre lateral = iniciar);
 * - Input fino de BPM (-5, -1, +1, +5, digitação exata e Tap Tempo);
 * - Seletor de compasso (1/4 a 7/8);
 * - Modo Bolso (feedback por vibração silenciosa) e detecção de fones de ouvido para gravação simultânea.
 */
@Composable
fun MetronomeOverlay(
    engine: MetronomeEngine,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val state by engine.state.collectAsState()
    val tapTimestamps = remember { mutableStateListOf<Long>() }
    var showBpmInputDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        engine.refreshHeadphoneStatus()
    }

    Box(modifier = modifier.fillMaxSize()) {
        VintageWoodBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Cabeçalho com botão voltar + status de fones de ouvido
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(VintageColors.KeycapTop)
                        .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = VintageColors.InkDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "VOLTAR",
                        color = VintageColors.InkDark,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }

                // Indicador de fones de ouvido (para gravação simultânea)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(VintageColors.OledBackground)
                        .border(1.dp, VintageColors.OledBorder, RoundedCornerShape(8.dp))
                        .clickable { engine.refreshHeadphoneStatus() }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = if (state.headphonesConnected) VintageColors.LedGreen else VintageColors.TextMutedOnOled,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (state.headphonesConnected) "FONES OK • REC SYNC" else "SEM FONES",
                        color = if (state.headphonesConnected) VintageColors.LedGreen else VintageColors.TextMutedOnOled,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }
            }

            // Visor OLED do Metrônomo (BPM clicável p/ input exato + compasso + LEDs de batida)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VintageColors.ChassisBevelShadow.copy(alpha = 0.55f))
                    .padding(2.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(VintageColors.OledBackground)
                    .border(1.dp, VintageColors.OledBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showBpmInputDialog = true }
                                .padding(end = 6.dp)
                        ) {
                            Text(
                                text = "${state.bpm}",
                                color = VintageColors.TextOnOled,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp,
                                letterSpacing = (-1).sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.padding(bottom = 5.dp)) {
                                Text(
                                    text = "BPM",
                                    color = VintageColors.TeOrange,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = MetronomePhysics.tempoMarking(state.bpm),
                                    color = VintageColors.TextMutedOnOled,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = state.timeSignature.label,
                                color = VintageColors.TextOnOled,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = state.feedbackMode.shortLabel,
                                color = if (state.feedbackMode == MetronomeFeedbackMode.POCKET_VIBRATION) {
                                    VintageColors.LedGreen
                                } else {
                                    VintageColors.TeOrange
                                },
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // LEDs de compasso (batida atual iluminada)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val beats = state.timeSignature.beatsPerBar
                        for (b in 1..beats) {
                            val active = state.isRunning && state.currentBeat == b
                            val color = when {
                                active && b == 1 -> VintageColors.TeOrange
                                active -> VintageColors.LedGreen
                                else -> Color(0xFF23262E)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (b == 1) 7.dp else 5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(color)
                            )
                        }
                    }
                }
            }

            // Metrônomo Analógico Interativo com Física de Pêndulo
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                AnalogMetronomeView(
                    bpm = state.bpm,
                    pendulumAngleDegrees = state.pendulumAngleDegrees,
                    isRunning = state.isRunning,
                    isAccentBeat = state.currentBeat == 1,
                    onBpmChanged = { engine.setBpm(it) },
                    onPushStartAngle = { releaseAngle -> engine.startFromAngle(scope, releaseAngle) },
                    onStopPendulum = { engine.stop() }
                )
            }

            Text(
                text = "ARRASTE O PESO P/ BPM • EMPURRE O PÊNDULO P/ INICIAR",
                color = VintageColors.InkMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Controles finos de BPM + Play/Stop + Tap Tempo
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FineStepButton(label = "-5", onClick = { engine.adjustBpm(-5) }, modifier = Modifier.weight(1f))
                FineStepButton(label = "-1", onClick = { engine.adjustBpm(-1) }, modifier = Modifier.weight(1f))

                // Botão Play / Stop laranja TE
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            if (state.isRunning) {
                                Brush.verticalGradient(listOf(VintageColors.KeycapDarkTop, VintageColors.KeycapDarkBottom))
                            } else {
                                Brush.verticalGradient(listOf(VintageColors.TeOrange, VintageColors.TeOrangeDark))
                            }
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { engine.toggle(scope) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isRunning) "Parar" else "Iniciar",
                        tint = if (state.isRunning) VintageColors.TeOrange else Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                FineStepButton(label = "+1", onClick = { engine.adjustBpm(1) }, modifier = Modifier.weight(1f))
                FineStepButton(label = "+5", onClick = { engine.adjustBpm(5) }, modifier = Modifier.weight(1f))

                // Tap Tempo
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .weight(1.25f)
                        .shadow(3.dp, RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp))
                        .background(VintageColors.KeycapDarkBottom)
                        .clickable {
                            val now = System.currentTimeMillis()
                            if (tapTimestamps.isNotEmpty() && now - tapTimestamps.last() > 2000L) {
                                tapTimestamps.clear()
                            }
                            tapTimestamps.add(now)
                            if (tapTimestamps.size > 5) tapTimestamps.removeAt(0)
                            if (tapTimestamps.size >= 2) {
                                val diffs = tapTimestamps.zipWithNext { a, b -> b - a }
                                val avgMs = diffs.average()
                                if (avgMs > 0) {
                                    engine.setBpm((60_000.0 / avgMs).roundToInt())
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = "Tap Tempo",
                            tint = VintageColors.TeOrange,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "TAP",
                            color = VintageColors.TextOnOled,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Painel inferior: Seletor de Compasso + Modo Bolso (Vibração)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VintageColors.ChassisDark.copy(alpha = 0.78f))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Linha de compassos (1/4 a 7/8)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimeSignature.entries.forEach { sig ->
                        val selected = state.timeSignature == sig
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (selected) VintageColors.OledBackground else VintageColors.KeycapTop)
                                .border(
                                    1.dp,
                                    if (selected) VintageColors.TeOrange else Color.White.copy(alpha = 0.75f),
                                    RoundedCornerShape(7.dp)
                                )
                                .clickable { engine.setTimeSignature(sig) }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = sig.label,
                                color = if (selected) VintageColors.TeOrange else VintageColors.InkDark,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Seletor de Feedback: Som | Som + Vibração | Modo Bolso (Só Vibração)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetronomeFeedbackMode.entries.forEach { mode ->
                        val selected = state.feedbackMode == mode
                        val icon = when (mode) {
                            MetronomeFeedbackMode.AUDIO_ONLY -> Icons.AutoMirrored.Rounded.VolumeUp
                            MetronomeFeedbackMode.AUDIO_AND_VIBRATION -> Icons.Rounded.Vibration
                            MetronomeFeedbackMode.POCKET_VIBRATION -> Icons.Rounded.Vibration
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        selected && mode == MetronomeFeedbackMode.POCKET_VIBRATION -> VintageColors.OledBackground
                                        selected -> VintageColors.TeOrange
                                        else -> VintageColors.KeycapTop
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        selected && mode == MetronomeFeedbackMode.POCKET_VIBRATION -> VintageColors.LedGreen
                                        selected -> VintageColors.TeOrange
                                        else -> Color.White.copy(alpha = 0.8f)
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { engine.setFeedbackMode(mode) }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.label,
                                tint = when {
                                    selected && mode == MetronomeFeedbackMode.POCKET_VIBRATION -> VintageColors.LedGreen
                                    selected -> Color.White
                                    else -> VintageColors.InkDark
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = mode.shortLabel,
                                color = when {
                                    selected && mode == MetronomeFeedbackMode.POCKET_VIBRATION -> VintageColors.LedGreen
                                    selected -> Color.White
                                    else -> VintageColors.InkDark
                                },
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBpmInputDialog) {
        BpmDirectInputDialog(
            currentBpm = state.bpm,
            onConfirm = { newBpm ->
                engine.setBpm(newBpm)
                showBpmInputDialog = false
            },
            onDismiss = { showBpmInputDialog = false }
        )
    }
}

@Composable
private fun FineStepButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .shadow(3.dp, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.verticalGradient(listOf(VintageColors.KeycapTop, VintageColors.KeycapBottom))
            )
            .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = VintageColors.InkDark,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun BpmDirectInputDialog(
    currentBpm: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember(currentBpm) { mutableStateOf(currentBpm.toString()) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(VintageColors.ChassisLight)
                .border(2.dp, VintageColors.AluminumDark.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(18.dp)
        ) {
            Text(
                text = "TEMPO EXATO (${MetronomePhysics.MIN_BPM}–${MetronomePhysics.MAX_BPM})",
                color = VintageColors.InkDark,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) input = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = VintageColors.InkDark
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VintageColors.TeOrange,
                    unfocusedBorderColor = VintageColors.AluminumDark,
                    cursorColor = VintageColors.TeOrange,
                    focusedContainerColor = VintageColors.KeycapTop,
                    unfocusedContainerColor = VintageColors.KeycapTop
                )
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(VintageColors.KeycapDarkBottom)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "CANCELAR",
                        color = VintageColors.TextOnOled,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(VintageColors.TeOrange)
                        .clickable {
                            val parsed = input.toIntOrNull() ?: currentBpm
                            onConfirm(MetronomePhysics.clampBpm(parsed))
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "APLICAR",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
