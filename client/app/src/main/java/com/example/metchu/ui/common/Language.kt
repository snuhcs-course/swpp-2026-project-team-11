package com.example.metchu.ui.common

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.LocaleListCompat
import com.example.metchu.R

/** The app's languages: locale tags with their names written in themselves. */
val Languages = listOf("ko" to R.string.language_ko, "en" to R.string.language_en)

/** The language the app is showing: Korean, or English for every other locale. */
@Composable
fun shownLanguage(): String = if (LocalConfiguration.current.locales[0].language == "ko") "ko" else "en"

/** Switches the app to [tag]. The activity handles the change itself, so Compose redraws in place. */
fun setLanguage(tag: String) = AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))

/** Goes back to the phone's language, as before any pick. */
fun followSystemLanguage() = AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
