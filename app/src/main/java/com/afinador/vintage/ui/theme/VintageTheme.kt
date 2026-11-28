package com.afinador.vintage.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Paleta inspirada no design industrial tátil da Teenage Engineering (OP-1 Field / TP-7 / Braun):
 * chassi de alumínio anodizado fosco, visor OLED preto profundo, teclas táteis off-white
 * e acentos icônicos em laranja sinalização, azul técnico e verde LED.
 */
object VintageColors {
    // Chassi de alumínio anodizado
    val ChassisLight = Color(0xFFE7E8E5)
    val ChassisMid = Color(0xFFDADBD7)
    val ChassisDark = Color(0xFFC5C7C2)
    val ChassisBevelLight = Color(0xFFF6F7F5)
    val ChassisBevelShadow = Color(0xFF9EA19B)

    // Metal usinado (aro CNC e parafusos)
    val AluminumLight = Color(0xFFF3F4F2)
    val AluminumMid = Color(0xFFC8CAC6)
    val AluminumDark = Color(0xFF7D807C)
    val AluminumShadow = Color(0xFF3E403E)

    // Visor OLED embutido
    val OledBackground = Color(0xFF0C0D0F)
    val OledSurface = Color(0xFF16181C)
    val OledBorder = Color(0xFF2E3138)

    // Face do mostrador analógico de precisão
    val DialFaceCenter = Color(0xFFF8F8F5)
    val DialFaceEdge = Color(0xFFE6E6E0)

    // Tinta e marcações técnicas
    val InkDark = Color(0xFF1A1B1E)
    val InkMuted = Color(0xFF6B6E75)
    val InkSubtle = Color(0xFFA2A5AC)

    // Acentos icônicos Teenage Engineering
    val TeOrange = Color(0xFFFF5500)
    val TeOrangeDark = Color(0xFFCC4000)
    val TeBlue = Color(0xFF2B7DE9)
    val TeOchre = Color(0xFFE5A419)
    val LedGreen = Color(0xFF1AD973)
    val LedGreenGlow = Color(0xFF55F59E)

    // Teclas táteis físicas (keycaps)
    val KeycapTop = Color(0xFFF4F4F1)
    val KeycapBottom = Color(0xFFE1E2DD)
    val KeycapDarkTop = Color(0xFF2C2E33)
    val KeycapDarkBottom = Color(0xFF1C1E22)

    val TextOnOled = Color(0xFFF4F5F7)
    val TextMutedOnOled = Color(0xFF8C9099)
}

private val TeColorScheme = lightColorScheme(
    primary = VintageColors.TeOrange,
    onPrimary = Color.White,
    secondary = VintageColors.TeBlue,
    onSecondary = Color.White,
    background = VintageColors.ChassisMid,
    onBackground = VintageColors.InkDark,
    surface = VintageColors.ChassisLight,
    onSurface = VintageColors.InkDark
)

@Composable
fun AfinadorVintageTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TeColorScheme,
        content = content
    )
}
