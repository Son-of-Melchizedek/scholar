package com.scholar.learning.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.scholar.learning.R

/**
 * Scholar typography (§3) — 3-family stack (Hallmark discipline):
 * Fraunces (warm serif) for display/page titles · Manrope for body & UI ·
 * JetBrains Mono for labels and stats (uppercase, tracked).
 */
val ScholarDisplayFont = FontFamily(
    Font(R.font.fraunces_400, FontWeight.Normal),
    Font(R.font.fraunces_600, FontWeight.SemiBold)
)

val ScholarBodyFont = FontFamily(
    Font(R.font.manrope_400, FontWeight.Normal),
    Font(R.font.manrope_500, FontWeight.Medium),
    Font(R.font.manrope_600, FontWeight.SemiBold),
    Font(R.font.manrope_700, FontWeight.Bold)
)

val ScholarMonoFont = FontFamily(
    Font(R.font.jetbrains_mono_500, FontWeight.Medium)
)

object ScholarType {
    val display = TextStyle(
        fontFamily = ScholarDisplayFont,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp
    )
    val displayGreeting = TextStyle(
        fontFamily = ScholarDisplayFont,
        fontSize = 30.sp,
        lineHeight = 37.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    )
    val pageTitle = TextStyle(
        fontFamily = ScholarDisplayFont,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    )
    val sectionTitle = TextStyle(
        fontFamily = ScholarDisplayFont,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    )
    val cardTitle = TextStyle(
        fontFamily = ScholarBodyFont,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold
    )
    val body = TextStyle(
        fontFamily = ScholarBodyFont,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal
    )
    val bodySmall = TextStyle(
        fontFamily = ScholarBodyFont,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    )
    val metadata = TextStyle(
        fontFamily = ScholarBodyFont,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    )
    val caption = TextStyle(
        fontFamily = ScholarBodyFont,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Medium
    )
    val buttonLabel = TextStyle(
        fontFamily = ScholarBodyFont,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    )
    val monoLabel = TextStyle(
        fontFamily = ScholarMonoFont,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.2.sp
    )
}
