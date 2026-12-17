package kr.sunb.anbu.core

import kotlinx.coroutines.flow.Flow

/**
 * 앱이 서버와 주고받는 일. 지금은 Supabase 구현(SupabaseStatusBackend)만 있지만,
 * 다른 서버로 바꿀 때는 이 인터페이스만 새로 구현하면 됩니다.
 */
interface StatusBackend {
    /** 익명 로그인을 보장하고 내 사용자 id 를 돌려줍니다. */
    suspend fun ensureSignedIn(): String

    // ---- 부모님 앱 ----
    /** 내 기기 줄을 만들고(없으면) 연결 코드를 돌려줍니다. */
    suspend fun registerDevice(displayName: String?): DeviceStatus
    suspend fun report(patch: StatusPatch)
    /** SunB님 앱이 "지금 위치"를 요청할 때마다 한 번씩 흘러나옵니다. */
    fun locationRequests(deviceId: String): Flow<Unit>

    // ---- SunB님 앱 ----
    /** 부모님 폰에 표시된 연결 코드로 연결하고 기기 id 를 돌려줍니다. */
    suspend fun pair(code: String): String
    suspend fun fetchStatus(deviceId: String): DeviceStatus?
    suspend fun requestLocation(deviceId: String)
}
