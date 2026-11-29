package com.example.metchu.data

import com.example.metchu.data.model.Engine
import com.example.metchu.data.repository.Setup
import com.example.metchu.data.repository.engineAvailable
import com.example.metchu.data.repository.setupStep
import com.example.metchu.data.repository.storedSetup
import com.example.metchu.data.repository.Area
import com.example.metchu.data.repository.Price
import com.example.metchu.data.repository.ids
import com.example.metchu.data.repository.levels
import com.example.metchu.data.repository.storedAreas
import com.example.metchu.data.repository.storedPrices
import com.example.metchu.data.repository.usableEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStoreTest {
    @Test
    fun rlIsTheDefaultAndReplacesAStoredLlmChoice() {
        assertEquals(Engine.RL, usableEngine(null))
        assertEquals(Engine.RL, usableEngine(Engine.LLM))
        assertEquals(Engine.RL, usableEngine(Engine.RL))
        assertEquals(Engine.DECISION_TREE, usableEngine(Engine.DECISION_TREE))
    }

    @Test
    fun onlyTheEnginesTheAppRunsCanBePicked() {
        assertTrue(engineAvailable(Engine.DECISION_TREE))
        assertTrue(engineAvailable(Engine.RL))
        assertFalse(engineAvailable(Engine.LLM))
    }

    @Test
    fun aFreshInstallStartsWithTheGreeting() {
        assertEquals(Setup.GREETING, storedSetup(null))
        assertEquals(Setup.GREETING, storedSetup("SOMETHING_ELSE"))
    }

    @Test
    fun theStepsOfOlderVersionsAfterTheLanguageGoOnToTheLocationStep() {
        assertEquals(Setup.MY_LOCATION, storedSetup("ACCOUNT"))
        assertEquals(Setup.MY_LOCATION, storedSetup("LOCATION"))
        for (step in Setup.entries) assertEquals(step, storedSetup(step.name))
    }

    @Test
    fun withLocationAllowedTheAskIsPassedOverBothWays() {
        assertEquals(Setup.MY_LOCATION_SET, setupStep(Setup.MY_LOCATION, Setup.LANGUAGE_SET, locationAllowed = true))
        assertEquals(Setup.LANGUAGE_SET, setupStep(Setup.MY_LOCATION, Setup.MY_LOCATION_SET, locationAllowed = true))
        assertEquals(Setup.MY_LOCATION_SET, setupStep(Setup.MY_LOCATION, Setup.GREETING, locationAllowed = true))
        assertEquals(Setup.MY_LOCATION, setupStep(Setup.MY_LOCATION, Setup.LANGUAGE_SET, locationAllowed = false))
        assertEquals(Setup.MY_LOCATION, setupStep(Setup.MY_LOCATION, Setup.MY_LOCATION_SET, locationAllowed = false))
        for (step in Setup.entries - Setup.MY_LOCATION) assertEquals(step, setupStep(step, Setup.LANGUAGE_SET, locationAllowed = true))
    }

    @Test
    fun churiConfirmsTheLanguageThenAsksForLocation() {
        assertEquals(Setup.LANGUAGE_SET, Setup.LANGUAGE.next)
        assertEquals(Setup.MY_LOCATION, Setup.LANGUAGE_SET.next)
        assertEquals(Setup.LANGUAGE, Setup.LANGUAGE_SET.previous)
        assertEquals(Setup.LANGUAGE_SET, Setup.MY_LOCATION.previous)
    }

    @Test
    fun churiAnswersTheLocationStepBeforeTheAllergies() {
        assertEquals(Setup.MY_LOCATION_SET, Setup.MY_LOCATION.next)
        assertEquals(Setup.ALLERGIES, Setup.MY_LOCATION_SET.next)
        assertEquals(Setup.MY_LOCATION_SET, Setup.ALLERGIES.previous)
        assertEquals(Setup.READY, Setup.ALLERGIES.next)
    }

    @Test
    fun anInstallAtTheAllergiesOrPastThemSkipsTheNewLocationStep() {
        assertEquals(Setup.ALLERGIES, storedSetup("ALLERGIES"))
        assertEquals(Setup.READY, storedSetup("READY"))
        assertEquals(Setup.DONE, storedSetup("DONE"))
    }

    @Test
    fun theStepsRunFromTheGreetingToDone() {
        assertEquals(Setup.LANGUAGE, Setup.GREETING.next)
        assertEquals(Setup.DONE, Setup.READY.next)
        assertEquals(Setup.DONE, Setup.DONE.next)
        assertEquals(Setup.GREETING, Setup.GREETING.previous)
    }

    @Test
    fun aStoredStartScreenTipCountsAsDone() {
        assertEquals(Setup.DONE, storedSetup("TIP"))
    }

    @Test
    fun theFirstLaunchPicksEveryAreaAndEveryPrice() {
        assertEquals(Area.entries.toSet(), storedAreas(null, null))
        assertEquals(Price.entries.toSet(), storedPrices(null, null))
    }

    @Test
    fun anOlderSingleChoiceBecomesItsSet() {
        assertEquals(setOf(Area.SNU_STATION), storedAreas(null, "SNU_STATION"))
        assertEquals(Area.entries.toSet(), storedAreas(null, "ALL"))
        assertEquals(setOf(Price.MID), storedPrices(null, "MID"))
        assertEquals(Price.entries.toSet(), storedPrices(null, "ANY"))
    }

    @Test
    fun storedSetsWinOverTheOlderChoiceAndMayBeEmpty() {
        assertEquals(setOf(Area.CAMPUS, Area.NAKSEONGDAE), storedAreas("CAMPUS,NAKSEONGDAE", "SNU_STATION"))
        assertEquals(setOf(Price.LOW, Price.HIGH), storedPrices("LOW,HIGH,GONE", "MID"))
        assertEquals(emptySet<Area>(), storedAreas("", "ALL"))
        assertEquals(emptySet<Price>(), storedPrices("", null))
    }

    @Test
    fun picksGoToTheServerInItsOrder() {
        assertEquals(listOf("campus", "nakseongdae"), setOf(Area.NAKSEONGDAE, Area.CAMPUS).ids())
        assertEquals(listOf(1, 3), setOf(Price.HIGH, Price.LOW).levels())
    }
}
