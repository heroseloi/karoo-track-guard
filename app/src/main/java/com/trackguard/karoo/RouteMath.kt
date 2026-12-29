package com.trackguard.karoo

import kotlin.math.*

/** Google encoded polyline precision 5; latitude precedes longitude. */
data class GeoPoint(val lat: Double, val lon: Double) {
    val valid: Boolean
        get() = lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0
}

object RouteMath {
    private const val METRES_PER_RADIAN = 6371008.8
    private const val METRES_PER_DEGREE = METRES_PER_RADIAN * Math.PI / 180.0

    fun decode(encoded: String): List<GeoPoint> {
        var index = 0
        var lat = 0L
        var lon = 0L
        val points = ArrayList<GeoPoint>()
        fun shiftValue(): Long {
            var value = 0L
            var shift = 0
            while (true) {
                require(index < encoded.length && shift <= 30) { "Invalid polyline" }
                val b = encoded[index++].code - 63
                require(b in 0..63) { "Invalid polyline character" }
                value = value or ((b and 31).toLong() shl shift)
                if (b < 32) break
                shift += 5
            }
            return if ((value and 1L) != 0L) (value shr 1).inv() else value shr 1
        }
        while (index < encoded.length) {
            lat += shiftValue()
            lon += shiftValue()
            val point = GeoPoint(lat / 100000.0, lon / 100000.0)
            require(point.valid) { "Coordinate outside valid range" }
            points.add(point)
        }
        require(points.size >= 2) { "Route must contain at least two points" }
        return points
    }

    private fun wrapLon(delta: Double): Double = ((delta + 540.0) % 360.0) - 180.0

    /**
     * Nearest point on any segment, not just nearest vertex. Uses a local
     * equirectangular projection; appropriate for small off-track thresholds.
     * Each segment is unwrapped independently across the dateline.
     */
    fun distanceMetres(point: GeoPoint, route: List<GeoPoint>): Double {
        require(point.valid && route.size >= 2)
        val lonScale = METRES_PER_DEGREE * cos(Math.toRadians(point.lat))
        var best = Double.POSITIVE_INFINITY
        for (i in 1 until route.size) {
            val a = route[i - 1]
            val b = route[i]
            val ay = (a.lat - point.lat) * METRES_PER_DEGREE
            val by = (b.lat - point.lat) * METRES_PER_DEGREE
            if (min(ay, by) > sqrt(best) || max(ay, by) < -sqrt(best)) continue
            val ax = wrapLon(a.lon - point.lon) * lonScale
            val bx = ax + wrapLon(b.lon - a.lon) * lonScale
            val dx = bx - ax
            val dy = by - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
            val x = ax + t * dx
            val y = ay + t * dy
            best = min(best, x * x + y * y)
            if (best == 0.0) break
        }
        return sqrt(best)
    }
}
