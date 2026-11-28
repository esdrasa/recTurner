package com.afinador.vintage.model

import kotlin.math.pow

enum class TuningCategory(val label: String) {
    STANDARD("Padrão"),
    OPEN("Abertas"),
    DROP("Drop"),
    ALTERNATE("Alternativas"),
    CHROMATIC("Livre")
}

data class MusicalNote(
    val name: String,
    val octave: Int,
    val midiNumber: Int
) {
    val fullName: String get() = "$name$octave"

    fun frequencyHz(a4Hz: Double = 440.0): Double {
        return a4Hz * 2.0.pow((midiNumber - 69) / 12.0)
    }

    companion object {
        val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

        fun fromMidi(midi: Int): MusicalNote {
            val clamped = midi.coerceIn(12, 127)
            val name = NOTE_NAMES[clamped % 12]
            val octave = (clamped / 12) - 1
            return MusicalNote(name = name, octave = octave, midiNumber = clamped)
        }

        fun of(name: String, octave: Int): MusicalNote {
            val index = NOTE_NAMES.indexOf(name)
            require(index >= 0) { "Nota inválida: $name" }
            val midi = (octave + 1) * 12 + index
            return MusicalNote(name = name, octave = octave, midiNumber = midi)
        }
    }
}

data class GuitarString(
    val stringNumber: Int, // 6 (mais grave) até 1 (mais aguda)
    val note: MusicalNote
)

data class TuningPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: TuningCategory,
    val strings: List<GuitarString>,
    val isChromatic: Boolean = false
) {
    val notesSummary: String
        get() = if (isChromatic) {
            "Todas as notas (C1 – B6)"
        } else {
            strings.joinToString(" ") { it.note.name }
        }
}

enum class TuningStatus {
    SILENT,
    FLAT,
    IN_TUNE,
    SHARP
}

data class TunerReading(
    val isActive: Boolean = false,
    val detectedFrequencyHz: Double = 0.0,
    val targetNote: MusicalNote? = null,
    val targetStringNumber: Int? = null,
    val targetFrequencyHz: Double = 0.0,
    val cents: Double = 0.0,
    val clampedCents: Float = 0f,
    val status: TuningStatus = TuningStatus.SILENT,
    val confidence: Float = 0f,
    val signalLevel: Float = 0f
)

object TuningPresets {
    private fun guitarStrings(vararg notes: Pair<String, Int>): List<GuitarString> {
        val total = notes.size
        return notes.mapIndexed { idx, (name, octave) ->
            GuitarString(
                stringNumber = total - idx,
                note = MusicalNote.of(name, octave)
            )
        }
    }

    val Standard = TuningPreset(
        id = "standard",
        name = "Padrão (Standard)",
        subtitle = "Afinação clássica de violão e guitarra",
        category = TuningCategory.STANDARD,
        strings = guitarStrings(
            "E" to 2, "A" to 2, "D" to 3, "G" to 3, "B" to 3, "E" to 4
        )
    )

    val OpenD = TuningPreset(
        id = "open_d",
        name = "Open D",
        subtitle = "Ré Maior aberto • Slide, Blues & Folk",
        category = TuningCategory.OPEN,
        strings = guitarStrings(
            "D" to 2, "A" to 2, "D" to 3, "F#" to 3, "A" to 3, "D" to 4
        )
    )

    val OpenG = TuningPreset(
        id = "open_g",
        name = "Open G",
        subtitle = "Sol Maior aberto • Blues & Rock clássico",
        category = TuningCategory.OPEN,
        strings = guitarStrings(
            "D" to 2, "G" to 2, "D" to 3, "G" to 3, "B" to 3, "D" to 4
        )
    )

    val OpenE = TuningPreset(
        id = "open_e",
        name = "Open E",
        subtitle = "Mi Maior aberto • Slide brilhante",
        category = TuningCategory.OPEN,
        strings = guitarStrings(
            "E" to 2, "B" to 2, "E" to 3, "G#" to 3, "B" to 3, "E" to 4
        )
    )

    val OpenA = TuningPreset(
        id = "open_a",
        name = "Open A",
        subtitle = "Lá Maior aberto • Delta Blues",
        category = TuningCategory.OPEN,
        strings = guitarStrings(
            "E" to 2, "A" to 2, "E" to 3, "A" to 3, "C#" to 4, "E" to 4
        )
    )

    val OpenC = TuningPreset(
        id = "open_c",
        name = "Open C",
        subtitle = "Dó Maior aberto • Timbre profundo",
        category = TuningCategory.OPEN,
        strings = guitarStrings(
            "C" to 2, "G" to 2, "C" to 3, "G" to 3, "C" to 4, "E" to 4
        )
    )

    val Dadgad = TuningPreset(
        id = "dadgad",
        name = "DADGAD",
        subtitle = "Afinação Céltica / Fingerstyle modal",
        category = TuningCategory.ALTERNATE,
        strings = guitarStrings(
            "D" to 2, "A" to 2, "D" to 3, "G" to 3, "A" to 3, "D" to 4
        )
    )

    val DropD = TuningPreset(
        id = "drop_d",
        name = "Drop D",
        subtitle = "6ª corda um tom abaixo • Rock & Fingerstyle",
        category = TuningCategory.DROP,
        strings = guitarStrings(
            "D" to 2, "A" to 2, "D" to 3, "G" to 3, "B" to 3, "E" to 4
        )
    )

    val DoubleDropD = TuningPreset(
        id = "double_drop_d",
        name = "Double Drop D",
        subtitle = "1ª e 6ª cordas em Ré • Folk & Rock",
        category = TuningCategory.DROP,
        strings = guitarStrings(
            "D" to 2, "A" to 2, "D" to 3, "G" to 3, "B" to 3, "D" to 4
        )
    )

    val DropC = TuningPreset(
        id = "drop_c",
        name = "Drop C",
        subtitle = "Um tom abaixo + 6ª em Dó • Peso grave",
        category = TuningCategory.DROP,
        strings = guitarStrings(
            "C" to 2, "G" to 2, "C" to 3, "F" to 3, "A" to 3, "D" to 4
        )
    )

    val HalfStepDown = TuningPreset(
        id = "eb_standard",
        name = "Meio Tom Abaixo (Eb)",
        subtitle = "Todas as cordas ½ tom abaixo",
        category = TuningCategory.ALTERNATE,
        strings = guitarStrings(
            "D#" to 2, "G#" to 2, "C#" to 3, "F#" to 3, "A#" to 3, "D#" to 4
        )
    )

    val FullStepDown = TuningPreset(
        id = "d_standard",
        name = "Um Tom Abaixo (D Std)",
        subtitle = "Todas as cordas 1 tom abaixo",
        category = TuningCategory.ALTERNATE,
        strings = guitarStrings(
            "D" to 2, "G" to 2, "C" to 3, "F" to 3, "A" to 3, "D" to 4
        )
    )

    val Chromatic = TuningPreset(
        id = "chromatic",
        name = "Cromático (Livre)",
        subtitle = "Detecta automaticamente qualquer nota",
        category = TuningCategory.CHROMATIC,
        strings = emptyList(),
        isChromatic = true
    )

    val all: List<TuningPreset> = listOf(
        Standard,
        OpenD,
        OpenG,
        OpenE,
        OpenA,
        OpenC,
        DADGAD_REF(),
        DropD,
        DoubleDropD,
        DropC,
        HalfStepDown,
        FullStepDown,
        Chromatic
    )

    private fun DADGAD_REF(): TuningPreset = Dadgad
}
