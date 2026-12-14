package com.nearsky.tv;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Bundle;
import java.util.*;
import org.json.*;

/** Dependency-free instrumentation covering data correctness, not a mirror of the UI. */
public final class SmokeInstrumentation extends Instrumentation {

    private int assertions;

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    private void check(boolean pass, String message) {
        assertions++;
        if (!pass) throw new AssertionError(message);
    }

    private Flight flight(String id, double lat, double lon, double age, boolean ground) {
        return new Flight(id, "", "", "", "", lat, lon, 10000, 200, 0, age, ground);
    }

    @Override
    public void onStart() {
        Bundle result = new Bundle();
        try {
            check(Math.abs(Geo.distanceKm(0, 0, 0, 1) - 111.195) < .01, "Great-circle distance in km");
            check(Math.abs(Geo.distanceKm(0, 179.9, 0, -179.9) - 22.239) < .01, "Date line wrapping");
            check(Geo.compass(359).equals("N"), "Compass wrap");
            check(Geo.compass(225).equals("SW"), "Compass southwest");
            check(!Geo.valid(Double.NaN, 0), "Reject invalid coordinates");
            List<Flight> input = Arrays.asList(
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
            List<Flight> selected = Geo.nearest(input, 0, 0, 50, 0);
            check(selected.size() == 3, "At most three unique airborne, fresh aircraft");
            check(
                selected.get(0).hex.equals("000001") && selected.get(2).hex.equals("000003"),
                "Nearest first, excludes out of radius"
            );
            check(Geo.nearest(input, 0, 0, 50, 61).isEmpty(), "Previously loaded positions expire without a refresh");
            check(Geo.nearest(Collections.emptyList(), 0, 0, 50, 0).isEmpty(), "Empty coverage stays empty");
            long now = System.currentTimeMillis();
            JSONObject root = new JSONObject();
            root.put("now", now / 1000.0);
            root.put(
                "aircraft",
                new JSONArray(
                    "[{\"hex\":\"800001\",\"flight\":\" TEST1  \",\"lat\":28.6,\"lon\":77.4,\"seen_pos\":2,\"alt_baro\":\"ground\"},null,{\"hex\":\"800002\",\"lat\":28.6,\"lon\":77.4,\"seen_pos\":1,\"alt_geom\":1500}]"
                )
            );
            List<Flight> parsed = FlightParser.parse(root, now);
            check(parsed.size() == 2 && parsed.get(0).grounded, "Ground marker and malformed entry");
            check(parsed.get(0).callsign.equals("TEST1"), "Trim padded callsign");
            check(parsed.get(1).altitudeFt == 1500, "Geometric altitude fallback");
            root.put("now", now);
            root.put("ac", root.remove("aircraft"));
            check(FlightParser.parse(root, now).size() == 2, "Milliseconds and alternate ac schema");
            root.put("now", (now - 120000) / 1000.0);
            boolean staleRejected = false;
            try {
                FlightParser.parse(root, now);
            } catch (JSONException e) {
                staleRejected = true;
            }
            check(staleRejected, "Stale provider response rejected");
            boolean missingRejected = false;
            try {
                FlightParser.parse(new JSONObject().put("now", now), now);
            } catch (JSONException e) {
                missingRejected = true;
            }
            check(missingRejected, "Malformed schema is an error, not zero aircraft");
            boolean invalidRejected = false;
            try {
                new Settings("x", 0, 0, Double.NaN, true);
            } catch (IllegalArgumentException e) {
                invalidRejected = true;
            }
            check(invalidRejected, "NaN radius rejected");
            Settings s = Settings.load(getTargetContext());
            check(Geo.valid(s.lat, s.lon) && s.radiusKm >= 1, "Persisted settings valid");
            check(LiveryDesign.fromCallsign("igo123A ").equals("IGO"), "ICAO callsign resolves to its operator design");
            check(LiveryDesign.fromCallsign("N123AB").isEmpty(), "US registration is not an airline code");
            check(LiveryDesign.fromCallsign("VT-ANB").isEmpty(), "Indian registration is not an airline code");
            check(LiveryDesign.normalized("<script>").isEmpty(), "Invalid identifiers cannot enter SVG markup");
            check(LiveryDesign.svg("IGO").equals(LiveryDesign.svg("igo")), "Design is stable and case independent");
            check(!LiveryDesign.svg("IGO").equals(LiveryDesign.svg("AIC")), "Airline codes receive distinct designs");
            for (String code : new String[] {
                "AAA",
                "AAB",
                "AAC",
                "AAD",
                "AAE",
                "AAF",
                "IGO",
                "AIC",
                "SEJ",
                "ZZZ",
                "",
            }) {
                android.graphics.Picture picture = com.caverock.androidsvg.SVG.getFromString(
                    LiveryDesign.svg(code)
                ).renderToPicture(1200, 440);
                check(picture.getWidth() == 1200 && picture.getHeight() == 440, "SVG parses and renders: " + code);
            }
            String[] assetCodes = getTargetContext().getAssets().list("liveries");
            AirlineNameRepository companyMetadata = new AirlineNameRepository(getTargetContext());
            int catalogueCount;
            try (java.io.InputStream catalogue = getTargetContext().getAssets().open("livery-catalogue.json")) {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int n;
                while ((n = catalogue.read(buffer)) != -1) bytes.write(buffer, 0, n);
                catalogueCount = new JSONObject(bytes.toString("UTF-8")).getJSONArray("airlines").length();
            }
            check(assetCodes != null && assetCodes.length == catalogueCount, "Catalogue and bundled SVG assets agree");
            for (String file : assetCodes) {
                String code = file.substring(0, 3);
                check(
                    AirlineLiveries.contains(code) && !AirlineNames.known(code).isEmpty(),
                    "Bundled airline metadata: " + code
                );
                check(!companyMetadata.country(code).isEmpty(), "Offline company country is available: " + code);
                for (String folder : new String[] { "liveries", "wordmarks" })
                    try (
                        java.io.InputStream inputSvg = getTargetContext()
                            .getAssets()
                            .open(folder + "/" + file)
                    ) {
                        com.caverock.androidsvg.SVG svg = com.caverock.androidsvg.SVG.getFromInputStream(inputSvg);
                        android.graphics.Picture picture = svg.renderToPicture(1200, 440);
                        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(
                            600,
                            220,
                            android.graphics.Bitmap.Config.ARGB_8888
                        );
                        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
                        canvas.scale(.5f, .5f);
                        canvas.drawPicture(picture);
                        int ink = 0;
                        for (int y = 0; y < 220; y += 5) for (int x = 0; x < 600; x += 5) if (
                            android.graphics.Color.alpha(bitmap.getPixel(x, y)) > 0
                        ) ink++;
                        bitmap.recycle();
                        check(ink > 20, "Native AndroidSVG produces visible artwork: " + folder + "/" + code);
                    }
            }
            companyMetadata.stop();
            try (java.io.InputStream page = getTargetContext().getAssets().open("phone-setup.html")) {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int n;
                while ((n = page.read(buffer)) != -1) bytes.write(buffer, 0, n);
                check(
                    bytes.toString("UTF-8").contains("__NEARSKY_SETTINGS__"),
                    "Phone setup page is bundled with its settings placeholder"
                );
            }
            check(Settings.load(getTargetContext()).units != null, "Saved settings load with display options");
            check(
                io.nayuki.qrcodegen.QrCode.encodeText(
                    "http://192.168.1.20:8737/abcdefghjk",
                    io.nayuki.qrcodegen.QrCode.Ecc.MEDIUM
                ).size >= 21,
                "QR code encodes a phone setup address"
            );
            FlightRoute.Airport india = new FlightRoute.Airport(
                new JSONObject("{\"iata_code\":\"DEL\",\"country_iso_name\":\"IN\",\"country_name\":\"India\"}")
            );
            FlightRoute.Airport mumbai = new FlightRoute.Airport(
                new JSONObject("{\"iata_code\":\"BOM\",\"country_iso_name\":\"in\"}")
            );
            FlightRoute.Airport america = new FlightRoute.Airport(
                new JSONObject("{\"iata_code\":\"JFK\",\"country_iso_name\":\"US\"}")
            );
            FlightRoute.Airport missingCountry = new FlightRoute.Airport(
                new JSONObject("{\"iata_code\":\"DEL\",\"country_name\":\"India\"}")
            );
            FlightRoute.Airport invalidCountry = new FlightRoute.Airport(
                new JSONObject("{\"iata_code\":\"BOM\",\"country_iso_name\":\"ZZ\"}")
            );
            check(
                new FlightRoute(india, mumbai).classification().equals("DOMESTIC"),
                "Same-country route is domestic, with normalized ISO codes"
            );
            check(
                new FlightRoute(india, america).classification().equals("INTERNATIONAL"),
                "Cross-country route is international"
            );
            check(
                new FlightRoute(america, america).classification().equals("DOMESTIC"),
                "Route classification is independent of airline home country and TV location"
            );
            check(
                new FlightRoute(india, missingCountry).classification().equals("ROUTE UNKNOWN"),
                "Missing airport country is never guessed from airport code or name"
            );
            check(
                new FlightRoute(india, invalidCountry).classification().equals("ROUTE UNKNOWN"),
                "Invalid airport country does not produce a false international label"
            );
            JSONObject companies = new JSONObject(
                "{\"response\":[{\"icao\":\"AIC\",\"country\":\"India\"},{\"icao\":\"ANA\",\"country\":\"Japan\"}]}"
            );
            check(
                AirlineNameRepository.parseCountry("ANA", companies).equals("Japan"),
                "Company country matches exact operator code"
            );
            check(
                AirlineNameRepository.parseCountry("IGO", companies).isEmpty(),
                "Another airline's country is not substituted"
            );
            check(
                AirlineNameRepository.parseCountry(
                    "IGO",
                    new JSONObject("{\"response\":[{\"icao\":\"IGO\"}]}")
                ).isEmpty(),
                "Missing company country remains unknown"
            );
            List<Flight> candidates = Geo.inRange(input, 0, 0, 50, 0);
            check(
                candidates.size() == 4,
                "Metadata filtering receives all fresh in-radius candidates, not only the first three"
            );
            FlightSelection.Result filtered = FlightSelection.select(candidates, (f, lookup) ->
                f.hex.equals("000001") ? FlightSelection.State.UNAVAILABLE : FlightSelection.State.COMPLETE
            );
            check(
                filtered.flights.size() == 3 &&
                    filtered.flights.get(0).hex.equals("000002") &&
                    filtered.flights.get(2).hex.equals("000004"),
                "Fourth-nearest complete flight fills the slot of an unknown nearest aircraft"
            );
            filtered = FlightSelection.select(candidates, (f, lookup) ->
                f.hex.equals("000001") ? FlightSelection.State.PENDING : FlightSelection.State.COMPLETE
            );
            check(
                filtered.pending && filtered.flights.size() == 3,
                "Pending metadata is hidden without blocking complete flights behind it"
            );
            filtered = FlightSelection.select(candidates, (f, lookup) -> FlightSelection.State.COMPLETE);
            check(
                filtered.flights.get(0).hex.equals("000001") && filtered.flights.size() == 3 && !filtered.pending,
                "Resolved metadata restores nearest-first selection"
            );
            List<Flight> busy = new ArrayList<>();
            for (int i = 0; i < 8; i++) busy.add(
                flight(String.format(java.util.Locale.US, "%06d", i), 0, .01 * i, 0, false)
            );
            int[] lookups = { 0 };
            filtered = FlightSelection.select(busy, (f, lookup) -> {
                if (lookup) lookups[0]++;
                return Integer.parseInt(f.hex) < 6 ? FlightSelection.State.PENDING : FlightSelection.State.COMPLETE;
            });
            check(
                lookups[0] == 6 && filtered.flights.size() == 2 && filtered.flights.get(0).hex.equals("000006"),
                "Six pending candidates cap new enrichment while cached farther flights remain visible"
            );
            check(
                FlightSelection.select(candidates, (f, lookup) -> FlightSelection.State.UNAVAILABLE).flights.isEmpty(),
                "No incomplete flight is used to fill an empty card"
            );
            Flight completeFlight = new Flight(
                "800001",
                "IGO123",
                "VT-ABC",
                "A320",
                "Airbus A320",
                0,
                .1,
                10000,
                250,
                120,
                0,
                false
            );
            FlightRoute fullRoute = new FlightRoute(
                new FlightRoute.Airport(
                    new JSONObject("{\"iata_code\":\"DEL\",\"municipality\":\"New Delhi\",\"country_iso_name\":\"IN\"}")
                ),
                new FlightRoute.Airport(
                    new JSONObject("{\"iata_code\":\"BOM\",\"municipality\":\"Mumbai\",\"country_iso_name\":\"IN\"}")
                )
            );
            check(
                FlightSelection.complete(completeFlight, "IndiGo", "India", fullRoute),
                "Complete airline, country, model, registration, metrics and route are eligible"
            );
            check(
                !FlightSelection.complete(completeFlight, "", "India", fullRoute) &&
                    !FlightSelection.complete(completeFlight, "IndiGo", "", fullRoute),
                "Missing airline or company country is excluded"
            );
            check(
                !FlightSelection.complete(completeFlight, "IndiGo", "India", null) &&
                    !FlightSelection.complete(
                        completeFlight,
                        "IndiGo",
                        "India",
                        new FlightRoute(india, invalidCountry)
                    ),
                "Unavailable or unclassifiable route is excluded"
            );
            check(
                !FlightSelection.complete(completeFlight, "IndiGo", "India", new FlightRoute(india, mumbai)),
                "Route without airport city details is excluded"
            );
            check(
                !FlightSelection.baseComplete(
                    new Flight("800001", "IGO123", "", "A320", "", 0, .1, 10000, 250, 120, 0, false)
                ),
                "Missing registration is excluded"
            );
            check(
                !FlightSelection.baseComplete(
                    new Flight("800001", "IGO123", "VT-ABC", "", "", 0, .1, 10000, 250, 120, 0, false)
                ),
                "Missing aircraft model is excluded"
            );
            check(
                !FlightSelection.baseComplete(
                    new Flight("800001", "IGO123", "VT-ABC", "A320", "", 0, .1, Double.NaN, 250, 120, 0, false)
                ),
                "Missing live metric is excluded"
            );
            check(
                !FlightSelection.known("Unknown") &&
                    !FlightSelection.known("Route unavailable") &&
                    !FlightSelection.known("—"),
                "Placeholder text is not treated as known information"
            );
            MainActivity activity = (MainActivity) startActivitySync(
                new android.content.Intent(getTargetContext(), MainActivity.class)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("preview", true)
                    .putExtra("demo", true)
            );
            waitForIdleSync();
            runOnMainSync(() -> {
                android.view.View gear = activity.findViewById(R.id.open_settings);
                check(
                    gear.isShown() && gear.isFocusable() && gear.isClickable() && gear.hasFocus(),
                    "Full-screen settings control is visible and remote-focused"
                );
            });
            sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
            waitForIdleSync();
            runOnMainSync(() -> {
                android.view.View panel = activity.findViewById(R.id.settings_panel);
                check(
                    panel.isShown() &&
                        activity.findViewById(R.id.open_settings).getVisibility() == android.view.View.GONE,
                    "Remote OK opens settings and hides the background gear"
                );
                ((android.widget.LinearLayout) panel).getChildAt(2).performClick();
            });
            sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
            waitForIdleSync();
            runOnMainSync(() -> {
                android.widget.LinearLayout panel = activity.findViewById(R.id.settings_panel);
                check(panel.isShown(), "Back reopens settings from full-screen preview");
                panel.getChildAt(2).performClick();
            });
            sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_MENU);
            waitForIdleSync();
            runOnMainSync(() -> {
                android.widget.LinearLayout panel = activity.findViewById(R.id.settings_panel);
                check(panel.isShown(), "Menu opens the settings panel");
                panel.getChildAt(2).performClick();
                activity.onNewIntent(new android.content.Intent().putExtra("open_settings", true));
                check(panel.isShown(), "Screensaver settings intent reopens settings in an existing activity");
                activity.finish();
            });
            result.putString("stream", "PASS: " + assertions + " data and settings assertions\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable error) {
            result.putString("stream", "FAIL after " + assertions + " assertions: " + error + "\n");
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
