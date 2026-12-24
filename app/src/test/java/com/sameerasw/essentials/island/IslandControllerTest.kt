package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.model.QueueInfo
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.state.Cancellable
import com.sameerasw.essentials.island.state.CompactWidthFit
import com.sameerasw.essentials.island.state.DelayScheduler
import com.sameerasw.essentials.island.state.IslandController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IslandControllerTest {
    private class FakeScheduler : DelayScheduler {
        val pending = mutableListOf<() -> Unit>()
        override fun schedule(delayMs: Long, action: () -> Unit): Cancellable {
            pending += action
            return Cancellable { pending.remove(action) }
        }
        fun runAll() = pending.toList().forEach { it() }.also { pending.clear() }
    }

    private val scheduler = FakeScheduler()
    private val controller = IslandController(scheduler)

    private fun item(key: String, priority: Int = 30, dismissed: () -> Unit = {}) = IslandItem(
        key = key,
        priority = priority,
        placement = CompactPlacement.Dynamic,
        compact = listOf(CompactCell("$key.icon") {}),
        line = LineContent(icon = {}, start = "a", end = "b"),
        expanded = ExpandedContent { },
        dismissible = true,
        onDismiss = dismissed,
    )

    private fun IslandItem.withInlinePeek() = asInlinePeek(compact)

    private val stage get() = controller.state.value.stage

    @Test fun hiddenWithoutItems() = assertEquals(IslandStage.Hidden, stage)

    @Test fun tapTogglesCompactAndExpanded() {
        controller.setItems("media", listOf(item("media")))
        assertEquals(IslandStage.Compact, stage)
        controller.onTap("media")
        assertEquals(IslandStage.Expanded, stage)
        controller.onTap(null)
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun peekReturnsToCompact() {
        controller.setItems("media", listOf(item("media")))
        controller.peek("media", 3000)
        assertEquals(IslandStage.Line, stage)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun inlinePeekTakesOverCompactAndGivesItBack() {
        controller.setItems("media", listOf(item("media")))
        controller.setItems("sound", listOf(item("sound", 40).withInlinePeek()))
        controller.peek("sound", 3000)
        assertEquals(IslandStage.Compact, stage)
        assertEquals(setOf("sound"), controller.state.value.arrangement.visibleItems)
        scheduler.runAll()
        assertEquals(setOf("media", "sound"), controller.state.value.arrangement.visibleItems)
    }

    @Test fun disabledInlinePeekUsesTheLinePeek() {
        controller.inlinePeekEnabled = false
        val alert = IslandItem(
            key = "sound",
            priority = 40,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("sound.icon") {}),
            line = LineContent(icon = {}, start = "Sound", end = "Vibrate"),
            inlinePeek = true,
        )
        controller.setItems("sound", listOf(alert))
        controller.peek("sound", 1000)
        assertEquals(IslandStage.Line, controller.state.value.stage)
    }

    @Test fun inlinePeekWithAnEndSlotStaysWithinTheCellLimit() {
        val alert = IslandItem(
            key = "battery",
            priority = 40,
            placement = CompactPlacement.Pinned,
            compact = listOf(CompactCell("battery") {}),
            line = LineContent(icon = {}, start = "80%", end = "Charging", endSlot = {}),
            inlinePeek = true,
        )
        controller.setItems("battery", listOf(alert))
        controller.peek("battery", 3000)
        assertEquals(2, controller.state.value.items.getValue("battery").compact.size)
    }

    @Test fun inlinePeekShrinksTheSideBubbleToOneIconWhenOutOfRoom() {
        controller.compactFits = { _, _, leftHub, rightHub, _ -> if (leftHub + rightHub > 0f) null else 0 }
        val icons = listOf(StackIcon("first") { }, StackIcon("second") { })
        val notifications = IslandItem(
            key = "notifications",
            priority = 10,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("notifications.icon") {}),
            compactVisible = false,
            sideBubble = SideBubble(priority = SideBubblePriority.NOTIFICATION, onOpen = {}, icons = icons),
        )
        controller.secondaryBubbleEnabled = true
        controller.setItems("notifications", listOf(notifications))
        controller.setItems("sound", listOf(item("sound", 40).withInlinePeek()))
        val before = controller.state.value.sideBubble?.icons?.size
        controller.peek("sound", 3000)
        assertEquals(1, controller.state.value.sideBubble?.icons?.size)
        scheduler.runAll()
        assertEquals(before, controller.state.value.sideBubble?.icons?.size)
    }

    @Test fun inlinePeekKeepsItsRelatedChipOutOfTheBubbleUntilItEnds() {
        controller.secondaryBubbleEnabled = true
        controller.setBubbledSources(setOf("devices"))
        controller.setItems("devices", listOf(item("devices.battery"), item("devices", 40).withInlinePeek()))
        controller.peek("devices", 3000)
        assertNull(controller.state.value.sideBubble)
        scheduler.runAll()
        assertEquals(2, controller.state.value.sideBubble?.icons?.size)
    }

    @Test fun inlinePeekLeavesTheSideBubbleAloneWhenThereIsRoom() {
        val icons = listOf(StackIcon("first") { }, StackIcon("second") { })
        val notifications = IslandItem(
            key = "notifications",
            priority = 10,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("notifications.icon") {}),
            compactVisible = false,
            sideBubble = SideBubble(priority = SideBubblePriority.NOTIFICATION, onOpen = {}, icons = icons),
        )
        controller.compactFits = { _, _, _, _, _ -> 0 }
        controller.setItems("notifications", listOf(notifications))
        controller.setItems("sound", listOf(item("sound", 40).withInlinePeek()))
        controller.peek("sound", 3000)
        assertEquals(2, controller.state.value.sideBubble?.icons?.size)
    }

    @Test fun tapInLineExpands() {
        controller.setItems("media", listOf(item("media")))
        controller.peek("media", 3000)
        controller.onTap(null)
        assertEquals(IslandStage.Expanded, stage)
        assertEquals("media", controller.state.value.focusedKey)
    }

    @Test fun peekNeverInterruptsExpanded() {
        controller.setItems("media", listOf(item("media")))
        controller.setItems("notif", listOf(item("notif", 10)))
        controller.expand("media")
        controller.peek("notif", 3000)
        assertEquals(IslandStage.Expanded, stage)
        assertEquals("media", controller.state.value.focusedKey)
    }

    @Test fun focusedItemRemovedFallsBack() {
        controller.setItems("media", listOf(item("media")))
        controller.setItems("notif", listOf(item("notif", 10)))
        controller.expand("notif")
        controller.setItems("notif", emptyList())
        assertEquals(IslandStage.Compact, stage)
        assertNull(controller.state.value.focusedKey)
    }

    @Test fun lineDisabledSkipsPeek() {
        controller.lineStageEnabled = false
        controller.setItems("media", listOf(item("media")))
        controller.peek("media", 3000)
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun dismissInvokesPlugin() {
        var dismissed = false
        controller.setItems("notif", listOf(item("notif", dismissed = { dismissed = true })))
        controller.expand("notif")
        controller.dismissFocused()
        assertEquals(true, dismissed)
    }

    @Test fun suppressionHides() {
        controller.setItems("media", listOf(item("media")))
        controller.setSuppressed(true)
        assertEquals(IslandStage.Hidden, stage)
    }

    @Test fun interactionRestartsPeekTimer() {
        controller.setItems("media", listOf(item("media")))
        controller.peek("media", 3000)
        controller.onUserInteraction()
        assertEquals(1, scheduler.pending.size)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun interactionRestartsExpandedTimer() {
        controller.expandedTimeoutMs = 5000
        controller.setItems("media", listOf(item("media")))
        controller.expand("media")
        controller.onUserInteraction()
        assertEquals(1, scheduler.pending.size)
        scheduler.runAll()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun collapseWaitsForAnimator() {
        var pendingCommit: (() -> Unit)? = null
        controller.collapseAnimator = { pendingCommit = it }
        controller.setItems("media", listOf(item("media")))
        controller.expand("media")
        controller.collapse()
        assertEquals(IslandStage.Expanded, stage)
        pendingCommit!!.invoke()
        assertEquals(IslandStage.Compact, stage)
    }

    @Test fun queuedDismissKeepsExpanded() {
        var dismissed = false
        val next = item("notif")
        val current = IslandItem(
            key = "notif",
            priority = 10,
            placement = CompactPlacement.Dynamic,
            compact = listOf(CompactCell("notif.icon") {}),
            expanded = ExpandedContent { },
            dismissible = true,
            onDismiss = { dismissed = true },
            queue = QueueInfo(next = next, onAdvance = {}),
        )
        controller.setItems("notif", listOf(current))
        controller.expand("notif")
        controller.dismissFocused()
        assertEquals(true, dismissed)
        assertEquals(IslandStage.Expanded, stage)
    }

    private fun bubbleItem(key: String, bubblePriority: Int, icons: Int, widthFactor: Float = 1f, cells: Int = icons) = IslandItem(
        key = key,
        priority = 10,
        placement = CompactPlacement.Dynamic,
        compact = listOf(CompactCell("$key.icon") {}),
        compactVisible = false,
        sideBubble = SideBubble(
            priority = bubblePriority,
            onOpen = {},
            icons = List(icons) { StackIcon("$key$it", widthFactor = widthFactor) {} },
            cells = cells,
        ),
    )

    private fun pinned(key: String, priority: Int) = IslandItem(
        key = key,
        priority = priority,
        placement = CompactPlacement.Pinned,
        compact = listOf(CompactCell(key) {}),
    )

    private fun notifications(count: Int) =
        controller.setItems("notifications", listOf(bubbleItem("notifications", SideBubblePriority.NOTIFICATION, count)))

    private fun splitWithFlashlight(vararg cells: String) {
        controller.secondaryBubbleEnabled = true
        controller.splitBubbles = true
        controller.expandedBubbles = true
        cells.forEachIndexed { i, key -> controller.setItems(key, listOf(pinned(key, i))) }
        controller.setItems("flashlight", listOf(bubbleItem("flashlight", SideBubblePriority.PROGRESS, 1, 2.3f, 3)))
        notifications(1)
    }

    private fun useRooms(left: Int, right: Int) {
        val fit = CompactWidthFit(left, right, cell = 72, spacing = 12, inset = 16, bubbleHeight = 108f, mirrored = true)
        controller.compactFits = { before, after, leftHub, rightHub, _ -> fit.measure(before, after, leftHub, rightHub) { 90 } }
    }

    private val arrangement get() = controller.state.value.arrangement

    @Test fun splitBubblesUseRoomierSideWhenLiveActivityCrowdsOppositeSide() {
        useRooms(left = 480, right = 300)
        splitWithFlashlight("time", "battery")
        notifications(2)
        assertEquals(setOf("time", "battery"), arrangement.visibleItems)
        assertEquals(setOf("time", "battery"), arrangement.before.toSet())
        assertEquals(emptyList<String>(), arrangement.after)
    }

    @Test fun cellsKeepTheirSideWhileSplitBubblesResize() {
        for (balance in listOf(true, false)) {
            for (cells in listOf(arrayOf("time"), arrayOf("time", "battery"))) {
                val fresh = IslandControllerTest()
                fresh.controller.balanceCompact = balance
                fresh.splitWithFlashlight(*cells)
                val start = fresh.arrangement
                for (count in listOf(2, 3, 4, 5, 2)) {
                    fresh.notifications(count)
                    assertEquals("balance=$balance count=$count", start, fresh.arrangement)
                }
            }
        }
    }

    @Test fun cellsMoveWhenTheirSideRunsOut() {
        useRooms(left = 480, right = 480)
        splitWithFlashlight("time")
        assertEquals(listOf("time"), arrangement.before)
        useRooms(left = 200, right = 480)
        controller.relayout()
        assertEquals(listOf("time"), arrangement.after)
    }
}
