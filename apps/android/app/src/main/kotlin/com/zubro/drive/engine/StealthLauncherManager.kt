package com.zubro.drive.engine

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.zubro.drive.data.db.StealthLauncherAlias

/**
 * Switches launcher icon & app label cleanly between ZubroDrive, Quick Notes, and Unit Calc
 * using `<activity-alias>` components without interrupting background services.
 */
object StealthLauncherManager {

    fun currentAlias(context: Context): StealthLauncherAlias {
        val pm = context.packageManager
        for (alias in StealthLauncherAlias.entries) {
            val cn = ComponentName(context.packageName, alias.aliasClass)
            val state = pm.getComponentEnabledSetting(cn)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return alias
            }
        }
        return StealthLauncherAlias.DEFAULT
    }

    fun applyAlias(context: Context, target: StealthLauncherAlias) {
        val pm = context.packageManager
        // Enable target first so the system always sees at least one launcher component active.
        val enableCn = ComponentName(context.packageName, target.aliasClass)
        pm.setComponentEnabledSetting(
            enableCn,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        for (alias in StealthLauncherAlias.entries) {
            if (alias == target) continue
            val disableCn = ComponentName(context.packageName, alias.aliasClass)
            pm.setComponentEnabledSetting(
                disableCn,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
