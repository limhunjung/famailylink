package kr.sunb.anbu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class CoreTest {
    private val now = Instant.parse("2026-12-17T12:00:00Z")

    @Test fun noDataWhenNothingReported() {
        assertEquals(InactivityVerdict.NoData, InactivityPolicy.evaluate(DeviceStatus(id = "a"), now))
    }

    @Test fun okWithinSixHours() {
        val s = DeviceStatus(id = "a", lastScreenOn = now - 5.hours, lastHeartbeat = now - 5.minutes)
        assertEquals(InactivityVerdict.Ok, InactivityPolicy.evaluate(s, now))
    }

    @Test fun unlockCountsAsActivity() {
        val s = DeviceStatus(id = "a", lastScreenOn = now - 8.hours, lastUnlock = now - 1.hours)
        assertEquals(InactivityVerdict.Ok, InactivityPolicy.evaluate(s, now))
    }

    @Test fun inactiveAfterSixHours() {
        val s = DeviceStatus(id = "a", lastScreenOn = now - 7.hours, lastHeartbeat = now - 10.minutes)
        val v = InactivityPolicy.evaluate(s, now) as InactivityVerdict.Inactive
        assertEquals(7.hours, v.idleFor)
        assertEquals(false, v.phoneSilent)
    }

    @Test fun silentPhoneFlagged() {
        val s = DeviceStatus(id = "a", lastScreenOn = now - 7.hours, lastHeartbeat = now - 2.hours)
        assertTrue((InactivityPolicy.evaluate(s, now) as InactivityVerdict.Inactive).phoneSilent)
    }

    @Test fun versionCompare() {
        assertTrue(Versions.compare("1.2.10", "1.2.9") > 0)
        assertEquals(0, Versions.compare("1.2", "1.2.0"))
        assertTrue(Versions.compare("0.1.0", "0.2.0") < 0)
    }

    @Test fun pairCode() {
        val c = PairCode.generate()
        assertTrue(PairCode.isValid(c))
        assertEquals(c, PairCode.normalize(PairCode.pretty(c).lowercase()))
    }

    @Test fun parsesSupabaseTimestamp() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val s = json.decodeFromString<DeviceStatus>(
            """{"id":"x","last_screen_on":"2026-12-17T03:04:05.123456+00:00","latitude":37.5,"extra":1}"""
        )
        assertEquals(Instant.parse("2026-12-17T03:04:05.123456Z"), s.lastScreenOn)
    }
}
