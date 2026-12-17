package kr.sunb.anbu.sunb

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kr.sunb.anbu.common.AppConfig
import kr.sunb.anbu.common.TimeText
import kr.sunb.anbu.core.InactivityPolicy
import kr.sunb.anbu.core.InactivityVerdict
import java.util.concurrent.TimeUnit
import kotlin.time.Clock

/**
 * 15분마다 부모님 폰 상태를 읽어, 화면이 6시간 넘게 안 켜졌으면 알림을 띄웁니다.
 * 서버 쪽 예약 작업 없이 SunB님 폰이 직접 확인하므로 Supabase 무료 요금제로 충분합니다.
 */
class InactivityWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (!AppConfig.isBackendConfigured) return Result.success()
        val prefs = Prefs(applicationContext)
        val deviceId = prefs.deviceId ?: return Result.success()
        val status = runCatching { AppConfig.backend.fetchStatus(deviceId) }.getOrElse { return Result.retry() }
        when (val v = InactivityPolicy.evaluate(status, Clock.System.now())) {
            is InactivityVerdict.Inactive -> {
                val key = InactivityPolicy.alertKey(v)
                if (prefs.lastAlertKey != key) {
                    notify(applicationContext, v)
                    prefs.lastAlertKey = key
                }
            }
            InactivityVerdict.Ok -> prefs.lastAlertKey = null
            InactivityVerdict.NoData -> Unit
        }
        return Result.success()
    }

    companion object {
        private const val CHANNEL = "inactivity"
        private const val NOTIFICATION_ID = 100

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<InactivityWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork("inactivity-check", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun notify(ctx: Context, v: InactivityVerdict.Inactive) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, ctx.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH)
            )
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            val text = buildString {
                append("마지막 사용: ${TimeText.clock(v.since)} (${TimeText.duration(v.idleFor)} 전)")
                if (v.phoneSilent) append("\n폰 신호도 끊겼어요. 꺼졌거나 인터넷이 안 될 수 있어요.")
            }
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("부모님 폰 화면이 ${TimeText.duration(v.idleFor)} 동안 안 켜졌어요")
                .setContentText(text.lineSequence().first())
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            if (NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
                @Suppress("MissingPermission")
                NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, n)
            }
        }
    }
}
