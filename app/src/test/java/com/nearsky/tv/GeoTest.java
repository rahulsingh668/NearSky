package com.nearsky.tv;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class GeoTest {

    static Flight flight(String id, double lat, double lon, double age, boolean ground) {
        return new Flight(id, "", "", "", "", lat, lon, 10000, 200, 0, age, ground);
    }

    static final List<Flight> INPUT = Arrays.asList(
        flight("000003", 0, .3, 0, false),
        flight("000002", 0, .2, 0, false),
        flight("000001", 0, .1, 0, false),
        flight("000004", 0, .4, 0, false),
        flight("000005", 0, .01, 61, false),
        flight("000006", 0, .02, 0, true),
        flight("000007", 0, 1, 0, false),
        flight("000008", Double.NaN, 0, 0, false),
        flight("000001", 0, .1, 0, false),
        flight("~000009", 0, 0, 0, false)
    );

    @Test
    public void distanceAndBearing() {
        assertEquals(111.195, Geo.distanceKm(0, 0, 0, 1), .01);
        assertEquals(22.239, Geo.distanceKm(0, 179.9, 0, -179.9), .01);
        assertEquals("N", Geo.compass(359));
        assertEquals("SW", Geo.compass(225));
        assertEquals(90, Geo.bearing(0, 0, 0, 1), 1e-9);
        assertFalse(Geo.valid(Double.NaN, 0));
    }

    @Test
    public void nearestFiltersAndOrders() {
        List<Flight> selected = Geo.nearest(INPUT, 0, 0, 50, 0);
        assertEquals(3, selected.size());
        assertEquals("000001", selected.get(0).hex);
        assertEquals("000003", selected.get(2).hex);
        assertTrue(Geo.nearest(INPUT, 0, 0, 50, 61).isEmpty());
        assertEquals(4, Geo.inRange(INPUT, 0, 0, 50, 0).size());
    }

    @Test
    public void invalidSearchAreaIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Geo.inRange(INPUT, 0, 0, 0, 0));
    }
}
