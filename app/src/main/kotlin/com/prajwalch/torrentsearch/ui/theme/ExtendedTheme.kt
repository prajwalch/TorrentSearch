package com.prajwalch.torrentsearch.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class ExtendedColorScheme(
    val success: ColorFamily,
    val warning: ColorFamily,
    val info: ColorFamily,
)

@Immutable
data class ColorFamily(
    val color: Color,
    val onColor: Color,
    val colorContainer: Color,
    val onColorContainer: Color,
)

@Immutable
data class Spaces(
    val extraSmall: Dp = 4.dp,
    val small: Dp = 8.dp,
    val medium: Dp = 12.dp,
    val large: Dp = 16.dp,
    val extraLarge: Dp = 20.dp,
)

val ExtendedLightColorScheme = ExtendedColorScheme(
    success = ColorFamily(
        successLight,
        onSuccessLight,
        successContainerLight,
        onSuccessContainerLight,
    ),
    warning = ColorFamily(
        warningLight,
        onWarningLight,
        warningContainerLight,
        onWarningContainerLight,
    ),
    info = ColorFamily(
        infoLight,
        onInfoLight,
        infoContainerLight,
        onInfoContainerLight,
    ),
)

val ExtendedDarkColorScheme = ExtendedColorScheme(
    success = ColorFamily(
        successDark,
        onSuccessDark,
        successContainerDark,
        onSuccessContainerDark,
    ),
    warning = ColorFamily(
        warningDark,
        onWarningDark,
        warningContainerDark,
        onWarningContainerDark,
    ),
    info = ColorFamily(
        infoDark,
        onInfoDark,
        infoContainerDark,
        onInfoContainerDark,
    ),
)

val LocalExtendedColorScheme = staticCompositionLocalOf {
    ExtendedColorScheme(
        success = ColorFamily(
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
        ),

        warning = ColorFamily(
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
        ),
        info = ColorFamily(
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
        )
    )
}

object ExtendedTheme {
    val colorScheme: ExtendedColorScheme
        @Composable @ReadOnlyComposable get() = LocalExtendedColorScheme.current

    val spaces: Spaces = Spaces()

    @Composable
    fun ProvideExtendedTheme(
        darkTheme: Boolean = isSystemInDarkTheme(),
        content: @Composable () -> Unit,
    ) {
        val colorScheme = remember(darkTheme) {
            if (darkTheme) ExtendedDarkColorScheme else ExtendedLightColorScheme
        }

        CompositionLocalProvider(
            LocalExtendedColorScheme provides colorScheme,
            content,
        )
    }
}

//val ExtendedLightMediumContrastColorScheme = ExtendedColorScheme(
//    success = ColorFamily(
//        successLightMediumContrast,
//        onSuccessLightMediumContrast,
//        successContainerLightMediumContrast,
//        onSuccessContainerLightMediumContrast,
//    ),
//    warning = ColorFamily(
//        warningLightMediumContrast,
//        onWarningLightMediumContrast,
//        warningContainerLightMediumContrast,
//        onWarningContainerLightMediumContrast,
//    ),
//    info = ColorFamily(
//        infoLightMediumContrast,
//        onInfoLightMediumContrast,
//        infoContainerLightMediumContrast,
//        onInfoContainerLightMediumContrast,
//    ),
//)

//val ExtendedLightHighContrastColorScheme = ExtendedColorScheme(
//    success = ColorFamily(
//        successLightHighContrast,
//        onSuccessLightHighContrast,
//        successContainerLightHighContrast,
//        onSuccessContainerLightHighContrast,
//    ),
//    warning = ColorFamily(
//        warningLightHighContrast,
//        onWarningLightHighContrast,
//        warningContainerLightHighContrast,
//        onWarningContainerLightHighContrast,
//    ),
//    info = ColorFamily(
//        infoLightHighContrast,
//        onInfoLightHighContrast,
//        infoContainerLightHighContrast,
//        onInfoContainerLightHighContrast,
//    ),
//)

//val ExtendedDarkMediumContrastColorScheme = ExtendedColorScheme(
//    success = ColorFamily(
//        successDarkMediumContrast,
//        onSuccessDarkMediumContrast,
//        successContainerDarkMediumContrast,
//        onSuccessContainerDarkMediumContrast,
//    ),
//    warning = ColorFamily(
//        warningDarkMediumContrast,
//        onWarningDarkMediumContrast,
//        warningContainerDarkMediumContrast,
//        onWarningContainerDarkMediumContrast,
//    ),
//    info = ColorFamily(
//        infoDarkMediumContrast,
//        onInfoDarkMediumContrast,
//        infoContainerDarkMediumContrast,
//        onInfoContainerDarkMediumContrast,
//    ),
//)

//val ExtendedDarkHighContrastColorScheme = ExtendedColorScheme(
//    success = ColorFamily(
//        successDarkHighContrast,
//        onSuccessDarkHighContrast,
//        successContainerDarkHighContrast,
//        onSuccessContainerDarkHighContrast,
//    ),
//    warning = ColorFamily(
//        warningDarkHighContrast,
//        onWarningDarkHighContrast,
//        warningContainerDarkHighContrast,
//        onWarningContainerDarkHighContrast,
//    ),
//    info = ColorFamily(
//        infoDarkHighContrast,
//        onInfoDarkHighContrast,
//        infoContainerDarkHighContrast,
//        onInfoContainerDarkHighContrast,
//    ),
//)