package com.ikou.ai.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = Tokens.Color.PrimaryDark,
            onPrimary = Tokens.Color.OnPrimaryDark,
            primaryContainer = Tokens.Color.PrimaryContainerDark,
            onPrimaryContainer = Tokens.Color.OnPrimaryContainerDark,
            secondary = Tokens.Color.SecondaryDark,
            onSecondary = Tokens.Color.OnSecondaryDark,
            secondaryContainer = Tokens.Color.SecondaryContainerDark,
            onSecondaryContainer = Tokens.Color.OnSecondaryContainerDark,
            tertiary = Tokens.Color.TertiaryDark,
            onTertiary = Tokens.Color.OnTertiaryDark,
            tertiaryContainer = Tokens.Color.TertiaryContainerDark,
            onTertiaryContainer = Tokens.Color.OnTertiaryContainerDark,
            error = Tokens.Color.ErrorDark,
            onError = Tokens.Color.OnErrorDark,
            errorContainer = Tokens.Color.ErrorContainerDark,
            onErrorContainer = Tokens.Color.OnErrorContainerDark,
            background = Tokens.Color.BackgroundDark,
            onBackground = Tokens.Color.OnBackgroundDark,
            surface = Tokens.Color.SurfaceDark,
            onSurface = Tokens.Color.OnSurfaceDark,
            surfaceVariant = Tokens.Color.SurfaceVariantDark,
            onSurfaceVariant = Tokens.Color.OnSurfaceVariantDark,
            outline = Tokens.Color.OutlineDark,
            outlineVariant = Tokens.Color.OutlineVariantDark,
        )
    } else {
        lightColorScheme(
            primary = Tokens.Color.Primary,
            onPrimary = Tokens.Color.OnPrimary,
            primaryContainer = Tokens.Color.PrimaryContainer,
            onPrimaryContainer = Tokens.Color.OnPrimaryContainer,
            secondary = Tokens.Color.Secondary,
            onSecondary = Tokens.Color.OnSecondary,
            secondaryContainer = Tokens.Color.SecondaryContainer,
            onSecondaryContainer = Tokens.Color.OnSecondaryContainer,
            tertiary = Tokens.Color.Tertiary,
            onTertiary = Tokens.Color.OnTertiary,
            tertiaryContainer = Tokens.Color.TertiaryContainer,
            onTertiaryContainer = Tokens.Color.OnTertiaryContainer,
            error = Tokens.Color.Error,
            onError = Tokens.Color.OnError,
            errorContainer = Tokens.Color.ErrorContainer,
            onErrorContainer = Tokens.Color.OnErrorContainer,
            background = Tokens.Color.Background,
            onBackground = Tokens.Color.OnBackground,
            surface = Tokens.Color.Surface,
            onSurface = Tokens.Color.OnSurface,
            surfaceVariant = Tokens.Color.SurfaceVariant,
            onSurfaceVariant = Tokens.Color.OnSurfaceVariant,
            outline = Tokens.Color.Outline,
            outlineVariant = Tokens.Color.OutlineVariant,
        )
    }

    val typography = Typography(
        displayLarge = Tokens.Typography.DisplayLarge,
        displayMedium = Tokens.Typography.DisplayMedium,
        displaySmall = Tokens.Typography.DisplaySmall,
        headlineLarge = Tokens.Typography.HeadlineLarge,
        headlineMedium = Tokens.Typography.HeadlineMedium,
        headlineSmall = Tokens.Typography.HeadlineSmall,
        titleLarge = Tokens.Typography.TitleLarge,
        titleMedium = Tokens.Typography.TitleMedium,
        titleSmall = Tokens.Typography.TitleSmall,
        bodyLarge = Tokens.Typography.BodyLarge,
        bodyMedium = Tokens.Typography.BodyMedium,
        bodySmall = Tokens.Typography.BodySmall,
        labelLarge = Tokens.Typography.LabelLarge,
        labelMedium = Tokens.Typography.LabelMedium,
        labelSmall = Tokens.Typography.LabelSmall,
    )

    val shapes = Shapes(
        small = Tokens.Shape.Small,
        medium = Tokens.Shape.Medium,
        large = Tokens.Shape.Large
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = shapes,
        content = content
    )
}
