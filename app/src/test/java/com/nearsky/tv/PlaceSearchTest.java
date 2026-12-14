package com.nearsky.tv;

import static org.junit.Assert.*;

import java.util.List;
import org.json.JSONObject;
import org.junit.Test;

public class PlaceSearchTest {

    @Test
    public void parsesOpenMeteoResults() throws Exception {
        JSONObject root = new JSONObject(
            "{\"results\":[" +
                "{\"name\":\"Ghaziabad\",\"latitude\":28.66535,\"longitude\":77.43915,\"admin1\":\"Uttar Pradesh\",\"country\":\"India\"}," +
                "{\"name\":\"Broken\",\"latitude\":\"x\"}," +
                "{\"name\":\"Singapore\",\"latitude\":1.29,\"longitude\":103.85,\"admin1\":\"Singapore\",\"country\":\"Singapore\"}]}"
        );
        List<PlaceSearch.Place> places = PlaceSearch.parse(root);
        assertEquals(2, places.size());
        assertEquals("Ghaziabad, Uttar Pradesh, India", places.get(0).label);
        assertEquals(28.66535, places.get(0).lat, 1e-9);
        assertEquals("Singapore", places.get(1).label);
    }

    @Test
    public void noResultsIsEmpty() throws Exception {
        assertTrue(PlaceSearch.parse(new JSONObject("{\"generationtime_ms\":0.3}")).isEmpty());
    }
}
