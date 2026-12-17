package kr.sunb.anbu.common

import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.time.toJavaInstant

object TimeText {
    private val clockFmt = DateTimeFormatter.ofPattern("M월 d일 a h:mm")

    /** "3분 전", "2시간 10분 전" 같은 문구. */
    fun ago(at: Instant?, now: Instant = Clock.System.now()): String {
        if (at == null) return "기록 없음"
        val d = duration(now - at)
        return if (d == "방금") d else "$d 전"
    }

    fun duration(d: Duration): String {
        val totalMin = d.inWholeMinutes.coerceAtLeast(0)
        val days = totalMin / (60 * 24)
        val hours = (totalMin / 60) % 24
        val mins = totalMin % 60
        return when {
            totalMin < 1 -> "방금"
            days > 0 -> "${days}일 ${hours}시간"
            hours > 0 -> if (mins > 0) "${hours}시간 ${mins}분" else "${hours}시간"
            else -> "${mins}분"
        }
    }

    fun clock(at: Instant?): String =
        at?.toJavaInstant()?.atZone(ZoneId.systemDefault())?.format(clockFmt) ?: "-"
}
