package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = SchoolSkyAccent,
    onPrimary = SchoolNavyDeep,
    primaryContainer = SchoolNavy,
    onPrimaryContainer = SchoolNavyLight,
    secondary = SchoolCoralAccent,
    onSecondary = SchoolNavyDeep,
    secondaryContainer = Color(0xFF5A1020),
    onSecondaryContainer = SchoolRedLight,
    tertiary = SchoolGoldSoft,
    onTertiary = SchoolNavyDeep,
    tertiaryContainer = Color(0xFF4B3704),
    onTertiaryContainer = SchoolYellowLight,
    background = SchoolDarkBg,
    onBackground = SchoolDarkText,
    surface = SchoolDarkSurface,
    onSurface = SchoolDarkText,
    surfaceVariant = SchoolDarkSurfaceHigh,
    onSurfaceVariant = SchoolDarkMuted,
    outline = SchoolDarkBorder
)

private val LightColorScheme = lightColorScheme(
    primary = SchoolNavy,
    onPrimary = SchoolWhite,
    primaryContainer = SchoolNavyLight,
    onPrimaryContainer = SchoolNavyDeep,
    secondary = SchoolRed,
    onSecondary = SchoolWhite,
    secondaryContainer = SchoolRedLight,
    onSecondaryContainer = SchoolRed,
    tertiary = SchoolYellow,
    onTertiary = SchoolNavyDeep,
    tertiaryContainer = SchoolYellowLight,
    onTertiaryContainer = Color(0xFF713F12),
    background = SchoolLightBg,
    onBackground = SchoolTextDark,
    surface = SchoolWhite,
    onSurface = SchoolTextDark,
    surfaceVariant = SchoolSurfaceVariant,
    onSurfaceVariant = SchoolTextMuted,
    outline = SchoolBorder
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
