package com.nearsky.tv;

import static org.junit.Assert.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;

public class PhoneSetupServerTest {

    private final Settings base = new Settings("Home", 28.6, 77.4, 50, false, Units.METRIC, true);

    @Test
    public void parsesUrlEncodedForms() {
        Map<String, String> form = PhoneSetupServer.parseForm(
            "name=Raj+Nagar%20Ext%C3%A9&lat=28.7&lon=77.4&radius=30&junk"
        );
        assertEquals("Raj Nagar Exté", form.get("name"));
        assertEquals("28.7", form.get("lat"));
        assertFalse(form.containsKey("junk"));
    }

    @Test
    public void validatesThroughSettings() {
        Map<String, String> form = PhoneSetupServer.parseForm("name=Flat&lat=28.66&lon=77.45&radius=20");
        Settings s = PhoneSetupServer.fromForm(form, base);
        assertEquals("Flat", s.name);
        assertEquals(20, s.radiusKm, 0);
        assertEquals(Units.METRIC, s.units);
        assertThrows(IllegalArgumentException.class, () ->
            PhoneSetupServer.fromForm(PhoneSetupServer.parseForm("name=Flat&lat=abc&lon=77&radius=20"), base)
        );
        assertThrows(IllegalArgumentException.class, () ->
            PhoneSetupServer.fromForm(PhoneSetupServer.parseForm("name=Flat&lat=28&lon=77&radius=500"), base)
        );
        assertThrows(IllegalArgumentException.class, () -> PhoneSetupServer.fromForm(new HashMap<>(), base));
    }

    @Test
    public void settingsJsonCannotCloseTheScriptTag() {
        Settings sneaky = base.withLocation("</script><b>", 1, 1, 10);
        String json = PhoneSetupServer.settingsJson(sneaky);
        assertFalse(json.contains("</"));
        assertTrue(json.contains("\"radius\":10"));
    }

    @Test
    public void servesPageAndSavesOverHttp() throws Exception {
        AtomicReference<Settings> saved = new AtomicReference<>();
        PhoneSetupServer server = new PhoneSetupServer(
            "<script>const s=__NEARSKY_SETTINGS__;</script>",
            base,
            saved::set
        );
        String url = server.start("127.0.0.1");
        try {
            String page = request("GET", url, null, 200);
            assertTrue(page.contains("\"name\":\"Home\""));
            request("GET", url.substring(0, url.lastIndexOf('/')) + "/wrongtoken", null, 404);
            String reply = request("POST", url + "/save", "name=Balcony&lat=28.67&lon=77.46&radius=15", 200);
            assertTrue(reply.contains("\"ok\":true"));
            assertEquals("Balcony", saved.get().name);
            request("POST", url + "/save", "name=Balcony&lat=99&lon=77.46&radius=15", 400);
        } finally {
            server.stop();
        }
    }

    private static String request(String method, String address, String body, int expected) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection(Proxy.NO_PROXY);
        c.setRequestMethod(method);
        c.setConnectTimeout(3000);
        c.setReadTimeout(3000);
        if (body != null) {
            c.setDoOutput(true);
            c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
        }
        assertEquals(expected, c.getResponseCode());
        InputStream in = c.getResponseCode() < 400 ? c.getInputStream() : c.getErrorStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int n;
        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
        c.disconnect();
        return out.toString("UTF-8");
    }
}
