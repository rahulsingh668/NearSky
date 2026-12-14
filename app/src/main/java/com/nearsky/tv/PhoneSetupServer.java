package com.nearsky.tv;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A tiny, short-lived LAN web server for setting the location from a phone. It serves one page and accepts one
 * kind of POST, both under a random path token shown only in the on-screen QR code, so other devices on the network
 * cannot change settings by guessing the address. It stops when the setup window closes or after 15 minutes.
 */
final class PhoneSetupServer {

    interface Listener {
        /** Called on the server thread with validated settings; the caller saves and hops to the main thread. */
        void onSave(Settings settings);
    }

    static final int PREFERRED_PORT = 8737;
    private static final int MAX_HEADER = 8 * 1024,
        MAX_BODY = 2 * 1024;
    private static final long LIFETIME_MS = 15 * 60 * 1000;

    private final String page;
    private final Settings base;
    private final Listener listener;
    private final String token = newToken();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile ServerSocket socket;
    private volatile boolean stopped;
    private long startedAt;

    PhoneSetupServer(String pageTemplate, Settings base, Listener listener) {
        this.page = pageTemplate.replace("__NEARSKY_SETTINGS__", settingsJson(base));
        this.base = base;
        this.listener = listener;
    }

    /** Starts listening and returns the URL to show, or throws when the TV has no LAN address. */
    String start() throws IOException {
        return start(lanAddress());
    }

    String start(String host) throws IOException {
        if (host == null) throw new IOException("No local network address");
        ServerSocket server;
        try {
            server = new ServerSocket(PREFERRED_PORT, 8);
        } catch (IOException busy) {
            server = new ServerSocket(0, 8);
        }
        socket = server;
        startedAt = System.currentTimeMillis();
        worker.execute(this::loop);
        return "http://" + host + ":" + server.getLocalPort() + "/" + token;
    }

    void stop() {
        stopped = true;
        ServerSocket s = socket;
        if (s != null) try {
            s.close();
        } catch (IOException ignored) {}
        worker.shutdownNow();
    }

    private void loop() {
        while (!stopped) {
            if (System.currentTimeMillis() - startedAt > LIFETIME_MS) {
                stop();
                return;
            }
            try (Socket client = socket.accept()) {
                client.setSoTimeout(10_000);
                handle(client);
            } catch (IOException e) {
                if (stopped) return;
            } catch (RuntimeException ignored) {
                // One bad request must not end setup.
            }
        }
    }

    private void handle(Socket client) throws IOException {
        InputStream in = new BufferedInputStream(client.getInputStream());
        String head = readHead(in);
        String[] lines = head.split("\r\n");
        String[] request = lines[0].split(" ");
        if (request.length < 2) {
            respond(client, 400, "text/plain", "Bad request");
            return;
        }
        String method = request[0],
            path = request[1];
        int length = 0;
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase("content-length")) {
                length = Integer.parseInt(line.substring(colon + 1).trim());
            }
        }
        String root = "/" + token;
        if (method.equals("GET") && (path.equals(root) || path.equals(root + "/"))) {
            respond(client, 200, "text/html; charset=utf-8", page);
        } else if (method.equals("POST") && path.equals(root + "/save")) {
            if (length < 0 || length > MAX_BODY) {
                respond(client, 413, "application/json", "{\"ok\":false,\"error\":\"Request too large\"}");
                return;
            }
            byte[] body = new byte[length];
            int read = 0;
            while (read < length) {
                int n = in.read(body, read, length - read);
                if (n < 0) break;
                read += n;
            }
            try {
                Settings saved = fromForm(parseForm(new String(body, 0, read, StandardCharsets.UTF_8)), base);
                listener.onSave(saved);
                JSONObject ok = new JSONObject().put("ok", true).put("name", saved.name);
                respond(client, 200, "application/json", ok.toString());
            } catch (IllegalArgumentException | JSONException invalid) {
                respond(
                    client,
                    400,
                    "application/json",
                    "{\"ok\":false,\"error\":\"Use a name up to 40 characters, valid coordinates and a radius of 1–200 km.\"}"
                );
            }
        } else {
            respond(client, 404, "text/plain", "Not found");
        }
    }

    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int state = 0;
        while (state < 4) {
            int b = in.read();
            if (b < 0) break;
            out.write(b);
            if (out.size() > MAX_HEADER) throw new IOException("Header too large");
            state =
                (b == '\r' && (state == 0 || state == 2)) || (b == '\n' && (state == 1 || state == 3)) ? state + 1 : 0;
        }
        return out.toString("ISO-8859-1");
    }

    private static void respond(Socket client, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String reason =
            status == 200 ? "OK" : status == 404 ? "Not Found" : status == 413 ? "Payload Too Large" : "Bad Request";
        String head =
            "HTTP/1.1 " +
            status +
            " " +
            reason +
            "\r\nContent-Type: " +
            type +
            "\r\nContent-Length: " +
            bytes.length +
            "\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n";
        OutputStream out = client.getOutputStream();
        out.write(head.getBytes(StandardCharsets.ISO_8859_1));
        out.write(bytes);
        out.flush();
    }

    // ------------------------------------------------------------------ pure helpers (unit-tested)

    static Map<String, String> parseForm(String body) {
        Map<String, String> values = new HashMap<>();
        for (String pair : body.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            try {
                values.put(
                    URLDecoder.decode(pair.substring(0, eq), "UTF-8"),
                    URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                );
            } catch (UnsupportedEncodingException | IllegalArgumentException ignored) {}
        }
        return values;
    }

    /** Validates through the Settings constructor; keeps the existing display preferences. */
    static Settings fromForm(Map<String, String> form, Settings base) {
        String name = form.getOrDefault("name", "");
        try {
            return base.withLocation(
                name,
                Double.parseDouble(form.getOrDefault("lat", "").trim()),
                Double.parseDouble(form.getOrDefault("lon", "").trim()),
                Double.parseDouble(form.getOrDefault("radius", "").trim())
            );
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Numbers required", e);
        }
    }

    static String settingsJson(Settings s) {
        try {
            String json = new JSONObject()
                .put("name", s.name)
                .put("lat", s.lat)
                .put("lon", s.lon)
                .put("radius", s.radiusKm)
                .toString();
            // Inlined into a <script> block: never allow the name to close it.
            return json.replace("</", "<\\/");
        } catch (JSONException e) {
            return "{\"name\":\"\",\"lat\":0,\"lon\":0,\"radius\":50}";
        }
    }

    private static String newToken() {
        String alphabet = "abcdefghijkmnpqrstuvwxyz23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < 10; i++) out.append(alphabet.charAt(random.nextInt(alphabet.length())));
        return out.toString();
    }

    /** First up, non-loopback, site-local IPv4 address (Wi-Fi or Ethernet). */
    static String lanAddress() {
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nic.isUp() || nic.isLoopback() || nic.isVirtual()) continue;
                for (InetAddress address : Collections.list(nic.getInetAddresses())) {
                    if (
                        address instanceof Inet4Address && address.isSiteLocalAddress()
                    ) return address.getHostAddress();
                }
            }
        } catch (SocketException ignored) {}
        return null;
    }
}
