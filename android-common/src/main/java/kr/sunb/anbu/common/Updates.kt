package kr.sunb.anbu.common

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kr.sunb.anbu.core.AvailableUpdate
import java.io.File
import java.util.concurrent.TimeUnit

object UpdateInstaller {
    const val EXTRA_SHOW_UPDATE = "kr.sunb.anbu.SHOW_UPDATE"

    suspend fun check(): AvailableUpdate? = runCatching {
        AppConfig.updates.check(AppConfig.versionName)
    }.getOrNull()

    /** 출처를 알 수 없는 앱 설치 허용이 필요하면 설정 화면을 열고 false 를 돌려줍니다. */
    fun ensureInstallAllowed(context: Context): Boolean {
        if (context.packageManager.canRequestPackageInstalls()) return true
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return false
    }

    /** APK 를 내려받아 설치 화면을 엽니다. 설치는 사용자가 확인해야 끝납니다. */
    suspend fun downloadAndInstall(context: Context, update: AvailableUpdate) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val bytes: ByteArray = AppConfig.http.get(update.apkUrl).body()
            File(dir, "update-${update.version}.apk").apply { writeBytes(bytes) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** 하루에 한 번 새 버전을 확인하고, 있으면 알림을 띄웁니다. */
    fun scheduleDailyCheck(context: Context) {
        val req = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork("update-check", ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

class UpdateCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val update = UpdateInstaller.check() ?: return Result.success()
        val ctx = applicationContext
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, AppConfig.launcherActivity).putExtra(UpdateInstaller.EXTRA_SHOW_UPDATE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("새 버전 ${update.version}이 나왔어요")
            .setContentText("눌러서 업데이트하세요")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        if (NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, n)
        }
        return Result.success()
    }

    private companion object {
        const val CHANNEL = "updates"
        const val NOTIFICATION_ID = 9001
    }
}
