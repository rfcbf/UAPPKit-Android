package br.com.renatoferraz.uappkit

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** As cores do app nas telas do kit. A que faltar fica com a do sistema. */
data class UAPPTheme(val light: Palette = Palette(), val dark: Palette = Palette()) {
    data class Palette(
        val background: Color? = null,
        val cardBackground: Color? = null,
        val primaryText: Color? = null,
        val secondaryText: Color? = null,
        val accent: Color? = null,
        val separator: Color? = null,
        val buttonText: Color? = null,
    )

    internal fun colors(isDark: Boolean, projectColor: Color?): UAPPColors {
        val palette = if (isDark) dark else light
        val base = if (isDark) UAPPColors.dark else UAPPColors.light
        val card = palette.cardBackground ?: base.card
        val text = palette.primaryText ?: base.text
        val accent = palette.accent ?: projectColor?.readable(card, text) ?: base.accent
        return UAPPColors(
            background = palette.background ?: base.background,
            card = card,
            text = text,
            secondaryText = palette.secondaryText ?: base.secondaryText,
            accent = accent,
            separator = palette.separator ?: base.separator,
            onAccent = palette.buttonText ?: textOn(accent),
        )
    }
}

internal data class UAPPColors(
    val background: Color,
    val card: Color,
    val text: Color,
    val secondaryText: Color,
    val accent: Color,
    val separator: Color,
    val onAccent: Color,
) {
    companion object {
        val light = UAPPColors(
            Color(0xFFF2F2F7), Color.White, Color(0xFF111114), Color(0xFF5F5F66), Color(0xFF3F51B5), Color(0xFFD8D8DE), Color.White,
        )
        val dark = UAPPColors(
            Color(0xFF000000), Color(0xFF1C1C1E), Color(0xFFF5F5F7), Color(0xFFAEAEB6), Color(0xFF9FA8FF), Color(0xFF38383C), Color.Black,
        )
    }
}

/** Preto ou branco: o que se lê melhor em cima de [color]. */
internal fun textOn(color: Color): Color = if (color.luminance() > 0.35f) Color.Black else Color.White

private fun contrast(first: Color, second: Color): Float {
    val (dark, light) = listOf(first.luminance(), second.luminance()).sorted()
    return (light + 0.05f) / (dark + 0.05f)
}

/** A cor do projeto é uma só para claro e escuro: puxa para a cor do texto até dar para ler em cima de [background]. */
internal fun Color.readable(background: Color, text: Color): Color =
    (0..10).map { lerp(this, text, it / 10f) }.first { contrast(it, background) >= 4.5f || it == text }

internal fun hexColor(value: String?): Color? {
    val digits = value?.trim()?.removePrefix("#")?.takeIf { it.length == 6 } ?: return null
    return digits.toIntOrNull(16)?.let { Color(0xFF000000 or it.toLong()) }
}

internal val LocalUAPPColors = staticCompositionLocalOf { UAPPColors.light }

internal val uappColors: UAPPColors
    @Composable get() = LocalUAPPColors.current

@Composable
internal fun UAPPThemed(theme: UAPPTheme, projectColor: Color? = null, content: @Composable () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val colors = theme.colors(isDark, projectColor)
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = colors.accent, onPrimary = colors.onAccent, background = colors.background, onBackground = colors.text,
        surface = colors.background, onSurface = colors.text, onSurfaceVariant = colors.secondaryText,
        surfaceContainer = colors.card, surfaceContainerLow = colors.card, surfaceContainerHigh = colors.card,
        surfaceContainerHighest = colors.card, outline = colors.separator, outlineVariant = colors.separator,
    )
    MaterialTheme(scheme) { CompositionLocalProvider(LocalUAPPColors provides colors, content = content) }
}
