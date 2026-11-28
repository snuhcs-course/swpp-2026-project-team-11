package com.example.metchu.ui.common

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/**
 * Whether [word] ends in a consonant when read aloud in Korean, which picks the particle after it
 * ("학생회관이나" but "두레미담이나", "버거나"). Hangul goes by its final consonant, digits by their
 * Korean names, and Latin letters as spelled out (L, M, N and R end in one). Anything else
 * reads as ending in a vowel.
 */
fun endsInConsonant(word: String): Boolean {
    val last = word.trimEnd().lastOrNull { it.isLetterOrDigit() } ?: return false
    return when {
        last in '가'..'힣' -> (last - '가') % 28 != 0
        last.isDigit() -> last in "013678"
        last.isLetter() && last.code < 128 -> last.lowercaseChar() in "lmnr"
        else -> false
    }
}

/**
 * Whether [word] takes "으로" rather than "로": it ends in a consonant other than ㄹ, read as
 * [endsInConsonant] reads it ("학생회관으로", "301동으로", but "버거로", "서울대입구역 1번 출구로").
 */
fun takesEuro(word: String): Boolean {
    val last = word.trimEnd().lastOrNull { it.isLetterOrDigit() } ?: return false
    return when {
        last in '가'..'힣' -> (last - '가') % 28 !in setOf(0, RIEUL)
        last.isDigit() -> last in "036"
        last.isLetter() && last.code < 128 -> last.lowercaseChar() in "mn"
        else -> false
    }
}

/** The final ㄹ's place among Hangul's final consonants. */
private const val RIEUL = 8

/** [text] with every [word] in it bold, as Churi names a dish or a restaurant. */
fun boldened(text: String, vararg words: String): AnnotatedString = buildAnnotatedString {
    append(text)
    for (word in words.filter { it.isNotEmpty() }) {
        var at = text.indexOf(word)
        while (at >= 0) {
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), at, at + word.length)
            at = text.indexOf(word, at + word.length)
        }
    }
}
