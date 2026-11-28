package com.afinador.vintage.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.afinador.vintage.model.GuitarString
import com.afinador.vintage.model.TuningPreset
import com.afinador.vintage.model.TuningStatus
import com.afinador.vintage.ui.theme.VintageColors
import kotlin.math.abs

/**
 * Visor OLED preto embutido estilo Teenage Engineering OP-1 Field:
 * exibe nota alvo, desvio em cents, barra segmentada LED e frequência em Hz.
 */
@Composable
fun TeOledDisplay(
    noteText: String,
    centsText: String,
    frequencyText: String,
    statusLabel: String,
    clampedCents: Float,
    isActive: Boolean,
    status: TuningStatus,
    modifier: Modifier = Modifier
) {
    val accentColor = when {
        isActive && status == TuningStatus.IN_TUNE -> VintageColors.LedGreen
        isActive -> VintageColors.TeOrange
        else -> VintageColors.TextMutedOnOled
    }

    // Rebaixo chanfrado externo do visor no chassi
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(VintageColors.ChassisBevelShadow.copy(alpha = 0.55f))
            .padding(2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(VintageColors.OledBackground)
            .border(1.dp, VintageColors.OledBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Linha superior: Nota grande + Cents + Hz
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = noteText,
                        color = VintageColors.TextOnOled,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        letterSpacing = (-1).sp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = centsText,
                        color = accentColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = frequencyText,
                        color = VintageColors.TextOnOled,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                    Text(
                        text = statusLabel,
                        color = accentColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Barra segmentada LED (15 segmentos, centro = 0¢)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val totalSegments = 15
                val centerIdx = totalSegments / 2
                val activeIdx = if (isActive) {
                    val normalized = (clampedCents / 50f).coerceIn(-1f, 1f)
                    (centerIdx + (normalized * centerIdx).toInt()).coerceIn(0, totalSegments - 1)
                } else {
                    -1
                }

                for (i in 0 until totalSegments) {
                    val isCenter = i == centerIdx
                    val isLit = isActive && (
                        i == activeIdx ||
                            (status == TuningStatus.IN_TUNE && abs(i - centerIdx) <= 1)
                        )
                    val segColor = when {
                        isLit && isCenter -> VintageColors.LedGreen
                        isLit && status == TuningStatus.IN_TUNE -> VintageColors.LedGreen
                        isLit -> VintageColors.TeOrange
                        isCenter -> VintageColors.OledBorder.copy(alpha = 0.9f)
                        else -> Color(0xFF1F2228)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (isCenter) 7.dp else 4.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(segColor)
                    )
                }
            }
        }
    }
}

/**
 * Teclas táteis físicas (keycaps estilo OP-1 / EP-133) com LED indicador individual
 * para selecionar, travar ou ouvir cada corda da afinação.
 */
@Composable
fun VintageStringPegRow(
    strings: List<GuitarString>,
    activeStringNumber: Int?,
    lockedStringIndex: Int?,
    isInTune: Boolean,
    onStringClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        strings.forEachIndexed { index, guitarString ->
            val isLocked = lockedStringIndex == index
            val isDetected = activeStringNumber == guitarString.stringNumber
            val isHighlighted = isLocked || isDetected

            val ledColor = when {
                isHighlighted && isInTune -> VintageColors.LedGreen
                isLocked -> VintageColors.TeOrange
                isDetected -> VintageColors.TeBlue
                else -> Color(0xFFAEB1AA)
            }

            val keycapBrush = if (isLocked) {
                Brush.verticalGradient(
                    listOf(VintageColors.KeycapDarkTop, VintageColors.KeycapDarkBottom)
                )
            } else {
                Brush.verticalGradient(
                    listOf(VintageColors.KeycapTop, VintageColors.KeycapBottom)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(
                            elevation = if (isLocked) 2.dp else 5.dp,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clip(RoundedCornerShape(10.dp))
                        .background(keycapBrush)
                        .border(
                            width = if (isHighlighted) 1.5.dp else 1.dp,
                            color = when {
                                isHighlighted && isInTune -> VintageColors.LedGreen
                                isLocked -> VintageColors.TeOrange
                                isDetected -> VintageColors.TeBlue
                                else -> Color.White.copy(alpha = 0.85f)
                            },
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onStringClick(index) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // LED embutido no topo da tecla
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(ledColor)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Nota da corda
                        Text(
                            text = guitarString.note.name,
                            color = if (isLocked) VintageColors.TextOnOled else VintageColors.InkDark,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (guitarString.note.name.length > 1) 13.sp else 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${guitarString.stringNumber}",
                        color = if (isHighlighted) VintageColors.InkDark else VintageColors.InkMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    if (isLocked) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Travada",
                            tint = VintageColors.TeOrange,
                            modifier = Modifier.size(9.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Painel de controle inferior estilo hardware tátil da Teenage Engineering:
 * botão laranja de Tom de Referência, seletor central de Afinação e botão de Calibração A4.
 */
@Composable
fun VintageGlossyBottomBar(
    preset: TuningPreset,
    a4ReferenceHz: Int,
    isAutoMode: Boolean,
    onReferenceToneClick: () -> Unit,
    onTuningSelectorClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(VintageColors.ChassisDark.copy(alpha = 0.72f))
            .navigationBarsPadding()
    ) {
        // Sulco chanfrado separando o painel inferior do chassi
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(VintageColors.ChassisBevelShadow.copy(alpha = 0.6f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.55f))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Botão físico laranja TE: Tom de Referência
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(VintageColors.TeOrange, VintageColors.TeOrangeDark)
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .clickable(onClick = onReferenceToneClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Tocar tom de referência",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Botão tátil central: Seletor de Afinação
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .shadow(3.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(VintageColors.KeycapTop, VintageColors.KeycapBottom)
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onTuningSelectorClick)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preset.name.uppercase(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = VintageColors.InkDark,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "${if (isAutoMode) "AUTO" else "MANUAL"} • ${preset.notesSummary}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = VintageColors.InkMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.UnfoldMore,
                    contentDescription = "Mudar afinação",
                    tint = VintageColors.TeOrange,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Botão físico escuro: Calibração A4 / Configurações
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .shadow(4.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(VintageColors.KeycapDarkTop, VintageColors.KeycapDarkBottom)
                        )
                    )
                    .border(1.dp, VintageColors.OledBorder, RoundedCornerShape(10.dp))
                    .clickable(onClick = onInfoClick),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Calibração",
                        tint = VintageColors.TextOnOled,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$a4ReferenceHz",
                        color = VintageColors.TeOrange,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}
