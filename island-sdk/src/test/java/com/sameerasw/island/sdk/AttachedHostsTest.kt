package com.sameerasw.island.sdk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttachedHostsTest {
    private val dead = mutableSetOf<String>()
    private val hosts = AttachedHosts<String> { it !in dead }

    private fun info(name: String, width: Int = 0) = HostInfo(hostPackage = name, expandedWidthPx = width)

    @Test
    fun oneHostLeavingKeepsTheOther() {
        hosts.attach("essentials", "a", info("essentials", 300))
        hosts.attach("island", "b", info("island", 400))
        assertFalse(hosts.detach("essentials"))
        assertEquals(listOf("b"), hosts.live())
        assertEquals("island", hosts.info?.hostPackage)
        assertTrue(hosts.detach("island"))
        assertNull(hosts.info)
    }

    @Test
    fun attachingAgainReplacesTheSameHost() {
        hosts.attach("essentials", "old", info("essentials"))
        hosts.attach("essentials", "new", info("essentials"))
        assertEquals(listOf("new"), hosts.live())
    }

    @Test
    fun aHostWithoutALayoutNeverDecidesTheSize() {
        hosts.attach("island", "b", info("island", 400))
        hosts.attach("essentials", "a", info("essentials"))
        assertEquals("island", hosts.info?.hostPackage)
        hosts.update("island", info("island", 420))
        assertEquals(420, hosts.info?.expandedWidthPx)
    }

    @Test
    fun deadHostsAreDropped() {
        hosts.attach("essentials", "a", info("essentials"))
        hosts.attach("island", "b", info("island"))
        dead += "b"
        assertEquals(listOf("a"), hosts.live())
        assertTrue(hosts.detach("essentials"))
    }
}
