package kr.sunb.anbu.parent

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kr.sunb.anbu.core.Location
import kotlin.time.Instant

object LocationReader {
    /** 현재 위치를 새로 잡아 봅니다. 못 잡으면 마지막으로 알던 위치를 씁니다. */
    @SuppressLint("MissingPermission")
    suspend fun read(ctx: Context, precise: Boolean): Location? {
        if (!Permissions.location(ctx)) return null
        val client = LocationServices.getFusedLocationProviderClient(ctx)
        val priority = if (precise) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val cts = CancellationTokenSource()
        val fresh = runCatching {
            withTimeoutOrNull(30_000) { client.getCurrentLocation(priority, cts.token).await() }
        }.getOrNull()
        if (fresh == null) cts.cancel()
        val loc = fresh ?: runCatching { client.lastLocation.await() }.getOrNull() ?: return null
        return Location(
            latitude = loc.latitude,
            longitude = loc.longitude,
            accuracyM = if (loc.hasAccuracy()) loc.accuracy else null,
            at = Instant.fromEpochMilliseconds(loc.time),
        )
    }
}
