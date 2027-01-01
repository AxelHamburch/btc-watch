package app.btcwatch;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Queries an Esplora compatible server (Blockstream, mempool.space, own node). */
final class Api {
    /** Balance in satoshi and number of transactions, unconfirmed ones included. */
    static long[] fetch(String server, String address) throws IOException, JSONException {
        HttpURLConnection con = (HttpURLConnection) new URL(server + "/address/" + address).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(15000);
        try {
            if (con.getResponseCode() != 200) throw new IOException("HTTP " + con.getResponseCode());
            JSONObject o = new JSONObject(readText(con.getInputStream(), 65536));
            long balance = 0, count = 0;
            for (String key : new String[] {"chain_stats", "mempool_stats"}) {
                JSONObject s = o.getJSONObject(key);
                balance += s.getLong("funded_txo_sum") - s.getLong("spent_txo_sum");
                count += s.getLong("tx_count");
            }
            return new long[] {balance, count};
        } finally {
            con.disconnect();
        }
    }

    /** Reads UTF-8 text up to a size limit and closes the stream. */
    static String readText(InputStream source, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = source) {
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > limit) throw new IOException("> " + limit / 1024 + " KB");
            }
        }
        return out.toString("UTF-8");
    }
}
