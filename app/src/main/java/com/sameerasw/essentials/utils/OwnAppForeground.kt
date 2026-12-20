package com.sameerasw.essentials.utils

import android.app.Activity
import android.app.Application
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object OwnAppForeground : Application.ActivityLifecycleCallbacks {
    @Volatile
    private var startedActivities = 0

    val isVisible: Boolean get() = startedActivities > 0

    private var resumedActivities = 0
    private val resumedState = MutableStateFlow(false)
    val resumed: StateFlow<Boolean> = resumedState

    fun register(application: Application) = application.registerActivityLifecycleCallbacks(this)

    override fun onActivityStarted(activity: Activity) {
        startedActivities++
    }

    override fun onActivityStopped(activity: Activity) {
        startedActivities = (startedActivities - 1).coerceAtLeast(0)
    }

    override fun onActivityCreated(
        activity: Activity,
        savedInstanceState: Bundle?,
    ) = Unit

    override fun onActivityResumed(activity: Activity) {
        resumedActivities++
        resumedState.value = true
    }

    override fun onActivityPaused(activity: Activity) {
        resumedActivities = (resumedActivities - 1).coerceAtLeast(0)
        resumedState.value = resumedActivities > 0
    }

    override fun onActivitySaveInstanceState(
        activity: Activity,
        outState: Bundle,
    ) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
