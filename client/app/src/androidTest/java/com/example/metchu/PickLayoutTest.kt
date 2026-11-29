package com.example.metchu

import android.content.res.Configuration
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.metchu.data.model.Allergen
import com.example.metchu.data.repository.Area
import com.example.metchu.data.repository.Price
import com.example.metchu.ui.settings.AllergenGrid
import com.example.metchu.ui.start.FilterList
import com.example.metchu.ui.start.Meal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The picks on a 360 dp phone: English words, though longer, keep to one line. */
@RunWith(AndroidJUnit4::class)
class PickLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    /** [content] on a 360 dp wide phone showing English, with the 20 dp side margins. */
    private fun showInEnglish(content: @Composable () -> Unit) = compose.setContent {
        val config = Configuration(LocalConfiguration.current).apply { setLocale(Locale.ENGLISH) }
        CompositionLocalProvider(
            LocalContext provides LocalContext.current.createConfigurationContext(config),
            LocalConfiguration provides config
        ) {
            Column(Modifier.width(360.dp).padding(horizontal = 20.dp)) { content() }
        }
    }

    @Test
    fun theEnglishPlacesFitOnOneRow() {
        showInEnglish { FilterList(Meal.LUNCH, {}, Area.entries.toSet(), {}, Price.entries.toSet(), {}) }
        val places = Area.entries.map { compose.onNodeWithTag("area_${it.id}").getBoundsInRoot() }
        places.forEach { Log.i("PickLayoutTest", "place ${it.left} to ${it.right}, ${it.width}") }
        assertEquals(1, places.map { it.top }.distinct().size)
    }

    @Test
    fun everyEnglishAllergenFitsOnOneLine() {
        showInEnglish { AllergenGrid(emptyList(), {}) }
        Allergen.entries.forEach { allergen ->
            val layout = mutableListOf<TextLayoutResult>()
            compose.onNode(hasText("", substring = true) and hasAnyAncestor(hasTestTag("allergen_${allergen.id}")), useUnmergedTree = true)
                .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
            val text = layout.single()
            Log.i("PickLayoutTest", "${allergen.id} ${text.layoutInput.text} ${text.size.width}px of ${text.layoutInput.constraints.maxWidth}px")
            assertEquals(allergen.id, 1, text.lineCount)
        }
    }
}
