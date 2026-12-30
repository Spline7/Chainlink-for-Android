package com.spline7.chainlink;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Arrays;
import java.util.Set;

/** Status, setup steps, blocklist and recovery. The Brick is read only while this screen is open. */
public class MainActivity extends Activity implements NfcAdapter.ReaderCallback {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Store store;
    private NfcAdapter nfc;
    private LinearLayout page;
    private EditText input;
    private String draft = "";
    private byte[] firstScan;       // pairing needs the same ID twice
    private boolean emergency;      // showing the recovery-word form
    private boolean busy;           // hashing recovery words

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        nfc = NfcAdapter.getDefaultAdapter(this);
        if (state != null) {
            draft = state.getString("draft", "");
            emergency = state.getBoolean("emergency");
        }
        ScrollView scroll = new ScrollView(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(24), dp(24), dp(40));
        scroll.addView(page);
        setContentView(scroll);
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("draft", input == null ? draft : input.getText().toString());
        out.putBoolean("emergency", emergency);
    }
    @Override protected void onResume() {
        super.onResume();
        if (nfc != null) {
            nfc.enableReaderMode(this, this, NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B
                    | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V
                    | NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK, null);
        }
        render();
    }
    @Override protected void onPause() {
        super.onPause();
        if (nfc != null) nfc.disableReaderMode(this);
    }

    @Override public void onTagDiscovered(Tag tag) {
        final byte[] id = tag.getId();
        runOnUiThread(new Runnable() { @Override public void run() { scanned(id); } });
    }
    private void scanned(byte[] id) {
        if (id == null || id.length == 0) { toast("Couldn't read that tag. Try again."); return; }
        if (!store.paired()) {
            if (firstScan == null) {
                firstScan = id;
            } else if (Arrays.equals(firstScan, id)) {
                firstScan = null;
                store.pair(id);
                if (!store.hasWords() && store.pendingWords() == null) store.newWords();
                toast("Brick paired");
            } else {
                firstScan = null;
                toast("The two taps gave different IDs. Try again, using only your Brick.");
            }
        } else if (!store.isKey(id)) {
            toast("That isn't your paired Brick");
        } else if (store.linked()) {
            store.setLinked(false);
            emergency = false;
        } else if (!serviceOn() || !Admin.on(this) || !store.hasWords()) {
            toast("Finish the setup steps before linking");
        } else {
            store.setLinked(true);
        }
        changed();
        render();
    }

    private void changed() { if (BlockService.running != null) BlockService.running.checkSoon(); }

    private boolean serviceOn() {
        String on = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (on == null) return false;
        ComponentName me = new ComponentName(this, BlockService.class);
        for (String s : on.split(":")) if (me.equals(ComponentName.unflattenFromString(s))) return true;
        return false;
    }

    private void render() {
        if (input != null) draft = input.getText().toString();
        input = null;
        page.removeAllViews();
        if (emergency) { renderEmergency(); return; }
        if (store.pendingWords() != null) { renderWords(); return; }

        final boolean linked = store.linked(), service = serviceOn(), admin = Admin.on(this);
        final boolean ready = service && admin && store.paired() && store.hasWords();
        if (linked) {
            text(service ? "Chain linked" : "Linked, but blocking is off", 30, true);
            text(service ? "Tap your Brick to unlink."
                    : "Android has stopped Chainlink. Turn site blocking back on below.", 16, false);
        } else {
            text("Unlinked", 30, true);
            text(ready ? "Tap your Brick to chain link your phone."
                    : "Finish the setup below, then tap your Brick to chain link your phone.", 16, false);
        }

        if (nfc == null) {
            text("This phone has no NFC, so it can't read a Brick.", 16, false);
        } else if (!nfc.isEnabled()) {
            text("NFC is off", 20, true);
            button("Open NFC settings", new Runnable() { @Override public void run() {
                startActivity(new Intent(Settings.ACTION_NFC_SETTINGS));
            } });
        }
        if (!service) {
            text("Turn on site blocking", 20, true);
            text("In Accessibility, find Chainlink site blocking under downloaded apps and turn it on. "
                    + "If the switch is greyed out, open App info, tap the menu, and choose "
                    + "Allow restricted settings first.", 16, false);
            button("Open Accessibility settings", new Runnable() { @Override public void run() {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } });
            if (!linked) button("Open App info", new Runnable() { @Override public void run() {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } });
        }
        if (!admin) {
            text("Turn on uninstall protection", 20, true);
            text("Android calls this a device admin app. Chainlink uses it only to stop itself being "
                    + "uninstalled.", 16, false);
            button("Turn on protection", new Runnable() { @Override public void run() {
                startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, Admin.name(MainActivity.this)));
            } });
        }
        if (!store.paired()) {
            text("Pair your Brick", 20, true);
            text(firstScan == null ? "With this screen open, hold the back of the phone to your Brick."
                    : "Got it. Move the phone away, then tap the same Brick again to confirm.", 16, false);
        }
        if (!store.hasWords() && !linked) {
            text("Create recovery words", 20, true);
            text("These six words let you uninstall Chainlink if your Brick goes missing.", 16, false);
            button("Create recovery words", new Runnable() { @Override public void run() {
                if (!store.linked()) store.newWords();
                render();
            } });
        }

        renderSites(linked);

        if (linked) {
            text("Lost your Brick?", 20, true);
            button("Use recovery words", new Runnable() { @Override public void run() {
                emergency = true;
                render();
            } });
            return;
        }
        text("Manage", 20, true);
        if (store.hasWords()) button("Make new recovery words", new Runnable() { @Override public void run() {
            if (!store.linked()) store.newWords();
            render();
        } });
        if (store.paired()) button("Pair a different Brick", new Runnable() { @Override public void run() {
            if (!store.linked()) { store.unpair(); firstScan = null; }
            render();
        } });
        button("Uninstall Chainlink", new Runnable() { @Override public void run() {
            if (!store.linked()) uninstall(); else render();
        } });
    }

    /** The blocklist. It can only be changed while the phone is unlinked. */
    private void renderSites(boolean linked) {
        text("Blocked sites", 20, true);
        final Set<String> sites = store.sites();
        if (sites.isEmpty()) text("None yet.", 16, false);
        for (final String site : sites) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(48));
            TextView name = new TextView(this);
            name.setText(site);
            name.setTextSize(17);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            if (!linked) {
                Button remove = new Button(this, null, android.R.attr.borderlessButtonStyle);
                remove.setText("Remove");
                remove.setAllCaps(false);
                remove.setContentDescription("Remove " + site);
                remove.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (!store.linked()) {
                            sites.remove(site);
                            store.saveSites(sites);
                        }
                        render();
                    }
                });
                row.addView(remove);
            }
            page.addView(row);
        }
        if (linked) {
            text("Unlink to change this list.", 14, false);
            return;
        }
        input = new EditText(this);
        input.setHint("Add sites, one per line");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setText(draft);
        page.addView(input);
        button("Add to blocklist", new Runnable() { @Override public void run() { add(); } });
    }

    private void add() {
        if (store.linked()) { render(); return; }
        Set<String> sites = store.sites();
        StringBuilder bad = new StringBuilder();
        for (String line : input.getText().toString().split("\\s+")) {
            if (line.isEmpty()) continue;
            String entry = Rules.normalize(line);
            if (entry == null) bad.append(line).append('\n'); else sites.add(entry);
        }
        store.saveSites(sites);
        input.setText(bad.toString().trim());
        if (bad.length() > 0) toast("Some lines aren't web addresses. They're still in the box.");
        render();
    }

    private void renderWords() {
        final String words = store.pendingWords();
        text("Your recovery words", 30, true);
        text("Send these to someone you trust, then delete your own copy. If your Brick goes missing, "
                + "they are the way to uninstall Chainlink while your phone is linked.", 16, false);
        String[] each = words.split(" ");
        for (int i = 0; i < each.length; i++) text((i + 1) + ".  " + each[i], 24, false);
        text("Any earlier words stop working once you continue. These won't be shown again.", 14, false);
        button("They have the words", new Runnable() { @Override public void run() {
            if (busy) return;
            busy = true;
            new Thread(new Runnable() { @Override public void run() {
                final String sealed = Recovery.seal(words);
                runOnUiThread(new Runnable() { @Override public void run() {
                    busy = false;
                    store.confirmWords(sealed);
                    render();
                } });
            } }).start();
        } });
    }

    private void renderEmergency() {
        text("Emergency uninstall", 30, true);
        text("Enter the six recovery words in order, with spaces between them.", 16, false);
        final EditText words = new EditText(this);
        words.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        words.setHint("Recovery words");
        page.addView(words);
        button("Unlink and uninstall", new Runnable() { @Override public void run() {
            if (busy) return;
            long wait = store.waitSeconds();
            if (wait > 0) { toast("Wait " + wait + " seconds before trying again"); return; }
            busy = true;
            final String typed = words.getText().toString(), sealed = store.recovery();
            new Thread(new Runnable() { @Override public void run() {
                final boolean ok = Recovery.matches(typed, sealed);
                runOnUiThread(new Runnable() { @Override public void run() {
                    busy = false;
                    if (ok) {
                        store.reset();
                        emergency = false;
                        changed();
                        render();
                        uninstall();
                    } else {
                        store.missed();
                        toast("Those words don't match. Check the spelling and the order.");
                    }
                } });
            } }).start();
        } });
        button("Cancel", new Runnable() { @Override public void run() { emergency = false; render(); } });
    }

    /** Android refuses to uninstall an active admin, and switching that off takes a moment. */
    private void uninstall() {
        Admin.turnOff(this);
        final int[] tries = {0};
        handler.post(new Runnable() { @Override public void run() {
            if (Admin.on(MainActivity.this) && ++tries[0] < 25) { handler.postDelayed(this, 200); return; }
            render();
            startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + getPackageName())));
        } });
    }

    private TextView text(String s, int size, boolean heading) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        if (heading) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, heading && page.getChildCount() > 0 ? dp(28) : 0, 0, dp(6));
        page.addView(t);
        return t;
    }
    private void button(String label, final Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        page.addView(b, new LinearLayout.LayoutParams(-1, -2));
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
