package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Clean, modern normal typography stored locally in res/font/:
 * - uiBody (Vazirmatn): sleek, normal, crystal-clear font for all UI, ping numbers, and configs
 * - fantasyPersian & displayCyber: clean bold/black weights using normal readable Vazirmatn
 */
object PompFonts {
    val displayCyber = FontFamily(
        Font(R.font.vazirmatn, FontWeight.Bold),
        Font(R.font.vazirmatn, FontWeight.Black)
    )
    val fantasyPersian = FontFamily(
        Font(R.font.vazirmatn, FontWeight.Bold),
        Font(R.font.vazirmatn, FontWeight.Black)
    )
    val uiBody = FontFamily(
        Font(R.font.vazirmatn, FontWeight.Normal),
        Font(R.font.vazirmatn, FontWeight.Medium),
        Font(R.font.vazirmatn, FontWeight.SemiBold),
        Font(R.font.vazirmatn, FontWeight.Bold),
        Font(R.font.vazirmatn, FontWeight.Black)
    )
}

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = PompFonts.displayCyber,
        fontWeight = FontWeight.Black,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = 0.6.sp
    ),
    displayMedium = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.Black,
        fontSize = 22.sp,
        lineHeight = 30.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.Black,
        fontSize = 20.sp,
        lineHeight = 27.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 25.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PompFonts.displayCyber,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.4.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.Bold,
        fontSize = 12.5.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PompFonts.uiBody,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PompFonts.displayCyber,
        fontWeight = FontWeight.Bold,
        fontSize = 9.5.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.4.sp
    )
)
