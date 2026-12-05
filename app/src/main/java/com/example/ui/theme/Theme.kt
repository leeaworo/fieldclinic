package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ClinicalTeal,
    onPrimary = Color.White,
    primaryContainer = ClinicalTealContainer,
    onPrimaryContainer = OnClinicalTealContainer,
    secondary = ClinicalSlate,
    onSecondary = Color.White,
    secondaryContainer = ClinicalSlateContainer,
    onSecondaryContainer = OnClinicalSlateContainer,
    tertiary = ClinicalEmerald,
    onTertiary = Color.White,
    tertiaryContainer = ClinicalEmeraldContainer,
    onTertiaryContainer = OnClinicalEmeraldContainer,
    background = ClinicalBackgroundLight,
    onBackground = ClinicalOnSurfaceLight,
    surface = ClinicalSurfaceLight,
    onSurface = ClinicalOnSurfaceLight,
    surfaceVariant = ClinicalSurfaceVariantLight,
    onSurfaceVariant = ClinicalOnSurfaceVariantLight,
    outline = ClinicalOutlineLight,
    error = ClinicalErrorLight,
    onError = Color.White,
    errorContainer = ClinicalErrorContainerLight,
    onErrorContainer = ClinicalOnErrorContainerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = ClinicalTealLight,
    onPrimary = Color(0xFF00363B),
    primaryContainer = ClinicalTealDark,
    onPrimaryContainer = ClinicalTealContainer,
    secondary = Color(0xFFA8C7DA),
    onSecondary = Color(0xFF0F2D3D),
    secondaryContainer = Color(0xFF264456),
    onSecondaryContainer = ClinicalSlateContainer,
    tertiary = Color(0xFF7ADBA9),
    onTertiary = Color(0xFF003821),
    tertiaryContainer = Color(0xFF0E5134),
    onTertiaryContainer = ClinicalEmeraldContainer,
    background = ClinicalBackgroundDark,
    onBackground = ClinicalOnSurfaceDark,
    surface = ClinicalSurfaceDark,
    onSurface = ClinicalOnSurfaceDark,
    surfaceVariant = ClinicalSurfaceVariantDark,
    onSurfaceVariant = ClinicalOnSurfaceVariantDark,
    outline = ClinicalOutlineDark,
    error = ClinicalErrorDark,
    onError = Color(0xFF690005),
    errorContainer = ClinicalErrorContainerDark,
    onErrorContainer = ClinicalOnErrorContainerDark,
)

val ClinicalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FieldClinicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ClinicalShapes,
        content = content,
    )
}
