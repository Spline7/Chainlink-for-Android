package com.spline7.chainlink;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Covers the page area of Chrome or Firefox while a blocked site is showing. The address bar stays
 * reachable, so you can go elsewhere, switch tabs, or close the blocked tab. While linked, it
 * also leaves the Settings screens that would switch Chainlink off.
 */
public class BlockService extends AccessibilityService {
    private static final String CHROME = "com.android.chrome";
    private static final String CHROME_BAR = CHROME + ":id/url_bar";
    private static final String FIREFOX = "org.mozilla.firefox";
    /** Firefox's address bar, its slim version, and the one used before Firefox 152. */
    private static final List<String> FIREFOX_BARS = Arrays.asList("ADDRESSBAR_URL_BOX",
            "MINIMAL_ADDRESS_BAR", FIREFOX + ":id/mozac_browser_toolbar_url_view");
    /** Stock Android settings, and the Xiaomi app that holds App info. */
    private static final List<String> SETTINGS =
            Arrays.asList("com.android.settings", "com.miui.securitycenter");
    static BlockService running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean scheduled;
    private final Runnable check = new Runnable() {
        @Override public void run() { scheduled = false; check(); }
    };
    private Store store;
    private WindowManager windows;
    private LinearLayout cover;
    private TextView message;
    private WindowManager.LayoutParams params;
    private Rect covered;

    @Override protected void onServiceConnected() {
        store = new Store(this);
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        running = this;
        checkSoon();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (store == null) return;
        check();
        // The address can update just after the event that announced it. Not postponed by new
        // events, so a page that changes constantly can't hold the check off.
        if (!scheduled) schedule(300);
    }
    @Override public void onInterrupt() {}
    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        hide();
        running = null;
        super.onDestroy();
    }

    /** Called when the lock state or blocklist changes. */
    void checkSoon() { schedule(0); }

    private void schedule(long delay) {
        handler.removeCallbacks(check);
        scheduled = true;
        handler.postDelayed(check, delay);
    }

    private void check() {
        if (!store.linked()) { hide(); return; }
        for (AccessibilityWindowInfo window : getWindows()) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo root = window.getRoot();
            if (root == null) continue;
            String app = String.valueOf(root.getPackageName());
            if (SETTINGS.contains(app) && isOwnControls(root)) {
                hide();
                performGlobalAction(GLOBAL_ACTION_HOME);
                Toast.makeText(this, "Chainlink is linked. Tap your Brick in the app first.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            List<AccessibilityNodeInfo> bars = new ArrayList<AccessibilityNodeInfo>();
            if (CHROME.equals(app)) bars.addAll(root.findAccessibilityNodeInfosByViewId(CHROME_BAR));
            else if (FIREFOX.equals(app)) findFirefoxBars(root, bars, 0);
            for (AccessibilityNodeInfo bar : bars) {
                // While the bar has focus its text is what's being typed, not the current page.
                if (!bar.isVisibleToUser() || bar.isFocused()) continue;
                String address = bar.getText() == null || bar.getText().length() == 0
                        ? Rules.fromDescription(bar.getContentDescription()) : bar.getText().toString();
                String site = Rules.match(address, store.sites());
                if (site == null) continue;
                Rect area = new Rect(), at = new Rect();
                window.getBoundsInScreen(area);
                bar.getBoundsInScreen(at);
                show(site, pageArea(area, at));
                // Not every app's events arrive here, so poll while covering to notice it closing.
                if (!scheduled) schedule(400);
                return;
            }
        }
        hide();
    }

    /**
     * Firefox draws its address bar with Compose, which Android's search by ID can't see, so walk
     * the window instead. Web pages are skipped: they are large, and could imitate the bar.
     */
    private static void findFirefoxBars(AccessibilityNodeInfo node, List<AccessibilityNodeInfo> found, int depth) {
        if (node == null || depth > 40 || "android.webkit.WebView".contentEquals(String.valueOf(node.getClassName()))) return;
        if (FIREFOX_BARS.contains(node.getViewIdResourceName())) { found.add(node); return; }
        for (int i = 0; i < node.getChildCount(); i++) findFirefoxBars(node.getChild(i), found, depth + 1);
    }

    /**
     * True on the Settings screens that switch Chainlink off: its accessibility page, its device
     * admin page (both show our own description) and its App info. Other Settings screens are left alone.
     */
    private boolean isOwnControls(AccessibilityNodeInfo root) {
        if (has(root, getString(R.string.service_marker))) return true;
        // If protection is already off, leave its page open so it can be turned back on.
        if (Admin.on(this) && has(root, getString(R.string.admin_marker))) return true;
        if (!has(root, "Force stop")) return false;
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText("Chainlink")) {
            if (n.getText() != null && n.getText().toString().trim().equals("Chainlink")) return true;
        }
        return false;
    }
    private static boolean has(AccessibilityNodeInfo root, String text) {
        return !root.findAccessibilityNodeInfosByText(text).isEmpty();
    }

    /** The part of the window on the page's side of the address bar (it can be at top or bottom). */
    private Rect pageArea(Rect window, Rect bar) {
        int gap = dp(8);
        Rect page = new Rect(window);
        if (bar.centerY() < window.centerY()) {
            page.top = bar.bottom + gap;
            int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
            if (id != 0) page.bottom -= getResources().getDimensionPixelSize(id);
        } else {
            page.bottom = bar.top - gap;
        }
        return page;
    }

    private void show(String site, final Rect page) {
        if (page.width() <= 0 || page.height() <= 0) return;
        if (cover == null) {
            build();
            params = new WindowManager.LayoutParams(page.width(), page.height(),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.OPAQUE);
            params.gravity = Gravity.TOP | Gravity.LEFT;
            params.x = page.left;
            params.y = page.top;
            covered = page;
            message.setText(site + " is blocked");
            try { windows.addView(cover, params); } catch (RuntimeException e) { cover = null; return; }
            align(page);
            return;
        }
        message.setText(site + " is blocked");
        if (page.equals(covered)) return;
        params.x += page.left - covered.left;
        params.y += page.top - covered.top;
        params.width = page.width();
        params.height = page.height();
        covered = page;
        windows.updateViewLayout(cover, params);
    }

    /** Some phones offset windows by the status bar or camera cutout; measure once and correct it. */
    private void align(final Rect page) {
        final View view = cover;
        view.post(new Runnable() {
            @Override public void run() {
                if (cover != view || covered != page || !view.isLaidOut()) return;
                int[] at = new int[2];
                view.getLocationOnScreen(at);
                if (at[0] == page.left && at[1] == page.top) return;
                params.x += page.left - at[0];
                params.y += page.top - at[1];
                windows.updateViewLayout(view, params);
            }
        });
    }

    private void hide() {
        if (cover == null) return;
        try { windows.removeViewImmediate(cover); } catch (RuntimeException ignored) { }
        cover = null;
        covered = null;
    }

    private void build() {
        cover = new LinearLayout(this);
        cover.setOrientation(LinearLayout.VERTICAL);
        cover.setGravity(Gravity.CENTER);
        cover.setPadding(dp(32), dp(16), dp(32), dp(16));
        cover.setBackgroundColor(Color.rgb(24, 38, 35));
        cover.setClickable(true);   // swallow touches so the page underneath can't be used
        message = new TextView(this);
        message.setTextColor(Color.WHITE);
        message.setTextSize(22);
        message.setGravity(Gravity.CENTER);
        cover.addView(message);
        TextView hint = new TextView(this);
        hint.setText("To unlock it, open Chainlink and tap your Brick.");
        hint.setTextColor(Color.rgb(190, 208, 203));
        hint.setTextSize(16);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(8), 0, dp(24));
        cover.addView(hint);
        Button back = new Button(this);
        back.setText("Go back");
        back.setAllCaps(false);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { performGlobalAction(GLOBAL_ACTION_BACK); }
        });
        cover.addView(back, new LinearLayout.LayoutParams(-2, -2));
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
