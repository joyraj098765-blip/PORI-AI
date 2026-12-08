package com.poriai.app

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.ActivityManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

/** Snapshot of device metrics obtained from Android system APIs. */
internal data class PoriSystemSnapshot(
    val batteryPercent: Int?,
    val batteryTemperatureC: Float?,
    val availableMemoryMb: Long,
    val totalMemoryMb: Long,
    val lowMemory: Boolean,
    val powerSaveMode: Boolean,
    val thermalStatus: String
)

internal object PoriSystemDiagnostics {
    fun read(context: Context): PoriSystemSnapshot {
        val battery = context.getSystemService(BatteryManager::class.java)
        val batteryPercent = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 }
        val batteryIntent: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?: Int.MIN_VALUE
        val temperature = if (tempTenths != Int.MIN_VALUE) tempTenths / 10f else null

        val activity = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo()
        activity?.getMemoryInfo(memory)
        val power = context.getSystemService(PowerManager::class.java)
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && power != null) {
            when (power.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "স্বাভাবিক"
                PowerManager.THERMAL_STATUS_LIGHT -> "হালকা"
                PowerManager.THERMAL_STATUS_MODERATE -> "মাঝারি"
                PowerManager.THERMAL_STATUS_SEVERE -> "উচ্চ"
                PowerManager.THERMAL_STATUS_CRITICAL -> "সঙ্কটজনক"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "জরুরি"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "বন্ধের ঝুঁকি"
                else -> "অজানা"
            }
        } else "এই Android সংস্করণে নেই"

        return PoriSystemSnapshot(
            batteryPercent = batteryPercent,
            batteryTemperatureC = temperature,
            availableMemoryMb = memory.availMem / (1024L * 1024L),
            totalMemoryMb = memory.totalMem / (1024L * 1024L),
            lowMemory = memory.lowMemory,
            powerSaveMode = power?.isPowerSaveMode ?: false,
            thermalStatus = thermal
        )
    }
}
