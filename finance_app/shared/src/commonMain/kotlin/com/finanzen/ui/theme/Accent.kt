package com.finanzen.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Presets de acento elegibles por el usuario. La cromática neutra (fondo, superficies, error) se
 * mantiene constante entre presets — solo cambia la tríada de acento (primary/secondary/tertiary y
 * sus contenedores) — para que la app se sienta del mismo producto, no de dos apps distintas.
 *
 * [swatch] es el color que se pinta en el selector (el primary en claro, reconocible de un vistazo).
 * Mono-acento a propósito: secondary y tertiary heredan el primary del preset para un look limpio.
 *
 * 10 acentos de tono claramente distinto (dic. 2026: eran 20, varios casi iguales; los retirados se
 * mapean al más parecido en [fromKey]). Los terrosos (salvo Terracota) reutilizan matices de
 * [LightCategoryColors]/[DarkCategoryColors] usados en el chart de gastos por categoría, para que el
 * selector de Apariencia y el chart compartan una sola identidad cromática. Terracota se mantiene con
 * su valor histórico más brillante (identidad con el scheme base, no-op) en vez del terracota de
 * categoría (más oscuro) para no cambiar el look por defecto de la app en un dispositivo de uso
 * personal.
 *
 * Los acentos finales (vinos, púrpuras, azules) NO están en la paleta de categorías: añadirlos ahí
 * cambiaría el `hash % size` de [colorForCategory] y recolorearía las categorías ya existentes.
 *
 * Derivación de container/onContainer (H,S constantes del primary de cada tema, solo se mueve L):
 * container claro = L90%, onContainer claro = L28%, onPrimary oscuro = L13%, container oscuro = L20%,
 * onContainer oscuro = L72%. Los primarios claros de ochre/olive/moss/fern/light terracotta se
 * oscurecieron ligeramente (mismo H,S, ΔL 1-4 puntos) respecto del valor de categoría porque ese
 * valor no alcanzaba 4.5:1 contra blanco (ver [LocalAccentColor]).
 */
enum class AccentPreset(
    val label: String,
    val swatch: Color,
    val light: ColorScheme,
    val dark: ColorScheme,
) {
    // Terracotta es el acento por defecto histórico — identidad con el scheme base (no-op), se
    // mantiene aparte del terracota de categoría (más oscuro) para no romper el look por defecto.
    Terracotta("Terracota", Color(0xFFAD6332), FinanZenLightScheme, FinanZenDarkScheme),

    Olive(
        "Oliva",
        Color(0xFF677D40),
        FinanZenLightScheme.withAccent(Color(0xFF677D40), Color.White, Color(0xFFE8EEDD), Color(0xFF4E5F30)),
        FinanZenDarkScheme.withAccent(Color(0xFFB8C794), Color(0xFF252C17), Color(0xFF3A4323), Color(0xFFC1CEA1)),
    ),

    Moss(
        "Musgo",
        Color(0xFF4C8242),
        FinanZenLightScheme.withAccent(Color(0xFF4C8242), Color.White, Color(0xFFE0EEDD), Color(0xFF375F30)),
        FinanZenDarkScheme.withAccent(Color(0xFFA1C794), Color(0xFF1C2C17), Color(0xFF2B4323), Color(0xFFADCEA1)),
    ),

    Amber(
        "Ámbar",
        Color(0xFF8C6B32),
        FinanZenLightScheme.withAccent(Color(0xFF8C6B32), Color.White, Color(0xFFF2E9D9), Color(0xFF695026)),
        FinanZenDarkScheme.withAccent(Color(0xFFD2B682), Color(0xFF312612), Color(0xFF4B3A1B), Color(0xFFD9C296)),
    ),

    DustyRose(
        "Rosa Polvo",
        Color(0xFF8A5A5A),
        FinanZenLightScheme.withAccent(Color(0xFF8A5A5A), Color.White, Color(0xFFEBE0E0), Color(0xFF563838)),
        FinanZenDarkScheme.withAccent(Color(0xFFD0A5AA), Color(0xFF2C1719), Color(0xFF432327), Color(0xFFCEA1A6)),
    ),

    // Vinos, púrpuras y azules apagados: fuera de la paleta de categorías a propósito (ver KDoc).
    Wine(
        "Vinotinto",
        Color(0xFF742F40),
        FinanZenLightScheme.withAccent(Color(0xFF742F40), Color.White, Color(0xFFF0DBE0), Color(0xFF652938)),
        FinanZenDarkScheme.withAccent(Color(0xFFC992A0), Color(0xFF2F131A), Color(0xFF481E28), Color(0xFFD39DAA)),
    ),

    Plum(
        "Ciruela",
        Color(0xFF713D68),
        FinanZenLightScheme.withAccent(Color(0xFF713D68), Color.White, Color(0xFFEDDEEB), Color(0xFF5D3256)),
        FinanZenDarkScheme.withAccent(Color(0xFFC19ABA), Color(0xFF2B1728), Color(0xFF42243D), Color(0xFFCBA4C4)),
    ),

    Mauve(
        "Malva",
        Color(0xFF6F5483),
        FinanZenLightScheme.withAccent(Color(0xFF6F5483), Color.White, Color(0xFFE6E0EB), Color(0xFF4A3857)),
        FinanZenDarkScheme.withAccent(Color(0xFFB09FBC), Color(0xFF221A28), Color(0xFF35283E), Color(0xFFBAA9C6)),
    ),

    Petrol(
        "Petróleo",
        Color(0xFF2A636F),
        FinanZenLightScheme.withAccent(Color(0xFF2A636F), Color.White, Color(0xFFDAEDF1), Color(0xFF275D68)),
        FinanZenDarkScheme.withAccent(Color(0xFF90C1CB), Color(0xFF122B30), Color(0xFF1C424A), Color(0xFF9BCBD5)),
    ),

    Navy(
        "Azul Marino",
        Color(0xFF314772),
        FinanZenLightScheme.withAccent(Color(0xFF314772), Color.White, Color(0xFFDBE2F0), Color(0xFF2B3E64)),
        FinanZenDarkScheme.withAccent(Color(0xFF93A5C8), Color(0xFF141D2E), Color(0xFF1F2C47), Color(0xFF9EAFD1)),
    ),
    ;

    companion object {
        /** Acentos retirados al reducir la paleta de 20 a 10 → el vigente más parecido. */
        private val RETIRED = mapOf(
            "Ochre" to Amber,
            "LightTerracotta" to Terracotta,
            "Sienna" to Terracotta,
            "DarkOlive" to Olive,
            "Fern" to Moss,
            "Clay" to Wine,
            "Burgundy" to Wine,
            "Rose" to Plum,
            "Steel" to Navy,
            "Slate" to Navy,
        )

        fun fromKey(key: String): AccentPreset = entries.firstOrNull { it.name == key } ?: RETIRED[key] ?: Terracotta
    }
}

/** Reescribe solo la tríada de acento sobre un scheme base, conservando neutros/error/superficies. */
private fun ColorScheme.withAccent(
    primary: Color,
    onPrimary: Color,
    container: Color,
    onContainer: Color,
): ColorScheme = copy(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = container,
    onPrimaryContainer = onContainer,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = container,
    onSecondaryContainer = onContainer,
    tertiary = primary,
    onTertiary = onPrimary,
    tertiaryContainer = container,
    onTertiaryContainer = onContainer,
    inversePrimary = container,
)
