package com.example.metchu.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.example.metchu.R
import com.example.metchu.ui.common.NoIndication

/** The color variables of the Figma file metchu-new (i5-P22 refresh). */
object Palette {
    val Accent = Color(0xFFFFC242)
    val Text = Color(0xFF1A1F26)
    val TextSecondary = Color(0xFF767676)
    val OnAccent = Text
    val IconNav = Color(0xFF999999)
    val LineStrong = Color(0xFFCCCCCC)
    val Divider = Color(0xFFE6E6E6)
    val SurfaceSoft = Color(0xFFF7F7F7)
    val Surface = Color.White
    val Location = Color(0xFF4597F8)
    val MascotBody = Color(0xFFFFD945)
    val MascotEye = Color(0xFF141400)
    val MascotShadow = Color(0xFFE3E3E3)
}

/** Pretendard, subset to KS X 1001 Hangul and Latin and renamed as the OFL requires. */
val MetchuSans = FontFamily(
    Font(R.font.metchu_sans_regular, FontWeight.Normal),
    Font(R.font.metchu_sans_medium, FontWeight.Medium),
    Font(R.font.metchu_sans_semibold, FontWeight.SemiBold),
    Font(R.font.metchu_sans_bold, FontWeight.Bold)
)

/** The text styles of metchu-new: everything is Pretendard Regular. */
object Type {
    private val base = TextStyle(
        fontFamily = MetchuSans,
        fontWeight = FontWeight.Normal,
        color = Palette.Text,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    )
    /** What Churi says, at Pretendard's own line height as in Figma; Korean breaks between words, not inside them. */
    val Bubble = base.copy(fontSize = 16.sp, lineHeight = 19.sp, lineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase))
    /** A screen's title in the top bar. */
    val Title = base.copy(fontSize = 16.sp, lineHeight = 24.sp)
    val Button = base.copy(fontSize = 14.sp, lineHeight = 24.sp)
    /** List rows, options and other running text. */
    val Body = base.copy(fontSize = 14.sp, lineHeight = 20.sp)
    val Caption = base.copy(fontSize = 12.sp, lineHeight = 18.sp, color = Palette.TextSecondary)
    val Note = base.copy(fontSize = 11.sp, lineHeight = 14.sp, color = Palette.TextSecondary)
    /** The room code keypad. */
    val Key = base.copy(fontSize = 20.sp, lineHeight = 32.sp)
}

@Composable
fun MetchuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.Accent,
            onPrimary = Palette.OnAccent,
            background = Palette.Surface,
            onBackground = Palette.Text,
            surface = Palette.Surface,
            onSurface = Palette.Text
        )
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides Type.Body,
            LocalIndication provides NoIndication,
            content = content
        )
    }
}
