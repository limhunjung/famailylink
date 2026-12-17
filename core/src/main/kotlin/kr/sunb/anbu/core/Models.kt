package kr.sunb.anbu.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** 부모님 폰 한 대의 최신 상태. 서버에는 기기당 한 줄만 남깁니다(기록을 쌓지 않음). */
@Serializable
data class DeviceStatus(
    val id: String,
    @SerialName("pair_code") val pairCode: String? = null,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("last_screen_on") val lastScreenOn: Instant? = null,
    @SerialName("last_unlock") val lastUnlock: Instant? = null,
    @SerialName("last_heartbeat") val lastHeartbeat: Instant? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("accuracy_m") val accuracyM: Float? = null,
    @SerialName("located_at") val locatedAt: Instant? = null,
    @SerialName("battery_pct") val batteryPct: Int? = null,
    @SerialName("app_version") val appVersion: String? = null,
) {
    /** 화면 켜짐과 잠금 해제 중 더 최근 시각. */
    val lastActivity: Instant?
        get() = listOfNotNull(lastScreenOn, lastUnlock).maxOrNull()
}

data class Location(val latitude: Double, val longitude: Double, val accuracyM: Float?, val at: Instant)

/** 부모님 폰이 서버에 올리는 변경분. null 인 칸은 건드리지 않습니다. */
data class StatusPatch(
    val screenOn: Instant? = null,
    val unlock: Instant? = null,
    val heartbeat: Instant? = null,
    val location: Location? = null,
    val batteryPct: Int? = null,
    val appVersion: String? = null,
)
