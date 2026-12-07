package com.jaafarsaleh.powersback.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.jaafarsaleh.powersback.R

/** Checks and shortcuts into system settings for the first-launch guide. */
object DeviceSettings {

    /** Android 17 (API 37) adds a runtime permission for local network traffic. */
    const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    const val LOCAL_NETWORK_API = 37

    fun hasNotificationPermission(ctx: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun needsLocalNetworkPermission(ctx: Context) =
        Build.VERSION.SDK_INT >= LOCAL_NETWORK_API &&
            ContextCompat.checkSelfPermission(ctx, LOCAL_NETWORK_PERMISSION) != PackageManager.PERMISSION_GRANTED

    fun isIgnoringBatteryOptimizations(ctx: Context) =
        ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

    @SuppressLint("BatteryLife") // An alarm that must survive Doze is the textbook exemption case.
    fun requestBatteryExemption(ctx: Context) {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${ctx.packageName}".toUri())
        if (!tryStart(ctx, direct)) tryStart(ctx, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    fun canUseFullScreenIntent(ctx: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun openFullScreenIntentSettings(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            tryStart(ctx, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, "package:${ctx.packageName}".toUri()))
        }
    }

    fun openNotificationSettings(ctx: Context) {
        val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        else appDetails(ctx)
        if (!tryStart(ctx, i)) tryStart(ctx, appDetails(ctx))
    }

    /** Brand-specific text for the "allow background activity" step. */
    @StringRes
    fun backgroundHint(): Int = when (brand()) {
        Brand.XIAOMI -> R.string.setup_bg_xiaomi
        Brand.SAMSUNG -> R.string.setup_bg_samsung
        Brand.HUAWEI -> R.string.setup_bg_huawei
        Brand.OPPO -> R.string.setup_bg_oppo
        Brand.VIVO -> R.string.setup_bg_vivo
        Brand.OTHER -> R.string.setup_bg_generic
    }

    /** Opens the brand's autostart / background manager, falling back to app details. */
    fun openBackgroundSettings(ctx: Context) {
        val candidates = when (brand()) {
            Brand.XIAOMI -> listOf(
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            )
            Brand.SAMSUNG -> listOf(
                "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
                "com.samsung.android.sm" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            )
            Brand.HUAWEI -> listOf(
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
            )
            Brand.OPPO -> listOf(
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
            )
            Brand.VIVO -> listOf(
                "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
            )
            Brand.OTHER -> emptyList()
        }
        for ((pkg, cls) in candidates) {
            if (tryStart(ctx, Intent().setComponent(ComponentName(pkg, cls)))) return
        }
        tryStart(ctx, appDetails(ctx))
    }

    fun appDetails(ctx: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${ctx.packageName}".toUri())

    fun tryStart(ctx: Context, intent: Intent): Boolean = try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }

    private enum class Brand { XIAOMI, SAMSUNG, HUAWEI, OPPO, VIVO, OTHER }

    private fun brand(): Brand {
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        return when {
            "xiaomi" in m || "redmi" in m || "poco" in m -> Brand.XIAOMI
            "samsung" in m -> Brand.SAMSUNG
            "huawei" in m || "honor" in m -> Brand.HUAWEI
            "oppo" in m || "realme" in m || "oneplus" in m -> Brand.OPPO
            "vivo" in m || "iqoo" in m -> Brand.VIVO
            else -> Brand.OTHER
        }
    }
}
