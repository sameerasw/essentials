package com.sameerasw.island.sdk

internal class AttachedHosts<H>(private val isAlive: (H) -> Boolean) {
    private class Entry<H>(val host: H, val info: HostInfo)

    private val entries = LinkedHashMap<String, Entry<H>>()

    // Hosts that only read data report no layout, so they never decide how views are drawn
    @get:Synchronized
    val info: HostInfo?
        get() = (entries.values.lastOrNull { it.info.expandedWidthPx > 0 } ?: entries.values.lastOrNull())?.info

    @Synchronized
    fun attach(packageName: String, host: H, info: HostInfo) {
        entries.remove(packageName)
        entries[packageName] = Entry(host, info)
    }

    @Synchronized
    fun update(packageName: String, info: HostInfo) {
        val entry = entries[packageName] ?: return
        entries[packageName] = Entry(entry.host, info)
    }

    // True when no other host is left
    @Synchronized
    fun detach(packageName: String): Boolean {
        entries.remove(packageName)
        return live().isEmpty()
    }

    @Synchronized
    fun live(): List<H> {
        entries.values.removeAll { !isAlive(it.host) }
        return entries.values.map { it.host }
    }

    @Synchronized
    fun clear() = entries.clear()
}
