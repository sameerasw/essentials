package com.sameerasw.essentials.utils.backdrop

import android.content.Intent
import android.os.IBinder
import com.topjohnwu.superuser.ipc.RootService

class LumaRootService : RootService() {
    override fun onBind(intent: Intent): IBinder = LumaSamplerService()
}
