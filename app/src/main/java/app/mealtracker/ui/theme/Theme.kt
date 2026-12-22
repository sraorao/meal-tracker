package app.mealtracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Each part of the app has its own pastel colour. Ink on its card colour is at least 9:1,
 * button text at least 5:1, and accent on card colour at least 4.5:1, in light and dark mode
 * (checked with WCAG contrast; see scripts/check_theme_contrast.py).
 */
enum class Section { CALORIES, MEALS, ACTIVITY, WEIGHT, HISTORY, FEELING, NEUTRAL }

@Immutable
data class SectionColours(
    /** Card fill. */
    val container: Color,
    /** Text and icons on the card. */
    val ink: Color,
    /** Buttons, progress, highlights. */
    val accent: Color,
    val onAccent: Color,
    /** Screen background behind the cards. */
    val wash: Color,
)

private val Light = mapOf(
    Section.CALORIES to SectionColours(Color(0xFFFFE2D1), Color(0xFF5C2A12), Color(0xFFA3471F), Color.White, Color(0xFFFFF7F2)),
    Section.MEALS to SectionColours(Color(0xFFD3F0E0), Color(0xFF11432C), Color(0xFF276B4B), Color.White, Color(0xFFF3FBF6)),
    Section.ACTIVITY to SectionColours(Color(0xFFE6DFF8), Color(0xFF33245C), Color(0xFF6650AE), Color.White, Color(0xFFF7F4FD)),
    Section.WEIGHT to SectionColours(Color(0xFFD6E8F7), Color(0xFF15395A), Color(0xFF2D6A99), Color.White, Color(0xFFF3F8FD)),
    Section.HISTORY to SectionColours(Color(0xFFFCEDBE), Color(0xFF47380A), Color(0xFF7E6210), Color.White, Color(0xFFFEFAEE)),
    Section.FEELING to SectionColours(Color(0xFFFADCE4), Color(0xFF5A1A30), Color(0xFFA63D60), Color.White, Color(0xFFFEF6F8)),
    Section.NEUTRAL to SectionColours(Color(0xFFEDE7DF), Color(0xFF3A322A), Color(0xFF276B4B), Color.White, Color(0xFFFBF8F3)),
)

private val Dark = mapOf(
    Section.CALORIES to SectionColours(Color(0xFF4A2F25), Color(0xFFFFDCCB), Color(0xFFFFB596), Color(0xFF4A1A05), Color(0xFF1E1714)),
    Section.MEALS to SectionColours(Color(0xFF21402F), Color(0xFFC8EED9), Color(0xFF8ED6AE), Color(0xFF0A3420), Color(0xFF131B16)),
    Section.ACTIVITY to SectionColours(Color(0xFF352D4E), Color(0xFFE4DBFB), Color(0xFFC6B6F7), Color(0xFF2A1A5A), Color(0xFF18161E)),
    Section.WEIGHT to SectionColours(Color(0xFF22374A), Color(0xFFCFE4F7), Color(0xFF9DC9EE), Color(0xFF0D3150), Color(0xFF13181E)),
    Section.HISTORY to SectionColours(Color(0xFF433819), Color(0xFFF8E8B6), Color(0xFFE5C76B), Color(0xFF3A2C00), Color(0xFF1B1912)),
    Section.FEELING to SectionColours(Color(0xFF4A2631), Color(0xFFFBD9E2), Color(0xFFF2A9BD), Color(0xFF4D1127), Color(0xFF1E1518)),
    Section.NEUTRAL to SectionColours(Color(0xFF38332D), Color(0xFFEDE4D8), Color(0xFF8ED6AE), Color(0xFF0A3420), Color(0xFF171513)),
)

private val LocalDark = staticCompositionLocalOf { false }

@Composable
fun sectionColours(section: Section): SectionColours = (if (LocalDark.current) Dark else Light).getValue(section)

private val Shapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

private fun typography(): Typography {
    val t = Typography()
    return t.copy(
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

private fun scheme(dark: Boolean, s: SectionColours) = if (dark) {
    darkColorScheme(
        primary = s.accent, onPrimary = s.onAccent,
        primaryContainer = s.container, onPrimaryContainer = s.ink,
        secondaryContainer = s.container, onSecondaryContainer = s.ink,
        background = s.wash, surface = s.wash,
        surfaceContainerHighest = s.container,
        outline = s.accent.copy(alpha = 0.6f),
    )
} else {
    lightColorScheme(
        primary = s.accent, onPrimary = s.onAccent,
        primaryContainer = s.container, onPrimaryContainer = s.ink,
        secondaryContainer = s.container, onSecondaryContainer = s.ink,
        background = s.wash, surface = s.wash,
        surfaceContainerHighest = s.container,
        outline = s.accent.copy(alpha = 0.6f),
        // Dialogs and menus sit on a clean near-white.
        surfaceContainerHigh = Color(0xFFFFFCF8),
    )
}

/** App theme: warm neutral base; screens switch to their own pastel with [SectionTheme]. */
@Composable
fun MealTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalDark provides darkTheme) {
        MaterialTheme(
            colorScheme = scheme(darkTheme, (if (darkTheme) Dark else Light).getValue(Section.NEUTRAL)),
            typography = typography(),
            shapes = Shapes,
            content = content,
        )
    }
}

/**
 * Gives everything inside it (cards, buttons, text fields, progress bars, top bar, background)
 * the colours of [section].
 */
@Composable
fun SectionTheme(section: Section, content: @Composable () -> Unit) {
    val dark = LocalDark.current
    MaterialTheme(
        colorScheme = scheme(dark, sectionColours(section)),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}
