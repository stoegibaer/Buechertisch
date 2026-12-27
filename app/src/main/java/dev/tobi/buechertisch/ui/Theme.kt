package dev.tobi.buechertisch.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF2F5D50), onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE6DC), onPrimaryContainer = Color(0xFF0C2A22),
    secondary = Color(0xFF52635C), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE7E1), onSecondaryContainer = Color(0xFF17241F),
    tertiary = Color(0xFF7E5700), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDFA8), onTertiaryContainer = Color(0xFF291800),
    background = Color(0xFFFAFBF9), onBackground = Color(0xFF1A1D1B),
    surface = Color(0xFFFAFBF9), onSurface = Color(0xFF1A1D1B),
    surfaceVariant = Color(0xFFDEE4E0), onSurfaceVariant = Color(0xFF434B47),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F6F3),
    surfaceContainer = Color(0xFFEDF1EE), surfaceContainerHigh = Color(0xFFE7ECE9),
    surfaceContainerHighest = Color(0xFFE1E7E3),
    outline = Color(0xFF727A76), outlineVariant = Color(0xFFC3CAC6),
    inverseSurface = Color(0xFF2F3330), inverseOnSurface = Color(0xFFEFF2EF), inversePrimary = Color(0xFFA3D0C0),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA3D0C0), onPrimary = Color(0xFF07372B),
    primaryContainer = Color(0xFF234A3F), onPrimaryContainer = Color(0xFFCFE6DC),
    secondary = Color(0xFFBACBC3), onSecondary = Color(0xFF25342E),
    secondaryContainer = Color(0xFF3A4A43), onSecondaryContainer = Color(0xFFDCE7E1),
    tertiary = Color(0xFFF3BE5C), onTertiary = Color(0xFF432C00),
    tertiaryContainer = Color(0xFF604100), onTertiaryContainer = Color(0xFFFFDFA8),
    background = Color(0xFF121513), onBackground = Color(0xFFE1E5E2),
    surface = Color(0xFF121513), onSurface = Color(0xFFE1E5E2),
    surfaceVariant = Color(0xFF434B47), onSurfaceVariant = Color(0xFFC3CAC6),
    surfaceContainerLowest = Color(0xFF0D0F0E), surfaceContainerLow = Color(0xFF1A1D1B),
    surfaceContainer = Color(0xFF1E2220), surfaceContainerHigh = Color(0xFF282D2A),
    surfaceContainerHighest = Color(0xFF333835),
    outline = Color(0xFF8D9591), outlineVariant = Color(0xFF434B47),
    inverseSurface = Color(0xFFE1E5E2), inverseOnSurface = Color(0xFF2F3330), inversePrimary = Color(0xFF2F5D50),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
