package kr.sunb.anbu.parent

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat

object Permissions {
    private fun granted(ctx: Context, p: String) =
        ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    fun location(ctx: Context) = granted(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ||
        granted(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun backgroundLocation(ctx: Context) = granted(ctx, Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    fun notifications(ctx: Context) =
        Build.VERSION.SDK_INT < 33 || granted(ctx, Manifest.permission.POST_NOTIFICATIONS)

    fun batteryUnrestricted(ctx: Context) =
        ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

    /** 서비스가 백그라운드에서 위치를 쓰려면 "항상 허용"까지 필요합니다. */
    fun readyToMonitor(ctx: Context) = location(ctx) && backgroundLocation(ctx)
}
