package com.abdo.manhwa.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.abdo.manhwa.R

private val BaseTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp)
)

private val Tajawal = FontFamily(Font(R.font.tajawal_regular), Font(R.font.tajawal_bold, FontWeight.Bold))
private val Almarai = FontFamily(Font(R.font.almarai_regular), Font(R.font.almarai_bold, FontWeight.Bold))

fun appTypography(choice: Int): Typography {
    val f = when (choice) { 0 -> Tajawal; 1 -> Almarai; else -> FontFamily.Default }
    fun TextStyle.f() = copy(fontFamily = f)
    return BaseTypography.run {
        copy(headlineMedium = headlineMedium.f(), titleLarge = titleLarge.f(), titleMedium = titleMedium.f(),
            bodyLarge = bodyLarge.f(), bodyMedium = bodyMedium.f(), labelLarge = labelLarge.f(), labelSmall = labelSmall.f())
    }
}
