package com.nearsky.tv;

import static org.junit.Assert.*;

import org.junit.Test;

public class SkyTest {

    @Test
    public void projectsAlongTrackAtGroundSpeed() {
        double[] p = Sky.project(0, 0, 480, 0, 30);
        double km = Geo.distanceKm(0, 0, p[0], p[1]);
        assertEquals("480 kt for 30 s", 7.408, km, 0.01);
        assertEquals("due north keeps longitude", 0, p[1], 1e-9);
        assertTrue(p[0] > 0);
    }

    @Test
    public void projectionIsCappedAndSafe() {
        double[] capped = Sky.project(10, 10, 480, 90, 600);
        double[] thirty = Sky.project(10, 10, 480, 90, 30);
        assertEquals(thirty[0], capped[0], 1e-12);
        assertEquals(thirty[1], capped[1], 1e-12);
        double[] still = Sky.project(10, 10, Double.NaN, 90, 20);
        assertEquals(10, still[0], 0);
        assertEquals(10, still[1], 0);
        double[] negative = Sky.project(10, 10, 300, 90, -5);
        assertEquals(10, negative[1], 0);
    }

    @Test
    public void projectionWrapsTheDateLine() {
        double[] p = Sky.project(0, 179.99, 480, 90, 30);
        assertTrue("crossed to the western hemisphere: " + p[1], p[1] < -179.9);
    }

    @Test
    public void elevationIncludesCurvature() {
        assertEquals(16.9, Sky.elevationDeg(10, 10000), 0.1);
        assertEquals(2.16, Sky.elevationDeg(200, 35000), 0.05);
        assertEquals(90, Sky.elevationDeg(0, 3000), 0);
        assertTrue(Sky.elevationDeg(400, 1000) < 0);
        assertTrue(Double.isNaN(Sky.elevationDeg(Double.NaN, 1000)));
    }

    @Test
    public void approachingAircraftPassesOverhead() {
        Sky.Approach a = Sky.closestApproach(0, 0, 0, 0.1, 360, 270);
        assertNotNull(a);
        assertFalse(a.receding);
        assertEquals(60.0, a.seconds, 0.5);
        assertEquals(0, a.distanceKm, 0.01);
    }

    @Test
    public void crossingAircraftPassesToTheSouth() {
        Sky.Approach a = Sky.closestApproach(0, 0, -0.09, -0.2, 300, 90);
        assertFalse(a.receding);
        assertEquals(10.0, a.distanceKm, 0.1);
        assertEquals("S", Geo.compass(a.bearingDeg));
    }

    @Test
    public void departingAircraftIsReceding() {
        Sky.Approach a = Sky.closestApproach(0, 0, 0, 0.1, 360, 90);
        assertTrue(a.receding);
        assertEquals(11.1, a.distanceKm, 0.1);
        assertEquals("E", Geo.compass(a.bearingDeg));
    }

    @Test
    public void slowOrUnknownMotionHasNoApproach() {
        assertNull(Sky.closestApproach(0, 0, 0, 0.1, 20, 270));
        assertNull(Sky.closestApproach(0, 0, 0, 0.1, 300, Double.NaN));
        assertNull(Sky.closestApproach(Double.NaN, 0, 0, 0.1, 300, 0));
    }

    @Test
    public void verticalTrendThresholds() {
        assertEquals(Sky.Trend.CLIMBING, Sky.trend(300));
        assertEquals(Sky.Trend.DESCENDING, Sky.trend(-1200));
        assertEquals(Sky.Trend.LEVEL, Sky.trend(-299));
        assertEquals(Sky.Trend.UNKNOWN, Sky.trend(Double.NaN));
    }

    @Test
    public void emergencySquawks() {
        assertEquals("EMERGENCY", Sky.emergency("7700"));
        assertEquals("RADIO FAILURE", Sky.emergency(" 7600"));
        assertEquals("SECURITY ALERT", Sky.emergency("7500"));
        assertEquals("", Sky.emergency("2000"));
        assertEquals("", Sky.emergency(null));
    }

    @Test
    public void notableAircraft() {
        assertEquals("AIRBUS A380", Sky.notable("a388", "", false));
        assertEquals("BOEING 747", Sky.notable("B748", "A5", false));
        assertEquals("HELICOPTER", Sky.notable("EC35", "A7", false));
        assertEquals("MILITARY", Sky.notable("A320", "A3", true));
        assertEquals("C-17 GLOBEMASTER", Sky.notable("C17", "A5", true));
        assertEquals("", Sky.notable("A20N", "A3", false));
        assertEquals("", Sky.notable(null, "", false));
    }

    @Test
    public void nightHours() {
        assertTrue(Sky.isNight(22));
        assertTrue(Sky.isNight(0));
        assertTrue(Sky.isNight(5));
        assertFalse(Sky.isNight(6));
        assertFalse(Sky.isNight(21));
    }

    @Test
    public void burnInOffsetStaysWithinRadius() {
        for (long t = 0; t < 1_300_000L; t += 7_000) {
            float[] o = Sky.burnInOffset(t, 22);
            assertTrue(Math.abs(o[0]) <= 22.0001f && Math.abs(o[1]) <= 13.2001f);
        }
        float[] start = Sky.burnInOffset(0, 22),
            later = Sky.burnInOffset(300_000, 22);
        assertTrue("moves over five minutes", Math.hypot(start[0] - later[0], start[1] - later[1]) > 10);
    }
}
