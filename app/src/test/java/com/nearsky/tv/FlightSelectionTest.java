package com.nearsky.tv;

import static org.junit.Assert.*;

import java.util.*;
import org.json.JSONObject;
import org.junit.Test;

public class FlightSelectionTest {

    private final List<Flight> candidates = Geo.inRange(GeoTest.INPUT, 0, 0, 50, 0);

    @Test
    public void unavailableNearestIsSkipped() {
        FlightSelection.Result r = FlightSelection.select(candidates, (f, lookup) ->
            f.hex.equals("000001") ? FlightSelection.State.UNAVAILABLE : FlightSelection.State.COMPLETE
        );
        assertEquals(3, r.flights.size());
        assertEquals("000002", r.flights.get(0).hex);
        assertEquals("000004", r.flights.get(2).hex);
    }

    @Test
    public void pendingDoesNotBlockLaterFlights() {
        FlightSelection.Result r = FlightSelection.select(candidates, (f, lookup) ->
            f.hex.equals("000001") ? FlightSelection.State.PENDING : FlightSelection.State.COMPLETE
        );
        assertTrue(r.pending);
        assertEquals(3, r.flights.size());
    }

    @Test
    public void lookupsAreCappedAtSixPending() {
        List<Flight> busy = new ArrayList<>();
        for (int i = 0; i < 8; i++) busy.add(GeoTest.flight(String.format(Locale.US, "%06d", i), 0, .01 * i, 0, false));
        int[] lookups = { 0 };
        FlightSelection.Result r = FlightSelection.select(busy, (f, lookup) -> {
            if (lookup) lookups[0]++;
            return Integer.parseInt(f.hex) < 6 ? FlightSelection.State.PENDING : FlightSelection.State.COMPLETE;
        });
        assertEquals(6, lookups[0]);
        assertEquals(2, r.flights.size());
        assertEquals("000006", r.flights.get(0).hex);
    }

    @Test
    public void completeness() throws Exception {
        Flight f = new Flight("800001", "IGO123", "VT-ABC", "A320", "Airbus A320", 0, .1, 10000, 250, 120, 0, false);
        FlightRoute route = new FlightRoute(
            new FlightRoute.Airport(
                new JSONObject("{\"iata_code\":\"DEL\",\"municipality\":\"New Delhi\",\"country_iso_name\":\"IN\"}")
            ),
            new FlightRoute.Airport(
                new JSONObject("{\"iata_code\":\"BOM\",\"municipality\":\"Mumbai\",\"country_iso_name\":\"IN\"}")
            )
        );
        assertTrue(FlightSelection.complete(f, "IndiGo", "India", route));
        assertFalse(FlightSelection.complete(f, "", "India", route));
        assertFalse(FlightSelection.complete(f, "IndiGo", "India", null));
        assertFalse(
            FlightSelection.baseComplete(
                new Flight("800001", "IGO123", "", "A320", "", 0, .1, 10000, 250, 120, 0, false)
            )
        );
        assertFalse(FlightSelection.known("Unknown"));
        assertFalse(FlightSelection.known("—"));
    }
}
