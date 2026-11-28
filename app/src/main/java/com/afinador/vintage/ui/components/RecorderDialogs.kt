package com.afinador.vintage.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.afinador.vintage.model.AudioBitrate
import com.afinador.vintage.model.AudioEffect
import com.afinador.vintage.model.RecordingItem
import com.afinador.vintage.ui.theme.VintageColors
import java.util.Locale

@Composable
fun BitrateSelectorDialog(
    currentBitrate: AudioBitrate,
    onSelect: (AudioBitrate) -> Unit,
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
                text = "REC BITRATE // AAC",
                color = VintageColors.InkDark,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioBitrate.entries.forEach { bitrate ->
                    val selected = bitrate == currentBitrate
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) VintageColors.OledBackground else VintageColors.KeycapTop)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) VintageColors.TeOrange else VintageColors.ChassisBevelShadow.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelect(bitrate) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = bitrate.label.uppercase(),
                                color = if (selected) VintageColors.TeOrange else VintageColors.InkDark,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = bitrate.description,
                                color = if (selected) VintageColors.TextMutedOnOled else VintageColors.InkMuted,
                                fontSize = 11.sp
                            )
                        }

                        if (selected) {
                            Text(
                                text = "ATIVO",
                                color = VintageColors.LedGreen,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
fun AudioEffectSelectorDialog(
    currentEffect: AudioEffect,
    onSelect: (AudioEffect) -> Unit,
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
                text = "AUDIO FX // FILTROS",
                color = VintageColors.InkDark,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioEffect.entries.forEach { effect ->
                    val selected = effect == currentEffect
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) VintageColors.OledBackground else VintageColors.KeycapTop)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) VintageColors.TeOrange else VintageColors.ChassisBevelShadow.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelect(effect) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = effect.label.uppercase(),
                                color = if (selected) VintageColors.TeOrange else VintageColors.InkDark,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = effect.description,
                                color = if (selected) VintageColors.TextMutedOnOled else VintageColors.InkMuted,
                                fontSize = 11.sp
                            )
                        }

                        if (selected) {
                            Text(
                                text = "ATIVO",
                                color = VintageColors.LedGreen,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
fun TakeActionsDropdownButton(
    iconTint: Color,
    activeEffectTag: String? = null,
    onOpenEffects: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Opções do take",
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(VintageColors.OledBackground)
                .border(1.dp, VintageColors.OledBorder, RoundedCornerShape(8.dp))
        ) {
            val fxText = if (activeEffectTag != null) "Filtros FX ($activeEffectTag)" else "Filtros FX"
            DropdownMenuItem(
                text = {
                    Text(
                        text = fxText,
                        color = VintageColors.TeOrange,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = VintageColors.TeOrange,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    expanded = false
                    onOpenEffects()
                }
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Renomear",
                        color = VintageColors.TextOnOled,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = VintageColors.TextOnOled,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    expanded = false
                    onRename()
                }
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Compartilhar",
                        color = VintageColors.TextOnOled,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = VintageColors.LedGreen,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    expanded = false
                    onShare()
                }
            )

            HorizontalDivider(color = VintageColors.OledBorder)

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Excluir",
                        color = Color(0xFFFF6B57),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF6B57),
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    expanded = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
fun RecordingsLibraryDialog(
    recordings: List<RecordingItem>,
    selectedFilePath: String?,
    activeEffect: AudioEffect,
    onSelect: (RecordingItem) -> Unit,
    onOpenEffects: (RecordingItem) -> Unit,
    onRenameRequest: (RecordingItem) -> Unit,
    onShare: (RecordingItem) -> Unit,
    onDelete: (RecordingItem) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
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
                    text = "TAPE LIBRARY",
                    color = VintageColors.InkDark,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "${recordings.size} TAKES",
                    color = VintageColors.TeOrange,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (recordings.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nenhuma gravação ainda.\nPressione REC para gravar.",
                        color = VintageColors.InkMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(recordings, key = { it.file.absolutePath }) { item ->
                        val isLoaded = item.file.absolutePath == selectedFilePath
                        val iconTint = if (isLoaded) VintageColors.TextOnOled else VintageColors.InkDark

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isLoaded) VintageColors.OledBackground else VintageColors.KeycapTop)
                                .border(
                                    width = if (isLoaded) 1.5.dp else 1.dp,
                                    color = if (isLoaded) VintageColors.TeOrange else VintageColors.ChassisBevelShadow.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelect(item) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (isLoaded) VintageColors.TextOnOled else VintageColors.InkDark,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${formatDurationMs(item.durationMs)} • ${item.bitrateKbps} kbps • ${item.formattedSize}",
                                        color = if (isLoaded) VintageColors.TeOrange else VintageColors.InkMuted,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                }

                                TakeActionsDropdownButton(
                                    iconTint = iconTint,
                                    activeEffectTag = if (isLoaded && activeEffect != AudioEffect.NONE) activeEffect.shortLabel else null,
                                    onOpenEffects = { onOpenEffects(item) },
                                    onRename = { onRenameRequest(item) },
                                    onShare = { onShare(item) },
                                    onDelete = { onDelete(item) }
                                )
                            }
                        }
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
fun RenameRecordingDialog(
    item: RecordingItem,
    errorMessage: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(item.file.absolutePath) { mutableStateOf(item.name) }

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
                text = "RENAME TAKE",
                color = VintageColors.InkDark,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        text = "NOME DO ARQUIVO (.m4a)",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                },
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = VintageColors.InkDark
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VintageColors.TeOrange,
                    unfocusedBorderColor = VintageColors.AluminumDark,
                    focusedLabelColor = VintageColors.TeOrange,
                    cursorColor = VintageColors.TeOrange,
                    focusedContainerColor = VintageColors.KeycapTop,
                    unfocusedContainerColor = VintageColors.KeycapTop
                )
            )

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = errorMessage,
                    color = VintageColors.TeOrangeDark,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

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
                        .padding(vertical = 11.dp),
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
                        .clickable { onConfirm(text) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "SALVAR",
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

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val tenths = ((ms % 1000L) / 100L).coerceIn(0L, 9L)
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}
