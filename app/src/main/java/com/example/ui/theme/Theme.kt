package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.i18n.stringsFor

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = DarkTerracottaPrimary,
    onPrimary = DarkTerracottaOnPrimary,
    primaryContainer = DarkTerracottaContainer,
    onPrimaryContainer = DarkTerracottaOnContainer,
    secondary = DarkOliveSecondary,
    onSecondary = DarkOliveOnSecondary,
    secondaryContainer = DarkOliveContainer,
    onSecondaryContainer = DarkOliveOnContainer,
    tertiary = DarkBrassTertiary,
    onTertiary = DarkBrassOnTertiary,
    tertiaryContainer = DarkBrassContainer,
    onTertiaryContainer = DarkBrassOnContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = StatusErrorRedDark
)

private val LightColorScheme = lightColorScheme(
    primary = VaultTerracottaPrimary,
    onPrimary = VaultTerracottaOnPrimary,
    primaryContainer = VaultTerracottaContainer,
    onPrimaryContainer = VaultTerracottaOnContainer,
    secondary = VaultOliveSecondary,
    onSecondary = VaultOliveOnSecondary,
    secondaryContainer = VaultOliveContainer,
    onSecondaryContainer = VaultOliveOnContainer,
    tertiary = VaultBrassTertiary,
    onTertiary = VaultBrassOnTertiary,
    tertiaryContainer = VaultBrassContainer,
    onTertiaryContainer = VaultBrassOnContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF1EAE0),
    surfaceContainerHighest = Color(0xFFE5DBCD),
    surfaceDim = Color(0xFFDDD3C5),
    surfaceBright = Color(0xFFFFFDF9),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = StatusErrorRed,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFADAD4),
    onErrorContainer = Color(0xFF400D08),
    inverseSurface = Color(0xFF1C1917),
    inverseOnSurface = Color(0xFFF6F2EB),
    inversePrimary = DarkTerracottaPrimary,
    scrim = Color(0xFF000000)
)

private val VaultShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun InstaVaultTheme(
    themeMode: String = "system",
    language: String = "ar",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val layoutDirection = if (language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
    val vaultStrings = stringsFor(language)

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalVaultStrings provides vaultStrings,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = VaultShapes,
            content = content
        )
    }
}
