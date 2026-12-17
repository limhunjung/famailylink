package kr.sunb.anbu.parent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.sunb.anbu.common.AppConfig
import kr.sunb.anbu.core.StatusPatch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * 부모님 폰에서 계속 도는 서비스.
 * - 화면 켜짐·잠금 해제 시각을 서버에 올립니다(안드로이드 8 이후로는 이 신호를 받으려면 서비스가 떠 있어야 함).
 * - SunB님 앱의 "지금 위치" 요청을 실시간으로 받아 위치를 새로 잡아 올립니다.
 */
class MonitorService : LifecycleService() {

    private var lastScreenSent: Instant? = null
    private var lastUnlockSent: Instant? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val now = Clock.System.now()
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> if (shouldSend(lastScreenSent, now)) {
                    lastScreenSent = now
                    send(StatusPatch(screenOn = now, heartbeat = now))
                }
                Intent.ACTION_USER_PRESENT -> if (shouldSend(lastUnlockSent, now)) {
                    lastUnlockSent = now
                    send(StatusPatch(unlock = now, heartbeat = now))
                }
            }
        }
    }

    // 화면을 자주 켜도 1분에 한 번만 올립니다(데이터·배터리 절약).
    private fun shouldSend(last: Instant?, now: Instant) = last == null || now - last >= 1.minutes

    private fun send(patch: StatusPatch) {
        lifecycleScope.launch {
            runCatching { AppConfig.backend.report(patch) }
                .onFailure { Log.w(TAG, "report failed", it) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        ContextCompat.registerReceiver(
            this, screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (AppConfig.isBackendConfigured) listenForRequests()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        super.onDestroy()
    }

    private fun listenForRequests() {
        lifecycleScope.launch {
            // 연결이 끊기면 잠시 뒤 다시 붙습니다.
            while (true) {
                runCatching {
                    val backend = AppConfig.backend
                    val device = backend.registerDevice(null)
                    backend.report(StatusPatch(heartbeat = Clock.System.now(), appVersion = AppConfig.versionName))
                    backend.locationRequests(device.id).collect {
                        val loc = LocationReader.read(this@MonitorService, precise = true)
                        backend.report(
                            StatusPatch(heartbeat = Clock.System.now(), location = loc, batteryPct = batteryPercent())
                        )
                    }
                }.onFailure { Log.w(TAG, "request listener stopped", it) }
                delay(30.seconds)
            }
        }
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_monitor), NotificationManager.IMPORTANCE_MIN)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_myplaces)
            .setContentTitle("안부 확인 중")
            .setContentText("화면 사용과 위치를 가족에게 알리고 있어요")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
    }

    companion object {
        private const val TAG = "MonitorService"
        private const val CHANNEL = "monitor"
        private const val NOTIFICATION_ID = 1

        /** 권한이 갖춰졌을 때만 서비스를 띄웁니다. 백그라운드에서 막히면 조용히 넘어갑니다. */
        fun start(ctx: Context) {
            if (!Permissions.readyToMonitor(ctx)) return
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, MonitorService::class.java)) }
                .onFailure { Log.w(TAG, "could not start service", it) }
        }
    }
}
