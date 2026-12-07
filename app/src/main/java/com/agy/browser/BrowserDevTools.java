package com.agy.browser;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/**
 * On-device DevTools drawer & log store for NativeBrowserController.
 * Features Console + JS REPL, full fetch/XHR Network inspector (status, ms, body),
 * Storage viewer, and Tap-to-Inspect Element Picker with 1-tap Send-to-Chat.
 */
final class BrowserDevTools {

    interface HostCallbacks {
        void onEval(String expression, ResultConsumer consumer);
        void onToggleInspect(boolean enable);
        void onSendToChat(String message);
    }

    interface ResultConsumer {
        void accept(String result, String error);
    }

    private static final int MAX_ENTRIES = 200;

    private final Activity activity;
    private final HostCallbacks host;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private final ArrayDeque<JSONObject> consoleLogs = new ArrayDeque<JSONObject>();
    private final ArrayDeque<JSONObject> networkLogs = new ArrayDeque<JSONObject>();

    private final LinearLayout root;
    private final LinearLayout tabBar;
    private final ImageView btnInspect;
    private final TextView tabConsole;
    private final TextView tabNetwork;
    private final TextView tabStorage;
    private final TextView tabElements;
    private final ImageView btnSendChat;
    private final ImageView btnRefresh;
    private final ImageView btnClear;
    private final ScrollView scrollView;
    private final TextView outputView;
    private final LinearLayout replBar;
    private final EditText replInput;
    private final ImageView replSend;

    private String activeTab = "console";
    private boolean visible = false;
    private boolean inspectMode = false;
    private boolean darkTheme = true;
    private JSONObject lastInspectedElement = null;
    private boolean renderScheduled = false;
    private final Runnable debouncedRender = new Runnable() {
        @Override
        public void run() {
            renderScheduled = false;
            if (visible) renderActiveTab();
        }
    };

    BrowserDevTools(Activity activity, HostCallbacks host) {
        this.activity = activity;
        this.host = host;

        root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setVisibility(View.GONE);

        tabBar = new LinearLayout(activity);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setGravity(Gravity.CENTER_VERTICAL);
        tabBar.setPadding(dp(6), dp(4), dp(6), dp(4));

        btnInspect = makeSmallIcon();
        tabConsole = makeTab("Console");
        tabNetwork = makeTab("Network");
        tabStorage = makeTab("Storage");
        tabElements = makeTab("Elements");

        View spacer = new View(activity);
        LinearLayout.LayoutParams spacerLp = new LinearLayout.LayoutParams(0, 1, 1f);

        btnSendChat = makeSmallIcon();
        btnRefresh = makeSmallIcon();
        btnClear = makeSmallIcon();

        tabBar.addView(btnInspect);
        tabBar.addView(tabConsole);
        tabBar.addView(tabNetwork);
        tabBar.addView(tabStorage);
        tabBar.addView(tabElements);
        tabBar.addView(spacer, spacerLp);
        tabBar.addView(btnSendChat);
        tabBar.addView(btnRefresh);
        tabBar.addView(btnClear);

        scrollView = new ScrollView(activity);
        outputView = new TextView(activity);
        outputView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        outputView.setTypeface(Typeface.MONOSPACE);
        outputView.setTextIsSelectable(true);
        outputView.setPadding(dp(10), dp(6), dp(10), dp(6));
        scrollView.addView(outputView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        replBar = new LinearLayout(activity);
        replBar.setOrientation(LinearLayout.HORIZONTAL);
        replBar.setGravity(Gravity.CENTER_VERTICAL);
        replBar.setPadding(dp(8), dp(4), dp(8), dp(6));

        replInput = new EditText(activity);
        replInput.setSingleLine(true);
        replInput.setHint("> Evaluate JS expression...");
        replInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        replInput.setTypeface(Typeface.MONOSPACE);
        replInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        replInput.setPadding(dp(10), dp(4), dp(10), dp(4));

        replSend = makeSmallIcon();
        replBar.addView(replInput, new LinearLayout.LayoutParams(0, dp(32), 1f));
        replBar.addView(replSend);

        root.addView(tabBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(replBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        wireEvents();
    }

    View getView() { return root; }

    boolean isVisible() { return visible; }

    boolean isInspectMode() { return inspectMode; }

    void setVisible(final boolean show) {
        visible = show;
        if (!show && inspectMode) {
            setInspectMode(false);
        }
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                root.setVisibility(show ? View.VISIBLE : View.GONE);
                if (show) renderActiveTab();
            }
        });
    }

    void toggle() { setVisible(!visible); }

    void setInspectMode(final boolean enable) {
        inspectMode = enable;
        host.onToggleInspect(enable);
        mainHandler.post(new Runnable() {
            @Override
            public void run() { styleIcons(); }
        });
    }

    void onElementInspected(final JSONObject info) {
        lastInspectedElement = info;
        inspectMode = false;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                visible = true;
                root.setVisibility(View.VISIBLE);
                activeTab = "elements";
                styleTabs();
                styleIcons();
                replBar.setVisibility(View.GONE);
                renderActiveTab();
            }
        });
    }

    void applyTheme(final boolean dark) {
        darkTheme = dark;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                int bg = dark ? Color.parseColor("#111216") : Color.parseColor("#F8F9FA");
                int barBg = dark ? Color.parseColor("#18191F") : Color.parseColor("#ECEEF1");
                int inputBg = dark ? Color.parseColor("#23252C") : Color.parseColor("#FFFFFF");
                int fg = dark ? Color.parseColor("#E4E4E7") : Color.parseColor("#18181B");
                int muted = dark ? Color.parseColor("#9CA3AF") : Color.parseColor("#6B7280");

                root.setBackgroundColor(bg);
                tabBar.setBackgroundColor(barBg);
                replBar.setBackgroundColor(barBg);

                GradientDrawable inBg = new GradientDrawable();
                inBg.setColor(inputBg);
                inBg.setCornerRadius(dp(8));
                replInput.setBackground(inBg);
                replInput.setTextColor(fg);
                replInput.setHintTextColor(muted);

                styleIcons();
                styleTabs();
                if (visible) renderActiveTab();
            }
        });
    }

    private void styleIcons() {
        int muted = mutedColor();
        int accent = Color.parseColor("#3B82F6");
        BrowserIcons.apply(btnInspect, BrowserIcons.Type.INSPECT, inspectMode ? accent : muted, 16);
        BrowserIcons.apply(btnSendChat, BrowserIcons.Type.SEND_CHAT, accent, 15);
        BrowserIcons.apply(btnRefresh, BrowserIcons.Type.RELOAD, muted, 15);
        BrowserIcons.apply(btnClear, BrowserIcons.Type.TRASH, muted, 15);
        BrowserIcons.apply(replSend, BrowserIcons.Type.SEND, accent, 16);
    }

    private void scheduleDebouncedRender() {
        if (renderScheduled) return;
        renderScheduled = true;
        mainHandler.postDelayed(debouncedRender, 250);
    }

    synchronized void addConsole(String level, String message, String sourceId, int lineNumber) {
        try {
            JSONObject entry = new JSONObject();
            entry.put("time", timeFmt.format(new Date()));
            entry.put("level", level != null ? level : "LOG");
            entry.put("message", message != null ? message : "");
            if (sourceId != null && !sourceId.isEmpty()) {
                entry.put("source", sourceId + ":" + lineNumber);
            }
            if (consoleLogs.size() >= MAX_ENTRIES) consoleLogs.pollFirst();
            consoleLogs.addLast(entry);
        } catch (JSONException ignored) {
        }
        if (visible && "console".equals(activeTab)) {
            scheduleDebouncedRender();
        }
    }

    synchronized void addNetwork(String method, String url, int status, long durationMs, String preview, String error) {
        try {
            JSONObject entry = new JSONObject();
            entry.put("time", timeFmt.format(new Date()));
            entry.put("method", method != null ? method : "GET");
            entry.put("url", url != null ? url : "");
            if (status > 0) entry.put("status", status);
            if (durationMs >= 0) entry.put("durationMs", durationMs);
            if (preview != null && !preview.isEmpty()) entry.put("bodyPreview", preview);
            if (error != null && !error.isEmpty()) entry.put("error", error);
            if (networkLogs.size() >= MAX_ENTRIES) networkLogs.pollFirst();
            networkLogs.addLast(entry);
        } catch (JSONException ignored) {
        }
        if (visible && "network".equals(activeTab)) {
            scheduleDebouncedRender();
        }
    }

    synchronized JSONObject getConsoleJson() throws JSONException {
        JSONArray arr = new JSONArray();
        for (JSONObject o : consoleLogs) arr.put(o);
        return new JSONObject().put("count", arr.length()).put("entries", arr);
    }

    synchronized void clearConsole() {
        consoleLogs.clear();
        if (visible && "console".equals(activeTab)) {
            mainHandler.post(new Runnable() {
                @Override public void run() { renderActiveTab(); }
            });
        }
    }

    synchronized JSONObject getNetworkJson() throws JSONException {
        JSONArray arr = new JSONArray();
        for (JSONObject o : networkLogs) arr.put(o);
        return new JSONObject().put("count", arr.length()).put("entries", arr);
    }

    synchronized void clearNetwork() {
        networkLogs.clear();
        if (visible && "network".equals(activeTab)) {
            mainHandler.post(new Runnable() {
                @Override public void run() { renderActiveTab(); }
            });
        }
    }

    private void wireEvents() {
        btnInspect.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setInspectMode(!inspectMode); }
        });
        tabConsole.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchTab("console"); }
        });
        tabNetwork.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchTab("network"); }
        });
        tabStorage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchTab("storage"); }
        });
        tabElements.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchTab("elements"); }
        });
        btnSendChat.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendActiveContextToChat(); }
        });
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { renderActiveTab(); }
        });
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if ("network".equals(activeTab)) clearNetwork();
                else if ("elements".equals(activeTab)) {
                    lastInspectedElement = null;
                    renderActiveTab();
                } else clearConsole();
            }
        });
        replSend.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runRepl(); }
        });
        replInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEND
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    runRepl();
                    return true;
                }
                return false;
            }
        });
    }

    private void sendActiveContextToChat() {
        if ("elements".equals(activeTab) && lastInspectedElement != null) {
            String msg = "Inspected browser element:\n```json\n"
                    + lastInspectedElement.toString() + "\n```\n";
            host.onSendToChat(msg);
            return;
        }
        if ("console".equals(activeTab)) {
            StringBuilder sb = new StringBuilder("Browser console logs:\n```\n");
            synchronized (this) {
                int count = 0;
                for (JSONObject o : consoleLogs) {
                    if (++count > 25) break;
                    sb.append("[").append(o.optString("level")).append("] ")
                            .append(o.optString("message")).append("\n");
                }
            }
            sb.append("```\n");
            host.onSendToChat(sb.toString());
            return;
        }
        if ("network".equals(activeTab)) {
            StringBuilder sb = new StringBuilder("Recent browser network requests:\n```\n");
            synchronized (this) {
                int count = 0;
                for (JSONObject o : networkLogs) {
                    if (++count > 20) break;
                    sb.append(o.optString("method")).append(" ")
                            .append(o.optInt("status", 0)).append(" ")
                            .append(o.optString("url")).append("\n");
                }
            }
            sb.append("```\n");
            host.onSendToChat(sb.toString());
        }
    }

    private void switchTab(String tab) {
        activeTab = tab;
        styleTabs();
        replBar.setVisibility("console".equals(tab) ? View.VISIBLE : View.GONE);
        renderActiveTab();
    }

    private void runRepl() {
        final String expr = replInput.getText().toString().trim();
        if (expr.isEmpty()) return;
        replInput.setText("");
        addConsole("IN", "> " + expr, null, 0);
        host.onEval(expr, new ResultConsumer() {
            @Override
            public void accept(String result, String error) {
                if (error != null) addConsole("ERROR", error, null, 0);
                else addConsole("OUT", result != null ? result : "undefined", null, 0);
            }
        });
    }

    private void renderActiveTab() {
        final SpannableStringBuilder ssb = new SpannableStringBuilder();
        if ("console".equals(activeTab)) {
            JSONArray arr;
            synchronized (this) {
                arr = new JSONArray();
                for (JSONObject o : consoleLogs) arr.put(o);
            }
            if (arr.length() == 0) {
                appendColored(ssb, "No console output yet. Evaluate JS below or interact with the page.", mutedColor());
                outputView.setText(ssb);
                return;
            }
            int start = Math.max(0, arr.length() - 80);
            for (int i = start; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String lvl = o.optString("level", "LOG");
                int color = fgColor();
                if ("ERROR".equals(lvl)) color = Color.parseColor("#F87171");
                else if ("WARN".equals(lvl) || "WARNING".equals(lvl)) color = Color.parseColor("#FBBF24");
                else if ("IN".equals(lvl)) color = Color.parseColor("#60A5FA");
                else if ("OUT".equals(lvl)) color = Color.parseColor("#34D399");
                appendColored(ssb, "[" + o.optString("time") + " " + lvl + "] " + o.optString("message") + "\n", color);
            }
            outputView.setText(ssb);
            scrollView.post(new Runnable() {
                @Override public void run() { scrollView.fullScroll(View.FOCUS_DOWN); }
            });
        } else if ("network".equals(activeTab)) {
            JSONArray arr;
            synchronized (this) {
                arr = new JSONArray();
                for (JSONObject o : networkLogs) arr.put(o);
            }
            if (arr.length() == 0) {
                appendColored(ssb, "No network requests recorded yet.", mutedColor());
                outputView.setText(ssb);
                return;
            }
            int end = Math.max(0, arr.length() - 80);
            for (int i = arr.length() - 1; i >= end; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                int status = o.optInt("status", 0);
                long ms = o.optLong("durationMs", -1);
                String err = o.optString("error", "");
                String preview = o.optString("bodyPreview", "");
                int color = (!err.isEmpty() || status >= 400)
                        ? Color.parseColor("#F87171")
                        : (status >= 200 && status < 300 ? Color.parseColor("#34D399") : fgColor());
                StringBuilder line = new StringBuilder();
                line.append(o.optString("time")).append(" ").append(o.optString("method"));
                if (status > 0) line.append(" [").append(status).append("]");
                else if (!err.isEmpty()) line.append(" [ERR]");
                if (ms >= 0) line.append(" ").append(ms).append("ms");
                line.append(" ").append(o.optString("url")).append("\n");
                appendColored(ssb, line.toString(), color);
                if (!preview.isEmpty()) {
                    appendColored(ssb, "  -> " + preview + "\n", mutedColor());
                }
            }
            outputView.setText(ssb);
        } else if ("storage".equals(activeTab)) {
            appendColored(ssb, "Loading cookies & web storage...", mutedColor());
            outputView.setText(ssb);
            String js = "JSON.stringify({ cookies: document.cookie || '(empty)', "
                    + "localStorage: Object.keys(localStorage).slice(0,30).map(k => k + '=' + String(localStorage.getItem(k)).slice(0,80)), "
                    + "sessionStorage: Object.keys(sessionStorage).slice(0,30).map(k => k + '=' + String(sessionStorage.getItem(k)).slice(0,80)) }, null, 2)";
            host.onEval(js, new ResultConsumer() {
                @Override
                public void accept(final String result, final String error) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!"storage".equals(activeTab)) return;
                            SpannableStringBuilder out = new SpannableStringBuilder();
                            appendColored(out, error != null ? ("Error: " + error) : (result != null ? result : "(empty)"),
                                    error != null ? Color.parseColor("#F87171") : fgColor());
                            outputView.setText(out);
                        }
                    });
                }
            });
        } else if ("elements".equals(activeTab)) {
            if (lastInspectedElement != null) {
                appendColored(ssb, "Inspected Element (tap chat icon above to send to Agent):\n", Color.parseColor("#60A5FA"));
                try {
                    appendColored(ssb, lastInspectedElement.toString(2), fgColor());
                } catch (JSONException e) {
                    appendColored(ssb, lastInspectedElement.toString(), fgColor());
                }
                outputView.setText(ssb);
                return;
            }
            appendColored(ssb, "Tap the crosshair icon at top-left, then tap any element on the page to inspect its box model & styles.", mutedColor());
            outputView.setText(ssb);
        }
    }

    private static void appendColored(SpannableStringBuilder ssb, String text, int color) {
        int start = ssb.length();
        ssb.append(text);
        ssb.setSpan(new ForegroundColorSpan(color), start, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private TextView makeTab(String label) {
        TextView tv = new TextView(activity);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setPadding(dp(8), dp(4), dp(8), dp(4));
        tv.setClickable(true);
        return tv;
    }

    private ImageView makeSmallIcon() {
        ImageView iv = new ImageView(activity);
        iv.setClickable(true);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));
        return iv;
    }

    private void styleTabs() {
        TextView[] tabs = {tabConsole, tabNetwork, tabStorage, tabElements};
        String[] keys = {"console", "network", "storage", "elements"};
        int activeBg = darkTheme ? Color.parseColor("#272A34") : Color.parseColor("#DCE2EC");
        int activeFg = Color.parseColor("#60A5FA");
        int inactiveFg = mutedColor();
        for (int i = 0; i < tabs.length; i++) {
            boolean isSel = keys[i].equals(activeTab);
            tabs[i].setTextColor(isSel ? activeFg : inactiveFg);
            tabs[i].setTypeface(isSel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            if (isSel) {
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(activeBg);
                bg.setCornerRadius(dp(6));
                tabs[i].setBackground(bg);
            } else {
                tabs[i].setBackground(null);
            }
        }
    }

    private int fgColor() {
        return darkTheme ? Color.parseColor("#E4E4E7") : Color.parseColor("#18181B");
    }

    private int mutedColor() {
        return darkTheme ? Color.parseColor("#9CA3AF") : Color.parseColor("#6B7280");
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
