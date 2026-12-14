package com.nearsky.tv;

import java.util.*;

/** Verified offline names; exact-code API lookups extend this small seed catalogue. */
public final class AirlineNames {

    private AirlineNames() {}

    private static final Map<String, String> KNOWN;

    static {
        Map<String, String> names = new HashMap<>();
        names.put("AAL", "American Airlines");
        names.put("AAR", "Asiana Airlines");
        names.put("AAY", "Allegiant Air");
        names.put("ACA", "Air Canada");
        names.put("AEA", "Air Europa");
        names.put("AEE", "Aegean Airlines");
        names.put("AFL", "Aeroflot");
        names.put("AFR", "Air France");
        names.put("AIC", "Air India");
        names.put("AKJ", "Akasa Air");
        names.put("ALK", "SriLankan Airlines");
        names.put("AMX", "Aeromexico");
        names.put("ANA", "All Nippon Airways");
        names.put("ANZ", "Air New Zealand");
        names.put("ASA", "Alaska Airlines");
        names.put("AUA", "Austrian Airlines");
        names.put("AVA", "Avianca");
        names.put("AXB", "Air India Express");
        names.put("AXM", "AirAsia");
        names.put("AZU", "Azul Brazilian Airlines");
        names.put("BAW", "British Airways");
        names.put("BEL", "Brussels Airlines");
        names.put("CCA", "Air China");
        names.put("CEB", "Cebu Pacific");
        names.put("CES", "China Eastern Airlines");
        names.put("CFG", "Condor");
        names.put("CHH", "Hainan Airlines");
        names.put("CMP", "Copa Airlines");
        names.put("CPA", "Cathay Pacific");
        names.put("CSN", "China Southern Airlines");
        names.put("DAL", "Delta Air Lines");
        names.put("DLH", "Lufthansa");
        names.put("EIN", "Aer Lingus");
        names.put("ELY", "EL AL");
        names.put("ETD", "Etihad Airways");
        names.put("ETH", "Ethiopian Airlines");
        names.put("EWG", "Eurowings");
        names.put("EZY", "easyJet");
        names.put("FDB", "flydubai");
        names.put("FDX", "FedEx Express");
        names.put("FFT", "Frontier Airlines");
        names.put("FIN", "Finnair");
        names.put("FJI", "Fiji Airways");
        names.put("GFA", "Gulf Air");
        names.put("GIA", "Garuda Indonesia");
        names.put("GLO", "GOL Linhas Aereas");
        names.put("HVN", "Vietnam Airlines");
        names.put("IBE", "Iberia");
        names.put("IGO", "IndiGo");
        names.put("ITY", "ITA Airways");
        names.put("JAL", "Japan Airlines");
        names.put("JBU", "JetBlue");
        names.put("JST", "Jetstar");
        names.put("KAC", "Kuwait Airways");
        names.put("KAL", "Korean Air");
        names.put("KLM", "KLM");
        names.put("KQA", "Kenya Airways");
        names.put("LAN", "LATAM Airlines");
        names.put("LOT", "LOT Polish Airlines");
        names.put("MAS", "Malaysia Airlines");
        names.put("MEA", "Middle East Airlines");
        names.put("MSR", "EgyptAir");
        names.put("NAX", "Norwegian");
        names.put("OMA", "Oman Air");
        names.put("PAL", "Philippine Airlines");
        names.put("PGT", "Pegasus Airlines");
        names.put("QFA", "Qantas");
        names.put("QTR", "Qatar Airways");
        names.put("RAM", "Royal Air Maroc");
        names.put("RJA", "Royal Jordanian");
        names.put("RYR", "Ryanair");
        names.put("SAA", "South African Airways");
        names.put("SAS", "SAS");
        names.put("SEJ", "SpiceJet");
        names.put("SIA", "Singapore Airlines");
        names.put("SVA", "Saudia");
        names.put("SWA", "Southwest Airlines");
        names.put("SWR", "SWISS");
        names.put("TAP", "TAP Air Portugal");
        names.put("TGW", "Scoot");
        names.put("THA", "Thai Airways");
        names.put("THY", "Turkish Airlines");
        names.put("TRA", "Transavia");
        names.put("UAE", "Emirates");
        names.put("UAL", "United Airlines");
        names.put("UPS", "UPS");
        names.put("VIR", "Virgin Atlantic");
        names.put("VLG", "Vueling");
        names.put("VOI", "Volaris");
        names.put("VOZ", "Virgin Australia");
        names.put("WJA", "WestJet");
        KNOWN = Collections.unmodifiableMap(names);
    }

    public static String known(String code) {
        return KNOWN.getOrDefault(LiveryDesign.normalized(code), "");
    }

    public static String clean(String value) {
        if (value == null) return "";
        StringBuilder result = new StringBuilder();
        value
            .codePoints()
            .filter(
                c ->
                    c >= 32 &&
                    !Character.isISOControl(c) &&
                    Character.getType(c) != Character.FORMAT &&
                    !(c >= 0xD800 && c <= 0xDFFF) &&
                    c != 0xFFFE &&
                    c != 0xFFFF
            )
            .limit(80)
            .forEach(result::appendCodePoint);
        String name = result.toString().trim().replaceAll("\\s+", " ");
        return name.equalsIgnoreCase("null") ? "" : name;
    }

    public static String display(String code, String providerName) {
        String name = clean(providerName);
        if (name.isEmpty()) return "";
        // Match the public brand spelling on the carriers' official websites.
        if (code.equals("IGO")) return "IndiGo";
        if (code.equals("SEJ")) return "SpiceJet";
        return name;
    }
}
