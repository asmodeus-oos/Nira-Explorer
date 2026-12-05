package com.nira.explorer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Accent = Color(0xFF4B5CF5)
private val AccentSoft = Color(0xFF7B61FF)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E5FF),
    onPrimaryContainer = Color(0xFF1A2170),
    secondary = AccentSoft,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE8FF),
    onSecondaryContainer = Color(0xFF2A1B6B),
    background = Color(0xFFE9EDFB),
    onBackground = Color(0xFF1A1C2B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C2B),
    surfaceVariant = Color(0xFFECEEF9),
    onSurfaceVariant = Color(0xFF666A85),
    outline = Color(0xFFB9BDD4),
    outlineVariant = Color(0xFFE4E6F3),
    error = Color(0xFFD6455D)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DA7FF),
    onPrimary = Color(0xFF10184F),
    primaryContainer = Color(0xFF2B3480),
    onPrimaryContainer = Color(0xFFDDE0FF),
    secondary = Color(0xFFC4B8FF),
    onSecondary = Color(0xFF2A1B6B),
    secondaryContainer = Color(0xFF3B2E7A),
    onSecondaryContainer = Color(0xFFE9E2FF),
    background = Color(0xFF0D0F16),
    onBackground = Color(0xFFE7E8F4),
    surface = Color(0xFF161923),
    onSurface = Color(0xFFE7E8F4),
    surfaceVariant = Color(0xFF212533),
    onSurfaceVariant = Color(0xFF9BA0B8),
    outline = Color(0xFF4A4F63),
    outlineVariant = Color(0xFF2A2E3D),
    error = Color(0xFFFF8C9B)
)

private val NiraTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.2.sp
    )
)

private val NiraShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
)

@Composable
fun NiraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NiraTypography,
        shapes = NiraShapes,
        content = content
    )
}
