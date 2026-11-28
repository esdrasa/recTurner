package com.afinador.vintage.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import com.afinador.vintage.model.TuningStatus
import com.afinador.vintage.ui.theme.VintageColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mostrador analógico circular de precisão industrial inspirado nos equipamentos
 * da Teenage Engineering (TP-7 / OP-1 Field) e instrumentos Braun:
 * aro de alumínio usinado CNC, escala técnica limpa de cents (-50 a +50),
 * agulha de alta precisão em laranja sinalização e disco central usinado.
 */
@Composable
fun VintageTunerDial(
    clampedCents: Float,
    isActive: Boolean,
    status: TuningStatus,
    a4ReferenceHz: Int,
    modifier: Modifier = Modifier
) {
    // Mapeia -50..+50 cents para -120°..+120° no mostrador circular
    val targetAngle = if (isActive) {
        (clampedCents / 50f) * 120f
    } else {
        0f
    }

    val animatedAngle by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 210f
        ),
        label = "needle_angle"
    )

    val monoBoldPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(26, 27, 30)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    val monoRegularPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(90, 94, 102)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
    }

    val techLabelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(122, 126, 134)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    ) {
        val diameter = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerRadius = diameter * 0.47f
        val bezelThickness = outerRadius * 0.115f
        val dialRadius = outerRadius - bezelThickness

        // 1. Sombra suave projetada sobre o chassi de alumínio
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.28f),
                    Color.Black.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = center + Offset(0f, outerRadius * 0.06f),
                radius = outerRadius * 1.13f
            ),
            radius = outerRadius * 1.13f,
            center = center + Offset(0f, outerRadius * 0.06f)
        )

        // 2. Aro metálico usinado em alumínio CNC
        drawMachinedAluminumBezel(center = center, outerRadius = outerRadius, dialRadius = dialRadius)

        // 3. Face limpa de instrumento de precisão off-white
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    VintageColors.DialFaceCenter,
                    VintageColors.DialFaceEdge
                ),
                center = center - Offset(dialRadius * 0.08f, dialRadius * 0.10f),
                radius = dialRadius * 1.08f
            ),
            radius = dialRadius,
            center = center
        )

        // Brilho sutil verde LED no topo quando afinado
        if (isActive && status == TuningStatus.IN_TUNE) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VintageColors.LedGreenGlow.copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = center - Offset(0f, dialRadius * 0.45f),
                    radius = dialRadius * 0.65f
                ),
                radius = dialRadius * 0.96f,
                center = center
            )
        }

        // 4. Linhas técnicas minimalistas (anéis concêntricos + eixos de calibração, sem rosa dos ventos)
        drawTechnicalGrid(center = center, dialRadius = dialRadius)

        // 5. Escala graduada de precisão (-50 a +50 cents)
        drawPrecisionScale(
            center = center,
            dialRadius = dialRadius,
            status = status,
            isActive = isActive,
            a4ReferenceHz = a4ReferenceHz,
            monoBoldPaint = monoBoldPaint,
            monoRegularPaint = monoRegularPaint,
            techLabelPaint = techLabelPaint
        )

        // 6. Sombra interna sutil do vidro recuado
        drawCircle(
            brush = Brush.radialGradient(
                0.82f to Color.Transparent,
                0.95f to Color.Black.copy(alpha = 0.09f),
                1.00f to Color.Black.copy(alpha = 0.24f),
                center = center,
                radius = dialRadius
            ),
            radius = dialRadius,
            center = center
        )

        // 7. Agulha de precisão industrial (laranja TE ou verde LED)
        drawPrecisionNeedle(
            center = center,
            dialRadius = dialRadius,
            angleDegrees = animatedAngle,
            isActive = isActive,
            isInTune = isActive && status == TuningStatus.IN_TUNE
        )

        // 8. Disco central usinado estilo TP-7 tape reel / encoder
        drawTp7CenterHub(
            center = center,
            hubRadius = dialRadius * 0.17f,
            angleDegrees = animatedAngle,
            isInTune = isActive && status == TuningStatus.IN_TUNE
        )

        // 9. Reflexo fino e limpo do cristal superior
        drawArc(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.28f),
                    Color.Transparent
                ),
                startY = center.y - dialRadius,
                endY = center.y - dialRadius * 0.15f
            ),
            startAngle = 205f,
            sweepAngle = 130f,
            useCenter = true,
            topLeft = Offset(center.x - dialRadius * 0.96f, center.y - dialRadius * 0.96f),
            size = Size(dialRadius * 1.92f, dialRadius * 1.92f)
        )
    }
}

private fun DrawScope.drawMachinedAluminumBezel(
    center: Offset,
    outerRadius: Float,
    dialRadius: Float
) {
    // Borda externa de contraste
    drawCircle(
        color = VintageColors.AluminumShadow.copy(alpha = 0.45f),
        radius = outerRadius,
        center = center
    )

    // Corpo do aro em alumínio anodizado fresado
    drawCircle(
        brush = Brush.sweepGradient(
            0.00f to VintageColors.AluminumMid,
            0.14f to VintageColors.AluminumLight,
            0.28f to VintageColors.AluminumDark,
            0.46f to VintageColors.AluminumMid,
            0.64f to VintageColors.AluminumLight,
            0.80f to VintageColors.AluminumDark,
            1.00f to VintageColors.AluminumMid,
            center = center
        ),
        radius = outerRadius * 0.992f,
        center = center
    )

    // Chanfro superior iluminado
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.85f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.25f)
            ),
            start = center - Offset(outerRadius, outerRadius),
            end = center + Offset(outerRadius, outerRadius)
        ),
        radius = outerRadius * 0.965f,
        center = center,
        style = Stroke(width = (outerRadius - dialRadius) * 0.18f)
    )

    // Anel interno escuro recuado ao redor do cristal
    drawCircle(
        color = VintageColors.OledSurface,
        radius = dialRadius + (outerRadius - dialRadius) * 0.16f,
        center = center
    )
}

private fun DrawScope.drawTechnicalGrid(center: Offset, dialRadius: Float) {
    val lineColor = VintageColors.InkDark.copy(alpha = 0.08f)

    // Anéis concêntricos de precisão
    drawCircle(
        color = lineColor,
        radius = dialRadius * 0.62f,
        center = center,
        style = Stroke(width = 1.2f)
    )
    drawCircle(
        color = lineColor,
        radius = dialRadius * 0.36f,
        center = center,
        style = Stroke(width = 1.0f)
    )

    // Cruz fina de calibração (hairline)
    val crossR = dialRadius * 0.56f
    drawLine(
        color = lineColor,
        start = Offset(center.x - crossR, center.y),
        end = Offset(center.x + crossR, center.y),
        strokeWidth = 1.0f
    )
    drawLine(
        color = lineColor,
        start = Offset(center.x, center.y - crossR),
        end = Offset(center.x, center.y + crossR * 0.65f),
        strokeWidth = 1.0f
    )
}

private fun DrawScope.drawPrecisionScale(
    center: Offset,
    dialRadius: Float,
    status: TuningStatus,
    isActive: Boolean,
    a4ReferenceHz: Int,
    monoBoldPaint: Paint,
    monoRegularPaint: Paint,
    techLabelPaint: Paint
) {
    val outerTickR = dialRadius * 0.91f
    val majorInnerR = dialRadius * 0.79f
    val medInnerR = dialRadius * 0.83f
    val minorInnerR = dialRadius * 0.86f
    val numberR = dialRadius * 0.69f

    // Arco guia da zona ativa (-120° a +120°)
    val arcR = dialRadius * 0.925f
    drawArc(
        color = VintageColors.InkDark.copy(alpha = 0.18f),
        startAngle = 150f,
        sweepAngle = 240f,
        useCenter = false,
        topLeft = Offset(center.x - arcR, center.y - arcR),
        size = Size(arcR * 2f, arcR * 2f),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round)
    )

    // Arco de tolerância afinada (±3.5¢ ≈ ±8.4° ao redor do topo 270°)
    val inTuneColor = if (isActive && status == TuningStatus.IN_TUNE) {
        VintageColors.LedGreen
    } else {
        VintageColors.TeOrange.copy(alpha = 0.85f)
    }
    drawArc(
        color = inTuneColor,
        startAngle = 270f - 8.5f,
        sweepAngle = 17f,
        useCenter = false,
        topLeft = Offset(center.x - arcR, center.y - arcR),
        size = Size(arcR * 2f, arcR * 2f),
        style = Stroke(width = 5.5f, cap = StrokeCap.Butt)
    )

    // Ticks de -50¢ até +50¢ (passo de 2 cents = 4.8°)
    for (cent in -50..50 step 2) {
        val deg = (cent / 50f) * 120f
        val rad = (deg - 90.0) * PI / 180.0
        val isZero = cent == 0
        val isMajor = cent % 10 == 0
        val isMedium = cent % 5 == 0

        val startR = when {
            isZero -> majorInnerR - dialRadius * 0.03f
            isMajor -> majorInnerR
            isMedium -> medInnerR
            else -> minorInnerR
        }

        val tickColor = when {
            isZero -> inTuneColor
            isMajor -> VintageColors.InkDark
            else -> VintageColors.InkMuted.copy(alpha = 0.65f)
        }

        val strokeW = when {
            isZero -> 4.2f
            isMajor -> 2.4f
            isMedium -> 1.6f
            else -> 1.1f
        }

        drawLine(
            color = tickColor,
            start = Offset(
                center.x + cos(rad).toFloat() * startR,
                center.y + sin(rad).toFloat() * startR
            ),
            end = Offset(
                center.x + cos(rad).toFloat() * outerTickR,
                center.y + sin(rad).toFloat() * outerTickR
            ),
            strokeWidth = strokeW,
            cap = StrokeCap.Butt
        )
    }

    // Pontos minimalistas na parte inferior do mostrador (detalhe técnico TE)
    for (deg in 132..228 step 12) {
        val rad = (deg - 90.0) * PI / 180.0
        drawCircle(
            color = VintageColors.InkSubtle.copy(alpha = 0.5f),
            radius = 1.6f,
            center = Offset(
                center.x + cos(rad).toFloat() * outerTickR,
                center.y + sin(rad).toFloat() * outerTickR
            )
        )
    }

    // Rótulos técnicos limpos
    monoRegularPaint.textSize = dialRadius * 0.072f
    monoBoldPaint.textSize = dialRadius * 0.088f
    techLabelPaint.textSize = dialRadius * 0.068f

    val centLabels = listOf(-50, -30, -10, 0, 10, 30, 50)
    drawContext.canvas.nativeCanvas.apply {
        for (c in centLabels) {
            val deg = (c / 50f) * 120f
            val rad = (deg - 90.0) * PI / 180.0
            val x = center.x + cos(rad).toFloat() * numberR
            val y = center.y + sin(rad).toFloat() * numberR + monoRegularPaint.textSize * 0.35f
            val label = when {
                c > 0 -> "+$c"
                else -> "$c"
            }
            val paint = if (c == 0) monoBoldPaint else monoRegularPaint
            drawText(label, x, y, paint)
        }

        // Indicadores técnicos FLAT (♭) e SHARP (♯)
        val sideX = dialRadius * 0.45f
        val sideY = center.y + dialRadius * 0.28f
        drawText("♭ FLAT", center.x - sideX, sideY, techLabelPaint)
        drawText("SHARP ♯", center.x + sideX, sideY, techLabelPaint)

        // Gravação técnica inferior estilo serigrafia Teenage Engineering
        drawText(
            "A4=${a4ReferenceHz}HZ // CENTS",
            center.x,
            center.y + dialRadius * 0.67f,
            techLabelPaint
        )
    }
}

private fun DrawScope.drawPrecisionNeedle(
    center: Offset,
    dialRadius: Float,
    angleDegrees: Float,
    isActive: Boolean,
    isInTune: Boolean
) {
    val tipLength = dialRadius * 0.83f
    val tailLength = dialRadius * 0.22f
    val needleColor = when {
        isInTune -> VintageColors.LedGreen
        isActive -> VintageColors.TeOrange
        else -> VintageColors.TeOrange.copy(alpha = 0.72f)
    }

    // Sombra fina deslocada da agulha
    rotate(degrees = angleDegrees, pivot = center + Offset(3f, 5f)) {
        drawLine(
            color = Color.Black.copy(alpha = 0.18f),
            start = Offset(center.x + 3f, center.y + 5f + tailLength),
            end = Offset(center.x + 3f, center.y + 5f - tipLength),
            strokeWidth = dialRadius * 0.024f,
            cap = StrokeCap.Round
        )
    }

    // Haste da agulha de precisão
    rotate(degrees = angleDegrees, pivot = center) {
        // Contrapeso grafite
        drawLine(
            color = VintageColors.InkDark,
            start = Offset(center.x, center.y + tailLength),
            end = center,
            strokeWidth = dialRadius * 0.032f,
            cap = StrokeCap.Butt
        )

        // Ponteiro afilado laranja TE / verde LED
        val needlePath = Path().apply {
            moveTo(center.x, center.y - tipLength)
            lineTo(center.x + dialRadius * 0.020f, center.y)
            lineTo(center.x - dialRadius * 0.020f, center.y)
            close()
        }
        drawPath(path = needlePath, color = needleColor)
    }
}

/**
 * Disco central usinado inspirado no "tape reel" do gravador TP-7 da Teenage Engineering.
 */
private fun DrawScope.drawTp7CenterHub(
    center: Offset,
    hubRadius: Float,
    angleDegrees: Float,
    isInTune: Boolean
) {
    // Sombra projetada do disco
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = 0.32f), Color.Transparent),
            center = center + Offset(0f, hubRadius * 0.22f),
            radius = hubRadius * 1.45f
        ),
        radius = hubRadius * 1.45f,
        center = center + Offset(0f, hubRadius * 0.22f)
    )

    // Base escura anodizada
    drawCircle(
        color = VintageColors.KeycapDarkBottom,
        radius = hubRadius,
        center = center
    )

    // Face superior metálica prateada
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                VintageColors.AluminumLight,
                VintageColors.AluminumMid,
                VintageColors.AluminumDark
            ),
            start = center - Offset(hubRadius, hubRadius),
            end = center + Offset(hubRadius, hubRadius)
        ),
        radius = hubRadius * 0.86f,
        center = center
    )

    // Marcador excêntrico que gira junto com a agulha (referência direta ao disco do TP-7!)
    rotate(degrees = angleDegrees, pivot = center) {
        drawCircle(
            color = if (isInTune) VintageColors.LedGreen else VintageColors.TeOrange,
            radius = hubRadius * 0.17f,
            center = Offset(center.x, center.y - hubRadius * 0.52f)
        )
    }

    // Eixo central grafite
    drawCircle(
        color = VintageColors.OledBackground,
        radius = hubRadius * 0.24f,
        center = center
    )
}
