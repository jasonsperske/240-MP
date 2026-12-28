// SPDX-License-Identifier: GPL-3.0-only
package com.mp240.exercise

/** Time-weighted average, lowest and highest of one reading. */
data class Range(val avg: Float, val min: Float, val max: Float)

/** The ride so far, for the overview shown when the video ends. */
data class RideSummary(
    /** Time spent pedalling. */
    val movingMs: Long,
    val speedMps: Range,
    val rpm: Range,
    val resistance: Range,
    val distanceMeters: Double,
    val calories: Double,
)

/**
 * Adds up a ride from the samples the player takes. It outlives any one [RideGate], so a playlist
 * is one ride.
 *
 * Only time spent pedalling counts: a rider who has stopped, or a bike that isn't connected, would
 * otherwise make every minimum 0. Pedalling counts whether or not the video is playing.
 * Not thread-safe: call it from one thread.
 */
class RideStats {
    private class Track {
        var sum = 0.0
        var min = Float.MAX_VALUE
        var max = 0f

        fun add(value: Float, dtMs: Long) {
            sum += value.toDouble() * dtMs
            if (value < min) min = value
            if (value > max) max = value
        }

        fun range(ms: Long) = Range((sum / ms).toFloat(), min, max)
    }

    private val speed = Track()
    private val rpm = Track()
    private val resistance = Track()
    private var joules = 0.0
    private var movingMs = 0L
    private var lastNowMs = -1L

    /** Feeds one sample, which stands for the time since the previous one. [nowMs] is a monotonic clock. */
    fun update(nowMs: Long, sample: RideSample) {
        // A long gap means the player was stalled, not that the rider held this reading throughout.
        val dt = if (lastNowMs < 0) 0L else (nowMs - lastNowMs).coerceIn(0L, MAX_STEP_MS)
        lastNowMs = nowMs
        if (dt == 0L || !sample.live || sample.rpm <= 0f) return
        movingMs += dt
        speed.add(RideMath.speedMps(sample.watts), dt)
        rpm.add(sample.rpm, dt)
        resistance.add(sample.resistance, dt)
        joules += sample.watts.toDouble() * dt / 1000.0
    }

    /** The ride so far, or null if it was too short to be worth showing. */
    fun summary(): RideSummary? {
        if (movingMs < MIN_RIDE_MS) return null
        val s = speed.range(movingMs)
        return RideSummary(
            movingMs = movingMs,
            speedMps = s,
            rpm = rpm.range(movingMs),
            resistance = resistance.range(movingMs),
            distanceMeters = speed.sum / 1000.0,
            calories = RideMath.calories(joules),
        )
    }

    companion object {
        /** Less pedalling than this isn't a ride. */
        const val MIN_RIDE_MS = 10_000L
        private const val MAX_STEP_MS = 2_000L
    }
}

/** Estimates from power: the bike has no road speed or heart rate of its own. */
object RideMath {
    // An average rider on a road bike, on a flat road with no wind.
    private const val AIR_DENSITY = 1.225 // kg/m3
    private const val DRAG_AREA = 0.32 // m2, hands on the hoods
    private const val ROLLING_RESISTANCE = 0.004
    private const val WEIGHT_NEWTONS = 85.0 * 9.81 // rider and bike

    /** Share of the energy a rider burns that reaches the pedals. */
    private const val EFFICIENCY = 0.24
    private const val JOULES_PER_KCAL = 4184.0

    /**
     * The road speed [watts] would hold: solves
     * `watts = 1/2 * airDensity * dragArea * v^3 + rollingResistance * weight * v` for v.
     */
    fun speedMps(watts: Float): Float {
        if (!(watts > 0f)) return 0f
        val a = 0.5 * AIR_DENSITY * DRAG_AREA
        val b = ROLLING_RESISTANCE * WEIGHT_NEWTONS
        // Newton's method. The curve is convex and rising, so starting above the root converges steadily.
        var v = Math.cbrt(watts / a)
        repeat(20) { v -= (a * v * v * v + b * v - watts) / (3 * a * v * v + b) }
        return v.toFloat()
    }

    /** Kilocalories burned to put [joules] into the pedals. */
    fun calories(joules: Double): Double = joules / EFFICIENCY / JOULES_PER_KCAL
}
