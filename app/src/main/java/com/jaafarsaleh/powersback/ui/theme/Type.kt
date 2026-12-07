package com.jaafarsaleh.powersback.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Set of Material typography styles to start with
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
    /* Other default text styles to override
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
    */
)

/** Arabic letters join together, so letter spacing would pull words apart. */
val ArabicTypography = Typography.run {
    fun TextStyle.joined() = copy(letterSpacing = 0.sp)
    copy(
        displayLarge = displayLarge.joined(),
        displayMedium = displayMedium.joined(),
        displaySmall = displaySmall.joined(),
        headlineLarge = headlineLarge.joined(),
        headlineMedium = headlineMedium.joined(),
        headlineSmall = headlineSmall.joined(),
        titleLarge = titleLarge.joined(),
        titleMedium = titleMedium.joined(),
        titleSmall = titleSmall.joined(),
        bodyLarge = bodyLarge.joined(),
        bodyMedium = bodyMedium.joined(),
        bodySmall = bodySmall.joined(),
        labelLarge = labelLarge.joined(),
        labelMedium = labelMedium.joined(),
        labelSmall = labelSmall.joined(),
    )
}
