package app.btcwatch;

import java.math.BigInteger;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Collator;
import java.util.Arrays;
import java.util.Locale;

/** Pure Java without Android classes, so it can be tested on the PC. */
final class Logic {
    private static final String BASE58 = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    private static final String BECH32 = "qpzry9x8gf2tvdw0s3jn54khce6mua7l";

    static final String BLOCKSTREAM = "https://blockstream.info/api";
    static final String MEMPOOL = "https://mempool.space/api";

    /** Returns the normalized mainnet address, or null if it is invalid. */
    static String normalize(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (s.regionMatches(true, 0, "bitcoin:", 0, 8)) s = s.substring(8);
        int q = s.indexOf('?');
        if (q >= 0) s = s.substring(0, q);
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.startsWith("bc1")) {
            // mixed case is forbidden by BIP173
            if (!s.equals(lower) && !s.equals(s.toUpperCase(Locale.ROOT))) return null;
            return validBech32(lower) ? lower : null;
        }
        return validBase58(s) ? s : null;
    }

    private static boolean validBase58(String s) {
        if (s.length() < 26 || s.length() > 35) return false;
        BigInteger n = BigInteger.ZERO;
        for (char c : s.toCharArray()) {
            int d = BASE58.indexOf(c);
            if (d < 0) return false;
            n = n.multiply(BigInteger.valueOf(58)).add(BigInteger.valueOf(d));
        }
        byte[] raw = n.toByteArray();
        if (raw.length > 1 && raw[0] == 0) raw = Arrays.copyOfRange(raw, 1, raw.length);
        int zeros = 0;
        while (zeros < s.length() && s.charAt(zeros) == '1') zeros++;
        byte[] data = new byte[25];
        int len = n.signum() == 0 ? 0 : raw.length;
        if (zeros + len != 25) return false;
        System.arraycopy(raw, 0, data, zeros, len);
        if (data[0] != 0 && data[0] != 5) return false;
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] hash = sha.digest(sha.digest(Arrays.copyOf(data, 21)));
            return Arrays.equals(Arrays.copyOf(hash, 4), Arrays.copyOfRange(data, 21, 25));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean validBech32(String s) {
        if (s.length() < 14 || s.length() > 74) return false;
        int[] values = new int[s.length() - 3];
        for (int i = 3; i < s.length(); i++) {
            values[i - 3] = BECH32.indexOf(s.charAt(i));
            if (values[i - 3] < 0) return false;
        }
        int chk = 1;
        for (int v : new int[] {'b' >> 5, 'c' >> 5, 0, 'b' & 31, 'c' & 31}) chk = polymod(chk, v);
        for (int v : values) chk = polymod(chk, v);
        int version = values[0];
        // witness program: 5-bit groups between version and 6 checksum chars
        int bits = (values.length - 7) * 5;
        int bytes = bits / 8, pad = bits % 8;
        if (version > 16 || pad >= 5 || bytes < 2 || bytes > 40) return false;
        if (pad > 0 && (values[values.length - 7] & ((1 << pad) - 1)) != 0) return false;
        if (version == 0) return chk == 1 && (bytes == 20 || bytes == 32);
        return chk == 0x2bc830a3;
    }

    private static int polymod(int chk, int v) {
        int[] gen = {0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3};
        int top = chk >>> 25;
        chk = ((chk & 0x1ffffff) << 5) ^ v;
        for (int i = 0; i < 5; i++) if (((top >>> i) & 1) != 0) chk ^= gen[i];
        return chk;
    }

    /** Alphabetical order by German rules: case does not matter, umlauts sort next to their base letter. */
    static int compareLabels(String a, String b) {
        return Collator.getInstance(Locale.GERMAN).compare(a, b);
    }

    /** Label to use when the user gave none. */
    static String labelOrDefault(String label, String address) {
        String s = label.trim();
        return s.isEmpty() ? address.substring(0, 10) + "…" : s;
    }

    static String btc(long sats, String separator) {
        long a = Math.abs(sats);
        return String.format(Locale.ROOT, "%s%d%s%08d BTC", sats < 0 ? "-" : "",
                a / 100_000_000L, separator, a % 100_000_000L);
    }

    /** Index in a btc() text where the leading zeros end; for a zero amount that is the last digit. */
    static int significantStart(String btc) {
        int last = btc.indexOf(' ') - 1;
        for (int i = 0; i < last; i++) if (btc.charAt(i) >= '1' && btc.charAt(i) <= '9') return i;
        return last;
    }

    /** Web page of an address on the chosen server; the API lives under /api of the same site. */
    static String explorerUrl(String server, String address) {
        String site = server.endsWith("/api") ? server.substring(0, server.length() - 4) : server;
        return site + "/address/" + address;
    }

    /** https everywhere; plain http only for hosts in the home network or Tailscale. */
    static String normalizeServer(String input) {
        String s = input.trim();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        try {
            URI u = new URI(s);
            String host = u.getHost();
            if (host == null || u.getQuery() != null || u.getFragment() != null) return null;
            if ("https".equals(u.getScheme())) return s;
            if (!"http".equals(u.getScheme())) return null;
            boolean local = host.equals("localhost") || host.endsWith(".local")
                    || host.matches("(10|127)(\\.\\d{1,3}){3}")
                    || host.matches("192\\.168(\\.\\d{1,3}){2}")
                    || host.matches("172\\.(1[6-9]|2\\d|3[01])(\\.\\d{1,3}){2}")
                    // Tailscale / CGNAT range
                    || host.matches("100\\.(6[4-9]|[7-9]\\d|1[01]\\d|12[0-7])(\\.\\d{1,3}){2}");
            return local ? s : null;
        } catch (java.net.URISyntaxException e) {
            return null;
        }
    }
}
