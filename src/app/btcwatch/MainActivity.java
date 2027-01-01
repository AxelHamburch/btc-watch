package app.btcwatch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateFormat;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.IOException;
import java.util.Date;
import java.util.List;

public class MainActivity extends Activity {
    private ArrayAdapter<Store.Entry> adapter;
    private TextView empty;
    private Button refreshButton;
    private static boolean queriedSinceStart;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = column(12);
        root.setFitsSystemWindows(true);

        TextView title = new TextView(this);
        title.setText("btc-watch");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(getColor(R.color.orange));
        title.setPadding(dp(4), dp(4), 0, dp(8));
        root.addView(title);

        LinearLayout bar = new LinearLayout(this);
        bar.addView(button("Hinzufügen", v -> addDialog()), weight());
        refreshButton = button("Aktualisieren", v -> refresh());
        bar.addView(refreshButton, weight());
        bar.addView(button("Server", v -> serverDialog()), weight());
        root.addView(bar);

        empty = new TextView(this);
        empty.setText("Noch keine Adresse hinterlegt.");
        empty.setPadding(0, dp(24), 0, 0);
        root.addView(empty);

        adapter = new ArrayAdapter<Store.Entry>(this, android.R.layout.simple_list_item_2, android.R.id.text1) {
            @Override
            public View getView(int pos, View reuse, ViewGroup parent) {
                View v = super.getView(pos, reuse, parent);
                Store.Entry e = getItem(pos);
                ((TextView) v.findViewById(android.R.id.text1)).setText(
                        e.label + "\n" + (e.checkedAt == 0 ? "noch nicht abgefragt" : Logic.btc(e.balance)));
                ((TextView) v.findViewById(android.R.id.text2)).setText(statusLine(e));
                return v;
            }
        };
        ListView list = new ListView(this);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> detailDialog(adapter.getItem(pos)));
        root.addView(list);
        setContentView(root);

        show();
        // one query per app start, everything else via the button
        if (!queriedSinceStart) {
            queriedSinceStart = true;
            refresh();
        }
    }

    private void show() {
        List<Store.Entry> entries = Store.load(this);
        adapter.clear();
        adapter.addAll(entries);
        empty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String statusLine(Store.Entry e) {
        StringBuilder s = new StringBuilder(e.address);
        if (e.checkedAt != 0) {
            s.append("\n").append(e.txCount).append(" Transaktionen · Stand ")
                    .append(DateFormat.format("dd.MM. HH:mm", new Date(e.checkedAt)));
        }
        if (!e.error.isEmpty()) s.append("\n").append(e.error);
        return s.toString();
    }

    private void refresh() {
        refreshButton.setEnabled(false);
        Context app = getApplicationContext();
        String server = Store.server(this);
        List<Store.Entry> entries = Store.load(this);
        new Thread(() -> {
            for (Store.Entry e : entries) {
                try {
                    Store.update(app, e.address, Api.fetch(server, e.address), "");
                } catch (IOException | JSONException ex) {
                    Store.update(app, e.address, null, "Abfrage fehlgeschlagen: " + ex.getMessage());
                }
                runOnUiThread(this::show);
            }
            runOnUiThread(() -> refreshButton.setEnabled(true));
        }).start();
    }

    private void addDialog() {
        LinearLayout box = column(20);
        EditText label = field("Bezeichnung", "");
        EditText address = field("Bitcoin-Adresse", "");
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        box.addView(label);
        box.addView(address);
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Adresse hinzufügen").setView(box)
                .setPositiveButton("Speichern", null).setNegativeButton("Abbrechen", null).show();
        // own listener, so the dialog stays open on invalid input
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String a = Logic.normalize(address.getText().toString());
            if (a == null) {
                address.setError("Keine gültige Bitcoin-Adresse");
                return;
            }
            String name = label.getText().toString().trim();
            if (!Store.add(this, name.isEmpty() ? a.substring(0, 10) + "…" : name, a)) {
                address.setError("Schon vorhanden");
                return;
            }
            d.dismiss();
            show();
        });
    }

    private void detailDialog(Store.Entry e) {
        LinearLayout box = column(20);
        EditText label = field("Bezeichnung", e.label);
        box.addView(label);
        TextView address = new TextView(this);
        address.setText(e.address);
        address.setTextIsSelectable(true);
        box.addView(address);
        box.addView(button("Adresse kopieren", v -> {
            getSystemService(ClipboardManager.class)
                    .setPrimaryClip(ClipData.newPlainText("Adresse", e.address));
            Toast.makeText(this, "Kopiert", Toast.LENGTH_SHORT).show();
        }));
        box.addView(button("Öffnen in Explorer", v -> {
            Uri page = Uri.parse(Logic.explorerUrl(Store.server(this), e.address));
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, page));
            } catch (ActivityNotFoundException ex) {
                Toast.makeText(this, "Kein Browser gefunden", Toast.LENGTH_SHORT).show();
            }
        }));
        new AlertDialog.Builder(this).setView(box)
                .setPositiveButton("Speichern", (d, w) -> {
                    String name = label.getText().toString().trim();
                    if (!name.isEmpty()) Store.rename(this, e.address, name);
                    show();
                })
                .setNegativeButton("Abbrechen", null)
                .setNeutralButton("Löschen", (d, w) -> new AlertDialog.Builder(this)
                        .setMessage("\"" + e.label + "\" wirklich löschen?")
                        .setPositiveButton("Löschen", (d2, w2) -> {
                            Store.remove(this, e.address);
                            show();
                        })
                        .setNegativeButton("Abbrechen", null).show())
                .show();
    }

    private void serverDialog() {
        LinearLayout box = column(20);
        TextView hint = new TextView(this);
        hint.setText("Esplora-API. Der Server sieht deine Adressen und deine IP. "
                + "Eigener Server z. B. http://192.168.1.10:3006/api");
        box.addView(hint);
        EditText url = field(Logic.BLOCKSTREAM, Store.server(this));
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        box.addView(url);
        box.addView(button("Blockstream verwenden", v -> url.setText(Logic.BLOCKSTREAM)));
        box.addView(button("mempool.space verwenden", v -> url.setText(Logic.MEMPOOL)));
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Server").setView(box)
                .setPositiveButton("Speichern", null).setNegativeButton("Abbrechen", null).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String input = url.getText().toString().trim();
            String s = Logic.normalizeServer(input.isEmpty() ? Logic.BLOCKSTREAM : input);
            if (s == null) {
                url.setError("https nötig (http nur im Heimnetz)");
                return;
            }
            Store.setServer(this, s);
            d.dismiss();
            show();
        });
    }

    private LinearLayout column(int padding) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(padding), dp(padding), dp(padding), dp(padding));
        return l;
    }

    private EditText field(String hint, String text) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(text);
        e.setSingleLine(true);
        return e;
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
