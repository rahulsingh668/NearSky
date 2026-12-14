package com.nearsky.tv;

import static org.junit.Assert.*;

import java.util.List;
import org.json.*;
import org.junit.Test;

public class FlightParserTest {

    private static JSONObject feed(long now, String aircraft) throws JSONException {
        return new JSONObject().put("now", now / 1000.0).put("aircraft", new JSONArray(aircraft));
    }

    @Test
    public void parsesCoreFields() throws Exception {
        long now = System.currentTimeMillis();
        List<Flight> parsed = FlightParser.parse(
            feed(
                now,
                "[{\"hex\":\"800001\",\"flight\":\" TEST1  \",\"lat\":28.6,\"lon\":77.4,\"seen_pos\":2,\"alt_baro\":\"ground\"},null," +
                    "{\"hex\":\"800002\",\"lat\":28.6,\"lon\":77.4,\"seen_pos\":1,\"alt_geom\":1500}]"
            ),
            now
        );
        assertEquals(2, parsed.size());
        assertTrue(parsed.get(0).grounded);
        assertEquals("TEST1", parsed.get(0).callsign);
        assertEquals(1500, parsed.get(1).altitudeFt, 0);
    }

    @Test
    public void parsesNewFields() throws Exception {
        long now = System.currentTimeMillis();
        List<Flight> parsed = FlightParser.parse(
            feed(
                now,
                "[{\"hex\":\"800003\",\"lat\":1,\"lon\":1,\"seen_pos\":0,\"alt_baro\":9000,\"squawk\":\"7700\",\"baro_rate\":-1408,\"category\":\"a5\",\"dbFlags\":1}," +
                    "{\"hex\":\"800004\",\"lat\":1,\"lon\":1,\"seen_pos\":0,\"alt_baro\":9000,\"geom_rate\":640,\"dbFlags\":8}," +
                    "{\"hex\":\"800005\",\"lat\":1,\"lon\":1,\"seen_pos\":0,\"alt_baro\":9000}]"
            ),
            now
        );
        Flight a = parsed.get(0),
            b = parsed.get(1),
            c = parsed.get(2);
        assertEquals("7700", a.squawk);
        assertEquals(-1408, a.verticalRateFpm, 0);
        assertEquals("A5", a.category);
        assertTrue(a.military);
        assertEquals(640, b.verticalRateFpm, 0);
        assertFalse("other dbFlags bits are not military", b.military);
        assertTrue(Double.isNaN(c.verticalRateFpm));
        assertEquals("", c.squawk);
    }

    @Test
    public void acceptsMillisecondsAndAlternateSchema() throws Exception {
        long now = System.currentTimeMillis();
        JSONObject root = new JSONObject().put("now", now).put("ac", new JSONArray("[{\"hex\":\"800001\"}]"));
        assertEquals(1, FlightParser.parse(root, now).size());
    }

    @Test
    public void rejectsStaleOrMalformedFeeds() throws Exception {
        long now = System.currentTimeMillis();
        assertThrows(JSONException.class, () -> FlightParser.parse(feed(now - 120000, "[]"), now));
        assertThrows(JSONException.class, () -> FlightParser.parse(new JSONObject().put("now", now), now));
    }
}
