package com.nearsky.tv;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;

public class FlightRouteTest {

    static FlightRoute.Airport airport(String json) throws Exception {
        return new FlightRoute.Airport(new JSONObject(json));
    }

    @Test
    public void classification() throws Exception {
        FlightRoute.Airport india = airport(
            "{\"iata_code\":\"DEL\",\"country_iso_name\":\"IN\",\"country_name\":\"India\"}"
        );
        FlightRoute.Airport mumbai = airport("{\"iata_code\":\"BOM\",\"country_iso_name\":\"in\"}");
        FlightRoute.Airport america = airport("{\"iata_code\":\"JFK\",\"country_iso_name\":\"US\"}");
        FlightRoute.Airport missing = airport("{\"iata_code\":\"DEL\",\"country_name\":\"India\"}");
        FlightRoute.Airport invalid = airport("{\"iata_code\":\"BOM\",\"country_iso_name\":\"ZZ\"}");
        assertEquals("DOMESTIC", new FlightRoute(india, mumbai).classification());
        assertEquals("INTERNATIONAL", new FlightRoute(india, america).classification());
        assertEquals("ROUTE UNKNOWN", new FlightRoute(india, missing).classification());
        assertEquals("ROUTE UNKNOWN", new FlightRoute(india, invalid).classification());
    }

    @Test
    public void parseRequiresMatchingCallsign() throws Exception {
        String body =
            "{\"response\":{\"flightroute\":{\"callsign\":\"IGO123\",\"origin\":{\"iata_code\":\"DEL\",\"municipality\":\"New Delhi\",\"country_iso_name\":\"IN\"}," +
            "\"destination\":{\"iata_code\":\"BOM\",\"municipality\":\"Mumbai\",\"country_iso_name\":\"IN\"}}}}";
        FlightRoute route = FlightRoute.parse("igo123", new JSONObject(body));
        assertNotNull(route);
        assertEquals("DEL", route.origin.code);
        assertEquals("Mumbai", route.destination.city);
        assertNull(FlightRoute.parse("AIC101", new JSONObject(body)));
        assertEquals("", FlightRoute.callsign("VT-ANB"));
    }
}
