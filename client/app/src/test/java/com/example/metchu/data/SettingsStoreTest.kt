package com.example.metchu.data

import com.example.metchu.data.model.Engine
import com.example.metchu.data.repository.Setup
import com.example.metchu.data.repository.engineAvailable
import com.example.metchu.data.repository.storedSetup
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
    fun theStepsOfOlderVersionsGoOnToTheAllergies() {
        assertEquals(Setup.ALLERGIES, storedSetup("ACCOUNT"))
        assertEquals(Setup.ALLERGIES, storedSetup("LOCATION"))
        for (step in Setup.entries) assertEquals(step, storedSetup(step.name))
    }
}
