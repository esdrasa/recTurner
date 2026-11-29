package com.afinador.vintage.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.afinador.vintage.ui.theme.VintageColors

/**
 * Pequeno botão minimalista com ícone geométrico de metrônomo para posicionar
 * no canto superior direito ao círculo central (em ambos os modos TUNER e REC).
 */
@Composable
fun MinimalMetronomeCornerButton(
    isRunning: Boolean,
    isAccentBeat: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .shadow(4.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isRunning) {
                    Brush.verticalGradient(listOf(VintageColors.KeycapDarkTop, VintageColors.KeycapDarkBottom))
                } else {
                    Brush.verticalGradient(listOf(VintageColors.KeycapTop, VintageColors.KeycapBottom))
                }
            )
            .border(
                width = 1.2.dp,
                color = if (isRunning) VintageColors.TeOrange else Color.White.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            val iconColor = if (isRunning) VintageColors.TextOnOled else VintageColors.InkDark

            // Silhueta minimalista piramidal de metrônomo
            val body = Path().apply {
                moveTo(w * 0.34f, h * 0.14f)
                lineTo(w * 0.66f, h * 0.14f)
                lineTo(w * 0.84f, h * 0.88f)
                lineTo(w * 0.16f, h * 0.88f)
                close()
            }
            drawPath(path = body, color = iconColor, style = Stroke(width = 1.8f))

            // Base horizontal interna
            drawLine(
                color = iconColor.copy(alpha = 0.7f),
                start = Offset(w * 0.24f, h * 0.72f),
                end = Offset(w * 0.76f, h * 0.72f),
                strokeWidth = 1.4f
            )

            // Haste do pêndulo inclinada
            drawLine(
                color = VintageColors.TeOrange,
                start = Offset(w * 0.50f, h * 0.72f),
                end = Offset(w * 0.78f, h * 0.22f),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round
            )
            // Peso no pêndulo
            drawCircle(
                color = VintageColors.TeOrange,
                radius = 2.3f,
                center = Offset(w * 0.68f, h * 0.40f)
            )
        }

        // LED indicador pulsante quando o metrônomo está rodando
        if (isRunning) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = 4.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isAccentBeat) VintageColors.LedGreen else VintageColors.TeOrange)
            )
        }
    }
}
