// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MonthlyDataCapAlertTest {

    private val oneGb = 1024L * 1024L * 1024L

    @Test
    fun evaluate_returnsNullWhenDisabled() {
        assertNull(MonthlyDataCapAlert.evaluate(usedBytes = 5L * oneGb, limitGb = 0))
        assertNull(MonthlyDataCapAlert.evaluate(usedBytes = 5L * oneGb, limitGb = -10))
    }

    @Test
    fun evaluate_classifiesNormalWarning80AndExceeded100() {
        val normal = MonthlyDataCapAlert.evaluate(usedBytes = 5L * oneGb, limitGb = 10)
        assertNotNull(normal)
        assertEquals(DataCapLevel.Normal, normal!!.level)
        assertEquals(0.5f, normal.fraction, 0.001f)

        val warn = MonthlyDataCapAlert.evaluate(usedBytes = 8L * oneGb, limitGb = 10)
        assertNotNull(warn)
        assertEquals(DataCapLevel.Warning80, warn!!.level)
        assertEquals(0.8f, warn.fraction, 0.001f)

        val over = MonthlyDataCapAlert.evaluate(usedBytes = 12L * oneGb, limitGb = 10)
        assertNotNull(over)
        assertEquals(DataCapLevel.Exceeded100, over!!.level)
        assertEquals(1.0f, over.fraction, 0.001f)
    }
}
