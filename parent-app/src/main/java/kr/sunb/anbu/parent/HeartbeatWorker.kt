package kr.sunb.anbu.parent

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kr.sunb.anbu.common.AppConfig
import kr.sunb.anbu.core.StatusPatch
import java.util.concurrent.TimeUnit
import kotlin.time.Clock

/** 15분마다(안드로이드가 허락하는 가장 짧은 주기) "폰이 살아 있음" 신호와 대략의 위치를 올립니다. */
class HeartbeatWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (!AppConfig.isBackendConfigured) return Result.success()
        MonitorService.start(applicationContext)
        return runCatching {
            val backend = AppConfig.backend
            backend.registerDevice(null)
            val loc = LocationReader.read(applicationContext, precise = false)
            backend.report(
                StatusPatch(
                    heartbeat = Clock.System.now(),
                    location = loc,
                    batteryPct = applicationContext.batteryPercent(),
                    appVersion = AppConfig.versionName,
                )
            )
        }.fold({ Result.success() }, { Result.retry() })
    }

    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<HeartbeatWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork("heartbeat", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
