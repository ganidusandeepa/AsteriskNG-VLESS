// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.proxy

import app.AppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalProxyCredentialsTest {
    @Test
    fun hasLocalProxyCredentialsRequiresBothParts() {
        assertFalse(hasLocalProxyCredentials("", ""))
        assertFalse(hasLocalProxyCredentials("user", ""))
        assertFalse(hasLocalProxyCredentials("", "pass"))
        assertFalse(hasLocalProxyCredentials("  ", "pass"))
        assertTrue(hasLocalProxyCredentials("asterisk", "secret123"))
    }

    @Test
    fun withLocalProxyCredentialsGeneratesOnceAndPreservesExisting() {
        val fresh = AppState().withLocalProxyCredentials()
        assertTrue(fresh.isLocalProxyProtected)
        assertEquals("asterisk", fresh.localProxyUsername)
        assertEquals(20, fresh.localProxyPassword.length)

        val second = fresh.withLocalProxyCredentials()
        assertEquals(fresh.localProxyPassword, second.localProxyPassword)

        val custom = AppState(localProxyUsername = "me", localProxyPassword = "customPassword123")
            .withLocalProxyCredentials()
        assertEquals("me", custom.localProxyUsername)
        assertEquals("customPassword123", custom.localProxyPassword)
    }

    @Test
    fun generateLocalProxyPasswordUsesUniqueUnambiguousCharacters() {
        val first = generateLocalProxyPassword()
        val second = generateLocalProxyPassword()
        assertNotEquals(first, second)
        val lookAlikes = setOf('0', 'O', 'o', '1', 'I', 'l')
        assertTrue(first.none { it in lookAlikes })
        assertTrue(second.none { it in lookAlikes })
    }
}
