package com.gaalf.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private fun style(
  size: TextUnit,
  lineHeight: TextUnit,
  letterSpacing: TextUnit,
  weight: FontWeight = FontWeight.Normal,
) =
  TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
    fontFeatureSettings = "tnum",
  )

val Typography =
  Typography(
    titleLarge = style(22.sp, 28.sp, (-0.2).sp, FontWeight.SemiBold),
    titleMedium = style(16.sp, 24.sp, 0.sp, FontWeight.Medium),
    titleSmall = style(14.sp, 20.sp, 0.05.sp, FontWeight.Medium),
    bodyLarge = style(16.sp, 24.sp, 0.3.sp),
    bodyMedium = style(14.sp, 20.sp, 0.25.sp),
    bodySmall = style(12.sp, 16.sp, 0.3.sp),
    labelLarge = style(14.sp, 20.sp, 0.1.sp, FontWeight.SemiBold),
    labelMedium = style(12.sp, 16.sp, 0.4.sp, FontWeight.Medium),
    labelSmall = style(11.sp, 16.sp, 0.4.sp, FontWeight.Medium),
  )
