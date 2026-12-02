package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.Major

private val SoloTryOutShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

fun majorAccentColor(major: Major): Color = when (major) {
    Major.RPL, Major.TKJ -> TechBluePrimary
    Major.DKV -> CreativeOrangePrimary
    Major.PRODUKSI_FILM -> CinemaRedPrimary
    Major.SMA -> AcademicGreenPrimary
}

fun majorAccentContainerColor(major: Major): Color = when (major) {
    Major.RPL, Major.TKJ -> TechBlueContainer
    Major.DKV -> CreativeOrangeContainer
    Major.PRODUKSI_FILM -> CinemaRedContainer
    Major.SMA -> AcademicGreenContainer
}

fun majorOnAccentContainerColor(major: Major): Color = when (major) {
    Major.RPL, Major.TKJ -> TechBlueOnContainer
    Major.DKV -> CreativeOrangeOnContainer
    Major.PRODUKSI_FILM -> CinemaRedOnContainer
    Major.SMA -> AcademicGreenOnContainer
}

private fun buildMajorColorScheme(major: Major): ColorScheme {
    val primary = majorAccentColor(major)
    val primaryContainer = majorAccentContainerColor(major)
    val onPrimaryContainer = majorOnAccentContainerColor(major)

    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = NeutralInkSecondary,
        onSecondary = Color.White,
        secondaryContainer = NeutralSurfaceVariant,
        onSecondaryContainer = NeutralInk,
        tertiary = primary,
        onTertiary = Color.White,
        tertiaryContainer = NeutralSurfaceVariant,
        onTertiaryContainer = NeutralInk,
        background = NeutralBackground,
        onBackground = NeutralInk,
        surface = NeutralSurface,
        onSurface = NeutralInk,
        surfaceVariant = NeutralSurfaceVariant,
        onSurfaceVariant = NeutralInkSecondary,
        surfaceContainerLowest = NeutralSurface,
        surfaceContainerLow = NeutralBackground,
        surfaceContainer = NeutralSurfaceVariant,
        surfaceContainerHigh = NeutralSurfaceContainerHigh,
        outline = NeutralOutline,
        outlineVariant = NeutralOutlineVariant,
        error = ErrorRed,
        onError = Color.White,
        errorContainer = ErrorContainer,
        onErrorContainer = CinemaRedOnContainer
    )
}

@Composable
fun SoloTryOutTheme(
    major: Major = Major.SMA,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = buildMajorColorScheme(major),
        typography = SoloTryOutTypography,
        shapes = SoloTryOutShapes,
        content = content
    )
}
