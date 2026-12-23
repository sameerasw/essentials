package com.sameerasw.essentials.domain

import com.sameerasw.essentials.domain.model.NotificationFilter
import com.sameerasw.essentials.domain.model.withCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterTest {
    private val categories = mapOf("chat" to mapOf("promos" to false), "shop" to mapOf("orders" to true))
    private val include = NotificationFilter(skipSelected = false, apps = setOf("chat"), categories = categories)
    private val skip = include.copy(skipSelected = true)

    @Test fun includeShowsOnlySelected() {
        assertTrue(include.allows("chat", "messages"))
        assertFalse(include.allows("chat", "promos"))
        assertFalse(include.allows("shop", "offers"))
        assertTrue(include.allows("shop", "orders"))
    }

    @Test fun skipHidesOnlySelected() {
        assertFalse(skip.allows("chat", "messages"))
        assertTrue(skip.allows("chat", "promos"))
        assertTrue(skip.allows("shop", "offers"))
        assertFalse(skip.allows("shop", "orders"))
    }

    @Test fun missingCategoryFollowsTheApp() {
        assertTrue(include.allows("chat", null))
        assertFalse(skip.allows("chat", null))
        assertTrue(skip.allows("other", null))
    }

    @Test fun onlyDifferencesFromTheAppAreKept() {
        val changed = emptyMap<String, Map<String, Boolean>>().withCategory("chat", "promos", selected = false, appSelected = true)
        assertEquals(mapOf("chat" to mapOf("promos" to false)), changed)
        assertEquals(emptyMap<String, Map<String, Boolean>>(), changed.withCategory("chat", "promos", selected = true, appSelected = true))
    }
}
