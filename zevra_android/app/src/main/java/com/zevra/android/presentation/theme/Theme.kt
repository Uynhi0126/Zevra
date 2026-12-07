package com.zevra.android.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = ZevraColors.Primary,
    onPrimary = ZevraColors.WhiteSurface,
    primaryContainer = ZevraColors.LavenderBackground,
    onPrimaryContainer = ZevraColors.PrimaryDark,
    secondary = ZevraColors.PrimaryLight,
    onSecondary = ZevraColors.WhiteSurface,
    secondaryContainer = ZevraColors.LavenderBackground,
    onSecondaryContainer = ZevraColors.MainText,
    background = ZevraColors.LavenderBackground,
    onBackground = ZevraColors.MainText,
    surface = ZevraColors.WhiteSurface,
    onSurface = ZevraColors.MainText,
    surfaceVariant = ZevraColors.LavenderBackground,
    onSurfaceVariant = ZevraColors.SecondaryText,
    outline = ZevraColors.Divider,
    error = ZevraColors.Error,
    onError = ZevraColors.WhiteSurface
)

private val DarkColorScheme = darkColorScheme(
    primary = ZevraColors.PrimaryLight,
    onPrimary = ZevraColors.MainText,
    primaryContainer = ZevraColors.PrimaryDark,
    onPrimaryContainer = ZevraColors.WhiteSurface,
    secondary = ZevraColors.Primary,
    onSecondary = ZevraColors.WhiteSurface,
    background = ZevraColors.MainText,
    onBackground = ZevraColors.WhiteSurface,
    surface = ZevraColors.DarkSurface,
    onSurface = ZevraColors.WhiteSurface,
    surfaceVariant = ZevraColors.DarkCard,
    onSurfaceVariant = ZevraColors.SecondaryText,
    outline = ZevraColors.Primary.copy(alpha = 0.25f),
    error = ZevraColors.Error,
    onError = ZevraColors.WhiteSurface
)

@Composable
fun ZevraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZevraTypography,
        content = content
    )
}
