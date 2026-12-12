package com.zubro.drive

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.zubro.drive.engine.ThumbnailCryptoHelper
import com.zubro.drive.security.VaultSessionManager

class ZubroDriveApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    VaultSessionManager.onAppBackgrounded()
                }

                override fun onStart(owner: LifecycleOwner) {
                    val before = VaultSessionManager.activeSession.value
                    VaultSessionManager.onAppForegrounded()
                    if (before != null && VaultSessionManager.activeSession.value == null) {
                        ThumbnailCryptoHelper.clearMemoryCache()
                    }
                }
            }
        )
    }
}
