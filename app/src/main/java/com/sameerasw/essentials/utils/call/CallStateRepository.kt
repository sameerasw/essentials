package com.sameerasw.essentials.utils.call

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.service.notification.StatusBarNotification
import android.telephony.TelephonyManager
import android.telecom.TelecomManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

enum class CallPhase { Ringing, Active }

data class CallSnapshot(
    val phase: CallPhase,
    val number: String?,
    val name: String?,
    val photo: Bitmap?,
    val incoming: Boolean,
    val startedAt: Long,
    
    val appName: String? = null,
    val appIcon: Bitmap? = null,
    val packageName: String? = null,
    val answerIntent: PendingIntent? = null,
    val endIntent: PendingIntent? = null,
    val contentIntent: PendingIntent? = null,
    val fromTelephony: Boolean = false,
    val extraActions: List<CallNotificationAction> = emptyList(),
    val allActions: List<CallNotificationAction> = emptyList(),
    val text: String? = null,
    val answerLabel: String? = null,
    val endLabel: String? = null,
)


object CallStateRepository {
    private val _state = MutableStateFlow<CallSnapshot?>(null)
    val state: StateFlow<CallSnapshot?> = _state.asStateFlow()

    private var telephony: CallSnapshot? = null
    private val notificationCalls = LinkedHashMap<String, NotificationCall>()
    private val activeSince = HashMap<String, Long>()

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "call-state") }
    private val contactLookup = Executors.newSingleThreadExecutor { r -> Thread(r, "caller-lookup") }

    fun onCallStateChanged(context: Context, state: Int, number: String?) = worker.execute {
        val previous = telephony
        telephony = try {
            telephonySnapshot(context, state, number, previous)
        } catch (_: Exception) {
            null
        }
        if (telephony == null) dropDialerNotificationCalls(context)
        publish()
        resolveContact(context.applicationContext)
    }

    private fun resolveContact(context: Context) {
        val call = telephony ?: return
        val number = call.number ?: return
        if (call.name != null && call.photo != null) return
        contactLookup.execute {
            val name = CallerLookup.name(context, number)
            val photo = CallerLookup.photo(context, number)
            worker.execute {
                val current = telephony?.takeIf { it.number == number } ?: return@execute
                telephony = current.copy(name = name ?: current.name, photo = photo ?: current.photo)
                publish()
            }
        }
    }

    private fun telephonySnapshot(context: Context, state: Int, number: String?, previous: CallSnapshot?): CallSnapshot? =
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> snapshot(context, CallPhase.Ringing, number, previous, incoming = true)
            TelephonyManager.CALL_STATE_OFFHOOK -> snapshot(context, CallPhase.Active, number, previous, incoming = previous?.incoming ?: false)
            else -> null
        }

    fun onCallNotificationPosted(context: Context, sbn: StatusBarNotification) = worker.execute {
        val call = try {
            CallNotificationParser.parse(context, sbn)
        } catch (_: Exception) {
            null
        } ?: return@execute
        if (!call.ringing) {
            val notified = call.startedAt
            if (notified != null) activeSince[call.key] = notified else activeSince.putIfAbsent(call.key, System.currentTimeMillis())
        }
        notificationCalls[call.key] = call
        publish()
    }

    fun onCallNotificationRemoved(key: String) = worker.execute {
        activeSince.remove(key)
        if (notificationCalls.remove(key) != null) publish()
    }

    private fun dropDialerNotificationCalls(context: Context) {
        val dialer = defaultDialer(context) ?: return
        val gone = notificationCalls.values.filter { it.packageName == dialer }.map { it.key }
        gone.forEach {
            notificationCalls.remove(it)
            activeSince.remove(it)
        }
    }

    fun reconcile(context: Context, notificationKeys: Set<String>?) = worker.execute {
        var changed = false
        if (notificationKeys != null) {
            val gone = notificationCalls.keys.filter { it !in notificationKeys }
            gone.forEach {
                notificationCalls.remove(it)
                activeSince.remove(it)
            }
            if (gone.isNotEmpty()) changed = true
        }
        if (telephony != null && phoneIsIdle(context)) {
            telephony = null
            dropDialerNotificationCalls(context)
            changed = true
        }
        if (changed) publish()
    }

    @Suppress("DEPRECATION")
    private fun phoneIsIdle(context: Context): Boolean = try {
        (context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)?.callState == TelephonyManager.CALL_STATE_IDLE
    } catch (_: Exception) {
        false
    }

    fun clearNotificationCalls() = worker.execute {
        notificationCalls.clear()
        activeSince.clear()
        publish()
    }

    private fun publish() {
        val fromNotification = notificationCalls.values
            .sortedWith(compareByDescending<NotificationCall> { it.ringing }.thenByDescending { it.postedAt })
            .firstOrNull()
        _state.value = fromNotification?.let { merge(it, telephony) } ?: telephony
    }

    private fun merge(call: NotificationCall, phone: CallSnapshot?): CallSnapshot {
        val phase = if (call.ringing) CallPhase.Ringing else CallPhase.Active
        return CallSnapshot(
            phase = phase,
            number = phone?.number,
            name = call.caller ?: phone?.name ?: phone?.number,
            photo = call.photo ?: phone?.photo,
            incoming = call.ringing || phone?.incoming == true,
            startedAt = activeSince[call.key] ?: phone?.startedAt ?: call.postedAt,
            appName = call.appName,
            appIcon = call.appIcon,
            packageName = call.packageName,
            answerIntent = call.answerIntent,
            endIntent = call.endIntent,
            contentIntent = call.contentIntent,
            fromTelephony = phone != null,
            extraActions = call.extraActions,
            allActions = call.allActions,
            text = call.text,
            answerLabel = call.answerLabel,
            endLabel = call.endLabel,
        )
    }

    private fun defaultDialer(context: Context): String? = try {
        (context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage
    } catch (_: Exception) {
        null
    }

    private fun snapshot(context: Context, phase: CallPhase, number: String?, previous: CallSnapshot?, incoming: Boolean): CallSnapshot {
        val sameCall = previous != null && (number == null || previous.number == number)
        val resolvedNumber = number ?: previous?.number
        return CallSnapshot(
            phase = phase,
            number = resolvedNumber,
            name = previous?.name.takeIf { sameCall },
            photo = previous?.photo.takeIf { sameCall },
            incoming = incoming,
            startedAt = if (sameCall && previous?.phase == phase) previous.startedAt else System.currentTimeMillis(),
            packageName = defaultDialer(context),
            fromTelephony = true,
        )
    }
}
