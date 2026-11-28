package com.afinador.vintage.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.afinador.vintage.BuildConfig
import com.afinador.vintage.model.TuningCategory
import com.afinador.vintage.model.TuningPreset
import com.afinador.vintage.model.TuningPresets
import com.afinador.vintage.ui.theme.VintageColors
import kotlin.math.roundToInt

@Composable
fun TuningSelectorDialog(
    currentPreset: TuningPreset,
    onSelect: (TuningPreset) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<TuningCategory?>(null) }

    val filteredPresets = remember(selectedCategory) {
        if (selectedCategory == null) {
            TuningPresets.all
        } else {
            TuningPresets.all.filter { it.category == selectedCategory }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(16.dp))
                .background(VintageColors.ChassisLight)
                .border(2.dp, VintageColors.AluminumDark.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TUNING PRESETS",
                    color = VintageColors.InkDark,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "${filteredPresets.size} MODOS",
                    color = VintageColors.TeOrange,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filtros por categoria estilo chaves TE
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CategoryChip(
                    label = "TODAS",
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null }
                )
                TuningCategory.entries.forEach { cat ->
                    CategoryChip(
                        label = cat.label.uppercase(),
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredPresets, key = { it.id }) { preset ->
                    val isSelected = preset.id == currentPreset.id
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) VintageColors.OledBackground else VintageColors.KeycapTop
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) VintageColors.TeOrange else VintageColors.ChassisBevelShadow.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelect(preset) }
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = preset.name,
                                color = if (isSelected) VintageColors.TextOnOled else VintageColors.InkDark,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = preset.category.label.uppercase(),
                                color = if (isSelected) VintageColors.LedGreen else VintageColors.InkMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(3.dp))

                        Text(
                            text = preset.notesSummary,
                            color = VintageColors.TeOrange,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )

                        Text(
                            text = preset.subtitle,
                            color = if (isSelected) VintageColors.TextMutedOnOled else VintageColors.InkMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VintageColors.KeycapDarkBottom)
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "FECHAR",
                    color = VintageColors.TextOnOled,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) VintageColors.TeOrange else VintageColors.ChassisDark
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else VintageColors.InkDark,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun CalibrationInfoDialog(
    a4ReferenceHz: Int,
    onA4Change: (Int) -> Unit,
    onDismiss: () -> Unit
) {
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
                text = "CALIBRATION // A4",
                color = VintageColors.InkDark,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Leitura em estilo mini-OLED
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(VintageColors.OledBackground)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "REF PITCH",
                    color = VintageColors.TextMutedOnOled,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
                Text(
                    text = "$a4ReferenceHz.0 HZ",
                    color = VintageColors.TeOrange,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Slider(
                value = a4ReferenceHz.toFloat(),
                onValueChange = { onA4Change(it.roundToInt()) },
                valueRange = 430f..450f,
                steps = 19,
                colors = SliderDefaults.colors(
                    thumbColor = VintageColors.TeOrange,
                    activeTrackColor = VintageColors.TeOrange,
                    inactiveTrackColor = VintageColors.ChassisDark
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(432, 440, 442).forEach { presetHz ->
                    val active = a4ReferenceHz == presetHz
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) VintageColors.TeOrange else VintageColors.KeycapTop)
                            .border(
                                1.dp,
                                if (active) VintageColors.TeOrange else VintageColors.ChassisBevelShadow.copy(alpha = 0.5f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onA4Change(presetHz) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${presetHz}HZ",
                            color = if (active) Color.White else VintageColors.InkDark,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "• Toque em uma tecla de corda para travar nela e ouvir o tom de referência.\n" +
                    "• Toque novamente na mesma tecla para voltar ao modo AUTO.\n" +
                    "• Centralize a agulha na marca 0 até o LED ficar verde.",
                color = VintageColors.InkMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "recTurner v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                color = VintageColors.InkSubtle,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VintageColors.TeOrange)
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "OK",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
