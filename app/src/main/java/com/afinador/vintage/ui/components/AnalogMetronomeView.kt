package com.afinador.vintage.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import com.afinador.vintage.model.MetronomePhysics
import com.afinador.vintage.ui.theme.VintageColors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Metrônomo analógico vintage com silhueta orgânica arredondada inspirada no Wittner Taktell Piccolo:
 * - Topo em arco/domo suave, laterais curvas e pezinhos cilíndricos na base;
 * - Ajuste manual 100% livre e contínuo do peso deslizante na haste (sem travar a cada BPM);
 * - Auto-play realista ao puxar/empurrar o pêndulo lateralmente e soltar (continua do ângulo exato).
 */
@Composable
fun AnalogMetronomeView(
    bpm: Int,
    pendulumAngleDegrees: Float,
    isRunning: Boolean,
    isAccentBeat: Boolean,
    onBpmChanged: (Int) -> Unit,
    onPushStartAngle: (releaseAngleDegrees: Float) -> Unit,
    onStopPendulum: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Mantém referências atualizadas sem reiniciar o pointerInput quando o BPM muda!
    val latestBpm by rememberUpdatedState(bpm)
    val latestRunning by rememberUpdatedState(isRunning)
    val latestAngle by rememberUpdatedState(pendulumAngleDegrees)
    val latestOnBpmChanged by rememberUpdatedState(onBpmChanged)
    val latestOnPushStart by rememberUpdatedState(onPushStartAngle)
    val latestOnStop by rememberUpdatedState(onStopPendulum)

    var isDraggingWeight by remember { mutableStateOf(false) }
    var freeWeightPosition by remember { mutableFloatStateOf(MetronomePhysics.bpmToWeightPosition(bpm)) }
    var isDraggingPendulum by remember { mutableStateOf(false) }
    var manualPendulumAngle by remember { mutableFloatStateOf(0f) }

    val displayedAngle = if (isDraggingPendulum) manualPendulumAngle else pendulumAngleDegrees
    val displayedWeightPos = if (isDraggingWeight) freeWeightPosition else MetronomePhysics.bpmToWeightPosition(bpm)

    val scaleNumberPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(34, 36, 42)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    val markingPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(88, 92, 102)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
    }

    val brandPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(240, 241, 238)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val cx = w / 2f
                    val pivotY = h * 0.72f
                    val scaleTopY = h * 0.14f
                    val scaleBottomY = h * 0.56f

                    val currentWeightPos = MetronomePhysics.bpmToWeightPosition(latestBpm)
                    val weightDist = (pivotY - scaleTopY) * (1f - currentWeightPos) +
                        (pivotY - scaleBottomY) * currentWeightPos
                    val curAngleRad = Math.toRadians(latestAngle.toDouble())
                    val weightX = cx + sin(curAngleRad).toFloat() * weightDist
                    val weightY = pivotY - cos(curAngleRad).toFloat() * weightDist

                    val distToWeight = hypot(
                        (down.position.x - weightX).toDouble(),
                        (down.position.y - weightY).toDouble()
                    )

                    val startX = down.position.x
                    val startY = down.position.y
                    var mode = if (distToWeight < w * 0.15f) "WEIGHT_OR_PENDULUM" else "NONE"
                    var moved = false

                    if (mode == "WEIGHT_OR_PENDULUM") {
                        freeWeightPosition = currentWeightPos
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break

                        val totalDx = change.position.x - startX
                        val totalDy = change.position.y - startY

                        if ((mode == "NONE" || mode == "WEIGHT_OR_PENDULUM") &&
                            (abs(totalDx) > 8f || abs(totalDy) > 8f)
                        ) {
                            moved = true
                            // Decide de forma natural: movimento predominantemente vertical = peso; lateral = pêndulo
                            mode = if (abs(totalDy) >= abs(totalDx) * 1.05f) {
                                isDraggingWeight = true
                                "WEIGHT"
                            } else {
                                isDraggingPendulum = true
                                "PENDULUM"
                            }
                        }

                        when (mode) {
                            "WEIGHT" -> {
                                // Projeta posição do dedo ao longo da haste (100% contínuo e livre!)
                                val angleRad = Math.toRadians(latestAngle.toDouble())
                                val dxFromPivot = change.position.x - cx
                                val dyFromPivot = pivotY - change.position.y
                                val distAlongRod = (dxFromPivot * sin(angleRad) + dyFromPivot * cos(angleRad)).toFloat()
                                val maxDist = pivotY - scaleTopY
                                val minDist = pivotY - scaleBottomY
                                val normalized = ((maxDist - distAlongRod) / (maxDist - minDist)).coerceIn(0f, 1f)

                                freeWeightPosition = normalized
                                val newBpm = MetronomePhysics.weightPositionToBpm(normalized)
                                if (newBpm != latestBpm) {
                                    latestOnBpmChanged(newBpm)
                                }
                                change.consume()
                            }
                            "PENDULUM" -> {
                                val angleRad = atan2(
                                    (change.position.x - cx).toDouble(),
                                    (pivotY - change.position.y).coerceAtLeast(24f).toDouble()
                                )
                                manualPendulumAngle = Math.toDegrees(angleRad).toFloat()
                                    .coerceIn(-MetronomePhysics.MAX_SWING_DEGREES, MetronomePhysics.MAX_SWING_DEGREES)
                                change.consume()
                            }
                        }
                    }

                    if (isDraggingPendulum) {
                        val releaseAngle = manualPendulumAngle
                        isDraggingPendulum = false
                        if (abs(releaseAngle) > 4f) {
                            // Auto-play imediato continuando exatamente do ângulo de soltura!
                            latestOnPushStart(releaseAngle)
                        } else if (latestRunning) {
                            latestOnStop()
                        }
                    } else if (!moved && down.position.y in (h * 0.08f)..(h * 0.85f)) {
                        // Toque direto no pêndulo: se parado, auto-play; se rodando, para!
                        if (latestRunning) {
                            latestOnStop()
                        } else {
                            latestOnPushStart(MetronomePhysics.MAX_SWING_DEGREES)
                        }
                    }
                    isDraggingWeight = false
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f

        val topY = h * 0.04f
        val bottomY = h * 0.91f
        val topRadius = w * 0.135f
        val bottomHalfW = w * 0.34f
        val pivotY = h * 0.72f
        val scaleTopY = h * 0.14f
        val scaleBottomY = h * 0.56f

        // Função auxiliar para silhueta arredondada estilo Wittner Taktell Piccolo
        fun buildRoundedBodyPath(offsetX: Float = 0f, offsetY: Float = 0f, inset: Float = 0f): Path {
            val tY = topY + offsetY + inset
            val bY = bottomY + offsetY - inset
            val tR = (topRadius - inset * 0.45f).coerceAtLeast(10f)
            val bHW = (bottomHalfW - inset).coerceAtLeast(24f)
            val cX = cx + offsetX

            return Path().apply {
                // Começa na base esquerda arredondada
                moveTo(cX - bHW + 18f, bY)
                // Base suavemente curva
                quadraticTo(cX, bY + 14f, cX + bHW - 18f, bY)
                // Canto inferior direito arredondado
                quadraticTo(cX + bHW, bY, cX + bHW, bY - 22f)
                // Lateral direita levemente convexa subindo até o arco superior
                cubicTo(
                    cX + bHW * 0.96f, tY + (bY - tY) * 0.52f,
                    cX + tR * 1.48f, tY + (bY - tY) * 0.14f,
                    cX + tR, tY + tR * 0.85f
                )
                // Domo superior bem arredondado (ogiva suave do Taktell Piccolo)
                cubicTo(
                    cX + tR * 0.75f, tY,
                    cX - tR * 0.75f, tY,
                    cX - tR, tY + tR * 0.85f
                )
                // Lateral esquerda levemente convexa descendo até a base
                cubicTo(
                    cX - tR * 1.48f, tY + (bY - tY) * 0.14f,
                    cX - bHW * 0.96f, tY + (bY - tY) * 0.52f,
                    cX - bHW, bY - 22f
                )
                // Canto inferior esquerdo arredondado
                quadraticTo(cX - bHW, bY, cX - bHW + 18f, bY)
                close()
            }
        }

        // 1. Sombra suave projetada no chassi
        drawPath(
            path = buildRoundedBodyPath(offsetX = 4f, offsetY = 10f),
            color = Color.Black.copy(alpha = 0.22f)
        )

        // Pezinhos cilíndricos arredondados na base (fiel ao Wittner Taktell Piccolo!)
        val footR = w * 0.036f
        val leftFoot = Offset(cx - bottomHalfW * 0.86f, bottomY + footR * 0.25f)
        val rightFoot = Offset(cx + bottomHalfW * 0.86f, bottomY + footR * 0.25f)
        drawCircle(color = Color(0xFF14161A), radius = footR, center = leftFoot)
        drawCircle(color = Color(0xFF2B2E36), radius = footR * 0.55f, center = leftFoot)
        drawCircle(color = Color(0xFF14161A), radius = footR, center = rightFoot)
        drawCircle(color = Color(0xFF2B2E36), radius = footR * 0.55f, center = rightFoot)

        // Chave lateral recartilhada de dar corda
        val keyY = h * 0.54f
        val keyStartX = cx + bottomHalfW * 0.82f
        drawLine(
            color = VintageColors.AluminumMid,
            start = Offset(keyStartX, keyY),
            end = Offset(keyStartX + w * 0.095f, keyY),
            strokeWidth = 6f,
            cap = StrokeCap.Round
        )
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(VintageColors.AluminumLight, VintageColors.AluminumDark)),
            topLeft = Offset(keyStartX + w * 0.08f, keyY - h * 0.028f),
            size = Size(w * 0.044f, h * 0.056f),
            cornerRadius = CornerRadius(8f, 8f)
        )

        // 2. Carcaça principal arredondada em grafite/preto acetinado
        val bodyPath = buildRoundedBodyPath()
        drawPath(
            path = bodyPath,
            brush = Brush.horizontalGradient(
                0.00f to Color(0xFF1D1F24),
                0.24f to Color(0xFF343841),
                0.50f to Color(0xFF23262D),
                0.82f to Color(0xFF17191E),
                1.00f to Color(0xFF101216)
            )
        )
        drawPath(
            path = bodyPath,
            color = Color.White.copy(alpha = 0.22f),
            style = Stroke(width = 2.0f)
        )

        // 3. Placa frontal metálica prateada com cantos arredondados (igual à imagem Taktell!)
        val plateTopY = topY + h * 0.048f
        val plateBottomY = h * 0.655f
        val plateTopR = topRadius * 0.72f
        val plateBotHW = bottomHalfW * 0.80f

        val platePath = Path().apply {
            moveTo(cx - plateBotHW + 14f, plateBottomY)
            quadraticTo(cx, plateBottomY + 12f, cx + plateBotHW - 14f, plateBottomY)
            quadraticTo(cx + plateBotHW, plateBottomY, cx + plateBotHW - 3f, plateBottomY - 16f)
            cubicTo(
                cx + plateBotHW * 0.88f, plateTopY + (plateBottomY - plateTopY) * 0.55f,
                cx + plateTopR * 1.40f, plateTopY + (plateBottomY - plateTopY) * 0.16f,
                cx + plateTopR, plateTopY + plateTopR * 0.75f
            )
            cubicTo(
                cx + plateTopR * 0.65f, plateTopY,
                cx - plateTopR * 0.65f, plateTopY,
                cx - plateTopR, plateTopY + plateTopR * 0.75f
            )
            cubicTo(
                cx - plateTopR * 1.40f, plateTopY + (plateBottomY - plateTopY) * 0.16f,
                cx - plateBotHW * 0.88f, plateTopY + (plateBottomY - plateTopY) * 0.55f,
                cx - plateBotHW + 3f, plateBottomY - 16f
            )
            quadraticTo(cx - plateBotHW, plateBottomY, cx - plateBotHW + 14f, plateBottomY)
            close()
        }
        drawPath(
            path = platePath,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFECEEEB), Color(0xFFDADCD8), Color(0xFFC8CBC6))
            )
        )
        drawPath(
            path = platePath,
            color = Color.Black.copy(alpha = 0.25f),
            style = Stroke(width = 1.4f)
        )

        // Faixa preta clássica na base da placa ("recTurner // TAKTELL") + 2 parafusinhos laterais
        val bandTopY = plateBottomY - h * 0.085f
        val bandHalfW = plateBotHW * 0.78f
        drawRoundRect(
            color = Color(0xFF15171C),
            topLeft = Offset(cx - bandHalfW, bandTopY),
            size = Size(bandHalfW * 2f, h * 0.056f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        brandPaint.textSize = w * 0.027f
        drawContext.canvas.nativeCanvas.drawText(
            "recTurner   TAKTELL",
            cx,
            bandTopY + h * 0.036f,
            brandPaint
        )
        // Parafusos prateados nos cantos inferiores da placa
        val screwY = plateBottomY - h * 0.022f
        drawCircle(color = VintageColors.AluminumLight, radius = 4.2f, center = Offset(cx - plateBotHW * 0.82f, screwY))
        drawCircle(color = VintageColors.AluminumLight, radius = 4.2f, center = Offset(cx + plateBotHW * 0.82f, screwY))

        // 4. Escala vertical graduada (40..208 BPM) + marcações italianas nas laterais (como na imagem!)
        val scaleMarks = listOf(40, 48, 56, 66, 76, 88, 100, 112, 126, 144, 168, 184, 200, 208)
        scaleNumberPaint.textSize = w * 0.025f
        markingPaint.textSize = w * 0.022f

        drawContext.canvas.nativeCanvas.apply {
            scaleMarks.forEachIndexed { idx, markBpm ->
                val pos = MetronomePhysics.bpmToWeightPosition(markBpm)
                val y = scaleTopY + pos * (scaleBottomY - scaleTopY)
                val isLeft = idx % 2 == 0
                val tickOffset = w * 0.042f

                drawLine(
                    color = VintageColors.InkDark.copy(alpha = 0.5f),
                    start = Offset(cx - tickOffset, y),
                    end = Offset(cx - tickOffset * 0.35f, y),
                    strokeWidth = 1.2f
                )
                drawLine(
                    color = VintageColors.InkDark.copy(alpha = 0.5f),
                    start = Offset(cx + tickOffset * 0.35f, y),
                    end = Offset(cx + tickOffset, y),
                    strokeWidth = 1.2f
                )

                val numX = if (isLeft) cx - w * 0.068f else cx + w * 0.068f
                drawText("$markBpm", numX, y + scaleNumberPaint.textSize * 0.35f, scaleNumberPaint)
            }

            // Blocos de texto italianos nas laterais (igual ao Wittner Taktell Piccolo!)
            val leftColX = cx - w * 0.165f
            val rightColX = cx + w * 0.165f
            drawText("Largo", leftColX, h * 0.33f, markingPaint)
            drawText("Adagio", leftColX, h * 0.40f, markingPaint)
            drawText("Moderato", leftColX, h * 0.47f, markingPaint)
            drawText("Presto", leftColX, h * 0.54f, markingPaint)

            drawText("Larghet.", rightColX, h * 0.33f, markingPaint)
            drawText("Andante", rightColX, h * 0.40f, markingPaint)
            drawText("Allegro", rightColX, h * 0.47f, markingPaint)
            drawText("Prestiss.", rightColX, h * 0.54f, markingPaint)
        }

        // 5. Fendas acústicas verticais na parte inferior escura (estilo Wittner Taktell)
        val ventTopY = h * 0.77f
        val ventBottomY = h * 0.875f
        val ventCount = 9
        val ventSpan = bottomHalfW * 1.16f
        for (i in 0 until ventCount) {
            val vx = cx - ventSpan / 2f + i * (ventSpan / (ventCount - 1))
            drawLine(
                color = Color(0xFF0A0B0E),
                start = Offset(vx, ventTopY),
                end = Offset(vx, ventBottomY),
                strokeWidth = 4.2f,
                cap = StrokeCap.Round
            )
        }

        // 6. HASTE DO PÊNDULO + CONTRAPESO + PESO DESLIZANTE (movimento 100% contínuo!)
        val pivot = Offset(cx, pivotY)
        val rodTopY = h * 0.095f
        val rodBottomY = h * 0.845f
        val weightY = scaleTopY + displayedWeightPos * (scaleBottomY - scaleTopY)

        rotate(degrees = displayedAngle, pivot = pivot) {
            // Sombra suave da haste
            drawLine(
                color = Color.Black.copy(alpha = 0.25f),
                start = Offset(cx + 4f, rodTopY + 4f),
                end = Offset(cx + 4f, rodBottomY + 4f),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )

            // Haste metálica
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(VintageColors.AluminumDark, VintageColors.AluminumLight, VintageColors.AluminumDark),
                    startX = cx - 3.5f,
                    endX = cx + 3.5f
                ),
                start = Offset(cx, rodTopY),
                end = Offset(cx, rodBottomY),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )

            // Contrapeso circular inferior grande em alumínio escovado (fiel à referência!)
            val bobCenter = Offset(cx, rodBottomY)
            val bobR = w * 0.072f
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = bobR,
                center = bobCenter + Offset(2f, 4f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(VintageColors.AluminumLight, VintageColors.AluminumMid, VintageColors.AluminumDark),
                    center = bobCenter - Offset(bobR * 0.28f, bobR * 0.28f),
                    radius = bobR * 1.25f
                ),
                radius = bobR,
                center = bobCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = bobR * 0.86f,
                center = bobCenter,
                style = Stroke(width = 1.4f)
            )

            // PESO DESLIZANTE arredondado estilo Wittner Taktell (com fenda central + linha laranja TE!)
            val wTopHalf = w * 0.068f
            val wBotHalf = w * 0.052f
            val wHalfH = h * 0.036f
            val weightPath = Path().apply {
                moveTo(cx - wTopHalf + 5f, weightY - wHalfH)
                lineTo(cx + wTopHalf - 5f, weightY - wHalfH)
                quadraticTo(cx + wTopHalf, weightY - wHalfH, cx + wTopHalf - 1f, weightY - wHalfH + 6f)
                lineTo(cx + wBotHalf, weightY + wHalfH - 6f)
                quadraticTo(cx + wBotHalf - 1f, weightY + wHalfH, cx + wBotHalf - 6f, weightY + wHalfH)
                lineTo(cx - wBotHalf + 6f, weightY + wHalfH)
                quadraticTo(cx - wBotHalf + 1f, weightY + wHalfH, cx - wBotHalf, weightY + wHalfH - 6f)
                lineTo(cx - wTopHalf + 1f, weightY - wHalfH + 6f)
                quadraticTo(cx - wTopHalf, weightY - wHalfH, cx - wTopHalf + 5f, weightY - wHalfH)
                close()
            }
            drawPath(
                path = weightPath,
                brush = Brush.linearGradient(
                    colors = listOf(VintageColors.AluminumLight, VintageColors.AluminumMid, VintageColors.AluminumDark),
                    start = Offset(cx - wTopHalf, weightY - wHalfH),
                    end = Offset(cx + wTopHalf, weightY + wHalfH)
                )
            )
            drawPath(
                path = weightPath,
                color = if (isDraggingWeight) VintageColors.TeOrange else Color.Black.copy(alpha = 0.45f),
                style = Stroke(width = if (isDraggingWeight) 2.8f else 1.5f)
            )

            // Fenda central + 2 pininhos do peso Taktell + ponteiro laranja TE
            drawLine(
                color = Color(0xFF1D1F24),
                start = Offset(cx, weightY - wHalfH + 4f),
                end = Offset(cx, weightY + wHalfH - 8f),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
            drawCircle(color = Color(0xFF2B2E35), radius = 2.6f, center = Offset(cx - wTopHalf * 0.46f, weightY - 2f))
            drawCircle(color = Color(0xFF2B2E35), radius = 2.6f, center = Offset(cx + wTopHalf * 0.46f, weightY - 2f))
            drawLine(
                color = if (isRunning && isAccentBeat) VintageColors.LedGreen else VintageColors.TeOrange,
                start = Offset(cx - wBotHalf * 0.72f, weightY + wHalfH * 0.48f),
                end = Offset(cx + wBotHalf * 0.72f, weightY + wHalfH * 0.48f),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
        }

        // 7. Barra frontal horizontal do pivô (arredondada com 2 parafusos laterais estilo Taktell!)
        val bridgeW = bottomHalfW * 1.18f
        drawRoundRect(
            color = Color(0xFF1D1F25),
            topLeft = Offset(cx - bridgeW / 2f, pivotY - 8f),
            size = Size(bridgeW, 16f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        drawCircle(color = VintageColors.AluminumLight, radius = 4.5f, center = Offset(cx - bridgeW * 0.42f, pivotY))
        drawCircle(color = VintageColors.AluminumLight, radius = 4.5f, center = Offset(cx + bridgeW * 0.42f, pivotY))
        drawCircle(
            color = if (isRunning) {
                if (isAccentBeat) VintageColors.LedGreen else VintageColors.TeOrange
            } else VintageColors.AluminumMid,
            radius = 3.5f,
            center = pivot
        )
    }
}
