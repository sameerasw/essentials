package com.sameerasw.essentials.utils.backdrop

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import com.sameerasw.essentials.BuildConfig
import com.sameerasw.essentials.utils.PrivilegedMode
import com.sameerasw.essentials.utils.ShellUtils
import com.topjohnwu.superuser.ipc.RootService
import eu.darken.porter.sdk.Porter
import eu.darken.porter.sdk.UserServiceArgs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

internal const val BACKDROP_TAG = "BackdropLuma"
private const val PROCESS_SUFFIX = "luma"

internal fun interface LumaConnection {
    fun disconnect()

    companion object {
        fun open(context: Context, onBinder: (IBinder?) -> Unit): LumaConnection? {
            if (!ShellUtils.isAvailable(context) || !ShellUtils.hasPermission(context)) return null
            return runCatching {
                when (ShellUtils.resolveMode(context)) {
                    PrivilegedMode.ROOT -> root(context, onBinder)
                    PrivilegedMode.PORTER -> porter(onBinder)
                    PrivilegedMode.SHIZUKU -> shizuku(onBinder)
                    else -> null
                }
            }.onFailure { Log.w(BACKDROP_TAG, "Sampler bind failed", it) }.getOrNull()
        }

        private fun serviceConnection(onBinder: (IBinder?) -> Unit) =
            object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, binder: IBinder?) = onBinder(binder)

                override fun onServiceDisconnected(name: ComponentName?) = onBinder(null)
            }

        private fun component() = ComponentName(BuildConfig.APPLICATION_ID, LumaSamplerService::class.java.name)

        private fun shizuku(onBinder: (IBinder?) -> Unit): LumaConnection {
            val args = Shizuku.UserServiceArgs(component())
                .daemon(false)
                .processNameSuffix(PROCESS_SUFFIX)
                .debuggable(BuildConfig.DEBUG)
                .version(BuildConfig.VERSION_CODE)
            val connection = serviceConnection(onBinder)
            Shizuku.bindUserService(args, connection)
            return LumaConnection { runCatching { Shizuku.unbindUserService(args, connection, true) } }
        }

        private fun porter(onBinder: (IBinder?) -> Unit): LumaConnection? {
            val porter = Porter.connection.value ?: return null
            val args = UserServiceArgs(
                componentName = component(),
                processNameSuffix = PROCESS_SUFFIX,
                tag = PROCESS_SUFFIX,
                version = BuildConfig.VERSION_CODE,
                debuggable = BuildConfig.DEBUG,
                daemon = false,
            )
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
            val job = scope.launch {
                try {
                    porter.userService(args).collect { onBinder(it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(BACKDROP_TAG, "Sampler bind failed", e)
                }
                onBinder(null)
            }
            return LumaConnection {
                job.cancel()
                scope.launch { runCatching { porter.stopUserService(args) } }
            }
        }

        private fun root(context: Context, onBinder: (IBinder?) -> Unit): LumaConnection {
            val connection = serviceConnection(onBinder)
            RootService.bind(Intent(context.applicationContext, LumaRootService::class.java), connection)
            return LumaConnection { RootService.unbind(connection) }
        }
    }
}
