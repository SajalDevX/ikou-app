package com.ikou.ai.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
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
    surface = Tokens.Color.Surface,
    onSurface = Tokens.Color.OnSurface,
    surfaceVariant = Tokens.Color.SurfaceVariant,
    onSurfaceVariant = Tokens.Color.OnSurfaceVariant,
    outline = Tokens.Color.Outline,
    outlineVariant = Tokens.Color.OutlineVariant,
    background = Tokens.Color.Background,
    onBackground = Tokens.Color.OnBackground,
)

private val DarkColorScheme = darkColorScheme(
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
    surface = Tokens.Color.SurfaceDark,
    onSurface = Tokens.Color.OnSurfaceDark,
    surfaceVariant = Tokens.Color.SurfaceVariantDark,
    onSurfaceVariant = Tokens.Color.OnSurfaceVariantDark,
    outline = Tokens.Color.OutlineDark,
    outlineVariant = Tokens.Color.OutlineVariantDark,
    background = Tokens.Color.BackgroundDark,
    onBackground = Tokens.Color.OnBackgroundDark,
)

fun lightColorScheme(): ColorScheme = LightColorScheme

fun darkColorScheme(): ColorScheme = DarkColorScheme