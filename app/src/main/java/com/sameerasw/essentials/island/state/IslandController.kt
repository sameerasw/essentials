package com.sameerasw.essentials.island.state

import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.IslandChips
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.model.PluginRequest
import com.sameerasw.essentials.island.model.QueueOverflow
import com.sameerasw.essentials.island.model.QueueRotation
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.ui.activityBubbleIcons
import com.sameerasw.essentials.island.ui.OVERLAP_MAX
import com.sameerasw.essentials.island.ui.inlineBubbleCell
import com.sameerasw.essentials.island.ui.inlinePeekCells
import com.sameerasw.essentials.island.ui.overlapMinFactor
import com.sameerasw.essentials.island.ui.overlapSlots
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IslandUiState(
    val stage: IslandStage = IslandStage.Hidden,
    val items: Map<String, IslandItem> = emptyMap(),
    val arrangement: CompactArrangement = CompactArrangement.Empty,
    val focusedKey: String? = null,
    val sideBubble: SideBubble? = null,
    val sideBubbleKey: String? = null,
    val splitBubble: SideBubble? = null,
    val splitBubbleKey: String? = null,
) {
    val focused: IslandItem? get() = focusedKey?.let { items[it] }
}

fun interface Cancellable {
    fun cancel()
}

fun interface DelayScheduler {
    fun schedule(delayMs: Long, action: () -> Unit): Cancellable
}

class IslandController(
    private val scheduler: DelayScheduler,
    private val anchorProvider: () -> CameraAnchor = { CameraAnchor.Center },
) {
    private val _state = MutableStateFlow(IslandUiState())
    val state: StateFlow<IslandUiState> = _state.asStateFlow()

    var maxCells: Int = CompactLayoutEngine.MAX_CELLS
    var compactFits: ((before: List<String>, after: List<String>, leftHub: Float, rightHub: Float, growing: Boolean) -> Int?)? = null
    var compactCellWidth: (String) -> Float = { 1f }
    var compactBubbleWidth: (cells: Int, split: Boolean) -> Float = { cells, _ -> cells.toFloat() }
    var balanceCompact: Boolean = true
    var persistentOrder: Boolean = false
    var chipsEnabled: Boolean = true
    var secondaryBubbleEnabled: Boolean = true
    var secondaryBubbleMax: Int = 0
    var expandedBubbles: Boolean = false
    var bubbleOnRight: Boolean = false
    var splitBubbles: Boolean = false
    var liveByPriority: Boolean = false
    var swipeSwitch: Boolean = true
    private var bubbledSources: Set<String> = emptySet()
    private val liveOrder = mutableListOf<String>()
    private val liveUrgent = mutableSetOf<String>()
    private var liveSortedByPriority = false
    private var rotation: QueueRotation? = null
    private var pairedInputs: PairedInputs? = null

    fun setBubbledSources(sources: Set<String>) {
        if (bubbledSources == sources) return
        bubbledSources = sources
        recompute()
    }

    private var briefOnlySources: Set<String> = emptySet()

    fun setBriefOnlySources(sources: Set<String>) {
        if (briefOnlySources == sources) return
        briefOnlySources = sources
        recompute()
    }

    fun cycleLive(step: Int) {
        if (liveOrder.size < 2) return
        val moved = liveOrder.removeAt(if (step > 0) 0 else liveOrder.lastIndex)
        if (step > 0) liveOrder.add(moved) else liveOrder.add(0, moved)
        rotation = QueueRotation((rotation?.id ?: 0) + 1, moved, step)
        recompute()
    }
    private var feedbackActive = false

    fun setFeedbackActive(active: Boolean) {
        if (feedbackActive == active) return
        feedbackActive = active
        recompute()
    }
    var lineStageEnabled: Boolean = true
    var inlinePeekEnabled: Boolean = true
    var expandedTimeoutMs: Long = 0L
    var keepExpanded: (String) -> Boolean = { false }
    var holdFocus: Boolean = false
    var onStageChanged: ((IslandStage) -> Unit)? = null
    var onStateChanged: ((IslandUiState) -> Unit)? = null
    var onAutoExpand: (() -> Unit)? = null
    var isDismissed = false
        private set

    var collapseAnimator: ((commit: () -> Unit) -> Unit)? = null
    private var collapsing = false

    private val itemsBySource = LinkedHashMap<String, List<IslandItem>>()
    private var suppressed = false
    private var expandedKey: String? = null
    private var peekKey: String? = null
    private var peekTimer: Cancellable? = null
    private var peekDurationMs: Long = 0L
    private var expandedTimer: Cancellable? = null
    private var stickyFocus = false

    private var hiddenPackage: String? = null
    private var hiddenSources: Set<String>? = null
    private var onLauncher = true
    private var landscape = false
    private var launcherModes: Map<String, String> = emptyMap()
    private var rotationModes: Map<String, String> = emptyMap()
    private var lockModes: Map<String, String> = emptyMap()
    private var locked = false
    private var deviceLocked = false
    private var chipOverrides: Map<String, Boolean> = emptyMap()
    private var updateOnlySources: Set<String> = emptySet()
    private var updateOnlyProviders: Set<String> = emptySet()
    private var updateRevealMs: Long = 0L
    private val seenUpdates = mutableMapOf<String, String?>()
    private val revealTimers = mutableMapOf<String, Cancellable>()

    fun setItems(sourceId: String, items: List<IslandItem>) {
        val previous = itemsBySource[sourceId].orEmpty()
        itemsBySource[sourceId] = items
        val updated = trackUpdates(sourceId, previous, items)
        recompute()
        updated.firstOrNull()?.let { peek(it, updateRevealMs) }
    }

    fun setUpdateOnly(sources: Set<String>, providers: Set<String>, revealMs: Long) {
        if (updateOnlySources == sources && updateOnlyProviders == providers && updateRevealMs == revealMs) return
        updateOnlySources = sources
        updateOnlyProviders = providers
        updateRevealMs = revealMs
        recompute()
    }

    private fun isUpdateOnly(sourceId: String, item: IslandItem): Boolean =
        sourceId in updateOnlySources || item.key.substringBefore(':') in updateOnlyProviders

    private fun trackUpdates(sourceId: String, previous: List<IslandItem>, items: List<IslandItem>): List<String> {
        val currentKeys = items.mapTo(mutableSetOf()) { it.key }
        previous.filter { it.key !in currentKeys }.forEach {
            seenUpdates.remove(it.key)
            revealTimers.remove(it.key)?.cancel()
        }
        return items.filter { isUpdateOnly(sourceId, it) }.mapNotNull { item ->
            val signature = item.updateKey ?: item.contentId
            if (item.key in seenUpdates && seenUpdates[item.key] == signature) return@mapNotNull null
            seenUpdates[item.key] = signature
            revealTimers.remove(item.key)?.cancel()
            revealTimers[item.key] = scheduler.schedule(updateRevealMs) {
                revealTimers.remove(item.key)
                recompute()
            }
            item.key
        }
    }

    fun setHiddenPackage(packageName: String?, onlySources: Set<String>? = null) {
        if (hiddenPackage == packageName && hiddenSources == onlySources) return
        hiddenPackage = packageName
        hiddenSources = onlySources
        recompute()
    }

    fun setVisibilityRules(
        onLauncher: Boolean,
        landscape: Boolean,
        launcherModes: Map<String, String>,
        rotationModes: Map<String, String>,
        chipOverrides: Map<String, Boolean>,
        locked: Boolean = false,
        lockModes: Map<String, String> = emptyMap(),
        deviceLocked: Boolean = locked,
    ) {
        if (this.onLauncher == onLauncher && this.landscape == landscape && this.launcherModes == launcherModes &&
            this.rotationModes == rotationModes && this.chipOverrides == chipOverrides &&
            this.locked == locked && this.lockModes == lockModes && this.deviceLocked == deviceLocked
        ) {
            return
        }
        this.locked = locked
        this.deviceLocked = deviceLocked
        this.lockModes = lockModes
        this.onLauncher = onLauncher
        this.landscape = landscape
        this.launcherModes = launcherModes
        this.rotationModes = rotationModes
        this.chipOverrides = chipOverrides
        recompute()
    }

    private fun allowedByVisibilityRules(group: String, item: IslandItem): Boolean {
        val launcherOk =
            item.bypassLauncherOnly ||
                item.key == expandedKey ||
                when (launcherModes[group]) {
                    SettingsRepository.ISLAND_LAUNCHER_HIDE -> !onLauncher
                    SettingsRepository.ISLAND_LAUNCHER_ONLY -> onLauncher
                    else -> true
                }
        val rotationOk =
            when (rotationModes[group]) {
                SettingsRepository.ISLAND_ROTATION_PORTRAIT -> !landscape
                SettingsRepository.ISLAND_ROTATION_LANDSCAPE -> landscape
                else -> true
            }
        val lockOk =
            when (lockModes[group]) {
                SettingsRepository.ISLAND_LOCK_UNLOCKED -> !locked
                SettingsRepository.ISLAND_LOCK_UNLOCKED_KEYGUARD -> !deviceLocked
                SettingsRepository.ISLAND_LOCK_LOCKED -> locked
                else -> true
            }
        return launcherOk && rotationOk && lockOk
    }

    fun relayout() = recompute()

    fun dismissIsland() {
        if (isDismissed) return
        isDismissed = true
        clearFocus()
        recompute()
    }

    fun restoreIsland(): Boolean {
        if (!isDismissed) return false
        isDismissed = false
        recompute()
        return _state.value.stage != IslandStage.Hidden
    }

    fun setSuppressed(value: Boolean) {
        if (suppressed == value) return
        suppressed = value
        if (value) clearFocus()
        recompute()
    }

    fun handle(request: PluginRequest) {
        when (request) {
            is PluginRequest.Peek -> peek(request.itemKey, request.durationMs, sticky = request.sticky)
            is PluginRequest.Expand -> {
                if (expandedKey?.let { it != request.itemKey && holdsExpanded(it) } == true) return
                expand(request.itemKey, request.sticky)
                if (expandedKey == request.itemKey) onAutoExpand?.invoke()
            }
            is PluginRequest.Collapse -> if (expandedKey == request.itemKey || peekKey == request.itemKey) collapse()
        }
    }

    var fallbackTapKey: (() -> String?)? = null
    var opensOnExpandedTap: (IslandItem) -> Boolean = { false }

    fun onTap(itemKey: String?): Boolean {
        val current = _state.value
        return when (current.stage) {
            IslandStage.Hidden -> false
            IslandStage.Expanded -> {
                val focused = current.focused
                val handled = focused?.interactions?.onExpandedTap?.invoke() == true
                if (!handled && focused != null && opensOnExpandedTap(focused)) focused.onOpen?.invoke()
                collapse()
                true
            }
            IslandStage.Line -> current.focusedKey?.let {
                if (current.focused?.interactions?.onLineTap?.invoke() != true) expand(it)
                true
            } ?: false
            IslandStage.Compact -> {
                val tapped = itemKey?.let { current.items[it] }
                if (tapped?.expanded == null && tapped?.interactions?.onTap?.invoke() == true) return true
                val target = tapped?.takeIf { it.expanded != null }
                    ?: fallbackTapKey?.invoke()?.let { current.items[it] }?.takeIf { it.expanded != null }
                    ?: return false
                if (target.interactions.onTap?.invoke() != true) expand(target.key)
                true
            }
        }
    }

    fun onLongPress(itemKey: String?) {
        val current = _state.value
        val item = (if (current.stage == IslandStage.Compact) itemKey?.let { current.items[it] } else current.focused)
            ?: return
        val action = item.interactions.onLongPress ?: item.onOpen ?: return
        action()
        collapse()
    }

    fun dismissFocused(): Boolean {
        val item = _state.value.focused ?: return false
        if (!item.dismissible) return false
        if (item.queue != null) {
            item.onDismiss?.invoke()
            restartExpandedTimer()
            return true
        }
        clearFocus()
        item.onDismiss?.invoke()
        recompute()
        return true
    }

    fun advanceFocused(): Boolean {
        val queue = _state.value.focused?.queue ?: return false
        queue.onAdvance()
        restartExpandedTimer()
        return true
    }

    fun collapse() {
        val animator = collapseAnimator
        val stage = _state.value.stage
        if (animator == null || isDismissed || (stage != IslandStage.Expanded && stage != IslandStage.Line)) {
            collapseNow()
            return
        }
        if (collapsing) return
        collapsing = true
        animator {
            collapsing = false
            collapseNow()
        }
    }

    fun collapseImmediately() = collapseNow()

    private fun collapseNow() {
        clearFocus()
        recompute()
    }

    fun holdsExpanded(itemKey: String): Boolean = allItems(includeBriefOnly = true)[itemKey]?.holdsExpanded == true

    fun canExpand(itemKey: String): Boolean = !suppressed && allItems(includeBriefOnly = true)[itemKey]?.expanded != null

    fun expand(itemKey: String, sticky: Boolean = false) {
        val item = allItems(includeBriefOnly = true)[itemKey] ?: return
        if (item.expanded == null || suppressed) return
        cancelPeek()
        expandedKey = itemKey
        stickyFocus = sticky
        restartExpandedTimer()
        recompute()
    }

    fun peek(itemKey: String, durationMs: Long, force: Boolean = false, sticky: Boolean = false) {
        if ((!lineStageEnabled && !force) || suppressed || expandedKey != null) return
        val item = allItems()[itemKey] ?: return
        if (item.line == null) return
        cancelPeek()
        if (item.inlinePeek && inlinePeekEnabled) {
            inlineKey = itemKey
            inlineTimer = scheduler.schedule(durationMs) {
                if (inlineKey == itemKey) {
                    inlineKey = null
                    recompute()
                }
            }
            recompute()
            return
        }
        peekKey = itemKey
        stickyFocus = sticky
        peekDurationMs = durationMs
        schedulePeekEnd(itemKey)
        recompute()
    }

    private var userHold = false

    private var inlineKey: String? = null
    private var inlineTimer: Cancellable? = null

    fun setUserHold(held: Boolean) {
        if (userHold == held) return
        userHold = held
        if (held) {
            expandedTimer?.cancel()
            expandedTimer = null
        } else {
            restartExpandedTimer()
        }
    }

    fun onUserInteraction() {
        if (expandedKey != null) restartExpandedTimer()
        peekKey?.let { key ->
            peekTimer?.cancel()
            schedulePeekEnd(key)
        }
    }

    private fun schedulePeekEnd(itemKey: String) {
        if (holdFocus || stickyFocus) return
        peekTimer = scheduler.schedule(peekDurationMs) {
            if (peekKey == itemKey) {
                peekKey = null
                recompute()
            }
        }
    }

    private fun restartExpandedTimer() {
        expandedTimer?.cancel()
        expandedTimer = null
        val timeout = expandedTimeoutMs
        val key = expandedKey ?: return
        if (timeout <= 0L || holdFocus || stickyFocus || userHold || keepExpanded(key)) return
        expandedTimer = scheduler.schedule(timeout) { if (expandedKey == key) collapse() }
    }

    private fun cancelPeek() {
        inlineTimer?.cancel()
        inlineTimer = null
        inlineKey = null
        peekTimer?.cancel()
        peekTimer = null
        peekKey = null
        stickyFocus = false
    }

    private fun clearFocus() {
        cancelPeek()
        expandedTimer?.cancel()
        expandedTimer = null
        expandedKey = null
    }

    private fun allItems(includeBriefOnly: Boolean = false): Map<String, IslandItem> =
        itemsBySource
            .flatMap { (source, items) ->
                val visible = items
                    .filter { allowedByVisibilityRules(it.priorityGroup ?: source, it) }
                    .map { item ->
                        val group = item.priorityGroup ?: source
                        val chip = chipOverrides[group] ?: (item.chip || group in IslandChips.items)
                        if (chip != item.chip) item.withChip(chip) else item
                    }
                    .filter { !isUpdateOnly(source, it) || it.key in revealTimers || it.key == expandedKey }
                    .filter { includeBriefOnly || it.key == expandedKey || (it.priorityGroup ?: source) !in briefOnlySources }
                val hideHere = hiddenPackage != null && hiddenSources?.contains(source) != false
                if (hideHere) visible.filter { it.sourcePackage != hiddenPackage || it.key == expandedKey } else visible
            }
            .map(::inlineBubbleIfDisabled)
            .associateBy { it.key }

    private fun inlineBubbleIfDisabled(item: IslandItem): IslandItem {
        val bubble = item.sideBubble
        if (secondaryBubbleEnabled || bubble == null || bubble.whenOccupiedOnly) return item
        return item.withInlineBubble(inlineBubbleCell(bubble, item.key), replace = !item.compactVisible || bubble.priority == SideBubblePriority.MEDIA)
    }

    private fun recompute() {
        val items = if (suppressed) emptyMap() else allItems()
        if (expandedKey != null && items[expandedKey]?.expanded == null) {
            expandedTimer?.cancel()
            expandedKey = null
        }
        if (peekKey != null && items[peekKey]?.line == null) cancelPeek()
        val inline = inlineKey?.let { items[it] }?.takeIf { it.line != null }?.let { it.asInlinePeek(inlinePeekCells(it)) }

        val liveProgress = items.values.any { item ->
            item.sideBubble?.let { it.priority == SideBubblePriority.PROGRESS && !it.whenOccupiedOnly && it.icons.isNotEmpty() } == true
        }
        val anchor = anchorProvider()
        val center = anchor == CameraAnchor.Center
        val mediaItem = items.values.firstOrNull { it.sideBubble?.priority == SideBubblePriority.MEDIA }
        val chips = if (secondaryBubbleEnabled) {
            bubbledSources.flatMap { itemsBySource[it].orEmpty() }
                .mapNotNull { items[it.key] }
                .filter { it.compactVisible && it.compact.isNotEmpty() && it.sideBubble == null }
                .filterNot { inline != null && it.key.substringBefore('.') == inline.key.substringBefore('.') }
                .sortedBy { it.effectivePriority }
        } else {
            emptyList()
        }
        fun ownerFor(split: Boolean): IslandItem? = items.values
            .filter { secondaryBubbleEnabled && it.sideBubble != null && it.sideBubble.priority != SideBubblePriority.MEDIA }
            .filter { !split || it.sideBubble!!.priority != SideBubblePriority.PROGRESS }
            .sortedBy { it.sideBubble!!.priority }
            .firstOrNull { candidate ->
                !candidate.sideBubble!!.whenOccupiedOnly || items.values.any {
                    it.key != candidate.key &&
                        it.compactVisible &&
                        it.placement == CompactPlacement.Dynamic &&
                        it.sideBubble?.whenOccupiedOnly != true
                }
            }
        val hasLive = liveProgress || mediaItem?.sideBubble?.icons?.isNotEmpty() == true || chips.isNotEmpty()
        val split = splitBubbles && secondaryBubbleEnabled && center && hasLive
        val notificationOwner = if (split) ownerFor(true) else null
        val mediaBubble = mediaItem?.sideBubble?.takeIf { secondaryBubbleEnabled && (split || !liveProgress) }
        val bubbleOwner = if (split) notificationOwner else ownerFor(false)
        val chipKeys = chips.mapTo(HashSet()) { it.key }
        val roomyMerged = mergedBubble(items, bubbleOwner.takeUnless { split }, mediaBubble, chips, single = false)
        val shrink = inline != null && !inlineFits(
            inline,
            hub = if (split) bubbleOwner?.sideBubble else roomyMerged ?: bubbleOwner?.sideBubble,
            activities = roomyMerged.takeIf { split },
            hubOnRight = bubbleOnRight && center,
        )
        val merged = if (shrink) mergedBubble(items, bubbleOwner.takeUnless { split }, mediaBubble, chips, single = true) else roomyMerged
        val usesBubbleOnly = (split || merged == null) && bubbleOwner?.sideBubble?.whenOccupiedOnly == true
        fun SideBubble?.fitted() = if (shrink) this?.singleIcon() else this
        val hub = (if (split) bubbleOwner?.sideBubble else merged ?: bubbleOwner?.sideBubble).fitted()
        val activities = merged.takeIf { split }.fitted()
        val hubFactor = hub?.let { overlapMinFactor(it.icons) } ?: 0f
        val activityFactor = activities?.let { overlapMinFactor(it.icons) } ?: 0f
        val hubCells = if (hub != null) ceil(hubFactor).toInt() else 0
        val activityCells = if (activities != null) ceil(activityFactor).toInt() else 0
        val hubWidth = hub?.let { compactBubbleWidth(it.cells.coerceAtLeast(1), false) } ?: 0f
        val activityWidth = activities?.let { compactBubbleWidth(it.cells.coerceAtLeast(1), true) } ?: 0f
        val hubOnRight = bubbleOnRight && center
        val leftWidth = if (hubOnRight) activityWidth else hubWidth
        val rightWidth = if (hubOnRight) hubWidth else activityWidth
        val paired = split && hub != null && activities != null
        val mirrored = center && if (leftWidth != rightWidth) rightWidth > leftWidth else bubbleOnRight
        fun CompactArrangement.flipped() = if (mirrored) CompactArrangement(after, before, visibleItems) else this
        val bubbleCount = listOfNotNull(hub, activities).size
        val pool = inline?.let(::listOf) ?: items.values.filter {
            it.compactVisible && !(usesBubbleOnly && it.key == bubbleOwner?.key) && !(mediaBubble != null && it.key == mediaItem?.key) && it.key !in chipKeys
        }
        val entries = pool.map { item ->
            CompactEntry(
                item.key,
                item.effectivePriority,
                item.placement == CompactPlacement.Pinned,
                item.compact.filterNot { it.soloOnly }.map { it.key },
                item.compact.filter { it.soloOnly }.map { it.key },
                item.needsCompanyAtCenter,
                item.companionOnly,
                chipsEnabled && item.chip,
            )
        }
        val leftHub = if (hubOnRight) activityFactor else hubFactor
        val rightHub = if (hubOnRight) hubFactor else activityFactor
        val inputs = if (paired) PairedInputs(entries, bubbleOnRight, balanceCompact, persistentOrder, maxCells) else null
        val sameInputs = inputs != null && inputs == pairedInputs
        pairedInputs = inputs
        val arrangement = CompactLayoutEngine.arrange(
            entries,
            anchor,
            maxCells = maxCells,
            leftExtra = abs(hubCells - activityCells),
            balance = balanceCompact || paired,
            persistentOrder = persistentOrder,
            highFirst = bubbleCount > 0 || mirrored,
            cellWidth = compactCellWidth,
            leftExtraWidth = abs(leftWidth - rightWidth),
            previous = _state.value.arrangement.flipped(),
            fits = compactFits?.let { fits ->
                val shown = (_state.value.arrangement.before + _state.value.arrangement.after).toSet()
                val wrapped: (List<String>, List<String>) -> Int? = { before, after ->
                    val growing = (before + after).any { it !in shown }
                    if (mirrored) fits(after, before, leftHub, rightHub, growing) else fits(before, after, leftHub, rightHub, growing)
                }
                wrapped
            },
        ).flipped().let { next ->
            val current = _state.value.arrangement
            val fits = compactFits
            val stays = paired && next.canStayAs(current, sameInputs) &&
                (fits == null || fits(current.before, current.after, leftHub, rightHub, false) != null)
            if (stays) current else next
        }
        val focusedKey = expandedKey ?: peekKey
        val stage = when {
            feedbackActive && !suppressed && expandedKey == null && peekKey == null -> IslandStage.Compact
            items.isEmpty() -> IslandStage.Hidden
            inline != null && expandedKey == null -> IslandStage.Compact
            expandedKey != null -> IslandStage.Expanded
            peekKey != null -> IslandStage.Line
            isDismissed -> IslandStage.Hidden
            arrangement.visibleItems.isEmpty() && bubbleOwner == null && merged == null -> IslandStage.Hidden
            else -> IslandStage.Compact
        }
        val previous = _state.value.stage
        val shownArrangement = if (isDismissed && inline == null) CompactArrangement.Empty else arrangement
        val shownItems = if (inline != null) items + (inline.key to inline) else items
        val bubble = hub.takeUnless { isDismissed }
        val bubbleKey = (if (merged != null && !split) MERGED_BUBBLE_KEY else bubbleOwner?.key).takeUnless { isDismissed }
        val splitBubble = activities.takeUnless { isDismissed }
        _state.value = IslandUiState(
            stage, shownItems, shownArrangement, focusedKey, bubble, bubbleKey,
            splitBubble, ACTIVITY_BUBBLE_KEY.takeIf { splitBubble != null },
        )
        val shownKeys = if (isDismissed) {
            listOfNotNull(focusedKey).toSet()
        } else {
            arrangement.visibleItems + listOfNotNull(bubbleOwner?.key, mediaItem?.key.takeIf { mediaBubble != null }, focusedKey) + chipKeys
        }
        val briefOnly = if (suppressed || briefOnlySources.isEmpty()) emptyMap() else allItems(includeBriefOnly = true) - items.keys
        IslandItemsState.publish(items + briefOnly, shownKeys, briefOnly.keys)
        IslandItemsState.publishPresence(itemsBySource, shownKeys)
        if (previous != stage) onStageChanged?.invoke(stage)
        onStateChanged?.invoke(_state.value)
    }

    private data class PairedInputs(
        val entries: List<CompactEntry>,
        val bubbleOnRight: Boolean,
        val balance: Boolean,
        val persistentOrder: Boolean,
        val maxCells: Int,
    )

    // Bubbles resizing on both sides shouldn't make the cells between them swap sides
    private fun CompactArrangement.canStayAs(previous: CompactArrangement, sameInputs: Boolean): Boolean {
        if (visibleItems != previous.visibleItems) return false
        val lone = visibleItems.size == 1 && (before.isEmpty() || after.isEmpty())
        val moved = before == previous.after && after == previous.before
        return (lone && moved) || (sameInputs && (before + after).toSet() == (previous.before + previous.after).toSet())
    }

    private class LiveEntry(val key: String, val narrow: StackIcon, val wide: StackIcon?, val urgent: Boolean = false, val priority: Int = IslandPriority.DEFAULT)

    private fun ordered(live: List<LiveEntry>): List<LiveEntry> {
        val byKey = live.associateBy { it.key }
        liveOrder.retainAll(byKey.keys)
        val added = byKey.keys.filter { it !in liveOrder }
        if (liveByPriority) {
            if (!liveSortedByPriority) liveOrder.sortBy { byKey.getValue(it).priority }
            added.sortedBy { byKey.getValue(it).priority }.forEach { key ->
                val priority = byKey.getValue(key).priority
                val at = liveOrder.indexOfFirst { byKey.getValue(it).priority > priority }
                liveOrder.add(if (at < 0) liveOrder.size else at, key)
            }
        } else {
            liveOrder.addAll(0, added)
        }
        liveSortedByPriority = liveByPriority
        liveUrgent.retainAll(live.filter { it.urgent }.mapTo(HashSet()) { it.key })
        live.asReversed().forEach {
            if (it.urgent && liveUrgent.add(it.key)) {
                liveOrder.remove(it.key)
                liveOrder.add(0, it.key)
            }
        }
        return liveOrder.mapNotNull(byKey::get)
    }

    private fun inlineFits(
        inline: IslandItem,
        hub: SideBubble?,
        activities: SideBubble?,
        hubOnRight: Boolean,
    ): Boolean {
        val fits = compactFits ?: return true
        val hubFactor = hub?.let { overlapMinFactor(it.icons) } ?: 0f
        val activityFactor = activities?.let { overlapMinFactor(it.icons) } ?: 0f
        val left = if (hubOnRight) activityFactor else hubFactor
        val right = if (hubOnRight) hubFactor else activityFactor
        val first = inline.compact.take(1).map { it.key }
        val rest = inline.compact.drop(1).map { it.key }
        return fits(first, rest, left, right, false) != null || fits(rest, first, left, right, false) != null
    }

    private fun SideBubble.singleIcon(): SideBubble =
        if (icons.isEmpty()) {
            this
        } else {
            SideBubble(
                priority = priority,
                onOpen = onOpen,
                icons = icons.take(1),
                content = content,
                whenOccupiedOnly = whenOccupiedOnly,
                onDismiss = onDismiss,
                maxIcons = 1,
                overflow = QueueOverflow.None,
                liveCount = minOf(liveCount, 1),
                onCycle = onCycle,
                rotation = rotation,
            )
        }

    private fun mergedBubble(
        items: Map<String, IslandItem>,
        owner: IslandItem?,
        media: SideBubble?,
        chips: List<IslandItem>,
        single: Boolean,
    ): SideBubble? {
        if (!secondaryBubbleEnabled) return null
        val progress = items.values
            .filter { item -> item.sideBubble?.let { it.priority == SideBubblePriority.PROGRESS && !it.whenOccupiedOnly && it.icons.isNotEmpty() } == true }
        val entries = buildList {
            progress.forEach { item ->
                val bubble = item.sideBubble ?: return@forEach
                bubble.icons.forEachIndexed { index, icon ->
                    add(LiveEntry(icon.key, icon, bubble.soloIcons?.getOrNull(index), priority = item.effectivePriority))
                }
            }
            media?.icons?.firstOrNull()?.let { add(LiveEntry(it.key, it, media.soloIcons?.firstOrNull(), priority = items.values.firstOrNull { item -> item.sideBubble === media }?.effectivePriority ?: IslandPriority.MEDIA)) }
            chips.forEach { item ->
                val (narrow, wide) = activityBubbleIcons(item, chipsEnabled && item.chip) { onTap(item.key) }
                add(LiveEntry(item.key, narrow, wide, item.priorityOverride != null || item.priority < 0, item.effectivePriority))
            }
        }
        if (entries.isEmpty()) return null
        val live = ordered(entries)
        val notifications = owner?.sideBubble?.takeIf { it.priority != SideBubblePriority.PROGRESS }
        val front = live.first()
        val liveIcons = listOf(front.wide?.takeIf { expandedBubbles && !single } ?: front.narrow) + live.drop(1).take(OVERLAP_MAX - 1).map { it.narrow }
        val icons = liveIcons + notifications?.icons.orEmpty()
        val notificationCount = notifications?.icons?.size ?: 0
        val liveSlots = liveIcons.size + liveIcons.count { it.widthFactor > 1f }
        val maxIcons = when {
            notificationCount == 0 -> liveSlots
            secondaryBubbleMax > 0 -> liveSlots + minOf(notificationCount, secondaryBubbleMax)
            else -> 0
        }
        val cap = overlapSlots(icons, maxIcons.takeIf { it > 0 } ?: (liveSlots + OVERLAP_MAX))
        val shown = icons.size.coerceIn(1, cap)
        val overflow = if (icons.size > cap && notifications?.overflow != QueueOverflow.None) 0.3f else 0f
        val wide = icons.take(shown).sumOf { (it.widthFactor - 1f).coerceAtLeast(0f).toDouble() }.toFloat()
        val cells = maxOf(ceil(1f + 0.55f * (shown - 1) + overflow + wide).toInt(), notifications?.cells ?: 1)
        return SideBubble(
            priority = SideBubblePriority.PROGRESS,
            onOpen = notifications?.onOpen ?: front.narrow.onSelect ?: {},
            icons = icons,
            onDismiss = notifications?.onDismiss,
            maxIcons = maxIcons,
            overflow = notifications?.overflow ?: QueueOverflow.Number,
            cells = cells,
            liveCount = liveIcons.size,
            onCycle = if (swipeSwitch && live.size > 1) ::cycleLive else null,
            rotation = rotation,
        )
    }

    companion object {
        const val MERGED_BUBBLE_KEY = "bubbles.merged"
        const val ACTIVITY_BUBBLE_KEY = "bubbles.activities"
    }
}
