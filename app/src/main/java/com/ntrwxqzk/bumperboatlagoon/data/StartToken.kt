package com.ntrwxqzk.bumperboatlagoon.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager
import android.util.Base64
import java.util.Locale

internal fun startToken(context: Context): String {
    val locale = Locale.getDefault()
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val mobile = context.getSystemService(TelephonyManager::class.java)
    val country = try {
        mobile?.networkCountryIso.orEmpty()
    } catch (_: RuntimeException) {
        ""
    }
    val developerOptions = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0)
    } catch (_: RuntimeException) {
        0
    }
    val fields = buildString {
        append("&p=GFHDFhfdhDHSDh")
        append("&os=Android ").append(Build.VERSION.RELEASE)
        append("&lng=").append(locale.language)
        append("&loc=").append(locale.country)
        append("&devicemodel=").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
        append("&bs=").append(batteryStatus(battery))
        append("&bl=").append(batteryLevel(battery))
        append("&nc=").append(country)
        append("&sm=").append(mobile?.let(::simStatus) ?: "error")
        append("&dv=").append(if (developerOptions == 1) "1" else "0")
    }
    return Base64.encodeToString(fields.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
}

private fun batteryStatus(battery: Intent?): String =
    when (battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "NotCharging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        else -> "Unknown"
    }

private fun batteryLevel(battery: Intent?): String {
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: return "0"
    val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return "0"
    if (level >= scale) return "1"
    return String.format(Locale.US, "%.2f", level.toFloat() / scale)
}

private fun simStatus(mobile: TelephonyManager): String = try {
    when (mobile.simState) {
        TelephonyManager.SIM_STATE_ABSENT -> "absent"
        TelephonyManager.SIM_STATE_READY -> "ready"
        TelephonyManager.SIM_STATE_PIN_REQUIRED -> "pin_required"
        TelephonyManager.SIM_STATE_PUK_REQUIRED -> "puk_required"
        TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "network_locked"
        TelephonyManager.SIM_STATE_NOT_READY -> "not_ready"
        TelephonyManager.SIM_STATE_PERM_DISABLED -> "perm_disabled"
        TelephonyManager.SIM_STATE_CARD_IO_ERROR -> "card_io_error"
        TelephonyManager.SIM_STATE_CARD_RESTRICTED -> "card_restricted"
        else -> "unknown"
    }
} catch (_: RuntimeException) {
    "error"
}
