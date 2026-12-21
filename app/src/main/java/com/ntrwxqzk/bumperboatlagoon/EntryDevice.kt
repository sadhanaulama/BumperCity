package com.ntrwxqzk.bumperboatlagoon

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager
import java.util.Locale

internal data class EntryDevice(
    val system: String,
    val language: String,
    val region: String,
    val model: String,
    val batteryStatus: String,
    val batteryLevel: String,
    val networkCountry: String,
    val simState: String,
    val developerOptions: Boolean,
)

internal fun readEntryDevice(context: Context): EntryDevice {
    val locale = Locale.getDefault()
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val batteryStatus = when (battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "NotCharging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        else -> "Unknown"
    }
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val batteryLevel = when {
        level < 0 || scale <= 0 -> "0"
        level >= scale -> "1"
        else -> String.format(Locale.US, "%.2f", level.toFloat() / scale)
    }
    val telephony = context.getSystemService(TelephonyManager::class.java)
    val networkCountry = runCatching { telephony?.networkCountryIso.orEmpty() }.getOrDefault("")
    val simState = runCatching {
        when (telephony?.simState) {
            TelephonyManager.SIM_STATE_ABSENT -> "absent"
            TelephonyManager.SIM_STATE_READY -> "ready"
            TelephonyManager.SIM_STATE_PIN_REQUIRED -> "pin_required"
            TelephonyManager.SIM_STATE_PUK_REQUIRED -> "puk_required"
            TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "network_locked"
            TelephonyManager.SIM_STATE_NOT_READY -> "not_ready"
            TelephonyManager.SIM_STATE_PERM_DISABLED -> "perm_disabled"
            TelephonyManager.SIM_STATE_CARD_IO_ERROR -> "card_io_error"
            TelephonyManager.SIM_STATE_CARD_RESTRICTED -> "card_restricted"
            null -> "error"
            else -> "unknown"
        }
    }.getOrDefault("error")
    val developerOptions = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
    }.getOrDefault(false)
    return EntryDevice(
        system = "Android ${Build.VERSION.RELEASE}",
        language = locale.language,
        region = locale.country,
        model = "${Build.MANUFACTURER} ${Build.MODEL}",
        batteryStatus = batteryStatus,
        batteryLevel = batteryLevel,
        networkCountry = networkCountry,
        simState = simState,
        developerOptions = developerOptions,
    )
}
