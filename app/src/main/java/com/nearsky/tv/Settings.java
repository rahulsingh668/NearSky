package com.nearsky.tv;

import android.content.Context;
import android.content.SharedPreferences;

public final class Settings {

    static final String DEFAULT_NAME = "Ghaziabad";
    static final double DEFAULT_LAT = 28.6692,
        DEFAULT_LON = 77.4538,
        DEFAULT_RADIUS = 50;
    static final int MAX_NAME = 40;

    public final String name;
    public final double lat, lon, radiusKm;
    public final boolean photos;
    public final Units units;
    /** Dim the whole display from 22:00 to 06:00 local time. */
    public final boolean nightDim;

    public Settings(String name, double lat, double lon, double radiusKm, boolean photos) {
        this(name, lat, lon, radiusKm, photos, Units.MIXED, true);
    }

    public Settings(
        String name,
        double lat,
        double lon,
        double radiusKm,
        boolean photos,
        Units units,
        boolean nightDim
    ) {
        if (
            name == null ||
            name.trim().isEmpty() ||
            name.trim().length() > MAX_NAME ||
            !Geo.valid(lat, lon) ||
            !Double.isFinite(radiusKm) ||
            radiusKm < 1 ||
            radiusKm > 200
        ) throw new IllegalArgumentException("Enter a name, valid coordinates and radius between 1 and 200 km.");
        this.name = name.trim();
        this.lat = lat;
        this.lon = lon;
        this.radiusKm = radiusKm;
        this.photos = photos;
        this.units = units == null ? Units.MIXED : units;
        this.nightDim = nightDim;
    }

    static Settings defaults() {
        return new Settings(DEFAULT_NAME, DEFAULT_LAT, DEFAULT_LON, DEFAULT_RADIUS, false);
    }

    /** Same display preferences, new place. */
    public Settings withLocation(String name, double lat, double lon, double radiusKm) {
        return new Settings(name, lat, lon, radiusKm, photos, units, nightDim);
    }

    /**
     * Never throws: corrupt or partially written preferences fall back to defaults rather than crashing the
     * screensaver, which has no visible error surface.
     */
    public static Settings load(Context context) {
        SharedPreferences p = context.getSharedPreferences("location", Context.MODE_PRIVATE);
        try {
            return new Settings(
                p.getString("name", DEFAULT_NAME),
                Double.parseDouble(p.getString("lat", Double.toString(DEFAULT_LAT))),
                Double.parseDouble(p.getString("lon", Double.toString(DEFAULT_LON))),
                Double.parseDouble(p.getString("radius", Double.toString(DEFAULT_RADIUS))),
                p.getBoolean("preferPhotos", false),
                Units.fromId(p.getString("units", Units.MIXED.id)),
                p.getBoolean("nightDim", true)
            );
        } catch (RuntimeException corrupt) {
            return defaults();
        }
    }

    public void save(Context context) {
        context
            .getSharedPreferences("location", Context.MODE_PRIVATE)
            .edit()
            .putString("name", name)
            .putString("lat", Double.toString(lat))
            .putString("lon", Double.toString(lon))
            .putString("radius", Double.toString(radiusKm))
            .putBoolean("preferPhotos", photos)
            .putString("units", units.id)
            .putBoolean("nightDim", nightDim)
            .apply();
    }
}
