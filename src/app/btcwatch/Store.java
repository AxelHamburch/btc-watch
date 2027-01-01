package app.btcwatch;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Address list, kept in the app's private preferences. */
final class Store {
    static final class Entry {
        String label, address, error = "";
        long balance, txCount;
        long checkedAt;   // 0 until the first successful query
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("store", Context.MODE_PRIVATE);
    }

    static String server(Context c) { return prefs(c).getString("server", Logic.BLOCKSTREAM); }

    static void setServer(Context c, String url) { prefs(c).edit().putString("server", url).apply(); }

    /** "en", "de" or empty for the language of the device. */
    static String language(Context c) { return prefs(c).getString("language", ""); }

    static void setLanguage(Context c, String code) { prefs(c).edit().putString("language", code).apply(); }

    static synchronized List<Entry> load(Context c) {
        List<Entry> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("entries", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Entry e = new Entry();
                e.label = o.getString("label");
                e.address = o.getString("address");
                e.error = o.optString("error");
                e.balance = o.optLong("balance");
                e.txCount = o.optLong("txCount");
                e.checkedAt = o.optLong("checkedAt");
                list.add(e);
            }
        } catch (JSONException ex) {
            throw new IllegalStateException(ex);
        }
        list.sort((x, y) -> Logic.compareLabels(x.label, y.label));
        return list;
    }

    private static void save(Context c, List<Entry> list) {
        JSONArray a = new JSONArray();
        try {
            for (Entry e : list) {
                a.put(new JSONObject().put("label", e.label).put("address", e.address)
                        .put("error", e.error).put("balance", e.balance)
                        .put("txCount", e.txCount).put("checkedAt", e.checkedAt));
            }
        } catch (JSONException ex) {
            throw new IllegalStateException(ex);
        }
        prefs(c).edit().putString("entries", a.toString()).apply();
    }

    static synchronized boolean add(Context c, String label, String address) {
        List<Entry> list = load(c);
        for (Entry e : list) if (e.address.equals(address)) return false;
        Entry e = new Entry();
        e.label = label;
        e.address = address;
        list.add(e);
        save(c, list);
        return true;
    }

    static synchronized void remove(Context c, String address) {
        List<Entry> list = load(c);
        list.removeIf(e -> e.address.equals(address));
        save(c, list);
    }

    static synchronized void rename(Context c, String address, String label) {
        List<Entry> list = load(c);
        for (Entry e : list) if (e.address.equals(address)) e.label = label;
        save(c, list);
    }

    /** All addresses with their labels as JSON, without balances. */
    static String exportJson(Context c) throws JSONException {
        JSONArray a = new JSONArray();
        for (Entry e : load(c)) a.put(new JSONObject().put("label", e.label).put("address", e.address));
        return a.toString(2);
    }

    /**
     * Merges exported JSON: known addresses get the imported label, unknown ones are added, nothing is removed.
     * Returns the number of added, known and invalid entries.
     */
    static synchronized int[] importJson(Context c, String json) throws JSONException {
        // some editors put a byte order mark in front
        JSONArray a = new JSONArray(json.startsWith("\uFEFF") ? json.substring(1) : json);
        List<Entry> list = load(c);
        Map<String, Entry> byAddress = new HashMap<>();
        for (Entry e : list) byAddress.put(e.address, e);
        int[] count = new int[3];
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            String address = o == null ? null : Logic.normalize(o.optString("address"));
            if (address == null) {
                count[2]++;
                continue;
            }
            Entry e = byAddress.get(address);
            count[e == null ? 0 : 1]++;
            if (e == null) {
                e = new Entry();
                e.address = address;
                list.add(e);
                byAddress.put(address, e);
            }
            e.label = Logic.labelOrDefault(o.optString("label"), address);
        }
        save(c, list);
        return count;
    }

    /** Stores a query result (null on error); ignores addresses deleted meanwhile. */
    static synchronized void update(Context c, String address, long[] result, String error) {
        List<Entry> list = load(c);
        for (Entry e : list) {
            if (!e.address.equals(address)) continue;
            e.error = error;
            if (result != null) {
                e.balance = result[0];
                e.txCount = result[1];
                e.checkedAt = System.currentTimeMillis();
            }
        }
        save(c, list);
    }
}
