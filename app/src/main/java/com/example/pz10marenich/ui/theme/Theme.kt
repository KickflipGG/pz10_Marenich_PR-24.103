package com.example.pz10marenich.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF10233F),
    primaryContainer = Color(0xFF27364F),
    onPrimaryContainer = Color(0xFFD7E4FF),
    secondary = Color(0xFFFFB86B),
    onSecondary = Color(0xFF3D2506),
    tertiary = Color(0xFF7EE0C3),
    onTertiary = Color(0xFF07352A),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE6E9F0),
    surface = Color(0xFF171A21),
    onSurface = Color(0xFFE6E9F0),
    surfaceVariant = Color(0xFF232833),
    onSurfaceVariant = Color(0xFFA7AEBB),
    outline = Color(0xFF3A4150),
    outlineVariant = Color(0xFF2A303C),
    error = Color(0xFFFF6B6B)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F5DA8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FA),
    onPrimaryContainer = Color(0xFF0F2445),
    secondary = Color(0xFFA65E12),
    onSecondary = Color.White,
    tertiary = Color(0xFF1E7F6B),
    onTertiary = Color.White,
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF171A20),
    surface = Color.White,
    onSurface = Color(0xFF171A20),
    surfaceVariant = Color(0xFFE9ECF2),
    onSurfaceVariant = Color(0xFF4E5563),
    outline = Color(0xFFB8BFCC),
    outlineVariant = Color(0xFFDDE2EA),
    error = Color(0xFFB3261E)
)

private val GalleryShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GalleryTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = GalleryShapes,
        content = content
    )
}
