package com.elsewhere.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupTest {
    private val nothing = SetupStatus()

    @Test fun goesThroughTheNeededStepsInOrder() {
        assertEquals(SetupStep.LOCATION, nothing.next)
        assertEquals(SetupStep.DEVELOPER_OPTIONS, nothing.copy(location = true).next)
        assertEquals(SetupStep.MOCK_APP, nothing.copy(location = true, developerOptions = true).next)
    }

    @Test fun optionalStepsNeverBlock() {
        val ready = nothing.copy(location = true, developerOptions = true, mockApp = true)
        assertTrue(ready.ready)
        assertEquals(null, ready.next)
        assertFalse(ready.isDone(SetupStep.NOTIFICATIONS))
    }

    @Test fun beingTheMockAppMeansDeveloperOptionsWereDone() {
        assertTrue(nothing.copy(location = true, mockApp = true).ready)
        assertTrue(nothing.copy(mockApp = true).isDone(SetupStep.DEVELOPER_OPTIONS))
    }

    @Test fun xiaomiPhonesHideDeveloperOptionsElsewhere() {
        assertTrue("OS version" in developerOptionsHelp("Xiaomi"))
        assertTrue("OS version" in developerOptionsHelp("POCO"))
        assertTrue("Build number" in developerOptionsHelp("samsung"))
    }
}
