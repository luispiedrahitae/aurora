package com.finanzen.ui.theme

import kotlin.test.Test
import kotlin.test.assertEquals

/** Paleta de acentos reducida a 10: quien tenía guardado un color retirado pasa al más parecido. */
class AccentPresetTest {
    @Test
    fun hayDiezAcentos() {
        assertEquals(10, AccentPreset.entries.size)
    }

    @Test
    fun losAcentosRetiradosPasanAlMasParecido() {
        val expected = mapOf(
            "Ochre" to AccentPreset.Amber,
            "LightTerracotta" to AccentPreset.Terracotta,
            "Sienna" to AccentPreset.Terracotta,
            "DarkOlive" to AccentPreset.Olive,
            "Fern" to AccentPreset.Moss,
            "Clay" to AccentPreset.Wine,
            "Burgundy" to AccentPreset.Wine,
            "Rose" to AccentPreset.Plum,
            "Steel" to AccentPreset.Navy,
            "Slate" to AccentPreset.Navy,
        )
        expected.forEach { (key, preset) -> assertEquals(preset, AccentPreset.fromKey(key), key) }
    }

    @Test
    fun losAcentosVigentesSeConservan() {
        AccentPreset.entries.forEach { assertEquals(it, AccentPreset.fromKey(it.name)) }
        assertEquals(AccentPreset.Terracotta, AccentPreset.fromKey("desconocido"))
    }
}
