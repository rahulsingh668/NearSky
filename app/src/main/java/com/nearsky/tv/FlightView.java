package com.nearsky.tv;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Three full-width landscape cards, scaled from a 1920 x 1080 composition.
 *
 * <p>Selection and metadata lookups happen in {@link #recompute()}, which runs when data arrives, when a lookup
 * finishes and once a second. {@link #onDraw} only reads the resulting {@link Card} snapshot and does cheap geometry,
 * so drawing never triggers network work and allocates almost nothing.
 */
public final class FlightView extends View {

    private static final int BG = Color.rgb(8, 13, 18),
        INK = Color.rgb(237, 242, 238),
        MUTED = Color.rgb(151, 167, 177),
        MINT = Color.rgb(196, 229, 201),
        AMBER = Color.rgb(236, 192, 124),
        ALERT = Color.rgb(239, 65, 72);
    private static final float CARD_TOP = 224,
        CARD_BOTTOM = 944,
        CARD_W = 576,
        IMAGE_BOTTOM = 490;
    private static final long TICK_MS = 500;
    /** For example "v1.6.1 · 3f2a9c1"; "local" for builds made outside CI. */
    static final String VERSION_LABEL = "v" + BuildConfig.VERSION_NAME + " · " + BuildConfig.COMMIT;

    /** Everything a card needs, resolved off the draw path. */
    static final class Card {

        final Flight flight;
        final String code, airlineName, country, notable, emergency, model;
        final RouteRepository.Result route;
        final PhotoRepository.Photo photo;
        final int accent;

        Card(
            Flight flight,
            String code,
            String airlineName,
            String country,
            RouteRepository.Result route,
            PhotoRepository.Photo photo,
            int accent
        ) {
            this.flight = flight;
            this.code = code;
            this.airlineName = airlineName;
            this.country = country;
            this.route = route;
            this.photo = photo;
            this.accent = accent;
            this.notable = Sky.notable(flight.type, flight.category, flight.military);
            this.emergency = Sky.emergency(flight.squawk);
            this.model = FlightSelection.model(flight, photo == null ? "" : photo.aircraft);
        }
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL),
        bold = Typeface.create("sans-serif-medium", Typeface.NORMAL),
        mono = Typeface.create("monospace", Typeface.NORMAL);
    private final LiveryCache liveries;
    private final Shader background;
    private final Shader[] cardShaders = new Shader[3];
    private final Shader photoFade;
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat date = new SimpleDateFormat("EEE, d MMM", Locale.getDefault());
    private final Calendar calendar = Calendar.getInstance();
    private final Date now = new Date();

    private Settings settings;
    private FlightRepository repository;
    private PhotoRepository photos;
    private AirlineNameRepository airlineNames;
    private RouteRepository routes;
    private List<Flight> all = Collections.emptyList();
    private List<Card> cards = Collections.emptyList();
    private long received;
    private int ticks;
    private boolean running, demo, resolvingDetails, recomputeQueued;
    private String error;
    private String accessibilityKey = "";
    private long accessibilityAt;

    private final Runnable recomputeNow = () -> {
        recomputeQueued = false;
        recompute();
        invalidate();
    };
    /** Lookup callbacks coalesce into one recompute on the next main-loop pass. */
    private final Runnable changed = () -> {
        if (!recomputeQueued && running) {
            recomputeQueued = true;
            post(recomputeNow);
        }
    };
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            // Positions age continuously: re-select once a second so expired aircraft leave and
            // newly eligible ones get their lookups started.
            if (++ticks % 2 == 0) recompute();
            invalidate();
            postDelayed(this, TICK_MS);
        }
    };

    public FlightView(Context c) {
        super(c);
        liveries = new LiveryCache(c.getAssets());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        background = new RadialGradient(
            1000,
            200,
            1300,
            new int[] { Color.rgb(22, 39, 47), BG },
            null,
            Shader.TileMode.CLAMP
        );
        for (int i = 0; i < 3; i++) {
            float x = cardLeft(i);
            cardShaders[i] = new LinearGradient(
                x,
                CARD_TOP,
                x + CARD_W,
                IMAGE_BOTTOM,
                Color.rgb(31, 51, 63),
                Color.rgb(17, 31, 42),
                Shader.TileMode.CLAMP
            );
        }
        photoFade = new LinearGradient(
            0,
            410,
            0,
            IMAGE_BOTTOM,
            Color.TRANSPARENT,
            Color.argb(220, 11, 22, 30),
            Shader.TileMode.CLAMP
        );
    }

    private static float cardLeft(int index) {
        return 64 + index * 608;
    }

    public void start(boolean demo) {
        stop();
        this.demo = demo;
        running = true;
        resolvingDetails = false;
        settings = Settings.load(getContext());
        photos = new PhotoRepository();
        routes = new RouteRepository();
        airlineNames = new AirlineNameRepository(getContext());
        all = Collections.emptyList();
        cards = Collections.emptyList();
        received = 0;
        error = null;
        accessibilityKey = "";
        if (demo) {
            all = demoFlights(settings);
            received = SystemClock.elapsedRealtime();
        } else {
            repository = new FlightRepository();
            repository.start(settings, (flights, at, failure) -> {
                if (flights != null) {
                    all = flights;
                    received = at;
                }
                error = failure;
                recompute();
                invalidate();
            });
        }
        recompute();
        tick.run();
    }

    private static List<Flight> demoFlights(Settings s) {
        return Arrays.asList(
            new Flight(
                "8005ec",
                "AIC101",
                "VT-ANB",
                "B788",
                "Boeing 787-8",
                s.lat - .045,
                s.lon + .025,
                12500,
                280,
                300,
                0,
                false,
                "",
                -900,
                "A5",
                false
            ),
            new Flight(
                "80163c",
                "IGO202",
                "VT-IQL",
                "A20N",
                "Airbus A320neo",
                s.lat - .11,
                s.lon - .08,
                24600,
                410,
                126,
                0,
                false,
                "",
                1800,
                "A3",
                false
            ),
            new Flight(
                "896450",
                "UAE512",
                "A6-EUA",
                "A388",
                "Airbus A380-800",
                s.lat + .16,
                s.lon + .12,
                36000,
                470,
                274,
                0,
                false,
                "",
                0,
                "A5",
                false
            )
        );
    }

    public void stop() {
        running = false;
        removeCallbacks(tick);
        removeCallbacks(recomputeNow);
        recomputeQueued = false;
        if (routes != null) {
            routes.stop();
            routes = null;
        }
        if (repository != null) {
            repository.stop();
            repository = null;
        }
        if (photos != null) {
            photos.stop();
            photos = null;
        }
        if (airlineNames != null) {
            airlineNames.stop();
            airlineNames = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    public List<String> photoSources() {
        List<String> urls = new ArrayList<>();
        if (settings == null || !settings.photos) return urls;
        for (Card card : cards) {
            if (card.photo != null && !card.photo.sourceUrl.isEmpty()) {
                urls.add(card.flight.registration + ": " + card.photo.sourceUrl);
            }
        }
        return urls;
    }

    // ---------------------------------------------------------------- selection (side effects allowed)

    private double elapsedSeconds() {
        return received == 0 ? 0 : Math.max(0, (SystemClock.elapsedRealtime() - received) / 1000.0);
    }

    private void recompute() {
        if (settings == null || !running) return;
        List<Flight> visible;
        if (demo) {
            visible = Geo.nearest(all, settings.lat, settings.lon, settings.radiusKm, 0);
            resolvingDetails = false;
        } else {
            List<Flight> candidates = Geo.inRange(all, settings.lat, settings.lon, settings.radiusKm, elapsedSeconds());
            FlightSelection.Result selection = FlightSelection.select(candidates, this::resolveDetails);
            resolvingDetails = selection.pending;
            visible = selection.flights;
        }
        List<Card> next = new ArrayList<>(visible.size());
        for (Flight f : visible) next.add(card(f));
        cards = next;
        updateAccessibility();
    }

    private Card card(Flight f) {
        String code = LiveryDesign.fromCallsign(f.callsign);
        PhotoRepository.Photo photo = photos != null ? photos.get(f.hex, settings.photos, changed) : null;
        if (code.isEmpty() && photo != null) code = photo.operator;
        String airlineName = airlineNames != null ? airlineNames.get(code, changed) : AirlineNames.known(code);
        String country = airlineNames == null ? "" : airlineNames.country(code);
        RouteRepository.Result route = demo || routes == null ? null : routes.get(f.callsign, changed);
        String brandColor = AirlineLiveries.primary(code);
        int accent = Color.parseColor(brandColor == null ? LiveryDesign.primary(code) : brandColor);
        return new Card(f, code, airlineName, country, route, photo, accent);
    }

    private FlightSelection.State resolveDetails(Flight f, boolean allowLookup) {
        if (!FlightSelection.baseComplete(f) || airlineNames == null || routes == null) {
            return FlightSelection.State.UNAVAILABLE;
        }
        String code = LiveryDesign.fromCallsign(f.callsign);
        String airline = allowLookup ? airlineNames.get(code, changed) : airlineNames.peek(code);
        String country = airlineNames.country(code);
        if (!FlightSelection.known(airline) || !FlightSelection.known(country) || airline.equalsIgnoreCase(code)) {
            return airlineNames.loading(code) ? FlightSelection.State.PENDING : FlightSelection.State.UNAVAILABLE;
        }
        RouteRepository.Result route = allowLookup ? routes.get(f.callsign, changed) : routes.peek(f.callsign);
        if (FlightSelection.complete(f, airline, country, route.route)) return FlightSelection.State.COMPLETE;
        return route.loading ? FlightSelection.State.PENDING : FlightSelection.State.UNAVAILABLE;
    }

    /**
     * TalkBack re-announces on every content-description change, so update only when the set of flights changes or,
     * for moving aircraft, at most every 30 seconds.
     */
    private void updateAccessibility() {
        StringBuilder key = new StringBuilder();
        for (Card card : cards) {
            key.append(card.flight.hex).append(card.route != null && card.route.route != null ? "r" : "-");
        }
        long nowMs = SystemClock.elapsedRealtime();
        if (key.toString().equals(accessibilityKey) && nowMs - accessibilityAt < 30_000) return;
        accessibilityKey = key.toString();
        accessibilityAt = nowMs;
        Units u = settings.units;
        Context ctx = getContext();
        StringBuilder text = new StringBuilder(settings.name).append(". ").append(statusText()).append(". ");
        for (Card card : cards) {
            Flight f = card.flight;
            String who = card.airlineName.isEmpty() ? f.title() : card.airlineName + " " + f.title();
            String away = u.distanceText(Geo.distanceKm(settings.lat, settings.lon, f.lat, f.lon));
            text.append(
                ctx.getString(R.string.a11y_flight, who, away, u.altitude(f.altitudeFt), u.speed(f.speedKnots))
            );
            if (card.route != null && card.route.route != null) {
                FlightRoute r = card.route.route;
                text.append(' ').append(
                    ctx.getString(
                        R.string.a11y_route,
                        r.origin.city,
                        r.origin.code,
                        r.destination.city,
                        r.destination.code
                    )
                );
            }
            if (!card.emergency.isEmpty()) text.append(' ').append(card.emergency).append('.');
            text.append(' ');
        }
        setContentDescription(text.toString().trim());
    }

    private boolean expired() {
        return received != 0 && SystemClock.elapsedRealtime() - received > 60000;
    }

    private String statusText() {
        if (demo) return getContext().getString(R.string.status_demo);
        if (error != null || expired()) return getContext().getString(R.string.status_delayed);
        if (received == 0) return getContext().getString(R.string.status_connecting);
        return getContext().getString(R.string.status_live);
    }

    // ---------------------------------------------------------------- drawing (read-only)

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        c.drawColor(BG);
        if (settings == null) return;
        Context ctx = getContext();
        long elapsedMs = SystemClock.elapsedRealtime();
        float s = Math.min(getWidth() / 1920f, getHeight() / 1080f);
        c.save();
        c.translate((getWidth() - 1920 * s) / 2, (getHeight() - 1080 * s) / 2);
        c.scale(s, s);
        p.setShader(background);
        c.drawRect(-60, -60, 1980, 1140, p);
        p.setShader(null);
        // Whole-layout orbit (about ±22 px over 20 minutes) keeps the header and card edges off fixed pixels.
        float[] shift = Sky.burnInOffset(elapsedMs, 22);
        c.translate(shift[0], shift[1]);
        p.setColor(Color.rgb(27, 43, 51));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1);
        for (int i = 1; i < 5; i++) c.drawCircle(1450, 320, i * 280, p);
        p.setStyle(Paint.Style.FILL);

        Units u = settings.units;
        text(c, "N E A R S K Y", 64, 60, 22, MINT, bold);
        fit(c, settings.name, 64, 140, 64, 1350, INK, bold);
        String radius = String.format(Locale.US, "%.0f", u.distance(settings.radiusKm));
        String header = ctx.getString(R.string.header_radius, radius, u.distanceUnit().toUpperCase(Locale.US));
        text(c, header, 67, 184, 21, MUTED, regular);
        now.setTime(System.currentTimeMillis());
        textRight(c, clock.format(now), 1856, 100, 54, INK, mono);
        textRight(c, date.format(now), 1856, 140, 20, MUTED, regular);

        boolean expired = expired();
        boolean live = !demo && error == null && !expired && received != 0;
        boolean connecting = !demo && error == null && received == 0;
        int stateColor = live || connecting ? MINT : AMBER;
        List<Card> visible = cards;
        String statusLabel = ctx.getString(R.string.status_in_view, statusText(), visible.size());
        textRight(c, statusLabel, 1856, 184, 19, stateColor, bold);
        if (live) {
            p.setTypeface(bold);
            p.setTextSize(19);
            float dotX = 1856 - p.measureText(statusLabel) - 18;
            p.setColor(ALERT);
            p.setAlpha(elapsedMs % 1000 < 500 ? 255 : 55);
            c.drawCircle(dotX, 177, 5, p);
            p.setAlpha(255);
        }

        double elapsed = demo ? 0 : elapsedSeconds();
        for (int i = 0; i < 3; i++) {
            float left = cardLeft(i);
            if (i < visible.size()) drawFlight(c, visible.get(i), i, left, elapsed);
            else drawEmpty(c, i, left, emptyMessage(expired));
        }
        text(c, ctx.getString(R.string.footer_source), 148, 1008, 18, MUTED, regular);
        textRight(c, ctx.getString(R.string.footer_credit), 1856, 1008, 17, MUTED, regular);
        textRight(c, VERSION_LABEL, 1856, 1040, 15, MUTED, mono);
        if (demo || error != null) {
            text(c, ctx.getString(demo ? R.string.footer_demo : R.string.footer_error), 148, 1040, 16, MUTED, regular);
        }
        c.restore();

        if (settings.nightDim) {
            calendar.setTimeInMillis(System.currentTimeMillis());
            if (Sky.isNight(calendar.get(Calendar.HOUR_OF_DAY))) c.drawColor(Color.argb(120, 0, 0, 0));
        }
    }

    private String emptyMessage(boolean expired) {
        if (received == 0 && error == null) return getContext().getString(R.string.empty_listening);
        if (error != null || expired) return getContext().getString(R.string.empty_waiting);
        if (resolvingDetails) return getContext().getString(R.string.empty_checking);
        return getContext().getString(R.string.empty_none);
    }

    private void drawFlight(Canvas c, Card card, int rank, float x, double elapsedSeconds) {
        Context ctx = getContext();
        Flight f = card.flight;
        float top = CARD_TOP,
            bottom = CARD_BOTTOM,
            w = CARD_W;
        Units u = settings.units;

        // Smooth motion: project the last report forward along its track (capped at 30 s).
        double age = demo ? 0 : f.positionAgeSeconds + elapsedSeconds;
        double[] at = Sky.project(f.lat, f.lon, f.speedKnots, f.heading, age);
        double distance = Geo.distanceKm(settings.lat, settings.lon, at[0], at[1]);
        double bearing = Geo.bearing(settings.lat, settings.lon, at[0], at[1]);

        round(c, x, top, x + w, bottom, 24, Color.rgb(21, 32, 41));
        c.save();
        clip.reset();
        rect.set(x, top, x + w, bottom);
        clip.addRoundRect(rect, 24, 24, Path.Direction.CW);
        c.clipPath(clip);
        p.setShader(cardShaders[rank]);
        c.drawRect(x, top, x + w, IMAGE_BOTTOM, p);
        p.setShader(null);
        boolean isPhoto = settings.photos && card.photo != null && card.photo.bitmap != null;
        if (isPhoto) {
            Bitmap b = card.photo.bitmap;
            float scale = Math.max(w / b.getWidth(), 266f / b.getHeight());
            float bw = b.getWidth() * scale,
                bh = b.getHeight() * scale;
            c.save();
            c.clipRect(x, top, x + w, IMAGE_BOTTOM);
            rect.set(x + (w - bw) / 2, top + (266 - bh) / 2, x + (w + bw) / 2, top + (266 + bh) / 2);
            c.drawBitmap(b, null, rect, p);
            c.restore();
            p.setShader(photoFade);
            c.drawRect(x, 410, x + w, IMAGE_BOTTOM, p);
            p.setShader(null);
        } else {
            text(c, card.code.isEmpty() ? "NS" : card.code, x + 28, 422, 148, Color.argb(16, 255, 255, 255), bold);
            rect.set(x + 10, 267, x + w - 10, 461);
            liveries.draw(c, card.code, card.airlineName, rect);
        }
        round(c, x + 24, 246, x + 175, 284, 9, Color.argb(225, 8, 19, 26));
        String rankLabel =
            rank == 0 ? ctx.getString(R.string.rank_nearest) : ctx.getString(R.string.rank_nearby, rank + 1);
        text(c, rankLabel, x + 38, 272, 17, MINT, bold);
        // Top-right badge: an emergency squawk outranks a notable aircraft type.
        boolean emergency = !card.emergency.isEmpty();
        String badge = emergency ? "SQUAWK " + f.squawk + " · " + card.emergency : card.notable;
        if (!badge.isEmpty()) {
            p.setTextSize(16);
            p.setTypeface(bold);
            float bw = Math.min(w - 230, p.measureText(badge) + 28);
            round(c, x + w - 24 - bw, 246, x + w - 24, 284, 9, emergency ? ALERT : Color.argb(225, 8, 19, 26));
            fit(c, badge, x + w - 10 - bw, 271, 16, bw - 28, emergency ? Color.WHITE : AMBER, bold);
        }
        String countryLabel = card.country.isEmpty()
            ? ctx.getString(R.string.country_unknown)
            : card.country.toUpperCase(Locale.US);
        String routeLabel =
            card.route == null || card.route.route == null
                ? ctx.getString(R.string.route_unknown)
                : card.route.route.classification();
        p.setTextSize(14);
        p.setTypeface(regular);
        String tag = countryLabel + "  /  " + routeLabel;
        float tagX = x + w - 24 - Math.min(w - 48, p.measureText(tag));
        fit(c, tag, tagX, 475, 14, w - 48, Color.rgb(204, 218, 225), regular);
        if (isPhoto) textRight(c, ctx.getString(R.string.photo_credit), x + w - 24, 456, 12, INK, regular);
        c.restore();
        if (emergency) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setColor(ALERT);
            rect.set(x + 1.5f, top + 1.5f, x + w - 1.5f, bottom - 1.5f);
            c.drawRoundRect(rect, 23, 23, p);
            p.setStyle(Paint.Style.FILL);
        }

        p.setColor(card.accent);
        c.drawRect(x + 24, 511, x + 28, 549, p);
        fit(c, card.airlineName.isEmpty() ? f.title() : card.airlineName, x + 43, 544, 38, w - 70, INK, regular);
        String subtitle = (card.airlineName.isEmpty() ? "" : f.title() + "  ·  ") + card.model;
        fit(c, subtitle, x + 26, 590, 21, w - 52, MUTED, regular);
        drawRoute(c, x, card.route);

        String distanceValue = u.distanceValue(distance);
        text(c, distanceValue, x + 24, 735, 54, MINT, mono);
        p.setTextSize(54);
        p.setTypeface(mono);
        float numberWidth = p.measureText(distanceValue);
        text(c, u.distanceUnit(), x + 36 + numberWidth, 733, 25, MUTED, regular);
        textRight(c, lookHint(distance, f.altitudeFt, bearing), x + w - 26, 729, 19, INK, bold);
        p.setColor(Color.rgb(43, 58, 68));
        c.drawRect(x + 26, 762, x + w - 26, 763, p);

        metric(c, x + 26, 810, u.altitude(f.altitudeFt), altitudeLabel(f));
        String speedLabel = Double.isFinite(f.heading)
            ? ctx.getString(R.string.label_speed_heading, f.heading)
            : ctx.getString(R.string.label_speed);
        metric(c, x + 306, 810, u.speed(f.speedKnots), speedLabel);
        String registration = f.registration.isEmpty() ? "—" : f.registration;
        metric(c, x + 26, 891, registration, ctx.getString(R.string.label_registration));
        Sky.Approach pass = Sky.closestApproach(settings.lat, settings.lon, at[0], at[1], f.speedKnots, f.heading);
        String closest = ctx.getString(R.string.label_closest);
        if (pass == null) {
            metric(c, x + 306, 891, "—", closest);
        } else if (pass.receding) {
            metric(c, x + 306, 891, ctx.getString(R.string.closest_away), closest);
        } else {
            String where = Geo.compass(pass.bearingDeg);
            String label =
                pass.seconds > 3600
                    ? ctx.getString(R.string.closest_later, where)
                    : ctx.getString(R.string.closest_when, where, Units.duration(pass.seconds));
            metric(c, x + 306, 891, u.distanceText(pass.distanceKm), label);
        }
    }

    private String lookHint(double distanceKm, double altitudeFt, double bearing) {
        double elevation = Sky.elevationDeg(distanceKm, altitudeFt);
        String direction = Geo.compass(bearing);
        if (!Double.isFinite(elevation)) return direction;
        if (elevation >= 80) return getContext().getString(R.string.look_overhead);
        if (elevation < 3) return getContext().getString(R.string.look_low, direction);
        return getContext().getString(R.string.look_up, direction, elevation);
    }

    private String altitudeLabel(Flight f) {
        String label = getContext().getString(R.string.label_altitude);
        switch (Sky.trend(f.verticalRateFpm)) {
            case CLIMBING:
                return label + " · " + getContext().getString(R.string.trend_climbing);
            case DESCENDING:
                return label + " · " + getContext().getString(R.string.trend_descending);
            default:
                return label;
        }
    }

    private void drawRoute(Canvas c, float x, RouteRepository.Result result) {
        text(c, getContext().getString(R.string.label_origin), x + 26, 619, 13, MUTED, bold);
        text(c, getContext().getString(R.string.label_destination), x + 306, 619, 13, MUTED, bold);
        if (result != null && result.route != null) {
            FlightRoute route = result.route;
            fit(c, route.origin.code, x + 26, 655, 32, 218, INK, mono);
            centered(c, "→", x + 277, 653, 30, MINT, regular);
            fit(c, route.destination.code, x + 306, 655, 32, 244, INK, mono);
            fit(c, route.origin.city, x + 26, 682, 18, 228, MUTED, regular);
            fit(c, route.destination.city, x + 306, 682, 18, 244, MUTED, regular);
        } else {
            int message;
            if (demo) message = R.string.route_demo;
            else if (result != null && result.loading) message = R.string.route_loading;
            else message = R.string.route_unavailable;
            fit(c, getContext().getString(message), x + 26, 647, 23, 524, MUTED, regular);
        }
    }

    private void drawEmpty(Canvas c, int rank, float x, String message) {
        round(c, x, CARD_TOP, x + CARD_W, CARD_BOTTOM, 24, Color.rgb(17, 27, 36));
        text(c, String.format(Locale.US, "%02d", rank + 1), x + 28, 274, 19, MUTED, mono);
        p.setColor(Color.rgb(41, 59, 70));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1);
        c.drawCircle(x + 288, 460, 95, p);
        c.drawCircle(x + 288, 460, 130, p);
        c.drawLine(x + 130, 460, x + 446, 460, p);
        c.drawLine(x + 288, 303, x + 288, 617, p);
        p.setStyle(Paint.Style.FILL);
        centered(c, "+", x + 288, 471, 32, MINT, mono);
        fit(c, message, x + 28, 698, 28, 520, INK, regular);
        int hint = demo ? R.string.empty_hint_demo : R.string.empty_hint_live;
        text(c, getContext().getString(hint), x + 28, 742, 20, MUTED, regular);
        text(c, getContext().getString(R.string.empty_radius), x + 28, 776, 18, MUTED, regular);
    }

    private void metric(Canvas c, float x, float y, String value, String label) {
        fit(c, value, x, y, 29, 244, INK, mono);
        fit(c, label, x, y + 30, 14, 244, MUTED, regular);
    }

    private void round(Canvas c, float l, float t, float r, float b, float radius, int color) {
        p.setColor(color);
        c.drawRoundRect(l, t, r, b, radius, radius, p);
    }

    private void text(Canvas c, String s, float x, float y, float size, int color, Typeface type) {
        p.setColor(color);
        p.setTextSize(size);
        p.setTypeface(type);
        c.drawText(s, x, y, p);
    }

    private void textRight(Canvas c, String s, float x, float y, float size, int color, Typeface type) {
        p.setTextSize(size);
        p.setTypeface(type);
        text(c, s, x - p.measureText(s), y, size, color, type);
    }

    private void centered(Canvas c, String s, float x, float y, float size, int color, Typeface type) {
        p.setTextSize(size);
        p.setTypeface(type);
        text(c, s, x - p.measureText(s) / 2, y, size, color, type);
    }

    private void fit(Canvas c, String s, float x, float y, float size, float width, int color, Typeface type) {
        p.setTextSize(size);
        p.setTypeface(type);
        if (p.measureText(s) > width) {
            while (p.measureText(s + "…") > width && s.length() > 1) s = s.substring(0, s.length() - 1);
            s += "…";
        }
        text(c, s, x, y, size, color, type);
    }
}
