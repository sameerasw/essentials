package com.sameerasw.essentials.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneInfo
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// NavDisplay, but a back swipe only reaches Nav3 once the running transition has landed
@Composable
fun <T : Any> AppNavDisplay(
    backStack: List<T>,
    onBack: () -> Unit,
    sceneStrategies: List<SceneStrategy<T>>,
    entryDecorators: List<NavEntryDecorator<T>>,
    transitionSpec: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform,
    popTransitionSpec: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform,
    predictivePopTransitionSpec: AnimatedContentTransitionScope<Scene<T>>.(Int) -> ContentTransform,
    entryProvider: (T) -> NavEntry<T>,
    modifier: Modifier = Modifier,
) {
    val entries = rememberDecoratedNavEntries(backStack, entryDecorators, entryProvider)
    val sceneState = rememberSceneState(entries = entries, sceneStrategies = sceneStrategies, onBack = onBack)
    val scene = sceneState.currentScene
    val currentInfo = SceneInfo(scene)
    val backInfo = sceneState.previousScenes.map { SceneInfo(it) }
    val gestureState = rememberNavigationEventState(currentInfo = currentInfo, backInfo = backInfo)
    val idleState = rememberNavigationEventState(currentInfo = currentInfo, backInfo = backInfo)

    val swiping = gestureState.transitionState is NavigationEventTransitionState.InProgress
    val landed = AppNavTransitions.movingEntries == 0
    // Once Nav3 has the swipe it keeps it, as seeking it counts as moving too
    val handedOver = remember { BooleanArray(1) }
    if (!swiping) handedOver[0] = false else if (landed) handedOver[0] = true

    val scope = rememberCoroutineScope()
    val currentOnBack by rememberUpdatedState(onBack)
    var pending by remember { mutableStateOf<Job?>(null) }
    val pops = entries.size - scene.previousEntries.size
    val popAll = { repeat(pops) { currentOnBack() } }

    NavigationBackHandler(
        state = gestureState,
        isBackEnabled = scene.previousEntries.isNotEmpty(),
        onBackCompleted = {
            if (handedOver[0] || AppNavTransitions.movingEntries == 0) {
                popAll()
            } else if (pending?.isActive != true) {
                pending = scope.launch {
                    withTimeoutOrNull(800) { snapshotFlow { AppNavTransitions.movingEntries == 0 }.first { it } }
                    withFrameNanos {}
                    AppNavTransitions.resetPull()
                    popAll()
                }
            }
        },
    )

    NavDisplay(
        sceneState = sceneState,
        navigationEventState = if (swiping && !handedOver[0]) idleState else gestureState,
        modifier = modifier,
        transitionSpec = transitionSpec,
        popTransitionSpec = popTransitionSpec,
        predictivePopTransitionSpec = predictivePopTransitionSpec,
    )
}
