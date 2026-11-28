package com.afinador.vintage.model

import java.io.File

enum class AppMode(val label: String) {
    TUNER("TUNER"),
    RECORDER("REC")
}

enum class AudioBitrate(
    val kbps: Int,
    val label: String,
    val description: String
) {
    KBPS_64(64, "64 kbps", "Voz / Compacto (Lo-Fi)"),
    KBPS_128(128, "128 kbps", "Padrão equilibrado"),
    KBPS_192(192, "192 kbps", "Alta fidelidade"),
    KBPS_256(256, "256 kbps", "Qualidade estúdio"),
    KBPS_320(320, "320 kbps", "Máxima definição AAC");

    val bps: Int get() = kbps * 1000
}

data class RecordingItem(
    val file: File,
    val name: String,
    val bitrateKbps: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val createdAtMs: Long
) {
    val formattedSize: String
        get() = when {
            sizeBytes >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0))
            sizeBytes >= 1024 -> String.format(java.util.Locale.US, "%.0f KB", sizeBytes / 1024.0)
            else -> "$sizeBytes B"
        }
}

enum class TransportState {
    IDLE,
    RECORDING,
    PLAYING,
    PAUSED,
    SCRATCHING
}

enum class AudioEffect(
    val shortLabel: String,
    val label: String,
    val description: String
) {
    NONE("OFF", "Original (Limpo)", "Áudio natural sem filtros"),
    ROBOT("ROBÔ", "Voz de Robô", "Ring modulation metálico + ressonância"),
    DJ("DJ FX", "DJ Mixer", "Filtro ressonante dinâmico + echo dub"),
    LOFI_VINYL("VINIL", "Lo-Fi Vinil", "Timbre quente de disco + estalos e chiado"),
    AUTOTUNE("TUNE", "Autotune Básico", "Correção cromática de afinação em tempo real")
}
