package com.nearsky.tv;

import static org.junit.Assert.*;

import org.junit.Test;

public class SettingsTest {

    @Test
    public void validation() {
        assertThrows(IllegalArgumentException.class, () -> new Settings("x", 0, 0, Double.NaN, true));
        assertThrows(IllegalArgumentException.class, () -> new Settings(" ", 0, 0, 50, true));
        assertThrows(IllegalArgumentException.class, () -> new Settings("x", 91, 0, 50, true));
        assertThrows(IllegalArgumentException.class, () -> new Settings("x", 0, 0, 201, true));
        assertThrows(IllegalArgumentException.class, () -> new Settings("x".repeat(41), 0, 0, 50, true));
        Settings ok = new Settings("  Home  ", 28.6, 77.4, 25, false);
        assertEquals("Home", ok.name);
        assertEquals(Units.MIXED, ok.units);
        assertTrue("night dimming is on by default", ok.nightDim);
    }

    @Test
    public void withLocationKeepsDisplayPreferences() {
        Settings base = new Settings("Home", 28.6, 77.4, 25, true, Units.AVIATION, false);
        Settings moved = base.withLocation("Office", 28.5, 77.0, 10);
        assertEquals("Office", moved.name);
        assertEquals(Units.AVIATION, moved.units);
        assertFalse(moved.nightDim);
        assertTrue(moved.photos);
    }

    @Test
    public void defaultsAreValid() {
        Settings d = Settings.defaults();
        assertEquals("Ghaziabad", d.name);
        assertEquals(50, d.radiusKm, 0);
    }
}
