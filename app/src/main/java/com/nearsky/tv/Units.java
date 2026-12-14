package com.nearsky.tv;

import java.util.Locale;

/** Display units. Settings store the id; values arrive in km, feet and knots. */
public enum Units {
    MIXED("mixed", "Feet, km/h and km (default)"),
    METRIC("metric", "Metres, km/h and km"),
    IMPERIAL("imperial", "Feet, mph and miles"),
    AVIATION("aviation", "Feet, knots and nautical miles");

    public final String id, label;

    Units(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public static Units fromId(String id) {
        for (Units u : values()) if (u.id.equals(id)) return u;
        return MIXED;
    }

    public String distanceUnit() {
        return this == IMPERIAL ? "mi" : this == AVIATION ? "NM" : "km";
    }

    public double distance(double km) {
        return this == IMPERIAL ? km / 1.609344 : this == AVIATION ? km / Sky.KM_PER_NM : km;
    }

    /** One decimal place, the card's large distance figure. */
    public String distanceValue(double km) {
        return Double.isFinite(km) ? String.format(Locale.US, "%.1f", distance(km)) : "—";
    }

    public String distanceText(double km) {
        return Double.isFinite(km) ? distanceValue(km) + " " + distanceUnit() : "—";
    }

    public String altitude(double feet) {
        if (!Double.isFinite(feet)) return "—";
        return this == METRIC
            ? String.format(Locale.US, "%,.0f m", feet * 0.3048)
            : String.format(Locale.US, "%,.0f ft", feet);
    }

    public String speed(double knots) {
        if (!Double.isFinite(knots)) return "—";
        switch (this) {
            case IMPERIAL:
                return String.format(Locale.US, "%,.0f mph", knots * 1.150779);
            case AVIATION:
                return String.format(Locale.US, "%,.0f kt", knots);
            default:
                return String.format(Locale.US, "%,.0f km/h", knots * Sky.KM_PER_NM);
        }
    }

    /** Minutes, or seconds under one minute. */
    public static String duration(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0) return "—";
        if (seconds < 60) return String.format(Locale.US, "%.0f s", Math.max(1, seconds));
        return String.format(Locale.US, "%.0f min", seconds / 60);
    }
}
