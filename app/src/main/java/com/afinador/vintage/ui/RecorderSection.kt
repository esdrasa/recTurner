package com.afinador.vintage.ui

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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.afinador.vintage.audio.AudioRecorderEngine
import com.afinador.vintage.audio.MetronomeEngine
import com.afinador.vintage.audio.RenameResult
import com.afinador.vintage.audio.ScratchAudioPlayer
import com.afinador.vintage.model.AudioBitrate
import com.afinador.vintage.model.AudioEffect
import com.afinador.vintage.model.RecordingItem
import com.afinador.vintage.model.TransportState
import com.afinador.vintage.ui.components.AudioEffectSelectorDialog
import com.afinador.vintage.ui.components.BitrateSelectorDialog
import com.afinador.vintage.ui.components.MinimalMetronomeCornerButton
import com.afinador.vintage.ui.components.RecordingsLibraryDialog
import com.afinador.vintage.ui.components.RenameRecordingDialog
import com.afinador.vintage.ui.components.TakeActionsDropdownButton
import com.afinador.vintage.ui.components.Tp7TapeWheel
import com.afinador.vintage.ui.components.formatDurationMs
import com.afinador.vintage.ui.theme.VintageColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RecorderSection(
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    metronomeEngine: MetronomeEngine,
    onOpenMetronome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val recorderEngine = remember { AudioRecorderEngine(context) }
    val scratchPlayer = remember { ScratchAudioPlayer() }
    val metronomeState by metronomeEngine.state.collectAsState()

    var selectedBitrate by remember { mutableStateOf(AudioBitrate.KBPS_192) }
    var selectedEffect by remember { mutableStateOf(AudioEffect.NONE) }
    var recordings by remember { mutableStateOf<List<RecordingItem>>(emptyList()) }
    var loadedItem by remember { mutableStateOf<RecordingItem?>(null) }
    var transportState by remember { mutableStateOf(TransportState.IDLE) }

    var wheelAngle by remember { mutableFloatStateOf(0f) }
    var progressFraction by remember { mutableFloatStateOf(0f) }
    var displayTimeMs by remember { mutableLongStateOf(0L) }
    var vuLevel by remember { mutableFloatStateOf(0f) }

    var showBitrateDialog by remember { mutableStateOf(false) }
    var showEffectDialog by remember { mutableStateOf(false) }
    var showLibraryDialog by remember { mutableStateOf(false) }
    var renamingItem by remember { mutableStateOf<RecordingItem?>(null) }
    var renameError by remember { mutableStateOf<String?>(null) }
    var isLoadingTrack by remember { mutableStateOf(false) }
    var isStartingRecording by remember { mutableStateOf(false) }

    fun loadRecordingIntoDeck(item: RecordingItem) {
        scope.launch {
            isLoadingTrack = true
            val ok = withContext(Dispatchers.IO) {
                scratchPlayer.loadFile(item.file)
            }
            if (ok) {
                loadedItem = item
                progressFraction = 0f
                displayTimeMs = 0L
                transportState = TransportState.IDLE
            }
            isLoadingTrack = false
        }
    }

    fun deleteTake(item: RecordingItem) {
        scope.launch {
            if (loadedItem?.file?.absolutePath == item.file.absolutePath) {
                scratchPlayer.stop()
                loadedItem = null
                progressFraction = 0f
                displayTimeMs = 0L
                transportState = TransportState.IDLE
            }
            withContext(Dispatchers.IO) { recorderEngine.deleteRecording(item) }
            val updated = withContext(Dispatchers.IO) { recorderEngine.listRecordings() }
            recordings = updated
            if (loadedItem == null && updated.isNotEmpty()) {
                loadRecordingIntoDeck(updated.first())
            }
        }
    }

    // Carrega lista inicial de gravações
    LaunchedEffect(Unit) {
        val list = withContext(Dispatchers.IO) { recorderEngine.listRecordings() }
        recordings = list
        if (list.isNotEmpty()) {
            loadRecordingIntoDeck(list.first())
        }
    }

    // Loop de animação da roda TP-7 (60fps) + atualização do OLED e VU meter
    LaunchedEffect(transportState) {
        var lastFrameMs = System.currentTimeMillis()
        while (true) {
            delay(16L)
            val now = System.currentTimeMillis()
            val dtSec = ((now - lastFrameMs).coerceIn(1L, 100L)) / 1000f
            lastFrameMs = now

            when (transportState) {
                TransportState.RECORDING -> {
                    // Roda gira continuamente a ~200°/s (33.3 RPM estilo TP-7)
                    wheelAngle = (wheelAngle + 200f * dtSec) % 360f
                    displayTimeMs = recorderEngine.getElapsedRecordingMs()
                    vuLevel = recorderEngine.getNormalizedAmplitude()
                }
                TransportState.PLAYING -> {
                    if (!scratchPlayer.isPlaying) {
                        transportState = TransportState.IDLE
                        progressFraction = 0f
                        displayTimeMs = 0L
                        vuLevel = 0f
                    } else {
                        wheelAngle = (wheelAngle + 200f * dtSec) % 360f
                        progressFraction = scratchPlayer.progressFraction
                        displayTimeMs = scratchPlayer.positionMs
                        vuLevel = scratchPlayer.outputLevel
                    }
                }
                TransportState.SCRATCHING -> {
                    progressFraction = scratchPlayer.progressFraction
                    displayTimeMs = scratchPlayer.positionMs
                    vuLevel = scratchPlayer.outputLevel
                }
                else -> {
                    vuLevel = 0f
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            metronomeEngine.setRecordingActive(false)
            recorderEngine.release()
            scratchPlayer.release()
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Visor OLED do gravador TP-7
        RecorderOledDisplay(
            timeText = formatDurationMs(displayTimeMs),
            statusLabel = when {
                isLoadingTrack -> "LOADING..."
                transportState == TransportState.RECORDING -> "● REC"
                transportState == TransportState.SCRATCHING -> "SCRATCH"
                transportState == TransportState.PLAYING -> "▶ PLAY"
                transportState == TransportState.PAUSED -> "❚❚ PAUSE"
                loadedItem != null -> "TAPE READY"
                else -> "EMPTY"
            },
            bitrateLabel = "${selectedBitrate.kbps} KBPS AAC",
            trackName = loadedItem?.name ?: "SEM GRAVAÇÃO",
            activeEffect = selectedEffect,
            onEffectClick = {
                if (transportState != TransportState.RECORDING) {
                    showEffectDialog = true
                }
            },
            vuLevel = vuLevel,
            transportState = transportState
        )

        // Roda central giratória estilo TP-7 com suporte a DJ Scratch
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Tp7TapeWheel(
                wheelAngleDegrees = wheelAngle,
                progressFraction = progressFraction,
                transportState = transportState,
                canScratch = scratchPlayer.hasAudio && transportState != TransportState.RECORDING,
                onScratchStart = {
                    scratchPlayer.beginScratch()
                    transportState = TransportState.SCRATCHING
                },
                onScratchDelta = { deltaDeg, deltaSec ->
                    wheelAngle = (wheelAngle + deltaDeg) % 360f
                    scratchPlayer.applyScratchDelta(deltaDeg, deltaSec)
                },
                onScratchEnd = {
                    scratchPlayer.endScratch()
                    transportState = if (scratchPlayer.isPlaying) {
                        TransportState.PLAYING
                    } else {
                        TransportState.PAUSED
                    }
                }
            )

            // Botão minimalista de metrônomo no canto superior direito ao círculo central
            MinimalMetronomeCornerButton(
                isRunning = metronomeState.isRunning,
                isAccentBeat = metronomeState.currentBeat == 1,
                onClick = onOpenMetronome,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 2.dp)
            )
        }

        // Botões físicos de transporte estilo Teenage Engineering (REC / PLAY / STOP)
        if (!hasAudioPermission) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(VintageColors.TeOrange)
                    .clickable(onClick = onRequestPermission)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "ATIVAR MICROFONE",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Botão REC (laranja/vermelho)
                val isRec = transportState == TransportState.RECORDING
                TransportKeyButton(
                    modifier = Modifier.weight(1f),
                    label = if (isRec) "PARAR" else "REC",
                    isActive = isRec,
                    activeColor = VintageColors.TeOrange,
                    onClick = {
                        if (isRec) {
                            scope.launch {
                                metronomeEngine.setRecordingActive(false)
                                val savedFile = withContext(Dispatchers.IO) {
                                    recorderEngine.stopRecording()
                                }
                                transportState = TransportState.IDLE
                                val updatedList = withContext(Dispatchers.IO) {
                                    recorderEngine.listRecordings()
                                }
                                recordings = updatedList
                                val newItem = updatedList.firstOrNull { it.file.absolutePath == savedFile?.absolutePath }
                                    ?: updatedList.firstOrNull()
                                if (newItem != null) {
                                    loadRecordingIntoDeck(newItem)
                                }
                            }
                        } else if (!isStartingRecording) {
                            isStartingRecording = true
                            scratchPlayer.stop()
                            metronomeEngine.setRecordingActive(true)
                            scope.launch {
                                val started = withContext(Dispatchers.IO) {
                                    recorderEngine.startRecording(selectedBitrate)
                                }
                                isStartingRecording = false
                                if (started != null) {
                                    progressFraction = 0f
                                    displayTimeMs = 0L
                                    transportState = TransportState.RECORDING
                                } else {
                                    metronomeEngine.setRecordingActive(false)
                                }
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FiberManualRecord,
                        contentDescription = "Gravar",
                        tint = if (isRec) Color.White else VintageColors.TeOrange,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Botão PLAY / PAUSE
                val isPlaying = transportState == TransportState.PLAYING
                TransportKeyButton(
                    modifier = Modifier.weight(1f),
                    label = if (isPlaying) "PAUSE" else "PLAY",
                    isActive = isPlaying,
                    activeColor = VintageColors.LedGreen,
                    onClick = {
                        if (transportState == TransportState.RECORDING || !scratchPlayer.hasAudio) return@TransportKeyButton
                        if (isPlaying) {
                            scratchPlayer.pause()
                            transportState = TransportState.PAUSED
                        } else {
                            scratchPlayer.play()
                            transportState = TransportState.PLAYING
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Reproduzir",
                        tint = if (isPlaying) VintageColors.OledBackground else VintageColors.InkDark,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Botão STOP
                TransportKeyButton(
                    modifier = Modifier.weight(1f),
                    label = "STOP",
                    isActive = false,
                    activeColor = VintageColors.InkDark,
                    onClick = {
                        if (transportState == TransportState.RECORDING) {
                            scope.launch {
                                metronomeEngine.setRecordingActive(false)
                                val savedFile = withContext(Dispatchers.IO) {
                                    recorderEngine.stopRecording()
                                }
                                transportState = TransportState.IDLE
                                val updatedList = withContext(Dispatchers.IO) {
                                    recorderEngine.listRecordings()
                                }
                                recordings = updatedList
                                val newItem = updatedList.firstOrNull { it.file.absolutePath == savedFile?.absolutePath }
                                if (newItem != null) loadRecordingIntoDeck(newItem)
                            }
                        } else {
                            scratchPlayer.stop()
                            progressFraction = 0f
                            displayTimeMs = 0L
                            transportState = TransportState.IDLE
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Parar",
                        tint = VintageColors.InkDark,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Mantém sempre o espaço reservado (efeito INVISIBLE em vez de GONE) para evitar saltos bruscos de layout
            val showMetronomeRecHint = transportState == TransportState.RECORDING && metronomeState.isRunning
            val showEmptyHint = !scratchPlayer.hasAudio
            val hintVisible = showMetronomeRecHint || showEmptyHint

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    showMetronomeRecHint && metronomeState.headphonesConnected ->
                        "METRÔNOMO ${metronomeState.bpm} BPM NOS FONES • GRAVANDO"
                    showMetronomeRecHint ->
                        "CONECTE FONES P/ OUVIR O METRÔNOMO NA GRAVAÇÃO"
                    else ->
                        "PRESSIONE REC PARA GRAVAR UM TAKE"
                },
                color = when {
                    showMetronomeRecHint && metronomeState.headphonesConnected -> VintageColors.LedGreen
                    showMetronomeRecHint -> VintageColors.TeOrange
                    else -> VintageColors.InkMuted
                },
                fontFamily = FontFamily.Monospace,
                fontWeight = if (showMetronomeRecHint) FontWeight.Bold else FontWeight.Normal,
                fontSize = 10.sp,
                modifier = Modifier.alpha(if (hintVisible) 1f else 0f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Barra inferior do gravador: Biblioteca de Takes | Info | Bitrate
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VintageColors.ChassisDark.copy(alpha = 0.72f))
                .navigationBarsPadding()
        ) {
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
                // Botão Biblioteca de gravações
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(VintageColors.KeycapDarkTop, VintageColors.KeycapDarkBottom)
                            )
                        )
                        .border(1.dp, VintageColors.OledBorder, CircleShape)
                        .clickable { showLibraryDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = "Gravações",
                            tint = VintageColors.TextOnOled,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${recordings.size}",
                            color = VintageColors.TeOrange,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    }
                }

                // Painel central clicável (abre biblioteca) + atalhos de renomear/compartilhar o take atual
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
                        .clickable { showLibraryDialog = true }
                        .padding(start = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = loadedItem?.name ?: "TAPE DECK // VAZIO",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = VintageColors.InkDark,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = loadedItem?.let {
                                "${formatDurationMs(it.durationMs)} • ${it.bitrateKbps}k • ${it.formattedSize}"
                            } ?: "Toque para ver takes salvos",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = VintageColors.InkMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }

                    val activeTake = loadedItem
                    if (activeTake != null && transportState != TransportState.RECORDING) {
                        TakeActionsDropdownButton(
                            iconTint = VintageColors.InkDark,
                            activeEffectTag = if (selectedEffect != AudioEffect.NONE) selectedEffect.shortLabel else null,
                            onOpenEffects = { showEffectDialog = true },
                            onRename = {
                                renameError = null
                                renamingItem = activeTake
                            },
                            onShare = { recorderEngine.shareRecording(activeTake) },
                            onDelete = { deleteTake(activeTake) }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = VintageColors.TeOrange,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(18.dp)
                        )
                    }
                }

                // Botão Seletor de Bitrate
                Box(
                    modifier = Modifier
                        .height(46.dp)
                        .width(62.dp)
                        .shadow(4.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(VintageColors.TeOrange, VintageColors.TeOrangeDark)
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .clickable(enabled = transportState != TransportState.RECORDING) {
                            showBitrateDialog = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${selectedBitrate.kbps}K",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "BITRATE",
                            color = Color.White.copy(alpha = 0.85f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.sp
                        )
                    }
                }
            }
        }
    }

    if (showBitrateDialog) {
        BitrateSelectorDialog(
            currentBitrate = selectedBitrate,
            onSelect = {
                selectedBitrate = it
                showBitrateDialog = false
            },
            onDismiss = { showBitrateDialog = false }
        )
    }

    if (showEffectDialog) {
        AudioEffectSelectorDialog(
            currentEffect = selectedEffect,
            onSelect = { effect ->
                selectedEffect = effect
                scratchPlayer.setEffect(effect)
                showEffectDialog = false
            },
            onDismiss = { showEffectDialog = false }
        )
    }

    if (showLibraryDialog) {
        RecordingsLibraryDialog(
            recordings = recordings,
            selectedFilePath = loadedItem?.file?.absolutePath,
            activeEffect = selectedEffect,
            onSelect = { item ->
                showLibraryDialog = false
                loadRecordingIntoDeck(item)
            },
            onOpenEffects = { item ->
                showLibraryDialog = false
                if (loadedItem?.file?.absolutePath != item.file.absolutePath) {
                    loadRecordingIntoDeck(item)
                }
                showEffectDialog = true
            },
            onRenameRequest = { item ->
                renameError = null
                renamingItem = item
            },
            onShare = { item ->
                recorderEngine.shareRecording(item)
            },
            onDelete = { item ->
                deleteTake(item)
            },
            onDismiss = { showLibraryDialog = false }
        )
    }

    val targetToRename = renamingItem
    if (targetToRename != null) {
        RenameRecordingDialog(
            item = targetToRename,
            errorMessage = renameError,
            onConfirm = { newName ->
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        recorderEngine.renameRecording(targetToRename, newName)
                    }
                    when (result) {
                        is RenameResult.Success -> {
                            val updatedList = withContext(Dispatchers.IO) {
                                recorderEngine.listRecordings()
                            }
                            recordings = updatedList
                            if (loadedItem?.file?.absolutePath == targetToRename.file.absolutePath) {
                                loadedItem = updatedList.firstOrNull {
                                    it.file.absolutePath == result.updatedFile.absolutePath
                                }
                            }
                            renameError = null
                            renamingItem = null
                        }
                        is RenameResult.Error -> {
                            renameError = result.message
                        }
                    }
                }
            },
            onDismiss = {
                renameError = null
                renamingItem = null
            }
        )
    }
}

@Composable
private fun RecorderOledDisplay(
    timeText: String,
    statusLabel: String,
    bitrateLabel: String,
    trackName: String,
    activeEffect: AudioEffect,
    onEffectClick: () -> Unit,
    vuLevel: Float,
    transportState: TransportState
) {
    val accent = when (transportState) {
        TransportState.RECORDING -> VintageColors.TeOrange
        TransportState.PLAYING -> VintageColors.LedGreen
        TransportState.SCRATCHING -> VintageColors.TeBlue
        else -> VintageColors.TextMutedOnOled
    }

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
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = timeText,
                    color = VintageColors.TextOnOled,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    letterSpacing = (-1).sp
                )

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = statusLabel,
                        color = accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = bitrateLabel,
                        color = VintageColors.TextMutedOnOled,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // VU meter segmentado LED (15 barras)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val totalBars = 15
                val litBars = (vuLevel * totalBars).toInt().coerceIn(0, totalBars)
                for (i in 0 until totalBars) {
                    val lit = i < litBars
                    val barColor = when {
                        !lit -> Color(0xFF1F2228)
                        i >= 12 -> VintageColors.TeOrange
                        i >= 9 -> VintageColors.TeOchre
                        else -> VintageColors.LedGreen
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(barColor)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = trackName,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = VintageColors.TextMutedOnOled,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )

                val isFxActive = activeEffect != AudioEffect.NONE
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (isFxActive) VintageColors.TeOrange.copy(alpha = 0.22f)
                            else Color(0xFF1F2228)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isFxActive) VintageColors.TeOrange else VintageColors.OledBorder,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .clickable(onClick = onEffectClick)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "FX:${activeEffect.shortLabel}",
                        color = if (isFxActive) VintageColors.TeOrange else VintageColors.TextMutedOnOled,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TransportKeyButton(
    label: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .shadow(if (isActive) 2.dp else 5.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isActive) {
                    Brush.verticalGradient(listOf(activeColor, activeColor.copy(alpha = 0.85f)))
                } else {
                    Brush.verticalGradient(listOf(VintageColors.KeycapTop, VintageColors.KeycapBottom))
                }
            )
            .border(
                width = 1.dp,
                color = if (isActive) activeColor else Color.White.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            icon()
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = if (isActive) {
                    if (activeColor == VintageColors.LedGreen) VintageColors.OledBackground else Color.White
                } else {
                    VintageColors.InkDark
                },
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }
    }
}
