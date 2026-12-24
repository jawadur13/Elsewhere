package com.elsewhere.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {
    @Test fun comparesVersionsAsNumbers() {
        assertTrue(isNewer("0.6", "0.5"))
        assertTrue(isNewer("0.10", "0.9"))
        assertTrue(isNewer("1.0", "0.99"))
        assertTrue(isNewer("0.5.1", "0.5"))
    }

    @Test fun sameOrOlderIsNotNewer() {
        assertFalse(isNewer("0.5", "0.5"))
        assertFalse(isNewer("0.5.0", "0.5"))
        assertFalse(isNewer("0.4", "0.5"))
        assertFalse(isNewer("0.4.9", "0.5"))
    }

    @Test fun readsTheVersionFromTheReleaseAddress() {
        assertEquals("0.5", versionFromReleaseUrl("https://github.com/jawadur13/Elsewhere/releases/tag/v0.5"))
        assertEquals("1.12.3", versionFromReleaseUrl("https://github.com/jawadur13/Elsewhere/releases/tag/v1.12.3"))
    }

    @Test fun ignoresAddressesWithoutAPlainVersion() {
        assertNull(versionFromReleaseUrl(null))
        assertNull(versionFromReleaseUrl("https://github.com/jawadur13/Elsewhere/releases"))
        assertNull(versionFromReleaseUrl("https://github.com/jawadur13/Elsewhere/releases/tag/v0.6-beta"))
        assertNull(versionFromReleaseUrl("https://github.com/login?return_to=/releases/tag/"))
        assertNull(versionFromReleaseUrl("https://github.com/jawadur13/Elsewhere/releases/tag/v99999999999"))
    }
}
