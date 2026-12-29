package com.trackguard.karoo

import org.junit.Assert.*
import org.junit.Test

class RouteMathTest {
    @Test fun googlePolylineExample() {
        val points = RouteMath.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
        assertEquals(3, points.size)
        assertEquals(38.5, points[0].lat, 0.000001)
        assertEquals(-120.2, points[0].lon, 0.000001)
        assertEquals(40.7, points[1].lat, 0.000001)
        assertEquals(-126.453, points[2].lon, 0.000001)
    }
    @Test fun nearestSegmentRatherThanVertex() {
        val route = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.01))
        assertEquals(0.0, RouteMath.distanceMetres(GeoPoint(0.0, 0.005), route), 0.01)
        assertEquals(33.36, RouteMath.distanceMetres(GeoPoint(0.0003, 0.005), route), 0.1)
    }
    @Test fun endpointAndDuplicateVertex() {
        val route = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.01))
        assertEquals(111.195, RouteMath.distanceMetres(GeoPoint(0.0, -0.001), route), 0.1)
    }
    @Test fun antimeridian() {
        val route = listOf(GeoPoint(0.0, 179.99), GeoPoint(0.0, -179.99))
        assertEquals(0.0, RouteMath.distanceMetres(GeoPoint(0.0, -180.0), route), 0.01)
        assertEquals(111.195, RouteMath.distanceMetres(GeoPoint(0.001, 180.0), route), 0.1)
    }
    @Test(expected = IllegalArgumentException::class)
    fun invalidPolyline() { RouteMath.decode("_") }
}
