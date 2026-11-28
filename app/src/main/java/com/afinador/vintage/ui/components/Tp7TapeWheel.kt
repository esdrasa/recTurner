package com.afinador.vintage.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import com.afinador.vintage.model.TransportState
import com.afinador.vintage.ui.theme.VintageColors
import kotlin.math.PI
import kotlin.math.atan2

/**
 * Roda motorizada central inspirada no gravador Teenage Engineering TP-7:
 * - Gira automaticamente durante a gravação e a reprodução;
 * - Possui cavidade circular (finger dimple) usinada para apoiar o dedo;
 * - Permite tocar, frear e girar para frente/trás produzindo efeito real de DJ Scratch.
 */
@Composable
fun Tp7TapeWheel(
    wheelAngleDegrees: Float,
    progressFraction: Float,
    transportState: TransportState,
    canScratch: Boolean,
    onScratchStart: () -> Unit,
    onScratchDelta: (deltaDegrees: Float, deltaSeconds: Float) -> Unit,
    onScratchEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(canScratch) {
                if (!canScratch) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    var lastAngle = Math.toDegrees(
                        atan2((down.position.y - cy).toDouble(), (down.position.x - cx).toDouble())
                    ).toFloat()
                    var lastTimeMs = down.uptimeMillis

                    onScratchStart()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            break
                        }

                        val currentAngle = Math.toDegrees(
                            atan2(
                                (change.position.y - cy).toDouble(),
                                (change.position.x - cx).toDouble()
                            )
                        ).toFloat()

                        var delta = currentAngle - lastAngle
                        // Normaliza o cruzamento de ±180°
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f

                        val nowMs = change.uptimeMillis
                        val dtSec = ((nowMs - lastTimeMs).coerceAtLeast(8L)) / 1000f

                        if (delta != 0f) {
                            onScratchDelta(delta, dtSec)
                            lastAngle = currentAngle
                            lastTimeMs = nowMs
                        }
                        change.consume()
                    }

                    onScratchEnd()
                }
            }
    ) {
        val diameter = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        val wellRadius = diameter * 0.47f
        val discRadius = diameter * 0.425f

        // 1. Rebaixo circular usinado no chassi (well)
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.24f),
                    VintageColors.ChassisDark,
                    Color.White.copy(alpha = 0.75f)
                ),
                start = center - Offset(wellRadius, wellRadius),
                end = center + Offset(wellRadius, wellRadius)
            ),
            radius = wellRadius,
            center = center
        )

        // Interior escuro do rebaixo
        drawCircle(
            color = VintageColors.OledSurface,
            radius = wellRadius * 0.965f,
            center = center
        )

        // 2. Anel de progresso / estado ao redor do disco
        val ringR = wellRadius * 0.945f
        val ringColor = when (transportState) {
            TransportState.RECORDING -> VintageColors.TeOrange
            TransportState.SCRATCHING -> VintageColors.TeBlue
            TransportState.PLAYING -> VintageColors.LedGreen
            else -> VintageColors.InkMuted.copy(alpha = 0.35f)
        }

        // Trilho base do anel
        drawCircle(
            color = Color.White.copy(alpha = 0.08f),
            radius = ringR,
            center = center,
            style = Stroke(width = 4.5f)
        )

        if (transportState == TransportState.RECORDING) {
            // Arco rotativo durante a gravação
            drawArc(
                color = ringColor,
                startAngle = wheelAngleDegrees - 90f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - ringR, center.y - ringR),
                size = Size(ringR * 2f, ringR * 2f),
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
        } else if (progressFraction > 0.001f) {
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = progressFraction * 360f,
                useCenter = false,
                topLeft = Offset(center.x - ringR, center.y - ringR),
                size = Size(ringR * 2f, ringR * 2f),
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
        }

        // Sombra projetada do disco motorizado
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
                center = center + Offset(0f, discRadius * 0.05f),
                radius = discRadius * 1.08f
            ),
            radius = discRadius * 1.08f,
            center = center + Offset(0f, discRadius * 0.05f)
        )

        // 3. Disco giratório TP-7 em alumínio anodizado escovado
        rotate(degrees = wheelAngleDegrees, pivot = center) {
            // Corpo principal com brilho cônico metálico
            drawCircle(
                brush = Brush.sweepGradient(
                    0.00f to Color(0xFFE2E4E0),
                    0.15f to Color(0xFFF7F8F6),
                    0.32f to Color(0xFFC7C9C5),
                    0.50f to Color(0xFFE7E9E5),
                    0.68f to Color(0xFFF6F7F5),
                    0.84f to Color(0xFFC5C7C3),
                    1.00f to Color(0xFFE2E4E0),
                    center = center
                ),
                radius = discRadius,
                center = center
            )

            // Borda externa chanfrada clara
            drawCircle(
                color = Color.White.copy(alpha = 0.8f),
                radius = discRadius * 0.99f,
                center = center,
                style = Stroke(width = 2.0f)
            )

            // Micro-sulcos concêntricos usinados no torno (característica do disco TP-7)
            for (factor in listOf(0.88f, 0.76f, 0.64f, 0.50f, 0.36f)) {
                drawCircle(
                    color = Color.Black.copy(alpha = 0.055f),
                    radius = discRadius * factor,
                    center = center,
                    style = Stroke(width = 1.0f)
                )
            }

            // Linha radial discreta de índice + marcador laranja na borda
            drawLine(
                color = VintageColors.TeOrange,
                start = Offset(center.x, center.y - discRadius * 0.96f),
                end = Offset(center.x, center.y - discRadius * 0.84f),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )

            // 3 marcas sutis a 120° para reforçar a percepção de giro
            for (deg in listOf(120, 240)) {
                val rad = (deg - 90.0) * PI / 180.0
                val x1 = center.x + kotlin.math.cos(rad).toFloat() * discRadius * 0.94f
                val y1 = center.y + kotlin.math.sin(rad).toFloat() * discRadius * 0.94f
                val x2 = center.x + kotlin.math.cos(rad).toFloat() * discRadius * 0.86f
                val y2 = center.y + kotlin.math.sin(rad).toFloat() * discRadius * 0.86f
                drawLine(
                    color = VintageColors.InkMuted.copy(alpha = 0.45f),
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round
                )
            }

            // Cavidade circular côncava para o dedo (TP-7 Finger Dimple)
            val dimpleCenter = Offset(center.x + discRadius * 0.48f, center.y - discRadius * 0.28f)
            val dimpleR = discRadius * 0.19f
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFA9ACA6),
                        Color(0xFFD5D7D3),
                        Color(0xFFF6F7F5)
                    ),
                    start = dimpleCenter - Offset(dimpleR, dimpleR),
                    end = dimpleCenter + Offset(dimpleR, dimpleR)
                ),
                radius = dimpleR,
                center = dimpleCenter
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.16f),
                radius = dimpleR,
                center = dimpleCenter,
                style = Stroke(width = 1.6f)
            )
            // Micro ponto central dentro da cavidade do dedo
            drawCircle(
                color = if (transportState == TransportState.SCRATCHING) {
                    VintageColors.TeOrange
                } else {
                    VintageColors.InkMuted.copy(alpha = 0.35f)
                },
                radius = dimpleR * 0.16f,
                center = dimpleCenter
            )
        }

        // 4. Eixo / calota central metálica usinada
        val hubR = discRadius * 0.18f
        drawCircle(
            color = VintageColors.KeycapDarkBottom,
            radius = hubR,
            center = center
        )
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    VintageColors.AluminumLight,
                    VintageColors.AluminumMid,
                    VintageColors.AluminumDark
                ),
                start = center - Offset(hubR, hubR),
                end = center + Offset(hubR, hubR)
            ),
            radius = hubR * 0.84f,
            center = center
        )
        // LED/pino central indicando estado ativo
        drawCircle(
            color = when (transportState) {
                TransportState.RECORDING -> VintageColors.TeOrange
                TransportState.PLAYING -> VintageColors.LedGreen
                TransportState.SCRATCHING -> VintageColors.TeBlue
                else -> VintageColors.OledBackground
            },
            radius = hubR * 0.28f,
            center = center
        )
    }
}
