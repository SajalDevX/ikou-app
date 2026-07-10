package com.ikou.ai.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Tokens {
    object Color {
        // Primary
        val Primary = Color(0xFF6366F1)
        val PrimaryContainer = Color(0xFFE0E7FF)
        val OnPrimary = androidx.compose.ui.graphics.Color.White
        val OnPrimaryContainer = Color(0xFF1E1B4B)

        // Secondary
        val Secondary = Color(0xFF14B8A6)
        val SecondaryContainer = Color(0xFF99F6E4)
        val OnSecondary = androidx.compose.ui.graphics.Color.White
        val OnSecondaryContainer = Color(0xFF134E4A)

        // Tertiary
        val Tertiary = Color(0xFFF59E0B)
        val TertiaryContainer = Color(0xFFFEF3C7)
        val OnTertiary = androidx.compose.ui.graphics.Color.White
        val OnTertiaryContainer = Color(0xFF78350F)

        // Error
        val Error = Color(0xFFEF4444)
        val ErrorContainer = Color(0xFFFEF2F2)
        val OnError = androidx.compose.ui.graphics.Color.White
        val OnErrorContainer = Color(0xFF7F1D1D)

        // Surface
        val Surface = Color(0xFFF8FAFC)
        val OnSurface = Color(0xFF0F172A)
        val SurfaceVariant = Color(0xFFE2E8F0)
        val OnSurfaceVariant = Color(0xFF475569)

        // Outline
        val Outline = Color(0xFF94A3B8)
        val OutlineVariant = Color(0xFFCBD5E1)

        // Background
        val Background = androidx.compose.ui.graphics.Color.White
        val OnBackground = Color(0xFF0F172A)

        // Dark variants
        val PrimaryDark = Color(0xFF818CF8)
        val PrimaryContainerDark = Color(0xFF312E81)
        val OnPrimaryDark = androidx.compose.ui.graphics.Color.White
        val OnPrimaryContainerDark = Color(0xFFE0E7FF)

        val SecondaryDark = Color(0xFF2DD4BF)
        val SecondaryContainerDark = Color(0xFF0F766E)
        val OnSecondaryDark = androidx.compose.ui.graphics.Color.White
        val OnSecondaryContainerDark = Color(0xFF99F6E4)

        val TertiaryDark = Color(0xFFFBBF24)
        val TertiaryContainerDark = Color(0xFF78350F)
        val OnTertiaryDark = androidx.compose.ui.graphics.Color.Black
        val OnTertiaryContainerDark = Color(0xFFFEF3C7)

        val ErrorDark = Color(0xFFF87171)
        val ErrorContainerDark = Color(0xFF7F1D1D)
        val OnErrorDark = androidx.compose.ui.graphics.Color.Black
        val OnErrorContainerDark = Color(0xFFFEF2F2)

        val SurfaceDark = Color(0xFF1E293B)
        val OnSurfaceDark = Color(0xFFF1F5F9)
        val SurfaceVariantDark = Color(0xFF334155)
        val OnSurfaceVariantDark = Color(0xFFCBD5E1)

        val OutlineDark = Color(0xFF64748B)
        val OutlineVariantDark = Color(0xFF475569)

        val BackgroundDark = Color(0xFF0F172A)
        val OnBackgroundDark = Color(0xFFF8FAFC)
    }

    object Typography {
        val DisplayLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 57.sp,
            lineHeight = 64.sp,
            letterSpacing = -0.25.sp
        )
        val DisplayMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 45.sp,
            lineHeight = 52.sp,
            letterSpacing = 0.sp
        )
        val DisplaySmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            letterSpacing = 0.sp
        )

        val HeadlineLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 40.sp,
            letterSpacing = 0.sp
        )
        val HeadlineMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.sp
        )
        val HeadlineSmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = 0.sp
        )

        val TitleLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.sp
        )
        val TitleMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp
        )
        val TitleSmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp
        )

        val BodyLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.5.sp
        )
        val BodyMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.25.sp
        )
        val BodySmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp
        )

        val LabelLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp
        )
        val LabelMedium = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp
        )
        val LabelSmall = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp
        )
    }

    object Spacing {
        val XS = 4.dp
        val SM = 8.dp
        val MD = 16.dp
        val LG = 24.dp
        val XL = 32.dp
        val XXL = 48.dp
    }

    object Shape {
        val None = RoundedCornerShape(0.dp)
        val Small = RoundedCornerShape(4.dp)
        val Medium = RoundedCornerShape(8.dp)
        val Large = RoundedCornerShape(16.dp)
        val Full = RoundedCornerShape(50.dp)
    }

    object Motion {
        val Short = 150
        val Medium = 300
        val Long = 500
    }
}
