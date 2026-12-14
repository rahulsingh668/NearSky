package com.nearsky.tv;

import static org.junit.Assert.*;

import org.junit.Test;

public class UnitsTest {

    @Test
    public void defaultMatchesPreviousDisplay() {
        assertEquals(Units.MIXED, Units.fromId("nonsense"));
        assertEquals(Units.MIXED, Units.fromId(null));
        assertEquals("12.3 km", Units.MIXED.distanceText(12.34));
        assertEquals("35,000 ft", Units.MIXED.altitude(35000));
        assertEquals("852 km/h", Units.MIXED.speed(460));
    }

    @Test
    public void conversions() {
        assertEquals("10,668 m", Units.METRIC.altitude(35000));
        assertEquals("6.2 mi", Units.IMPERIAL.distanceText(10));
        assertEquals("529 mph", Units.IMPERIAL.speed(460));
        assertEquals("5.4 NM", Units.AVIATION.distanceText(10));
        assertEquals("460 kt", Units.AVIATION.speed(460));
        assertEquals("—", Units.AVIATION.speed(Double.NaN));
        assertEquals("—", Units.METRIC.distanceText(Double.NaN));
    }

    @Test
    public void ids() {
        for (Units u : Units.values()) assertEquals(u, Units.fromId(u.id));
    }

    @Test
    public void durations() {
        assertEquals("45 s", Units.duration(45));
        assertEquals("1 s", Units.duration(0.2));
        assertEquals("3 min", Units.duration(170));
        assertEquals("—", Units.duration(-1));
    }
}
