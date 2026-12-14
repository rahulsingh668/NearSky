package com.nearsky.tv;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import io.nayuki.qrcodegen.QrCode;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {

    private FlightView display;
    private LinearLayout controls;
    private boolean demo, resumed;
    private Button demoButton;
    private SettingsButton settingsButton;
    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private PhoneSetupServer phoneServer;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        demo = state == null ? getIntent().getBooleanExtra("demo", false) : state.getBoolean("demo");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow()
            .getDecorView()
            .setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                    View.SYSTEM_UI_FLAG_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            );
        FrameLayout root = new FrameLayout(this);
        display = new FlightView(this);
        root.addView(display, new FrameLayout.LayoutParams(-1, -1));
        settingsButton = SettingsButton.attach(root, this::showControls);
        controls = new LinearLayout(this);
        controls.setId(R.id.settings_panel);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(dp(24), dp(18), dp(24), dp(18));
        controls.setBackgroundColor(Color.rgb(13, 22, 29));
        TextView title = new TextView(this);
        title.setText(R.string.panel_title);
        title.setTextSize(20);
        title.setTextColor(Color.rgb(196, 229, 201));
        controls.addView(title);
        TextView hint = new TextView(this);
        hint.setText(R.string.panel_hint);
        hint.setTextSize(14);
        hint.setPadding(0, dp(6), 0, dp(12));
        controls.addView(hint);
        // Child index 2 must stay "Full-screen preview": the instrumentation test and focus logic rely on it.
        button(R.string.action_preview, this::showPreview);
        button(R.string.action_location, this::showLocation);
        button(R.string.action_phone, this::showPhoneSetup);
        button(R.string.action_display, this::showDisplayOptions);
        demoButton = button(demo ? R.string.action_live : R.string.action_demo, () -> {
            demo = !demo;
            demoButton.setText(demo ? R.string.action_live : R.string.action_demo);
            display.start(demo);
        });
        button(R.string.action_screensaver, this::openScreensaverSettings);
        button(R.string.action_sources, this::showSources);
        TextView back = new TextView(this);
        back.setText(R.string.panel_footer);
        back.setTextSize(12);
        back.setPadding(0, dp(12), 0, 0);
        controls.addView(back);
        FrameLayout.LayoutParams menuParams = new FrameLayout.LayoutParams(dp(320), -2, Gravity.CENTER);
        root.addView(controls, menuParams);
        setContentView(root);
        if (
            getIntent().getBooleanExtra("preview", false) && !getIntent().getBooleanExtra("open_settings", false)
        ) showPreview();
        else showControls();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.getBooleanExtra("open_settings", false)) {
            demo = false;
            demoButton.setText(R.string.action_demo);
            if (resumed) display.start(false);
            showControls();
        }
    }

    private void showControls() {
        controls.setVisibility(View.VISIBLE);
        settingsButton.setVisibility(View.GONE);
        controls.getChildAt(2).requestFocus();
    }

    private void showPreview() {
        controls.setVisibility(View.GONE);
        settingsButton.setVisibility(View.VISIBLE);
        settingsButton.requestFocus();
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    private Button button(int label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
        lp.topMargin = dp(4);
        controls.addView(b, lp);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        display.start(demo);
    }

    @Override
    protected void onPause() {
        resumed = false;
        display.stop();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopPhoneServer();
        background.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("demo", demo);
        super.onSaveInstanceState(state);
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent event) {
        if (code == KeyEvent.KEYCODE_BACK && controls.getVisibility() != View.VISIBLE) {
            showControls();
            return true;
        }
        if (code == KeyEvent.KEYCODE_MENU) {
            showControls();
            return true;
        }
        return super.onKeyDown(code, event);
    }

    private void restartDisplay() {
        if (resumed) display.start(demo);
    }

    // ------------------------------------------------------------------ location

    private EditText field(LinearLayout form, int label, String value, boolean numeric) {
        TextView caption = new TextView(this);
        caption.setText(label);
        caption.setTextSize(14);
        caption.setPadding(0, dp(10), 0, 0);
        form.addView(caption);
        EditText field = new EditText(this);
        field.setText(value);
        field.setSingleLine(true);
        field.setTextSize(18);
        field.setSelectAllOnFocus(true);
        field.setInputType(
            numeric
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS
        );
        field.setFilters(new InputFilter[] { new InputFilter.LengthFilter(numeric ? 16 : Settings.MAX_NAME) });
        field.setContentDescription(getString(label));
        form.addView(field, new LinearLayout.LayoutParams(-1, dp(52)));
        return field;
    }

    private Button formButton(LinearLayout form, int label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        form.addView(b);
        return b;
    }

    private void showLocation() {
        Settings s = Settings.load(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(16));
        scroll.addView(form);
        TextView help = new TextView(this);
        help.setText(R.string.location_help);
        help.setTextSize(14);
        form.addView(help);
        Button search = formButton(form, R.string.location_search);
        Button preset = formButton(form, R.string.location_presets);
        EditText name = field(form, R.string.location_name, s.name, false);
        EditText lat = field(form, R.string.location_lat, Double.toString(s.lat), true);
        EditText lon = field(form, R.string.location_lon, Double.toString(s.lon), true);
        EditText radius = field(form, R.string.location_radius, Double.toString(s.radiusKm), true);
        Switch photos = new Switch(this);
        photos.setText(R.string.location_photos);
        photos.setChecked(s.photos);
        photos.setPadding(0, dp(18), 0, dp(8));
        form.addView(photos);
        PlacePicked fill = (placeName, placeLat, placeLon) -> {
            name.setText(placeName);
            lat.setText(Double.toString(placeLat));
            lon.setText(Double.toString(placeLon));
        };
        search.setOnClickListener(v -> showPlaceSearch(fill));
        preset.setOnClickListener(v -> {
            String[] cities = {
                "Ghaziabad",
                "New Delhi",
                "Mumbai",
                "Bengaluru",
                "Chennai",
                "Kolkata",
                "Hyderabad",
                "London",
                "New York",
            };
            double[][] coordinates = {
                { 28.6692, 77.4538 },
                { 28.6139, 77.209 },
                { 19.076, 72.8777 },
                { 12.9716, 77.5946 },
                { 13.0827, 80.2707 },
                { 22.5726, 88.3639 },
                { 17.385, 78.4867 },
                { 51.5074, -.1278 },
                { 40.7128, -74.006 },
            };
            new AlertDialog.Builder(this)
                .setTitle(R.string.presets_title)
                .setItems(cities, (d, i) -> fill.picked(cities[i], coordinates[i][0], coordinates[i][1]))
                .setNegativeButton(R.string.cancel, null)
                .show();
        });
        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(R.string.location_title)
            .setView(scroll)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, null)
            .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    new Settings(
                        name.getText().toString(),
                        Double.parseDouble(lat.getText().toString().trim()),
                        Double.parseDouble(lon.getText().toString().trim()),
                        Double.parseDouble(radius.getText().toString().trim()),
                        photos.isChecked(),
                        s.units,
                        s.nightDim
                    ).save(this);
                    dialog.dismiss();
                    restartDisplay();
                } catch (IllegalArgumentException e) {
                    new AlertDialog.Builder(this)
                        .setTitle(R.string.location_invalid_title)
                        .setMessage(R.string.location_invalid)
                        .setPositiveButton(R.string.ok, null)
                        .show();
                }
            });
            search.requestFocus();
        });
        dialog.show();
        dialog.getWindow().setLayout(dp(560), -1);
    }

    private interface PlacePicked {
        void picked(String name, double lat, double lon);
    }

    private void showPlaceSearch(PlacePicked fill) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(8));
        EditText query = new EditText(this);
        query.setHint(R.string.search_hint);
        query.setSingleLine(true);
        query.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        query.setFilters(new InputFilter[] { new InputFilter.LengthFilter(60) });
        form.addView(query, new LinearLayout.LayoutParams(-1, dp(52)));
        TextView credit = new TextView(this);
        credit.setText(R.string.search_credit);
        credit.setTextSize(12);
        credit.setPadding(0, dp(8), 0, 0);
        form.addView(credit);
        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(R.string.search_title)
            .setView(form)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.search_action, null)
            .create();
        dialog.setOnShowListener(ignored -> {
            Button go = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            go.setOnClickListener(v -> {
                String q = query.getText().toString();
                if (q.trim().length() < 2) return;
                go.setEnabled(false);
                go.setText(R.string.search_working);
                background.execute(() -> {
                    List<PlaceSearch.Place> places = null;
                    try {
                        places = PlaceSearch.search(q);
                    } catch (Exception failed) {
                        // Shown below as "search unavailable".
                    }
                    List<PlaceSearch.Place> result = places;
                    runOnUiThread(() -> {
                        if (isFinishing() || !dialog.isShowing()) return;
                        go.setEnabled(true);
                        go.setText(R.string.search_action);
                        if (result == null) message(R.string.search_title, getString(R.string.search_failed));
                        else if (result.isEmpty()) message(R.string.search_title, getString(R.string.search_none));
                        else {
                            String[] labels = new String[result.size()];
                            for (int i = 0; i < labels.length; i++) labels[i] = result.get(i).label;
                            new AlertDialog.Builder(this)
                                .setTitle(R.string.search_results)
                                .setItems(labels, (d, i) -> {
                                    PlaceSearch.Place place = result.get(i);
                                    fill.picked(place.name, place.lat, place.lon);
                                    dialog.dismiss();
                                })
                                .setNegativeButton(R.string.cancel, null)
                                .show();
                        }
                    });
                });
            });
            query.requestFocus();
        });
        dialog.show();
    }

    private void message(int title, String text) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(text).setPositiveButton(R.string.ok, null).show();
    }

    // ------------------------------------------------------------------ display options

    private void showDisplayOptions() {
        Settings s = Settings.load(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(8));
        TextView unitsLabel = new TextView(this);
        unitsLabel.setText(R.string.display_units);
        unitsLabel.setTextSize(14);
        form.addView(unitsLabel);
        RadioGroup units = new RadioGroup(this);
        for (Units u : Units.values()) {
            RadioButton option = new RadioButton(this);
            option.setId(View.generateViewId());
            option.setText(u.label);
            option.setTag(u);
            units.addView(option);
            if (u == s.units) units.check(option.getId());
        }
        form.addView(units);
        Switch night = new Switch(this);
        night.setText(R.string.display_night);
        night.setChecked(s.nightDim);
        night.setPadding(0, dp(16), 0, dp(8));
        form.addView(night);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        new AlertDialog.Builder(this)
            .setTitle(R.string.display_title)
            .setView(scroll)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, (d, w) -> {
                View checked = units.findViewById(units.getCheckedRadioButtonId());
                Units chosen = checked == null ? s.units : (Units) checked.getTag();
                new Settings(s.name, s.lat, s.lon, s.radiusKm, s.photos, chosen, night.isChecked()).save(this);
                restartDisplay();
            })
            .show();
    }

    // ------------------------------------------------------------------ phone setup

    private void showPhoneSetup() {
        stopPhoneServer();
        String template;
        try (InputStream in = getAssets().open("phone-setup.html")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            template = out.toString("UTF-8");
        } catch (IOException e) {
            message(R.string.phone_title, getString(R.string.phone_failed));
            return;
        }
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setGravity(Gravity.CENTER_HORIZONTAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(8));
        TextView status = new TextView(this);
        status.setTextSize(15);
        status.setTextColor(Color.rgb(196, 229, 201));
        PhoneSetupServer server = new PhoneSetupServer(template, Settings.load(this), saved -> {
            saved.save(this);
            runOnUiThread(() -> {
                status.setText(getString(R.string.phone_saved, saved.name));
                restartDisplay();
            });
        });
        String url;
        try {
            url = server.start();
        } catch (IOException e) {
            server.stop();
            message(
                R.string.phone_title,
                getString(PhoneSetupServer.lanAddress() == null ? R.string.phone_no_network : R.string.phone_failed)
            );
            return;
        }
        phoneServer = server;
        TextView help = new TextView(this);
        help.setText(R.string.phone_help);
        help.setTextSize(14);
        form.addView(help);
        ImageView code = new ImageView(this);
        code.setImageBitmap(qr(url));
        code.setContentDescription(url);
        LinearLayout.LayoutParams codeLayout = new LinearLayout.LayoutParams(dp(200), dp(200));
        codeLayout.topMargin = dp(12);
        form.addView(code, codeLayout);
        TextView address = new TextView(this);
        address.setText(getString(R.string.phone_address, url));
        address.setTextSize(13);
        address.setPadding(0, dp(10), 0, dp(4));
        form.addView(address);
        form.addView(status);
        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(R.string.phone_title)
            .setView(form)
            .setPositiveButton(R.string.close, null)
            .create();
        dialog.setOnDismissListener(d -> stopPhoneServer());
        dialog.show();
    }

    private void stopPhoneServer() {
        if (phoneServer != null) {
            phoneServer.stop();
            phoneServer = null;
        }
    }

    /** Black-on-white QR code with the standard four-module quiet zone. */
    private static Bitmap qr(String text) {
        QrCode code = QrCode.encodeText(text, QrCode.Ecc.MEDIUM);
        int border = 4,
            scale = 8,
            size = (code.size + border * 2) * scale;
        int[] pixels = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean dark = code.getModule(x / scale - border, y / scale - border);
                pixels[y * size + x] = dark ? Color.BLACK : Color.WHITE;
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
    }

    // ------------------------------------------------------------------ system screens

    private void openScreensaverSettings() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_DREAM_SETTINGS));
        } catch (ActivityNotFoundException e) {
            message(R.string.screensaver_title, getString(R.string.screensaver_help));
        }
    }

    private void showSources() {
        String credits = getString(R.string.sources_body) + String.join("\n\n", display.photoSources());
        TextView text = new TextView(this);
        text.setAutoLinkMask(android.text.util.Linkify.WEB_URLS);
        text.setText(credits);
        text.setTextSize(16);
        text.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        text.setPadding(dp(24), dp(12), dp(24), dp(16));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        new AlertDialog.Builder(this)
            .setTitle(R.string.sources_title)
            .setView(scroll)
            .setPositiveButton(R.string.close, null)
            .show();
    }
}
