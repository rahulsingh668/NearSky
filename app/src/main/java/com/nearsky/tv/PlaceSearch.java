package com.nearsky.tv;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.*;
import org.json.*;

/** City search through Open-Meteo's free, keyless geocoding API (GeoNames data). Call off the main thread. */
final class PlaceSearch {

    static final class Place {

        final String name, label;
        final double lat, lon;

        Place(String name, String label, double lat, double lon) {
            this.name = name;
            this.label = label;
            this.lat = lat;
            this.lon = lon;
        }
    }

    private PlaceSearch() {}

    static List<Place> search(String query) throws IOException, JSONException {
        String q = query == null ? "" : query.trim();
        if (q.length() < 2) return Collections.emptyList();
        String url =
            "https://geocoding-api.open-meteo.com/v1/search?count=8&language=en&format=json&name=" +
            URLEncoder.encode(q, "UTF-8");
        return parse(Network.json(url));
    }

    static List<Place> parse(JSONObject root) {
        JSONArray results = root.optJSONArray("results");
        if (results == null) return Collections.emptyList();
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < results.length(); i++) {
            JSONObject r = results.optJSONObject(i);
            if (r == null) continue;
            String name = r.optString("name", "").trim();
            double lat = r.optDouble("latitude", Double.NaN),
                lon = r.optDouble("longitude", Double.NaN);
            if (name.isEmpty() || !Geo.valid(lat, lon)) continue;
            StringBuilder label = new StringBuilder(name);
            for (String key : new String[] { "admin1", "country" }) {
                String part = r.optString(key, "").trim();
                if (!part.isEmpty() && !part.equals(name)) label.append(", ").append(part);
            }
            String shortName = name.length() > Settings.MAX_NAME ? name.substring(0, Settings.MAX_NAME) : name;
            places.add(new Place(shortName, label.toString(), lat, lon));
        }
        return places;
    }
}
