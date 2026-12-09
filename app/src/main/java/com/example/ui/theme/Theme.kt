package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val AtelierLightColorScheme = lightColorScheme(
    primary = AtelierPine,
    onPrimary = Color.White,
    primaryContainer = AtelierPineContainer,
    onPrimaryContainer = OnAtelierPineContainer,
    secondary = BurnishedBrass,
    onSecondary = Color.White,
    secondaryContainer = BrassContainer,
    onSecondaryContainer = OnBrassContainer,
    tertiary = TerracottaAccent,
    onTertiary = Color.White,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = AlabasterBackground,
    onBackground = CharcoalInk,
    surface = WarmCardSurface,
    onSurface = CharcoalInk,
    surfaceVariant = LinenSurface,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = WarmCardSurface,
    surfaceContainerLow = LinenSurface,
    surfaceContainer = WarmSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE2DCD0),
    outline = WarmOutline,
    outlineVariant = WarmOutlineSubtle,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val AtelierDarkColorScheme = darkColorScheme(
    primary = DarkAtelierPineLight,
    onPrimary = AtelierPineDeep,
    primaryContainer = DarkAtelierPineContainer,
    onPrimaryContainer = Color(0xFFCDE9E0),
    secondary = ChampagneGold,
    onSecondary = Color(0xFF281A04),
    secondaryContainer = Color(0xFF4F3811),
    onSecondaryContainer = BrassContainer,
    tertiary = Color(0xFFE09D8B),
    onTertiary = Color(0xFF3E1810),
    tertiaryContainer = Color(0xFF5B281B),
    onTertiaryContainer = TerracottaContainer,
    background = DarkCharcoalBg,
    onBackground = DarkAlabasterInk,
    surface = DarkAtelierSurface,
    onSurface = DarkAlabasterInk,
    surfaceVariant = DarkAtelierSurfaceHigh,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLowest = Color(0xFF0C110F),
    surfaceContainerLow = DarkAtelierSurface,
    surfaceContainer = DarkAtelierSurfaceHigh,
    surfaceContainerHigh = Color(0xFF2C3A36),
    outline = DarkOutline,
    outlineVariant = Color(0xFF28332F),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val AtelierShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CurtainStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> AtelierDarkColorScheme
        else -> AtelierLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AtelierShapes,
        content = content
    )
}
