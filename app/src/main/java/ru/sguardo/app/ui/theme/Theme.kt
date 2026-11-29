package ru.sguardo.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ru.sguardo.app.R

/** Цвета из макета: переменные --m-* (Material 3) и общие токены (--fg, --muted, оттенки карточек). */
@Immutable
data class SgColors(
    val dark: Boolean,
    val surface: Color, val cLow: Color, val c: Color, val cHigh: Color,
    val primary: Color, val onPrimary: Color, val pc: Color, val onPc: Color,
    val sc: Color, val onSc: Color, val outline: Color, val ov: Color, val inv: Color, val onInv: Color,
    val fg: Color, val muted: Color, val faint: Color, val teal: Color, val onTeal: Color,
    val wine: Color, val ok: Color, val warn: Color, val hair: Color, val rowBg: Color,
    val tBlue: Color, val tGreen: Color, val tYellow: Color, val tLilac: Color, val tPink: Color, val tPeach: Color,
    val danger: Color, val statInk: Color,
    /** красный значок непрочитанных, inversePrimary (действие в снекбаре), фоны ярлыков «Оплачено» / «Ждём оплату» */
    val red: Color, val iprim: Color, val okBg: Color, val warnBg: Color,
)

// Палитра макета Android (sguardo-apps-design/ANDROID-AUDIT.md, роли M3 поверх цветов Sguardo)
val LightColors = SgColors(
    dark = false,
    surface = Color(0xFFF7F2EB), cLow = Color(0xFFF2ECE4), c = Color(0xFFEFE8DE), cHigh = Color(0xFFE6DED2),
    primary = Color(0xFF0F3D42), onPrimary = Color(0xFFEFE7DA), pc = Color(0xFFCFE5E1), onPc = Color(0xFF0B2E31),
    sc = Color(0xFFCFE5E1), onSc = Color(0xFF0B2E31), outline = Color(0xFF79746B), ov = Color(0xFFCBC4B8),
    inv = Color(0xFF322F2B), onInv = Color(0xFFF5EFE7),
    fg = Color(0xFF141414), muted = Color(0xFF4A463F), faint = Color(0xFF8F897F), teal = Color(0xFF0F3D42), onTeal = Color(0xFFEFE7DA),
    wine = Color(0xFF7B1419), ok = Color(0xFF2F9E5A), warn = Color(0xFFC27A1A), hair = Color(0x1A141414), rowBg = Color(0xFFF2ECE4),
    tBlue = Color(0xFFC3DAE3), tGreen = Color(0xFFBFE0CF), tYellow = Color(0xFFF0DDA8), tLilac = Color(0xFFD9D0EC), tPink = Color(0xFFEFC0BC), tPeach = Color(0xFFF3C9AE),
    danger = Color(0xFFB3261E), statInk = Color(0xFF141414),
    red = Color(0xFFD0342C), iprim = Color(0xFFA9DCD5), okBg = Color(0xFFD6EEDC), warnBg = Color(0xFFF6E3C4),
)

val DarkColors = SgColors(
    dark = true,
    surface = Color(0xFF121314), cLow = Color(0xFF17181A), c = Color(0xFF1B1C1E), cHigh = Color(0xFF26282A),
    primary = Color(0xFF5FC2B4), onPrimary = Color(0xFF062320), pc = Color(0xFF1D4643), onPc = Color(0xFFCDEDE7),
    sc = Color(0xFF1D4643), onSc = Color(0xFFCDEDE7), outline = Color(0xFF948E85), ov = Color(0xFF49453F),
    inv = Color(0xFFE8E3DB), onInv = Color(0xFF1C1B19),
    fg = Color(0xFFF1EDE6), muted = Color(0xFFCAC4BA), faint = Color(0xFF827C73), teal = Color(0xFF5FC2B4), onTeal = Color(0xFF062320),
    wine = Color(0xFFB33A44), ok = Color(0xFF3CC46A), warn = Color(0xFFE39B3A), hair = Color(0x1AFFFFFF), rowBg = Color(0xFF17181A),
    tBlue = Color(0xFF29434D), tGreen = Color(0xFF26443A), tYellow = Color(0xFF4A4127), tLilac = Color(0xFF3A3450), tPink = Color(0xFF52302F), tPeach = Color(0xFF52392A),
    danger = Color(0xFFF2B8B5), statInk = Color(0xFFF1EDE6),
    red = Color(0xFFFF5A50), iprim = Color(0xFF0F3D42), okBg = Color(0xFF1E3A29), warnBg = Color(0xFF45341C),
)

val Onest = FontFamily(
    Font(R.font.onest_regular, FontWeight.Normal),
    Font(R.font.onest_medium, FontWeight.Medium),
    Font(R.font.onest_semibold, FontWeight.SemiBold),
    Font(R.font.onest_bold, FontWeight.Bold),
)
val Unbounded = FontFamily(
    Font(R.font.unbounded_medium, FontWeight.Medium),
    Font(R.font.unbounded_semibold, FontWeight.SemiBold),
    Font(R.font.unbounded_bold, FontWeight.Bold),
)

val LocalSg = staticCompositionLocalOf { LightColors }

object Sg {
    val c: SgColors @Composable get() = LocalSg.current
}

fun disp(size: Int, w: FontWeight = FontWeight.SemiBold) = TextStyle(fontFamily = Unbounded, fontWeight = w, fontSize = size.sp, letterSpacing = (-0.01 * size).sp)
/** Текст Android-макета: Roboto (системный шрифт), шкала M3. */
val Roboto: FontFamily = FontFamily.Default
fun body(size: Float, w: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = Roboto, fontWeight = w, fontSize = size.sp)
/** titleLarge M3: заголовок верхней панели 22/28 */
fun titleL() = TextStyle(fontFamily = Roboto, fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp)

@Composable
fun SgTheme(mode: String = "system", content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) darkColorScheme(
        primary = c.primary, onPrimary = c.onPrimary, primaryContainer = c.pc, onPrimaryContainer = c.onPc,
        secondaryContainer = c.sc, onSecondaryContainer = c.onSc, surface = c.surface, onSurface = c.fg,
        background = c.surface, onBackground = c.fg, surfaceContainerLowest = c.surface, surfaceContainerLow = c.cLow,
        surfaceContainer = c.c, surfaceContainerHigh = c.cHigh, surfaceContainerHighest = c.cHigh,
        outline = c.outline, outlineVariant = c.ov, inverseSurface = c.inv, inverseOnSurface = c.onInv,
        onSurfaceVariant = c.muted, error = c.danger, surfaceVariant = c.cHigh,
    ) else lightColorScheme(
        primary = c.primary, onPrimary = c.onPrimary, primaryContainer = c.pc, onPrimaryContainer = c.onPc,
        secondaryContainer = c.sc, onSecondaryContainer = c.onSc, surface = c.surface, onSurface = c.fg,
        background = c.surface, onBackground = c.fg, surfaceContainerLowest = c.surface, surfaceContainerLow = c.cLow,
        surfaceContainer = c.c, surfaceContainerHigh = c.cHigh, surfaceContainerHighest = c.cHigh,
        outline = c.outline, outlineVariant = c.ov, inverseSurface = c.inv, inverseOnSurface = c.onInv,
        onSurfaceVariant = c.muted, error = c.danger, surfaceVariant = c.cHigh,
    )
    val t = Typography()
    val typo = Typography(
        bodyLarge = t.bodyLarge.copy(fontFamily = Roboto), bodyMedium = t.bodyMedium.copy(fontFamily = Roboto),
        bodySmall = t.bodySmall.copy(fontFamily = Roboto), labelLarge = t.labelLarge.copy(fontFamily = Roboto, fontWeight = FontWeight.SemiBold),
        labelMedium = t.labelMedium.copy(fontFamily = Roboto), labelSmall = t.labelSmall.copy(fontFamily = Roboto),
        titleLarge = t.titleLarge.copy(fontFamily = Roboto), titleMedium = t.titleMedium.copy(fontFamily = Roboto),
        titleSmall = t.titleSmall.copy(fontFamily = Roboto), headlineSmall = t.headlineSmall.copy(fontFamily = Roboto),
        headlineMedium = t.headlineMedium.copy(fontFamily = Roboto), headlineLarge = t.headlineLarge.copy(fontFamily = Roboto),
    )
    CompositionLocalProvider(LocalSg provides c) {
        MaterialTheme(colorScheme = scheme, typography = typo, content = content)
    }
}
