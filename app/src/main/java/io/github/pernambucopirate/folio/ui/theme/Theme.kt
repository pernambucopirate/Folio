@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.theme

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.pernambucopirate.folio.data.ThemeMode

// Paleta "papel e tinta": verde-azulado profundo, âmbar de marcador e um rosa de capa.
private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6F6B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB4ECE5),
    onPrimaryContainer = Color(0xFF00201E),
    inversePrimary = Color(0xFF84D5CD),
    secondary = Color(0xFFA35F16),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDDB8),
    onSecondaryContainer = Color(0xFF2E1600),
    tertiary = Color(0xFFA63D57),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9DF),
    onTertiaryContainer = Color(0xFF3F0017),
    background = Color(0xFFFBF8F3),
    onBackground = Color(0xFF1D1B18),
    surface = Color(0xFFFBF8F3),
    onSurface = Color(0xFF1D1B18),
    surfaceVariant = Color(0xFFE9E2D8),
    onSurfaceVariant = Color(0xFF4D4740),
    surfaceTint = Color(0xFF1F6F6B),
    inverseSurface = Color(0xFF32302C),
    inverseOnSurface = Color(0xFFF5F0E9),
    outline = Color(0xFF7F776D),
    outlineVariant = Color(0xFFD2C9BD),
    surfaceBright = Color(0xFFFBF8F3),
    surfaceDim = Color(0xFFDCD8D0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F2EB),
    surfaceContainer = Color(0xFFF1ECE4),
    surfaceContainerHigh = Color(0xFFEBE5DC),
    surfaceContainerHighest = Color(0xFFE5DFD5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF84D5CD),
    onPrimary = Color(0xFF003734),
    primaryContainer = Color(0xFF00504C),
    onPrimaryContainer = Color(0xFFA0F2E9),
    inversePrimary = Color(0xFF1F6F6B),
    secondary = Color(0xFFFFB868),
    onSecondary = Color(0xFF4B2800),
    secondaryContainer = Color(0xFF6B3B00),
    onSecondaryContainer = Color(0xFFFFDDB8),
    tertiary = Color(0xFFFFB1C1),
    onTertiary = Color(0xFF65102B),
    tertiaryContainer = Color(0xFF84283F),
    onTertiaryContainer = Color(0xFFFFD9DF),
    background = Color(0xFF121413),
    onBackground = Color(0xFFE3E2DE),
    surface = Color(0xFF121413),
    onSurface = Color(0xFFE3E2DE),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    surfaceTint = Color(0xFF84D5CD),
    inverseSurface = Color(0xFFE3E2DE),
    inverseOnSurface = Color(0xFF2F3130),
    outline = Color(0xFF889390),
    outlineVariant = Color(0xFF3F4946),
    surfaceBright = Color(0xFF383A39),
    surfaceDim = Color(0xFF121413),
    surfaceContainerLowest = Color(0xFF0D0F0E),
    surfaceContainerLow = Color(0xFF1A1C1B),
    surfaceContainer = Color(0xFF1E2120),
    surfaceContainerHigh = Color(0xFF292B2A),
    surfaceContainerHighest = Color(0xFF333635),
)

/** Cores fixas de destaque (medalhas, fogo da sequência). */
object Accent {
    val flame = Color(0xFFFF8A3D)
    val flameDeep = Color(0xFFE5482B)
    val bronze = Color(0xFFC07A45)
    val silver = Color(0xFF9AA4AE)
    val gold = Color(0xFFE2A93B)
    val diamond = Color(0xFF59B8E0)

    fun tier(tier: Int): Color = when (tier) {
        1 -> bronze
        2 -> silver
        3 -> gold
        else -> diamond
    }
}

private val base = Typography()
private val Serif = FontFamily.Serif

val AppTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    displayMedium = base.displayMedium.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    displaySmall = base.displaySmall.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    headlineLarge = base.headlineLarge.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge,
    bodyMedium = base.bodyMedium,
    bodySmall = base.bodySmall,
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium,
    labelSmall = base.labelSmall,
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun FolioTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }.let { base ->
        // Preto profundo (AMOLED): fundos realmente pretos economizam bateria em telas OLED.
        if (dark && pureBlack) base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceBright = Color(0xFF262626),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0B0B0B),
            surfaceContainer = Color(0xFF121212),
            surfaceContainerHigh = Color(0xFF1A1A1A),
            surfaceContainerHighest = Color(0xFF232323),
        ) else base
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
}
