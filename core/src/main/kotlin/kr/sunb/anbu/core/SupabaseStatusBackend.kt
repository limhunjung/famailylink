package kr.sunb.anbu.core

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Supabase(무료 요금제)를 쓰는 구현. 테이블과 권한은 supabase/schema.sql 에 있습니다. */
class SupabaseStatusBackend(
    supabaseUrl: String,
    supabaseAnonKey: String,
) : StatusBackend {

    val client: SupabaseClient = createSupabaseClient(supabaseUrl, supabaseAnonKey) {
        // 로그인 세션은 supabase-kt 기본값대로 기기에 저장되어, 앱을 다시 켜도 같은 익명 사용자로 남습니다.
        install(Auth)
        install(Postgrest)
        install(Realtime)
    }

    override suspend fun ensureSignedIn(): String {
        val auth = client.auth
        auth.awaitInitialization()
        auth.currentUserOrNull()?.let { return it.id }
        auth.signInAnonymously()
        return auth.currentUserOrNull()?.id ?: error("익명 로그인에 실패했어요")
    }

    override suspend fun registerDevice(displayName: String?): DeviceStatus {
        val uid = ensureSignedIn()
        fetchStatus(uid)?.let { return it }
        val row = buildJsonObject {
            put("id", uid)
            put("pair_code", PairCode.generate())
            displayName?.let { put("display_name", it) }
        }
        client.from(DEVICES).insert(row)
        return fetchStatus(uid) ?: error("기기 등록에 실패했어요")
    }

    override suspend fun report(patch: StatusPatch) {
        val uid = ensureSignedIn()
        val body = buildJsonObject {
            patch.screenOn?.let { put("last_screen_on", it.toString()) }
            patch.unlock?.let { put("last_unlock", it.toString()) }
            patch.heartbeat?.let { put("last_heartbeat", it.toString()) }
            patch.location?.let {
                put("latitude", it.latitude)
                put("longitude", it.longitude)
                it.accuracyM?.let { acc -> put("accuracy_m", acc) }
                put("located_at", it.at.toString())
            }
            patch.batteryPct?.let { put("battery_pct", it) }
            patch.appVersion?.let { put("app_version", it) }
        }
        if (body.isEmpty()) return
        client.from(DEVICES).update(body) { filter { eq("id", uid) } }
    }

    override fun locationRequests(deviceId: String): Flow<Unit> = channelFlow {
        val channel = client.channel("requests-$deviceId")
        val changes = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = REQUESTS
            filter = "device_id=eq.$deviceId"
        }
        launch { changes.collect { send(Unit) } }
        channel.subscribe(blockUntilSubscribed = true)
        try {
            kotlinx.coroutines.awaitCancellation()
        } finally {
            channel.unsubscribe()
        }
    }

    override suspend fun pair(code: String): String {
        ensureSignedIn()
        val normalized = PairCode.normalize(code)
        require(PairCode.isValid(normalized)) { "연결 코드는 ${PairCode.LENGTH}자리예요" }
        return client.postgrest.rpc("pair_device", buildJsonObject { put("code", normalized) }).decodeAs<String>()
    }

    override suspend fun fetchStatus(deviceId: String): DeviceStatus? {
        ensureSignedIn()
        return client.from(DEVICES).select { filter { eq("id", deviceId) } }.decodeSingleOrNull<DeviceStatus>()
    }

    override suspend fun requestLocation(deviceId: String) {
        ensureSignedIn()
        client.from(REQUESTS).insert(buildJsonObject { put("device_id", deviceId) })
    }

    private companion object {
        const val DEVICES = "devices"
        const val REQUESTS = "location_requests"
    }
}
