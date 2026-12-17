package kr.sunb.anbu.core

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

sealed interface InactivityVerdict {
    data object Ok : InactivityVerdict
    data object NoData : InactivityVerdict
    /** 화면이 [since] 이후로 켜지지 않았음. [phoneSilent] 가 true 면 폰이 꺼졌거나 인터넷이 끊겼을 수 있음. */
    data class Inactive(val since: Instant, val idleFor: Duration, val phoneSilent: Boolean) : InactivityVerdict
}

object InactivityPolicy {
    val DEFAULT_THRESHOLD: Duration = 6.hours

    /** 부모님 폰은 15분마다 신호를 보냅니다. 절전 모드로 늦어질 수 있어 넉넉히 잡고, 이보다 오래 소식이 없으면 폰이 꺼졌을 수 있습니다. */
    val HEARTBEAT_STALE: Duration = 90.minutes

    fun evaluate(status: DeviceStatus?, now: Instant, threshold: Duration = DEFAULT_THRESHOLD): InactivityVerdict {
        val last = status?.lastActivity ?: return InactivityVerdict.NoData
        val idle = now - last
        if (idle < threshold) return InactivityVerdict.Ok
        val hb = status.lastHeartbeat
        val silent = hb == null || now - hb > HEARTBEAT_STALE
        return InactivityVerdict.Inactive(last, idle, silent)
    }

    /** 같은 무활동 구간에 대해 알림을 한 번만 보내기 위한 키. */
    fun alertKey(verdict: InactivityVerdict.Inactive): String = verdict.since.toString()
}
