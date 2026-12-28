// SPDX-License-Identifier: GPL-3.0-only
package com.mp240.exercise

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RideStatsTest {
    private fun sample(rpm: Float = 80f, res: Float = 40f, watts: Float = 150f, live: Boolean = true) =
        RideSample(live, rpm, res, watts)

    /** Feeds [seconds] of [s] every 200 ms, as the player does, and returns the new time. */
    private fun RideStats.ride(fromMs: Long, seconds: Int, s: RideSample): Long {
        var t = fromMs
        repeat(seconds * 5) { t += 200; update(t, s) }
        return t
    }

    @Test
    fun `speed follows power`() {
        assertEquals(0f, RideMath.speedMps(0f))
        assertEquals(0f, RideMath.speedMps(Float.NaN))
        assertEquals(8.5f, RideMath.speedMps(150f), 0.1f) // about 19 mph
        var last = 0f
        for (w in 1..3000) {
            val v = RideMath.speedMps(w.toFloat())
            assertTrue(v > last, "$w W gave $v after $last")
            last = v
        }
    }

    @Test
    fun `an hour at 150 W is about 540 kcal and 19 miles`() {
        val stats = RideStats()
        stats.update(0, sample())
        stats.ride(0, 3600, sample())
        val s = assertNotNull(stats.summary())
        assertEquals(3_600_000L, s.movingMs)
        assertEquals(538.0, s.calories, 1.0)
        assertEquals(RideMath.speedMps(150f) * 3600.0, s.distanceMeters, 5.0)
    }

    @Test
    fun `averages are weighted by time, with the lowest and highest`() {
        val stats = RideStats()
        stats.update(0, sample())
        val t = stats.ride(0, 30, sample(rpm = 60f, res = 20f))
        stats.ride(t, 10, sample(rpm = 100f, res = 60f))
        val s = assertNotNull(stats.summary())
        assertEquals(70f, s.rpm.avg, 0.01f)
        assertEquals(60f, s.rpm.min)
        assertEquals(100f, s.rpm.max)
        assertEquals(30f, s.resistance.avg, 0.01f)
        assertEquals(20f, s.resistance.min)
        assertEquals(60f, s.resistance.max)
    }

    @Test
    fun `stopping, or losing the bike, does not count`() {
        val stats = RideStats()
        stats.update(0, sample())
        var t = stats.ride(0, 20, sample())
        t = stats.ride(t, 60, sample(rpm = 0f, watts = 0f))
        stats.ride(t, 60, RideSample(live = false, rpm = 0f, resistance = 0f))
        val s = assertNotNull(stats.summary())
        assertEquals(20_000L, s.movingMs)
        assertEquals(80f, s.rpm.min)
        assertEquals(40f, s.resistance.min)
    }

    @Test
    fun `a gap between samples is not filled in`() {
        val stats = RideStats()
        stats.update(0, sample())
        val t = stats.ride(0, 20, sample())
        stats.update(t + 600_000, sample())
        assertEquals(22_000L, stats.summary()?.movingMs)
    }

    @Test
    fun `no overview without a ride`() {
        val stats = RideStats()
        assertNull(stats.summary())
        stats.update(0, sample())
        stats.ride(0, 5, sample())
        assertNull(stats.summary())
    }
}
