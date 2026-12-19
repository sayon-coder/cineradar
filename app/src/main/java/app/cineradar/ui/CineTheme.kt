package app.cineradar.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object CinePalette {
    val Background = Color(0xFF1A0B14)
    val Surface = Color(0xFF2A1322)
    val Elevated = Color(0xFF3A1B2E)
    val Magenta = Color(0xFFE8336D)
    val Saffron = Color(0xFFFF9F1C)
    val TextPrimary = Color(0xFFFFF1DC)
    val TextSecondary = Color(0xFFC9B5A8)
    val Divider = Color(0xFF684052)
    val PosterGradients = listOf(
        listOf(Color(0xFF641E46), Color(0xFFCE3D69)),
        listOf(Color(0xFF75321D), Color(0xFFDF8430)),
        listOf(Color(0xFF39204F), Color(0xFF9D4775)),
        listOf(Color(0xFF3B2730), Color(0xFF9E4D3F)),
        listOf(Color(0xFF4B263A), Color(0xFFB64B67))
    )
}

object CineShapes {
    val Card = RoundedCornerShape(24)
    val Large = RoundedCornerShape(30)
    val Chip = RoundedCornerShape(50)
    val Poster = RoundedCornerShape(18)
}

object CineType {
    val Display = FontFamily.SansSerif
    val Body = FontFamily.SansSerif
    val Typography = Typography(
        displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Normal, fontSize = 64.sp, lineHeight = 66.sp),
        headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp),
        headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 31.sp),
        titleLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 19.sp),
        titleMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        bodyLarge = TextStyle(fontFamily = Body, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = Body, fontSize = 13.sp, lineHeight = 19.sp),
        labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.1.sp),
        labelSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.sp)
    )
}
