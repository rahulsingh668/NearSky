package com.nearsky.tv;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Observer-centred sky geometry: where to look, when an aircraft passes closest, and smooth motion
 * between position reports. Pure Java so it can be unit-tested on the JVM.
 */
public final class Sky {

    private Sky() {}

    static final double EARTH_RADIUS_KM = 6371.0088;
    static final double KM_PER_FOOT = 0.0003048;
    static final double KM_PER_NM = 1.852;
    /** Never project a reported position further than this; older positions are dropped elsewhere. */
    static final double MAX_PROJECTION_SECONDS = 30;

    /**
     * Dead-reckons a reported position forward along its ground track at its ground speed. Returns {lat, lon}.
     * Invalid speed or track returns the reported position unchanged.
     */
    public static double[] project(double lat, double lon, double speedKnots, double trackDeg, double seconds) {
        double s = Math.min(Math.max(0, seconds), MAX_PROJECTION_SECONDS);
        if (!Double.isFinite(speedKnots) || speedKnots <= 0 || !Double.isFinite(trackDeg) || s == 0) {
            return new double[] { lat, lon };
        }
        double angular = (speedKnots * KM_PER_NM * s) / 3600.0 / EARTH_RADIUS_KM;
        double bearing = Math.toRadians(trackDeg),
            p1 = Math.toRadians(lat),
            l1 = Math.toRadians(lon);
        double p2 = Math.asin(Math.sin(p1) * Math.cos(angular) + Math.cos(p1) * Math.sin(angular) * Math.cos(bearing));
        double l2 =
            l1 +
            Math.atan2(
                Math.sin(bearing) * Math.sin(angular) * Math.cos(p1),
                Math.cos(angular) - Math.sin(p1) * Math.sin(p2)
            );
        double lon2 = ((Math.toDegrees(l2) + 540) % 360) - 180;
        return new double[] { Math.toDegrees(p2), lon2 };
    }

    /**
     * Angle above the horizon, in degrees, for an aircraft at the given ground distance and altitude above sea level.
     * Includes Earth's curvature, which matters beyond about 30 km. Observer is assumed near sea level.
     */
    public static double elevationDeg(double groundDistanceKm, double altitudeFt) {
        if (
            !Double.isFinite(groundDistanceKm) || !Double.isFinite(altitudeFt) || groundDistanceKm < 0
        ) return Double.NaN;
        double h = altitudeFt * KM_PER_FOOT;
        double drop = (groundDistanceKm * groundDistanceKm) / (2 * EARTH_RADIUS_KM);
        if (groundDistanceKm < 0.001) return h > 0 ? 90 : 0;
        return Math.toDegrees(Math.atan2(h - drop, groundDistanceKm));
    }

    /** Closest point of approach of a straight-line track to the observer. */
    public static final class Approach {

        /** True when the aircraft is already moving away; seconds and distance then describe now. */
        public final boolean receding;
        public final double seconds, distanceKm, bearingDeg;

        Approach(boolean receding, double seconds, double distanceKm, double bearingDeg) {
            this.receding = receding;
            this.seconds = seconds;
            this.distanceKm = distanceKm;
            this.bearingDeg = bearingDeg;
        }
    }

    /**
     * Straight-line closest approach on a local flat projection, accurate to a few percent within 200 km.
     * Returns null when speed or track are unknown or the aircraft is almost stationary.
     */
    public static Approach closestApproach(
        double observerLat,
        double observerLon,
        double lat,
        double lon,
        double speedKnots,
        double trackDeg
    ) {
        if (
            !Geo.valid(observerLat, observerLon) ||
            !Geo.valid(lat, lon) ||
            !Double.isFinite(speedKnots) ||
            speedKnots < 30 ||
            !Double.isFinite(trackDeg)
        ) return null;
        double dLon = ((lon - observerLon + 540) % 360) - 180;
        double x = Math.toRadians(dLon) * Math.cos(Math.toRadians((lat + observerLat) / 2)) * EARTH_RADIUS_KM;
        double y = Math.toRadians(lat - observerLat) * EARTH_RADIUS_KM;
        double v = (speedKnots * KM_PER_NM) / 3600.0;
        double vx = v * Math.sin(Math.toRadians(trackDeg)),
            vy = v * Math.cos(Math.toRadians(trackDeg));
        double t = -(x * vx + y * vy) / (v * v);
        if (t <= 0) return new Approach(true, 0, Math.hypot(x, y), (Math.toDegrees(Math.atan2(x, y)) + 360) % 360);
        double cx = x + vx * t,
            cy = y + vy * t;
        return new Approach(false, t, Math.hypot(cx, cy), (Math.toDegrees(Math.atan2(cx, cy)) + 360) % 360);
    }

    public enum Trend {
        CLIMBING,
        DESCENDING,
        LEVEL,
        UNKNOWN,
    }

    public static Trend trend(double verticalRateFpm) {
        if (!Double.isFinite(verticalRateFpm)) return Trend.UNKNOWN;
        if (verticalRateFpm >= 300) return Trend.CLIMBING;
        if (verticalRateFpm <= -300) return Trend.DESCENDING;
        return Trend.LEVEL;
    }

    /** Emergency transponder codes, or empty for anything else. Labels avoid alarming wording. */
    public static String emergency(String squawk) {
        switch (squawk == null ? "" : squawk.trim()) {
            case "7700":
                return "EMERGENCY";
            case "7600":
                return "RADIO FAILURE";
            case "7500":
                return "SECURITY ALERT";
            default:
                return "";
        }
    }

    private static final Set<String> JUMBO = new HashSet<>(
        Arrays.asList("B741", "B742", "B743", "B744", "B748", "B74S", "B74R", "B74D")
    );

    /** A short badge for aircraft worth stepping outside for, or empty. */
    public static String notable(String typeCode, String category, boolean military) {
        String t = typeCode == null ? "" : typeCode.trim().toUpperCase(Locale.ROOT);
        if (t.equals("A388")) return "AIRBUS A380";
        if (JUMBO.contains(t)) return "BOEING 747";
        if (t.equals("A3ST") || t.equals("A337")) return "BELUGA";
        if (t.equals("A124")) return "ANTONOV AN-124";
        if (t.equals("A225")) return "ANTONOV AN-225";
        if (t.equals("C17")) return "C-17 GLOBEMASTER";
        if (t.equals("C130") || t.equals("C30J")) return "C-130 HERCULES";
        if (t.equals("IL76")) return "ILYUSHIN IL-76";
        if ("A7".equals(category)) return "HELICOPTER";
        if (military) return "MILITARY";
        return "";
    }

    /** True from 22:00 to 05:59 local time. */
    public static boolean isNight(int hourOfDay) {
        return hourOfDay >= 22 || hourOfDay < 6;
    }

    /**
     * Slow, continuous whole-layout orbit that keeps static text and card edges from sitting on the same pixels.
     * Returns {dx, dy} in design pixels; one orbit takes 20 minutes.
     */
    public static float[] burnInOffset(long elapsedMillis, float radius) {
        double angle = ((elapsedMillis % 1_200_000L) / 1_200_000.0) * 2 * Math.PI;
        return new float[] { (float) (Math.cos(angle) * radius), (float) (Math.sin(angle) * radius * 0.6) };
    }
}
