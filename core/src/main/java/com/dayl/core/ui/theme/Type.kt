package com.dayl.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val DaylTypography = Typography(
    titleLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 13.sp),
    bodyMedium = TextStyle(fontSize = 12.5.sp),
    bodySmall = TextStyle(fontSize = 11.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
    labelSmall = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
)

/** 进度 / 速度 / 剩余时间：等宽数字，避免跳动。 */
val NumTextStyle = TextStyle(
    fontSize = 12.5.sp,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum"
)