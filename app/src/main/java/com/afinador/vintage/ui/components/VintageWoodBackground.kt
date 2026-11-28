package com.afinador.vintage.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.afinador.vintage.ui.theme.VintageColors

/**
 * Fundo de chassi industrial em alumínio anodizado fosco estilo Teenage Engineering (OP-1 / TP-7):
 * superfície metálica suave, sulcos de divisão sutis, grade de alto-falante perfurada no topo
 * e 4 parafusos de precisão usinados nos cantos.
 */
@Composable
fun VintageWoodBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Base de alumínio anodizado fosco com iluminação suave vinda do topo
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to VintageColors.ChassisLight,
                0.45f to VintageColors.ChassisMid,
                1.00f to VintageColors.ChassisDark
            )
        )

        // Micro-textura sutil de alumínio escovado horizontalmente
        val lineCount = 120
        val stepY = h / lineCount
        for (i in 0 until lineCount) {
            val y = i * stepY
            val alpha = if (i % 2 == 0) 0.025f else 0.015f
            val color = if (i % 3 == 0) Color.White.copy(alpha = alpha) else Color.Black.copy(alpha = alpha)
            drawLine(
                color = color,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f
            )
        }

        // Grade circular de micro-perfurações de alto-falante (assinatura visual OP-1 / TP-7)
        drawSpeakerGrille(
            center = Offset(w * 0.16f, h * 0.068f),
            radius = w * 0.075f
        )

        // 4 parafusos industriais chanfrados nos cantos do chassi
        val insetX = w * 0.055f
        val insetTop = h * 0.045f
        val insetBottom = h * 0.965f
        val screwR = w * 0.017f
        drawMachinedScrew(Offset(insetX, insetTop), screwR)
        drawMachinedScrew(Offset(w - insetX, insetTop), screwR)
        drawMachinedScrew(Offset(insetX, insetBottom), screwR)
        drawMachinedScrew(Offset(w - insetX, insetBottom), screwR)

        // Sombra suave nas extremidades do chassi para sensação de corpo físico 3D
        drawRect(
            brush = Brush.horizontalGradient(
                0.00f to Color.Black.copy(alpha = 0.09f),
                0.04f to Color.Transparent,
                0.96f to Color.Transparent,
                1.00f to Color.Black.copy(alpha = 0.09f)
            )
        )
    }
}

private fun DrawScope.drawSpeakerGrille(center: Offset, radius: Float) {
    val dotSpacing = radius * 0.30f
    val dotRadius = radius * 0.065f
    val steps = 3
    for (ix in -steps..steps) {
        for (iy in -steps..steps) {
            val dx = ix * dotSpacing
            val dy = iy * dotSpacing
            if (dx * dx + dy * dy <= radius * radius) {
                val pos = Offset(center.x + dx, center.y + dy)
                // Borda iluminada inferior do furo
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f),
                    radius = dotRadius,
                    center = pos + Offset(0f, 1.1f)
                )
                // Interior escuro do furo perfurado
                drawCircle(
                    color = VintageColors.InkDark.copy(alpha = 0.65f),
                    radius = dotRadius,
                    center = pos
                )
            }
        }
    }
}

private fun DrawScope.drawMachinedScrew(center: Offset, radius: Float) {
    // Rebaixo na carcaça
    drawCircle(
        color = Color.Black.copy(alpha = 0.18f),
        radius = radius * 1.18f,
        center = center + Offset(0f, 1f)
    )
    // Cabeça metálica do parafuso
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                VintageColors.AluminumLight,
                VintageColors.AluminumMid,
                VintageColors.AluminumDark
            ),
            start = center - Offset(radius, radius),
            end = center + Offset(radius, radius)
        ),
        radius = radius,
        center = center
    )
    drawCircle(
        color = VintageColors.AluminumShadow.copy(alpha = 0.45f),
        radius = radius,
        center = center,
        style = Stroke(width = 1f)
    )
    // Fenda minimalista inclinada a 45°
    val d = radius * 0.52f
    drawLine(
        color = VintageColors.AluminumShadow.copy(alpha = 0.75f),
        start = Offset(center.x - d, center.y - d),
        end = Offset(center.x + d, center.y + d),
        strokeWidth = 1.6f
    )
}
