package kr.sunb.anbu.parent

import android.content.Context
import android.os.BatteryManager

fun Context.batteryPercent(): Int? =
    getSystemService(BatteryManager::class.java)
        ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        ?.takeIf { it in 0..100 }
