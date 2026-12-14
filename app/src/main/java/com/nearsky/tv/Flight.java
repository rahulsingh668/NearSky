package com.nearsky.tv;

import java.util.Locale;

public final class Flight {

    public final String hex, callsign, registration, type, description;
    public final double lat, lon, altitudeFt, speedKnots, heading, positionAgeSeconds;
    public final boolean grounded;
    /** Transponder code as broadcast, for example "7700"; empty when not reported. */
    public final String squawk;
    /** Barometric (or geometric) vertical rate in feet per minute; NaN when not reported. */
    public final double verticalRateFpm;
    /** ADS-B emitter category such as "A3" or "A7"; empty when not reported. */
    public final String category;
    /** Provider database flag for military aircraft. */
    public final boolean military;

    public Flight(
        String hex,
        String callsign,
        String registration,
        String type,
        String description,
        double lat,
        double lon,
        double altitudeFt,
        double speedKnots,
        double heading,
        double positionAgeSeconds,
        boolean grounded
    ) {
        this(
            hex,
            callsign,
            registration,
            type,
            description,
            lat,
            lon,
            altitudeFt,
            speedKnots,
            heading,
            positionAgeSeconds,
            grounded,
            "",
            Double.NaN,
            "",
            false
        );
    }

    public Flight(
        String hex,
        String callsign,
        String registration,
        String type,
        String description,
        double lat,
        double lon,
        double altitudeFt,
        double speedKnots,
        double heading,
        double positionAgeSeconds,
        boolean grounded,
        String squawk,
        double verticalRateFpm,
        String category,
        boolean military
    ) {
        this.hex = hex;
        this.callsign = callsign;
        this.registration = registration;
        this.type = type;
        this.description = description;
        this.lat = lat;
        this.lon = lon;
        this.altitudeFt = altitudeFt;
        this.speedKnots = speedKnots;
        this.heading = heading;
        this.positionAgeSeconds = positionAgeSeconds;
        this.grounded = grounded;
        this.squawk = squawk == null ? "" : squawk.trim();
        this.verticalRateFpm = verticalRateFpm;
        this.category = category == null ? "" : category.trim().toUpperCase(Locale.ROOT);
        this.military = military;
    }

    public String title() {
        return callsign.isEmpty() ? (registration.isEmpty() ? hex.toUpperCase(Locale.ROOT) : registration) : callsign;
    }
}
