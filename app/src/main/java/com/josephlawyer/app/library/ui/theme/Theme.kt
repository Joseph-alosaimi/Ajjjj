package com.josephlawyer.app.library.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LauncherLight = lightColorScheme(
    primary = LauncherEmerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB8E9D4),
    onPrimaryContainer = LauncherEmeraldDeep,
    secondary = LauncherGold,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF2E6BE),
    onSecondaryContainer = Color(0xFF4A3B0C),
    tertiary = LauncherGold,
    background = LauncherPaper,
    onBackground = LauncherInk,
    surface = LauncherPaperCard,
    onSurface = LauncherInk,
    surfaceVariant = Color(0xFFEDE7D6),
    onSurfaceVariant = LauncherInkMuted,
    outline = LauncherGold.copy(alpha = 0.45f),
)

private val LauncherDark = darkColorScheme(
    primary = LauncherEmeraldBright,
    onPrimary = LauncherEmeraldDeep,
    primaryContainer = LauncherEmeraldDeep,
    onPrimaryContainer = LauncherEmeraldBright,
    secondary = LauncherGoldBright,
    onSecondary = LauncherNight,
    secondaryContainer = Color(0xFF3A2E14),
    onSecondaryContainer = LauncherGoldBright,
    tertiary = LauncherGoldBright,
    background = LauncherNight,
    onBackground = LauncherNightInk,
    surface = LauncherNightSurface,
    onSurface = LauncherNightInk,
    surfaceVariant = LauncherNightCard,
    onSurfaceVariant = LauncherNightMuted,
    outline = LauncherGold.copy(alpha = 0.4f),
)

@Composable
fun LauncherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeMode: String? = null,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode?.lowercase()) {
        "light", "parchment" -> false
        "dark" -> true
        null -> darkTheme
        else -> systemDark
    }
    MaterialTheme(
        colorScheme = if (useDark) LauncherDark else LauncherLight,
        content = content,
    )
}
