package app.btcwatch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.format.DateFormat;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String REPOSITORY = "https://github.com/AxelHamburch/btc-watch";
    private static final String DONATION = "btc-watch@21mio.space";
    private static final int EXPORT = 1, IMPORT = 2, SCAN = 3;

    private ArrayAdapter<Store.Entry> adapter;
    private TextView empty;
    private Button refreshButton;
    private EditText scanTarget;   // address field of the open dialog while scanning
    private static boolean queriedSinceStart;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Language.apply(base));
    }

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
        title.setPadding(dp(16), dp(4), 0, dp(8));
        TextView version = new TextView(this);
        version.setText(versionName());
        version.setTextSize(16);
        version.setTextColor(getColor(R.color.blue));
        version.setPadding(0, 0, dp(16), 0);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title, weight());
        header.addView(version);
        root.addView(header);

        LinearLayout bar = new LinearLayout(this);
        bar.addView(button(getString(R.string.add), v -> addDialog("")), weight());
        refreshButton = button(getString(R.string.refresh), v -> refresh());
        bar.addView(refreshButton, weight());
        bar.addView(button(getString(R.string.options), v -> optionsDialog()), weight());
        root.addView(bar);

        empty = new TextView(this);
        empty.setText(R.string.no_addresses);
        empty.setPadding(0, dp(24), 0, 0);
        root.addView(empty);

        adapter = new ArrayAdapter<Store.Entry>(this, android.R.layout.simple_list_item_2, android.R.id.text1) {
            @Override
            public View getView(int pos, View reuse, ViewGroup parent) {
                View v = super.getView(pos, reuse, parent);
                Store.Entry e = getItem(pos);
                SpannableStringBuilder text = new SpannableStringBuilder()
                        .append(e.label, new StyleSpan(Typeface.BOLD), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        .append("\n");
                if (e.checkedAt == 0) {
                    text.append(getString(R.string.not_queried));
                } else {
                    String btc = Logic.btc(e.balance, getString(R.string.decimal_separator));
                    int start = Logic.significantStart(btc);
                    text.append(btc, 0, start).append(btc.substring(start),
                            new StyleSpan(Typeface.BOLD), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                ((TextView) v.findViewById(android.R.id.text1)).setText(text);
                ((TextView) v.findViewById(android.R.id.text2)).setText(statusLine(e));
                return v;
            }
        };
        ListView list = new ListView(this);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> detailDialog(adapter.getItem(pos)));
        // takes all remaining height, so the footer stays at the bottom
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(footer());
        setContentView(root);

        show();
        // one query per app start, everything else via the button
        if (!queriedSinceStart) {
            queriedSinceStart = true;
            refresh();
        }
    }

    private String versionName() {
        try {
            return "v" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private View footer() {
        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER);
        TextView text = new TextView(this);
        text.setText("Made with 💙");
        footer.addView(text);
        footer.addView(icon(R.drawable.ic_github, R.string.open_repository, v -> openInBrowser(REPOSITORY)));
        return footer;
    }

    private void openInBrowser(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException ex) {
            toast(getString(R.string.no_browser));
        }
    }

    private void copy(String text) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(text, text));
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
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
            s.append("\n").append(getString(R.string.status, e.txCount,
                    DateFormat.format(getString(R.string.date_format), new Date(e.checkedAt))));
        }
        if (!e.error.isEmpty()) s.append("\n").append(getString(R.string.query_failed, e.error));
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
                    Store.update(app, e.address, null, String.valueOf(ex.getMessage()));
                }
                runOnUiThread(this::show);
            }
            runOnUiThread(() -> refreshButton.setEnabled(true));
        }).start();
    }

    private void addDialog(String scanned) {
        LinearLayout box = column(20);
        EditText label = field(getString(R.string.label), "");
        EditText address = field(getString(R.string.address), scanned);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        box.addView(label);
        box.addView(address);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(R.string.add_address).setView(box)
                .setPositiveButton(R.string.save, null).setNegativeButton(R.string.cancel, null)
                // the dialog hides buttons without any text
                .setNeutralButton(" ", null).show();
        Button scan = d.getButton(AlertDialog.BUTTON_NEUTRAL);
        scan.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_qr, 0, 0, 0);
        scan.setCompoundDrawableTintList(ColorStateList.valueOf(scan.getCurrentTextColor()));
        // closer to the cancel button; moved instead of padded, so the button row keeps its width
        scan.setTranslationX(dp(28));
        scan.setContentDescription(getString(R.string.scan_qr));
        scan.setOnClickListener(v -> {
            scanTarget = address;
            startActivityForResult(new Intent(this, ScanActivity.class), SCAN);
        });
        // own listener, so the dialog stays open on invalid input
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String a = Logic.normalize(address.getText().toString());
            if (a == null) {
                address.setError(getString(R.string.invalid_address));
                return;
            }
            if (!Store.add(this, Logic.labelOrDefault(label.getText().toString(), a), a)) {
                address.setError(getString(R.string.duplicate));
                return;
            }
            d.dismiss();
            show();
        });
    }

    private void detailDialog(Store.Entry e) {
        LinearLayout box = column(20);
        EditText label = field(getString(R.string.label), e.label);
        box.addView(label);
        TextView address = new TextView(this);
        address.setText(e.address);
        address.setTextIsSelectable(true);
        box.addView(address);
        box.addView(button(getString(R.string.copy_address), v -> {
            copy(e.address);
            toast(getString(R.string.copied));
        }));
        box.addView(button(getString(R.string.open_explorer),
                v -> openInBrowser(Logic.explorerUrl(Store.server(this), e.address))));
        new AlertDialog.Builder(this).setView(box)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = label.getText().toString().trim();
                    if (!name.isEmpty()) Store.rename(this, e.address, name);
                    show();
                })
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.delete, (d, w) -> new AlertDialog.Builder(this)
                        .setMessage(getString(R.string.confirm_delete, e.label))
                        .setPositiveButton(R.string.delete, (d2, w2) -> {
                            Store.remove(this, e.address);
                            show();
                        })
                        .setNegativeButton(R.string.cancel, null).show())
                .show();
    }

    private void optionsDialog() {
        new AlertDialog.Builder(this).setTitle(R.string.options)
                .setItems(new String[] {getString(R.string.server), getString(R.string.export),
                        getString(R.string.import_), getString(R.string.language), getString(R.string.about)}, (d, which) -> {
                    if (which == 0) serverDialog();
                    else if (which == 1) pickFile(EXPORT);
                    else if (which == 2) pickFile(IMPORT);
                    else if (which == 3) languageDialog();
                    else aboutDialog();
                }).show();
    }

    private void languageDialog() {
        String[] codes = {"en", "de"};
        int current = getString(R.string.language_code).equals("de") ? 1 : 0;
        new AlertDialog.Builder(this).setTitle(R.string.language)
                .setSingleChoiceItems(new String[] {"English", "Deutsch"}, current, (d, which) -> {
                    d.dismiss();
                    Store.setLanguage(this, codes[which]);
                    recreate();
                }).show();
    }

    private void aboutDialog() {
        LinearLayout box = column(24);
        box.addView(aboutText(getString(R.string.about_text)));
        box.addView(aboutText(getString(R.string.author)));
        box.addView(row(aboutText(getString(R.string.version, versionName())),
                icon(R.drawable.ic_github, R.string.open_releases,
                        v -> openInBrowser(REPOSITORY + "/releases/latest"))));
        box.addView(aboutText(getString(R.string.donate)));
        SpannableStringBuilder link = new SpannableStringBuilder()
                .append(DONATION, new ClickableSpan() {
                    @Override
                    public void onClick(View v) {
                        try {
                            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("lightning:" + DONATION)));
                        } catch (ActivityNotFoundException ex) {
                            copy(DONATION);
                            toast(getString(R.string.no_lightning_wallet));
                        }
                    }
                }, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView donation = aboutText(link);
        // makes the link clickable
        donation.setMovementMethod(LinkMovementMethod.getInstance());
        box.addView(row(donation, icon(R.drawable.ic_copy, R.string.copy_address, v -> {
            copy(DONATION);
            toast(getString(R.string.copied));
        })));
        new AlertDialog.Builder(this).setTitle(R.string.about).setView(box)
                .setPositiveButton(R.string.close, null).show();
    }

    private TextView aboutText(CharSequence text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(16);
        t.setPadding(0, dp(8), 0, dp(8));
        return t;
    }

    private LinearLayout row(View... views) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        for (View v : views) row.addView(v);
        return row;
    }

    /** Small clickable symbol in the text color. */
    private ImageView icon(int drawable, int description, View.OnClickListener listener) {
        ImageView icon = new ImageView(this);
        icon.setImageResource(drawable);
        icon.setImageTintList(ColorStateList.valueOf(new TextView(this).getCurrentTextColor()));
        icon.setContentDescription(getString(description));
        icon.setPadding(dp(12), dp(12), dp(12), dp(12));
        icon.setOnClickListener(listener);
        return icon;
    }

    /** Android's own file dialog; needs no storage permission. */
    private void pickFile(int request) {
        Intent i = new Intent(request == EXPORT ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        // file managers do not agree on a type for .json, so import accepts any file
        i.setType(request == EXPORT ? "application/json" : "*/*");
        if (request == EXPORT) {
            String date = new SimpleDateFormat("yyMMdd", Locale.ROOT).format(new Date());
            i.putExtra(Intent.EXTRA_TITLE, "btc-watch-" + date + ".json");
        }
        try {
            startActivityForResult(i, request);
        } catch (ActivityNotFoundException ex) {
            toast(getString(R.string.no_file_picker));
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == SCAN) {
            EditText target = scanTarget;
            scanTarget = null;
            if (result != RESULT_OK || data == null) return;
            String address = data.getStringExtra(ScanActivity.ADDRESS);
            // Android may have recreated this screen, then the dialog is gone
            if (target == null) addDialog(address);
            else target.setText(address);
            return;
        }
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri file = data.getData();
        // the file may be in a cloud storage, so stay off the main thread
        new Thread(() -> {
            String message;
            try {
                message = request == EXPORT ? exportTo(file) : importFrom(file);
            } catch (JSONException ex) {
                message = getString(R.string.invalid_file);
            } catch (IOException | SecurityException ex) {
                message = getString(R.string.file_error, ex.getMessage());
            }
            String text = message;
            runOnUiThread(() -> {
                show();
                toast(text);
            });
        }).start();
    }

    private String exportTo(Uri file) throws IOException, JSONException {
        byte[] json = Store.exportJson(this).getBytes(StandardCharsets.UTF_8);
        // "wt" truncates when an existing file is replaced
        try (OutputStream out = getContentResolver().openOutputStream(file, "wt")) {
            if (out == null) throw new IOException(getString(R.string.not_writable));
            out.write(json);
        }
        return getString(R.string.exported);
    }

    private String importFrom(Uri file) throws IOException, JSONException {
        InputStream in = getContentResolver().openInputStream(file);
        if (in == null) throw new IOException(getString(R.string.not_readable));
        int[] n = Store.importJson(this, Api.readText(in, 1 << 20));
        return getString(R.string.imported, n[0], n[1])
                + (n[2] > 0 ? getString(R.string.imported_invalid, n[2]) : "");
    }

    private void serverDialog() {
        LinearLayout box = column(20);
        TextView hint = new TextView(this);
        hint.setText(R.string.server_hint);
        box.addView(hint);
        EditText url = field(Logic.BLOCKSTREAM, Store.server(this));
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        box.addView(url);
        box.addView(button(getString(R.string.use_server, "Blockstream"), v -> url.setText(Logic.BLOCKSTREAM)));
        box.addView(button(getString(R.string.use_server, "mempool.space"), v -> url.setText(Logic.MEMPOOL)));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(R.string.server).setView(box)
                .setPositiveButton(R.string.save, null).setNegativeButton(R.string.cancel, null).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String input = url.getText().toString().trim();
            String s = Logic.normalizeServer(input.isEmpty() ? Logic.BLOCKSTREAM : input);
            if (s == null) {
                url.setError(getString(R.string.https_required));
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
