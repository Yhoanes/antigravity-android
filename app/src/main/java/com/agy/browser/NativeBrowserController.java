package com.agy.browser;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.agy.theme.ThemeManager;
import com.agy.ui.download.FileDownloader;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * State-of-the-art native 60-120 FPS Android WebView browser integrated into Antigravity.
 * - Top-bar icon integration (no floating pill over chat)
 * - Animated split-screen resizing with draggable divider & haptics
 * - Responsive Device Emulator (Native, Compact Phone, Tablet, Desktop + Portrait/Landscape flip)
 * - Localhost dev server auto-detector (3000, 5173, 8000, 8080, 4200, 5000) with 1-tap Preview chips
 * - Multi-tab engine + swipe-on-omnibox tab switching
 * - On-device DevTools (Console + REPL, fetch/XHR Network inspector, Storage, Tap-to-Inspect)
 * - Force Dark Mode, 1-tap Send-to-Chat, Live Agent Action HUD
 */
public final class NativeBrowserController {

    private static final String TAG = "NativeBrowser";
    private static final String PREFS_NAME = "agy_native_browser_state";
    private static final String KEY_SAVED_TABS = "saved_tabs_json";
    private static final String DESKTOP_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final int[] DEV_PORTS = {3000, 5173, 8000, 8080, 4200, 5000};

    enum DevicePreset {
        NATIVE("Mobile", 0, 0, false, BrowserIcons.Type.MOBILE),
        COMPACT("375x667", 375, 667, false, BrowserIcons.Type.MOBILE),
        TABLET("768x1024", 768, 1024, false, BrowserIcons.Type.TABLET),
        DESKTOP("1280x800", 1280, 800, true, BrowserIcons.Type.DESKTOP);

        final String label;
        final int width;
        final int height;
        final boolean desktopUa;
        final BrowserIcons.Type icon;

        DevicePreset(String label, int width, int height, boolean desktopUa, BrowserIcons.Type icon) {
            this.label = label;
            this.width = width;
            this.height = height;
            this.desktopUa = desktopUa;
            this.icon = icon;
        }

        DevicePreset next() {
            DevicePreset[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private static final class BrowserTab {
        final int id;
        final WebView webView;
        String url = "about:blank";
        String title = "New Tab";
        boolean loading = false;
        DevicePreset preset = DevicePreset.NATIVE;
        boolean landscape = false;
        boolean forceDark = false;

        BrowserTab(int id, WebView webView) {
            this.id = id;
            this.webView = webView;
        }

        int targetWidth() {
            if (preset == DevicePreset.NATIVE) return 0;
            return landscape ? preset.height : preset.width;
        }

        int targetHeight() {
            if (preset == DevicePreset.NATIVE) return 0;
            return landscape ? preset.width : preset.height;
        }

        String presetBadge() {
            if (preset == DevicePreset.NATIVE) return "";
            return targetWidth() + "x" + targetHeight();
        }
    }

    private final Activity activity;
    private final FrameLayout hostRoot;
    private final WebView chatWebView;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final LinearLayout sheetContainer;
    private final FrameLayout dragHandleBar;
    private final View dragHandlePill;
    private final HorizontalScrollView tabScroll;
    private final LinearLayout tabStrip;
    private final LinearLayout toolbar;
    private final ImageView btnBack;
    private final ImageView btnForward;
    private final LinearLayout omnibox;
    private final ImageView securityIcon;
    private final EditText urlInput;
    private final ImageView btnReload;
    private final ImageView btnDevice;
    private final ImageView btnRotate;
    private final ImageView btnDevTools;
    private final ImageView btnMore;
    private final ImageView btnClose;
    private final LinearLayout findBar;
    private final EditText findInput;
    private final ImageView btnFindPrev;
    private final ImageView btnFindNext;
    private final ImageView btnFindClose;
    private final ProgressBar progressBar;
    private final FrameLayout webViewFrame;
    private final FrameLayout webViewSlot;
    private final TextView agentHud;
    private final BrowserDevTools devTools;

    private final BrowserBridgeServer bridgeServer;
    private final List<BrowserTab> tabs = new ArrayList<BrowserTab>();
    private final List<Integer> activeDevPorts = new ArrayList<Integer>();
    private int nextTabId = 1;
    private int activeTabIndex = 0;
    private String defaultMobileUa;

    private boolean expanded = false;
    private boolean fullScreen = false;
    private boolean darkTheme = true;
    private boolean destroyed = false;
    private volatile boolean activityPaused = false;
    private volatile boolean agentPaused = false;
    private float splitFraction = 0.56f;
    private int currentSheetHeight = 0;
    private ValueAnimator heightAnimator;
    private Runnable hudHideRunnable;
    private Thread portScannerThread;

    public NativeBrowserController(Activity activity, ThemeManager themeManager,
                                   FrameLayout hostRoot, WebView chatWebView) {
        this.activity = activity;
        this.hostRoot = hostRoot;
        this.chatWebView = chatWebView;
        this.darkTheme = themeManager != null && themeManager.isDark();

        if ((activity.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            try {
                WebView.setWebContentsDebuggingEnabled(true);
            } catch (Exception ignored) {
            }
        }

        // Main browser sheet
        sheetContainer = new LinearLayout(activity);
        sheetContainer.setOrientation(LinearLayout.VERTICAL);
        sheetContainer.setVisibility(View.GONE);
        sheetContainer.setClickable(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            sheetContainer.setElevation(dp(12));
        }

        // Draggable top handle bar
        dragHandleBar = new FrameLayout(activity);
        dragHandlePill = new View(activity);
        FrameLayout.LayoutParams handleLp = new FrameLayout.LayoutParams(dp(40), dp(4));
        handleLp.gravity = Gravity.CENTER;
        dragHandleBar.addView(dragHandlePill, handleLp);

        // Multi-tab + Localhost Preview chips strip
        tabScroll = new HorizontalScrollView(activity);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabStrip = new LinearLayout(activity);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setGravity(Gravity.CENTER_VERTICAL);
        tabStrip.setPadding(dp(8), dp(2), dp(8), dp(4));
        tabScroll.addView(tabStrip, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Toolbar with pixel-perfect VectorDrawable icons
        toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(4), dp(2), dp(4), dp(6));

        btnBack = makeIconButton();
        btnForward = makeIconButton();
        btnDevice = makeIconButton();
        btnRotate = makeIconButton();
        btnRotate.setVisibility(View.GONE);
        btnDevTools = makeIconButton();
        btnMore = makeIconButton();
        btnClose = makeIconButton();

        // Sleek omnibox (security icon + URL + inline reload/stop)
        omnibox = new LinearLayout(activity);
        omnibox.setOrientation(LinearLayout.HORIZONTAL);
        omnibox.setGravity(Gravity.CENTER_VERTICAL);
        omnibox.setPadding(dp(8), 0, dp(4), 0);

        securityIcon = new ImageView(activity);
        securityIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(18), dp(18)));

        urlInput = new EditText(activity);
        urlInput.setSingleLine(true);
        urlInput.setBackground(null);
        urlInput.setHint("Search or enter URL");
        urlInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        urlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlInput.setPadding(dp(6), dp(4), dp(4), dp(4));
        urlInput.setSelectAllOnFocus(true);

        btnReload = new ImageView(activity);
        btnReload.setClickable(true);
        btnReload.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));

        omnibox.addView(securityIcon);
        omnibox.addView(urlInput, new LinearLayout.LayoutParams(0, dp(34), 1f));
        omnibox.addView(btnReload);

        LinearLayout.LayoutParams omniParams = new LinearLayout.LayoutParams(0, dp(34), 1f);
        omniParams.setMargins(dp(4), 0, dp(4), 0);

        toolbar.addView(btnBack);
        toolbar.addView(btnForward);
        toolbar.addView(omnibox, omniParams);
        toolbar.addView(btnDevice);
        toolbar.addView(btnRotate);
        toolbar.addView(btnDevTools);
        toolbar.addView(btnMore);
        toolbar.addView(btnClose);

        // Collapsible Find-in-Page bar
        findBar = new LinearLayout(activity);
        findBar.setOrientation(LinearLayout.HORIZONTAL);
        findBar.setGravity(Gravity.CENTER_VERTICAL);
        findBar.setPadding(dp(8), dp(4), dp(8), dp(4));
        findBar.setVisibility(View.GONE);
        findInput = new EditText(activity);
        findInput.setSingleLine(true);
        findInput.setHint("Find in page...");
        findInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        findInput.setPadding(dp(8), dp(4), dp(8), dp(4));
        btnFindPrev = makeIconButton();
        btnFindNext = makeIconButton();
        btnFindClose = makeIconButton();
        findBar.addView(findInput, new LinearLayout.LayoutParams(0, dp(30), 1f));
        findBar.addView(btnFindPrev);
        findBar.addView(btnFindNext);
        findBar.addView(btnFindClose);

        // Thin animated progress bar
        progressBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);

        // WebView container + Live Agent Action HUD overlay
        webViewFrame = new FrameLayout(activity);
        webViewSlot = new FrameLayout(activity);
        webViewFrame.addView(webViewSlot, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        agentHud = new TextView(activity);
        agentHud.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        agentHud.setTypeface(Typeface.DEFAULT_BOLD);
        agentHud.setTextColor(Color.WHITE);
        agentHud.setPadding(dp(12), dp(5), dp(12), dp(5));
        agentHud.setVisibility(View.GONE);
        GradientDrawable hudBg = new GradientDrawable();
        hudBg.setColor(Color.parseColor("#CC1D4ED8"));
        hudBg.setCornerRadius(dp(14));
        agentHud.setBackground(hudBg);
        FrameLayout.LayoutParams hudLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hudLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        hudLp.topMargin = dp(8);
        webViewFrame.addView(agentHud, hudLp);

        // On-device DevTools drawer
        devTools = new BrowserDevTools(activity, new BrowserDevTools.HostCallbacks() {
            @Override
            public void onEval(final String expression, final BrowserDevTools.ResultConsumer consumer) {
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            JSONObject res = evalJs(expression);
                            consumer.accept(res.opt("result") != null ? res.opt("result").toString() : "undefined", null);
                        } catch (Exception e) {
                            consumer.accept(null, e.getMessage());
                        }
                    }
                }).start();
            }

            @Override
            public void onToggleInspect(boolean enable) {
                setElementPickerActive(enable);
            }

            @Override
            public void onSendToChat(String message) {
                sendTextToChatComposer(message);
            }
        });

        sheetContainer.addView(dragHandleBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18)));
        sheetContainer.addView(tabScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sheetContainer.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sheetContainer.addView(findBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sheetContainer.addView(progressBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));
        sheetContainer.addView(webViewFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        sheetContainer.addView(devTools.getView(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        sheetLp.gravity = Gravity.BOTTOM;
        hostRoot.addView(sheetContainer, sheetLp);

        restoreSavedTabs();
        wireControls();
        wireDragHandle();
        wireOmniboxSwipe();
        applyTheme(darkTheme);
        startLocalhostScanner();
        BrowserPluginInstaller.ensureInstalledAsync(activity);

        bridgeServer = new BrowserBridgeServer(activity.getFilesDir(), this);
        bridgeServer.start();
    }

    /** Called from MainActivity onPause/onResume to pause port scanning in background. */
    public void setActivityPaused(boolean paused) {
        this.activityPaused = paused;
    }

    /** Called from AndroidBridge when user taps the top-bar Browser icon. */
    public void toggle() {
        if (expanded) {
            minimize();
        } else {
            expand();
        }
    }

    public boolean isExpanded() {
        return expanded;
    }

    public boolean hasActivePage() {
        for (BrowserTab t : tabs) {
            if (t.url != null && !t.url.isEmpty() && !"about:blank".equals(t.url)) {
                return true;
            }
        }
        return false;
    }

    private void notifyTopBarState() {
        if (chatWebView == null || destroyed) return;
        final boolean isExp = expanded;
        final boolean hasPage = hasActivePage();
        final int devCount;
        synchronized (activeDevPorts) {
            devCount = activeDevPorts.size();
        }
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                String js = "window.__agOnNativeBrowserState && window.__agOnNativeBrowserState("
                        + isExp + "," + hasPage + "," + devCount + ");";
                chatWebView.evaluateJavascript(js, null);
            }
        });
    }

    private void sendTextToChatComposer(final String text) {
        if (chatWebView == null || destroyed || TextUtils.isEmpty(text)) return;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                if (fullScreen) {
                    fullScreen = false;
                    animateToHeight(targetExpandedHeight(), null);
                    applyTheme(darkTheme);
                    syncUi();
                }
                String js = "(window.__agSendToChat ? window.__agSendToChat(" + JSONObject.quote(text) + ") : false)";
                chatWebView.evaluateJavascript(js, new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if ("true".equals(value)) {
                            showAgentHud("Inserted into chat");
                        } else {
                            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) {
                                cm.setPrimaryClip(ClipData.newPlainText("AGY Browser", text));
                            }
                            showAgentHud("Copied to clipboard · paste in chat");
                        }
                    }
                });
            }
        });
    }

    private void showAgentHud(final String label) {
        showHud(label, false);
    }

    private void showAgentActionHud(final String label) {
        showHud(label + " · Tap to pause", true);
    }

    private void showHud(final String label, final boolean isAgentAction) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                if (agentPaused && isAgentAction) {
                    renderPausedHud();
                    return;
                }
                GradientDrawable hudBg = new GradientDrawable();
                hudBg.setColor(agentPaused ? Color.parseColor("#D97706") : Color.parseColor("#CC1D4ED8"));
                hudBg.setCornerRadius(dp(14));
                agentHud.setBackground(hudBg);
                agentHud.setText(label);
                agentHud.setVisibility(View.VISIBLE);
                agentHud.setAlpha(0f);
                agentHud.animate().alpha(1f).setDuration(140).start();
                if (hudHideRunnable != null) mainHandler.removeCallbacks(hudHideRunnable);
                if (!agentPaused) {
                    hudHideRunnable = new Runnable() {
                        @Override
                        public void run() {
                            if (agentPaused) return;
                            agentHud.animate().alpha(0f).setDuration(220)
                                    .withEndAction(new Runnable() {
                                        @Override public void run() {
                                            if (!agentPaused) agentHud.setVisibility(View.GONE);
                                        }
                                    }).start();
                        }
                    };
                    mainHandler.postDelayed(hudHideRunnable, isAgentAction ? 2200 : 1500);
                }
            }
        });
    }

    private void renderPausedHud() {
        GradientDrawable hudBg = new GradientDrawable();
        hudBg.setColor(Color.parseColor("#D97706"));
        hudBg.setCornerRadius(dp(14));
        agentHud.setBackground(hudBg);
        agentHud.setText("Agent paused · Tap to resume");
        agentHud.setVisibility(View.VISIBLE);
        agentHud.setAlpha(1f);
        if (hudHideRunnable != null) mainHandler.removeCallbacks(hudHideRunnable);
    }

    private void saveTabs() {
        try {
            JSONArray arr = new JSONArray();
            for (BrowserTab t : tabs) {
                if (t.url != null && !t.url.isEmpty() && !"about:blank".equals(t.url)) {
                    arr.put(t.url);
                }
            }
            JSONObject state = new JSONObject();
            state.put("urls", arr);
            state.put("active", activeTabIndex);
            SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            prefs.edit().putString(KEY_SAVED_TABS, state.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private void restoreSavedTabs() {
        try {
            SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String raw = prefs.getString(KEY_SAVED_TABS, null);
            if (raw != null && !raw.isEmpty()) {
                JSONObject state = new JSONObject(raw);
                JSONArray urls = state.optJSONArray("urls");
                int savedActive = state.optInt("active", 0);
                if (urls != null && urls.length() > 0) {
                    int count = Math.min(urls.length(), 8);
                    for (int i = 0; i < count; i++) {
                        String u = urls.optString(i, "");
                        if (!u.isEmpty()) {
                            createTab(u, false);
                        }
                    }
                    if (!tabs.isEmpty()) {
                        selectTabIndex(Math.max(0, Math.min(savedActive, tabs.size() - 1)));
                        return;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        createTab("about:blank", true);
    }

    private void startLocalhostScanner() {
        portScannerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (!destroyed) {
                    try {
                        if (!activityPaused) {
                            List<Integer> found = new ArrayList<Integer>();
                            for (int port : DEV_PORTS) {
                                if (isLocalPortOpen(port)) {
                                    found.add(port);
                                }
                            }
                            boolean changed;
                            synchronized (activeDevPorts) {
                                changed = !found.equals(activeDevPorts);
                                if (changed) {
                                    activeDevPorts.clear();
                                    activeDevPorts.addAll(found);
                                }
                            }
                            if (changed) {
                                renderTabStrip();
                                notifyTopBarState();
                            }
                        }
                        Thread.sleep(4000);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        }, "agy-localhost-scanner");
        portScannerThread.setDaemon(true);
        portScannerThread.start();
    }

    private static boolean isLocalPortOpen(int port) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress("127.0.0.1", port), 120);
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try { s.close(); } catch (Exception ignored) {}
        }
    }

    /** Internal JS bridge installed on each browser tab for XHR/fetch capture & Tap-to-Inspect. */
    private final class PageInspectBridge {
        @JavascriptInterface
        public void onNetEvent(String method, String url, int status, long durationMs, String preview, String error) {
            devTools.addNetwork(method, url, status, durationMs, preview, error);
        }

        @JavascriptInterface
        public void onElementPicked(String json) {
            try {
                devTools.onElementInspected(new JSONObject(json));
            } catch (Exception ignored) {
            }
        }
    }

    private BrowserTab activeTab() {
        if (tabs.isEmpty()) createTab("about:blank", true);
        if (activeTabIndex < 0 || activeTabIndex >= tabs.size()) activeTabIndex = 0;
        return tabs.get(activeTabIndex);
    }

    private BrowserTab createTab(String initialUrl, boolean switchTo) {
        final WebView wv = new WebView(activity);
        wv.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setSupportZoom(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setSupportMultipleWindows(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
            CookieManager.getInstance().setAcceptCookie(true);
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try { ws.setOffscreenPreRaster(true); } catch (Exception ignored) {}
        }
        if (defaultMobileUa == null) {
            defaultMobileUa = ws.getUserAgentString();
        }

        wv.addJavascriptInterface(new PageInspectBridge(), "__agyBrowserInternal");

        // Native pull-to-refresh when WebView is scrolled to top
        wv.setOnTouchListener(new View.OnTouchListener() {
            float startY = -1f;
            boolean armed = false;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startY = wv.getScrollY() == 0 ? event.getRawY() : -1f;
                        armed = false;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (startY >= 0 && wv.getScrollY() == 0) {
                            float dy = event.getRawY() - startY;
                            if (dy > dp(88) && !armed) {
                                armed = true;
                                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                                showAgentHud("Release to reload");
                            }
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (armed && event.getActionMasked() == MotionEvent.ACTION_UP) {
                            wv.reload();
                        }
                        startY = -1f;
                        armed = false;
                        break;
                }
                return false;
            }
        });

        final BrowserTab tab = new BrowserTab(nextTabId++, wv);
        applyDeviceSettings(tab);

        wv.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimetype, long contentLength) {
                FileDownloader.handleDownload(activity, wv, url, userAgent,
                        contentDisposition, mimetype, contentLength);
            }
        });

        wv.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                tab.loading = true;
                if (url != null) tab.url = url;
                syncUi();
                notifyTopBarState();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                tab.loading = false;
                if (url != null) tab.url = url;
                if (view.getTitle() != null && !view.getTitle().isEmpty()) {
                    tab.title = view.getTitle();
                }
                injectViewportAndHooks(tab);
                saveTabs();
                syncUi();
                notifyTopBarState();
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (devTools.isVisible() && request != null && request.getUrl() != null) {
                    String u = request.getUrl().toString();
                    if (!u.contains("googlevideo.com") && !u.endsWith(".ts") && !u.endsWith(".m4s")) {
                        devTools.addNetwork(request.getMethod(), u, 0, -1, null, null);
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
                super.onReceivedHttpError(view, request, errorResponse);
                if (request != null && request.getUrl() != null && errorResponse != null) {
                    devTools.addNetwork(request.getMethod(), request.getUrl().toString(),
                            errorResponse.getStatusCode(), -1, null, errorResponse.getReasonPhrase());
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && request != null && request.getUrl() != null) {
                    CharSequence desc = error != null ? error.getDescription() : "Error";
                    devTools.addNetwork(request.getMethod(), request.getUrl().toString(),
                            0, -1, null, desc != null ? desc.toString() : "Error");
                }
            }
        });

        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (tab != activeTab()) return;
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                } else {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                }
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.isEmpty()) {
                    tab.title = title;
                    renderTabStrip();
                }
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage cm) {
                if (cm != null) {
                    devTools.addConsole(
                            cm.messageLevel() != null ? cm.messageLevel().name() : "LOG",
                            cm.message(), cm.sourceId(), cm.lineNumber());
                }
                return true;
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView.HitTestResult hit = view.getHitTestResult();
                if (hit != null && hit.getExtra() != null) {
                    createTab(hit.getExtra(), true);
                    return false;
                }
                return false;
            }
        });

        tabs.add(tab);
        if (switchTo) {
            selectTabIndex(tabs.size() - 1);
        } else {
            renderTabStrip();
        }
        if (initialUrl != null && !initialUrl.isEmpty() && !"about:blank".equals(initialUrl)) {
            wv.loadUrl(normalizeUrl(initialUrl));
        }
        return tab;
    }

    private void selectTabIndex(int idx) {
        if (idx < 0 || idx >= tabs.size()) return;
        activeTabIndex = idx;
        BrowserTab t = tabs.get(idx);
        webViewSlot.removeAllViews();
        if (t.webView.getParent() instanceof ViewGroup) {
            ((ViewGroup) t.webView.getParent()).removeView(t.webView);
        }
        webViewSlot.addView(t.webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        syncUi();
    }

    private void closeTabIndex(int idx) {
        if (idx < 0 || idx >= tabs.size()) return;
        BrowserTab removed = tabs.remove(idx);
        try {
            removed.webView.stopLoading();
            if (removed.webView.getParent() instanceof ViewGroup) {
                ((ViewGroup) removed.webView.getParent()).removeView(removed.webView);
            }
            removed.webView.destroy();
        } catch (Exception ignored) {
        }
        if (tabs.isEmpty()) {
            createTab("about:blank", true);
            minimize();
            return;
        }
        if (activeTabIndex >= tabs.size()) activeTabIndex = tabs.size() - 1;
        selectTabIndex(activeTabIndex);
        saveTabs();
        notifyTopBarState();
    }

    private void applyDeviceSettings(BrowserTab tab) {
        WebSettings ws = tab.webView.getSettings();
        boolean useWide = tab.preset != DevicePreset.NATIVE;
        ws.setUserAgentString(tab.preset.desktopUa ? DESKTOP_UA : defaultMobileUa);
        ws.setUseWideViewPort(useWide);
        ws.setLoadWithOverviewMode(useWide);
        if (!useWide) {
            tab.webView.setInitialScale(0);
        }
        applyForceDark(tab);
    }

    @SuppressWarnings("deprecation")
    private void applyForceDark(BrowserTab tab) {
        WebSettings ws = tab.webView.getSettings();
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                ws.setAlgorithmicDarkeningAllowed(tab.forceDark);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ws.setForceDark(tab.forceDark ? WebSettings.FORCE_DARK_ON : WebSettings.FORCE_DARK_OFF);
            }
        } catch (Exception ignored) {
        }
    }

    private void injectViewportAndHooks(BrowserTab tab) {
        // 1. Viewport emulation if a device preset is active
        int tw = tab.targetWidth();
        if (tw > 0) {
            int pxW = tab.webView.getWidth();
            float density = activity.getResources().getDisplayMetrics().density;
            float dpW = pxW > 0 ? (pxW / density) : 400f;
            float scale = Math.max(0.25f, Math.min(1.0f, dpW / (float) tw));
            String vpJs = "(() => {"
                    + "let m = document.querySelector('meta[name=\"viewport\"]');"
                    + "if (!m) { m = document.createElement('meta'); m.name = 'viewport'; document.head && document.head.appendChild(m); }"
                    + "if (m) m.setAttribute('content', 'width=" + tw + ", initial-scale="
                    + String.format(Locale.US, "%.3f", scale) + ", user-scalable=yes');"
                    + "})()";
            tab.webView.evaluateJavascript(vpJs, null);
        }

        // 2. Non-intrusive fetch/XHR network observer (status, duration ms, body preview)
        String netHook = "(() => {"
                + "if (window.__agyNetHookInstalled || !window.__agyBrowserInternal) return;"
                + "window.__agyNetHookInstalled = true;"
                + "const origFetch = window.fetch;"
                + "if (origFetch) {"
                + "  window.fetch = async function(input, init) {"
                + "    const t0 = Date.now();"
                + "    const method = (init && init.method) || (input && input.method) || 'GET';"
                + "    const url = typeof input === 'string' ? input : (input && input.url) || '';"
                + "    try {"
                + "      const res = await origFetch.apply(this, arguments);"
                + "      const dt = Date.now() - t0;"
                + "      let preview = '';"
                + "      try { const ct = res.headers.get('content-type') || ''; const cl = Number(res.headers.get('content-length') || 0); if ((ct.includes('json') || ct.includes('text')) && cl < 32768 && !String(url).includes('googlevideo.com')) preview = (await res.clone().text()).slice(0, 160); } catch(_) {}"
                + "      window.__agyBrowserInternal.onNetEvent(String(method).toUpperCase(), String(url), res.status, dt, preview, '');"
                + "      return res;"
                + "    } catch (e) {"
                + "      window.__agyBrowserInternal.onNetEvent(String(method).toUpperCase(), String(url), 0, Date.now() - t0, '', String(e));"
                + "      throw e;"
                + "    }"
                + "  };"
                + "}"
                + "const origOpen = XMLHttpRequest.prototype.open;"
                + "const origSend = XMLHttpRequest.prototype.send;"
                + "XMLHttpRequest.prototype.open = function(m, u) { this.__agyM = m; this.__agyU = u; return origOpen.apply(this, arguments); };"
                + "XMLHttpRequest.prototype.send = function() {"
                + "  const t0 = Date.now();"
                + "  this.addEventListener('loadend', () => {"
                + "    try {"
                + "      const preview = typeof this.responseText === 'string' ? this.responseText.slice(0, 180) : '';"
                + "      window.__agyBrowserInternal.onNetEvent(String(this.__agyM || 'GET').toUpperCase(), String(this.__agyU || ''), this.status || 0, Date.now() - t0, preview, '');"
                + "    } catch(_) {}"
                + "  });"
                + "  return origSend.apply(this, arguments);"
                + "};"
                + "})()";
        tab.webView.evaluateJavascript(netHook, null);

        // 3. CSS fallback dark mode if toggled on
        if (tab.forceDark) {
            String darkCss = "(() => {"
                    + "if (document.getElementById('__agy_dark_css')) return;"
                    + "const s = document.createElement('style'); s.id = '__agy_dark_css';"
                    + "s.textContent = 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #101010 !important; } img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; }';"
                    + "document.head && document.head.appendChild(s);"
                    + "})()";
            tab.webView.evaluateJavascript(darkCss, null);
        } else {
            tab.webView.evaluateJavascript(
                    "(() => { const s = document.getElementById('__agy_dark_css'); if (s) s.remove(); })()", null);
        }
    }

    private void setElementPickerActive(final boolean enable) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                WebView wv = activeTab().webView;
                if (enable) {
                    showAgentHud("Tap any element to inspect");
                    String js = "(() => {"
                            + "const old = document.getElementById('__agy_picker_shield__'); if (old) old.remove();"
                            + "const shield = document.createElement('div');"
                            + "shield.id = '__agy_picker_shield__';"
                            + "shield.style.cssText = 'position:fixed;inset:0;z-index:2147483647;background:rgba(59,130,246,0.06);touch-action:none;cursor:crosshair;';"
                            + "const pickAt = (x, y) => {"
                            + "  shield.remove();"
                            + "  const el = document.elementFromPoint(x, y);"
                            + "  if (!el) return;"
                            + "  const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);"
                            + "  const box = document.createElement('div');"
                            + "  box.style.cssText = 'position:fixed;pointer-events:none;z-index:2147483647;border:2px solid #3B82F6;background:rgba(59,130,246,0.18);left:' + r.left + 'px;top:' + r.top + 'px;width:' + r.width + 'px;height:' + r.height + 'px;border-radius:3px;';"
                            + "  document.body.appendChild(box); setTimeout(() => box.remove(), 1200);"
                            + "  const cls = (el.className && typeof el.className === 'string') ? el.className.trim().split(/\\s+/).filter(Boolean).slice(0,2).join('.') : '';"
                            + "  const sel = el.id ? '#' + CSS.escape(el.id) : el.tagName.toLowerCase() + (cls ? '.' + cls : '');"
                            + "  const info = { tag: el.tagName.toLowerCase(), selector: sel, text: (el.innerText || el.value || '').trim().slice(0, 120),"
                            + "    box: { x: Math.round(r.left), y: Math.round(r.top), width: Math.round(r.width), height: Math.round(r.height) },"
                            + "    styles: { display: cs.display, color: cs.color, background: cs.backgroundColor, fontSize: cs.fontSize, padding: cs.padding, margin: cs.margin } };"
                            + "  window.__agyBrowserInternal && window.__agyBrowserInternal.onElementPicked(JSON.stringify(info));"
                            + "};"
                            + "shield.addEventListener('touchend', (e) => { e.preventDefault(); e.stopPropagation(); const t = e.changedTouches && e.changedTouches[0]; if (t) pickAt(t.clientX, t.clientY); }, { passive: false });"
                            + "shield.addEventListener('click', (e) => { e.preventDefault(); e.stopPropagation(); pickAt(e.clientX, e.clientY); });"
                            + "document.documentElement.appendChild(shield);"
                            + "})()";
                    wv.evaluateJavascript(js, null);
                } else {
                    wv.evaluateJavascript(
                            "(() => { const s = document.getElementById('__agy_picker_shield__'); if (s) s.remove(); })()",
                            null);
                }
            }
        });
    }

    private void wireControls() {
        agentHud.setClickable(true);
        agentHud.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                agentPaused = !agentPaused;
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (agentPaused) {
                    renderPausedHud();
                } else {
                    showAgentHud("Agent resumed");
                }
            }
        });
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (activeTab().webView.canGoBack()) activeTab().webView.goBack();
            }
        });
        btnForward.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (activeTab().webView.canGoForward()) activeTab().webView.goForward();
            }
        });
        btnReload.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                BrowserTab t = activeTab();
                if (t.loading) t.webView.stopLoading();
                else t.webView.reload();
            }
        });
        btnDevice.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                BrowserTab t = activeTab();
                t.preset = t.preset.next();
                t.landscape = false;
                applyDeviceSettings(t);
                syncUi();
                showAgentHud("Viewport: " + (t.preset == DevicePreset.NATIVE ? "Native Mobile" : t.presetBadge()));
                t.webView.reload();
            }
        });
        btnRotate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                BrowserTab t = activeTab();
                t.landscape = !t.landscape;
                syncUi();
                showAgentHud("Rotated: " + t.presetBadge());
                injectViewportAndHooks(t);
            }
        });
        btnDevTools.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                devTools.toggle();
                syncUi();
            }
        });
        btnMore.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showOverflowMenu(v); }
        });
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { minimize(); }
        });
        btnFindPrev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { activeTab().webView.findNext(false); }
        });
        btnFindNext.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { activeTab().webView.findNext(true); }
        });
        btnFindClose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeFindBar(); }
        });
        findInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                activeTab().webView.findAllAsync(s != null ? s.toString() : "");
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        urlInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    String raw = urlInput.getText().toString().trim();
                    if (!raw.isEmpty()) {
                        activeTab().webView.loadUrl(normalizeUrl(raw));
                        hideKeyboard(urlInput);
                        activeTab().webView.requestFocus();
                    }
                    return true;
                }
                return false;
            }
        });
    }

    private void showOverflowMenu(View anchor) {
        final BrowserTab t = activeTab();
        PopupMenu menu = new PopupMenu(activity, anchor);
        String presetLabel = t.preset == DevicePreset.NATIVE ? "Native Mobile" : t.presetBadge();
        menu.getMenu().add(0, 1, 0, "Device: " + presetLabel + " (Next)");
        if (t.preset != DevicePreset.NATIVE) {
            menu.getMenu().add(0, 2, 1, t.landscape ? "Rotate to Portrait" : "Rotate to Landscape");
        }
        menu.getMenu().add(0, 3, 2, "Circle to Fix (Annotate -> Chat)");
        menu.getMenu().add(0, 4, 3, "Send Page / Selection to Chat");
        menu.getMenu().add(0, 5, 4, "Find in Page");
        menu.getMenu().add(0, 6, 5, t.forceDark ? "Force Dark Mode: ON" : "Force Dark Mode: OFF");
        menu.getMenu().add(0, 7, 6, fullScreen ? "Switch to Split Screen" : "Switch to Full Screen");
        menu.getMenu().add(0, 8, 7, "Copy URL");
        menu.getMenu().add(0, 9, 8, "Open in External Browser");

        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        t.preset = t.preset.next();
                        t.landscape = false;
                        applyDeviceSettings(t);
                        syncUi();
                        showAgentHud("Viewport: " + (t.preset == DevicePreset.NATIVE ? "Native Mobile" : t.presetBadge()));
                        t.webView.reload();
                        return true;
                    case 2:
                        t.landscape = !t.landscape;
                        syncUi();
                        showAgentHud("Rotated: " + t.presetBadge());
                        injectViewportAndHooks(t);
                        return true;
                    case 3:
                        launchAnnotator();
                        return true;
                    case 4:
                        sendCurrentPageToChat();
                        return true;
                    case 5:
                        findBar.setVisibility(View.VISIBLE);
                        findInput.requestFocus();
                        return true;
                    case 6:
                        t.forceDark = !t.forceDark;
                        applyForceDark(t);
                        injectViewportAndHooks(t);
                        syncUi();
                        showAgentHud(t.forceDark ? "Force Dark: ON" : "Force Dark: OFF");
                        return true;
                    case 7:
                        fullScreen = !fullScreen;
                        animateToHeight(targetExpandedHeight(), null);
                        applyTheme(darkTheme);
                        syncUi();
                        return true;
                    case 8:
                        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null && t.url != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("URL", t.url));
                            showAgentHud("Copied URL");
                        }
                        return true;
                    case 9:
                        if (t.url != null && !t.url.isEmpty() && !"about:blank".equals(t.url)) {
                            try {
                                activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(t.url)));
                            } catch (Exception ignored) {}
                        }
                        return true;
                }
                return false;
            }
        });
        menu.show();
    }

    private void closeFindBar() {
        findBar.setVisibility(View.GONE);
        findInput.setText("");
        activeTab().webView.clearMatches();
        hideKeyboard(findInput);
    }

    private void sendCurrentPageToChat() {
        final BrowserTab t = activeTab();
        t.webView.evaluateJavascript("window.getSelection ? String(window.getSelection()).trim() : ''",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        String sel = unquoteJsString(value);
                        StringBuilder msg = new StringBuilder();
                        msg.append("Browser page: ").append(t.title).append(" (").append(t.url).append(")");
                        if (sel != null && !sel.isEmpty()) {
                            msg.append("\nSelected text: \"").append(sel).append("\"");
                        }
                        sendTextToChatComposer(msg.toString());
                    }
                });
    }

    private void launchAnnotator() {
        final BrowserTab t = activeTab();
        final WebView wv = t.webView;
        final int w = wv.getWidth();
        final int h = wv.getHeight();
        if (w <= 0 || h <= 0) {
            showAgentHud("Open a page before annotating");
            return;
        }
        final Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        final Runnable openOverlay = new Runnable() {
            @Override
            public void run() {
                new BrowserAnnotatorOverlay(activity, hostRoot, bmp, new BrowserAnnotatorOverlay.Callback() {
                    @Override
                    public void onAnnotatedSaved(String filePath) {
                        sendTextToChatComposer("Annotated browser screenshot from " + t.url + ":\n" + filePath);
                    }
                }).show();
            }
        };
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity.getWindow() != null) {
            int[] loc = new int[2];
            wv.getLocationInWindow(loc);
            Rect rect = new Rect(loc[0], loc[1], loc[0] + w, loc[1] + h);
            try {
                PixelCopy.request(activity.getWindow(), rect, bmp, new PixelCopy.OnPixelCopyFinishedListener() {
                    @Override
                    public void onPixelCopyFinished(int copyResult) {
                        if (copyResult != PixelCopy.SUCCESS) {
                            Canvas c = new Canvas(bmp);
                            wv.draw(c);
                        }
                        mainHandler.post(openOverlay);
                    }
                }, mainHandler);
                return;
            } catch (Exception ignored) {
            }
        }
        Canvas c = new Canvas(bmp);
        wv.draw(c);
        openOverlay.run();
    }

    private void wireOmniboxSwipe() {
        omnibox.setOnTouchListener(new View.OnTouchListener() {
            float downX;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (tabs.size() <= 1) return false;
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    downX = event.getRawX();
                } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    float dx = event.getRawX() - downX;
                    if (Math.abs(dx) > dp(48)) {
                        int next = dx < 0
                                ? (activeTabIndex + 1) % tabs.size()
                                : (activeTabIndex - 1 + tabs.size()) % tabs.size();
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        selectTabIndex(next);
                        return true;
                    }
                }
                return false;
            }
        });
    }

    private void wireDragHandle() {
        dragHandleBar.setOnTouchListener(new View.OnTouchListener() {
            float startRawY;
            int startHeight;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int screenH = getHostHeight();
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (heightAnimator != null) heightAnimator.cancel();
                        startRawY = event.getRawY();
                        startHeight = currentSheetHeight;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int delta = Math.round(startRawY - event.getRawY());
                        int next = Math.max(dp(90), Math.min(screenH, startHeight + delta));
                        setSheetHeightImmediate(next);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        float ratio = (float) currentSheetHeight / Math.max(1, screenH);
                        if (ratio < 0.22f) {
                            minimize();
                        } else if (ratio > 0.88f) {
                            fullScreen = true;
                            animateToHeight(screenH, null);
                            applyTheme(darkTheme);
                            syncUi();
                        } else {
                            fullScreen = false;
                            splitFraction = Math.max(0.30f, Math.min(0.82f, ratio));
                            animateToHeight(Math.round(screenH * splitFraction), null);
                            applyTheme(darkTheme);
                            syncUi();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private int getHostHeight() {
        int h = hostRoot.getHeight();
        if (h <= 0) {
            DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            h = dm.heightPixels;
        }
        return h;
    }

    private int targetExpandedHeight() {
        int h = getHostHeight();
        return fullScreen ? h : Math.round(h * splitFraction);
    }

    private void setSheetHeightImmediate(int heightPx) {
        currentSheetHeight = Math.max(0, heightPx);
        ViewGroup.LayoutParams lp = sheetContainer.getLayoutParams();
        if (lp != null && lp.height != currentSheetHeight) {
            lp.height = currentSheetHeight;
            sheetContainer.setLayoutParams(lp);
        }
        if (chatWebView != null) {
            ViewGroup.LayoutParams clp = chatWebView.getLayoutParams();
            if (clp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) clp;
                int margin = fullScreen ? 0 : currentSheetHeight;
                if (mlp.bottomMargin != margin) {
                    mlp.bottomMargin = margin;
                    chatWebView.setLayoutParams(mlp);
                }
            }
        }
    }

    private void animateToHeight(int targetHeight, final Runnable onEnd) {
        if (heightAnimator != null) heightAnimator.cancel();
        heightAnimator = ValueAnimator.ofInt(currentSheetHeight, targetHeight);
        heightAnimator.setDuration(240);
        heightAnimator.setInterpolator(new DecelerateInterpolator(2.2f));
        heightAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                setSheetHeightImmediate((Integer) animation.getAnimatedValue());
            }
        });
        heightAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (onEnd != null) onEnd.run();
            }
        });
        heightAnimator.start();
    }

    private ImageView makeIconButton() {
        ImageView iv = new ImageView(activity);
        iv.setClickable(true);
        iv.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(32));
        lp.setMargins(dp(1), 0, dp(1), 0);
        iv.setLayoutParams(lp);
        return iv;
    }

    private void renderTabStrip() {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                tabStrip.removeAllViews();
                int activeBg = darkTheme ? Color.parseColor("#24262E") : Color.parseColor("#E4E6EB");
                int inactiveBg = darkTheme ? Color.parseColor("#17181C") : Color.parseColor("#F1F3F5");
                int fg = darkTheme ? Color.parseColor("#F4F4F5") : Color.parseColor("#18181B");
                int muted = darkTheme ? Color.parseColor("#9CA3AF") : Color.parseColor("#6B7280");

                for (int i = 0; i < tabs.size(); i++) {
                    final int idx = i;
                    BrowserTab t = tabs.get(i);
                    boolean active = (i == activeTabIndex);

                    LinearLayout chip = new LinearLayout(activity);
                    chip.setOrientation(LinearLayout.HORIZONTAL);
                    chip.setGravity(Gravity.CENTER_VERTICAL);
                    chip.setPadding(dp(10), dp(4), dp(6), dp(4));
                    GradientDrawable bg = new GradientDrawable();
                    bg.setColor(active ? activeBg : inactiveBg);
                    bg.setCornerRadius(dp(8));
                    chip.setBackground(bg);

                    TextView titleTv = new TextView(activity);
                    String label = !TextUtils.isEmpty(t.title) ? t.title : t.url;
                    if (label.length() > 16) label = label.substring(0, 16) + "\u2026";
                    if (active && !t.presetBadge().isEmpty()) {
                        label = label + " · " + t.presetBadge();
                    }
                    titleTv.setText(label);
                    titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    titleTv.setTextColor(active ? fg : muted);
                    titleTv.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                    chip.addView(titleTv);

                    ImageView closeBtn = new ImageView(activity);
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(18), dp(18));
                    clp.setMargins(dp(4), 0, 0, 0);
                    closeBtn.setLayoutParams(clp);
                    BrowserIcons.apply(closeBtn, BrowserIcons.Type.CLOSE, muted, 12);
                    closeBtn.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { closeTabIndex(idx); }
                    });
                    chip.addView(closeBtn);

                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { selectTabIndex(idx); }
                    });

                    LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, dp(26));
                    chipLp.setMargins(0, 0, dp(6), 0);
                    tabStrip.addView(chip, chipLp);
                }

                // + New Tab button
                ImageView addBtn = new ImageView(activity);
                addBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
                BrowserIcons.apply(addBtn, BrowserIcons.Type.PLUS, muted, 15);
                addBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        createTab("about:blank", true);
                        urlInput.requestFocus();
                    }
                });
                tabStrip.addView(addBtn);

                // Auto-detected localhost dev server 1-tap Preview chips
                List<Integer> portsCopy;
                synchronized (activeDevPorts) {
                    portsCopy = new ArrayList<Integer>(activeDevPorts);
                }
                for (final int port : portsCopy) {
                    TextView devChip = new TextView(activity);
                    devChip.setText("\u25CF :" + port);
                    devChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    devChip.setTypeface(Typeface.DEFAULT_BOLD);
                    devChip.setTextColor(Color.parseColor("#34D399"));
                    devChip.setPadding(dp(8), dp(3), dp(8), dp(3));
                    GradientDrawable dbg = new GradientDrawable();
                    dbg.setColor(darkTheme ? Color.parseColor("#132A22") : Color.parseColor("#DCFCE7"));
                    dbg.setCornerRadius(dp(8));
                    dbg.setStroke(dp(1), Color.parseColor("#10B981"));
                    devChip.setBackground(dbg);
                    devChip.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            activeTab().webView.loadUrl("http://127.0.0.1:" + port);
                        }
                    });
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, dp(24));
                    dlp.setMargins(dp(6), 0, 0, 0);
                    tabStrip.addView(devChip, dlp);
                }
            }
        });
    }

    public void applyTheme(final boolean dark) {
        this.darkTheme = dark;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                int bg = dark ? Color.parseColor("#101010") : Color.parseColor("#FFFFFF");
                int barBg = dark ? Color.parseColor("#16171B") : Color.parseColor("#F4F4F5");
                int omniBg = dark ? Color.parseColor("#23252C") : Color.parseColor("#E4E4E7");
                int fg = dark ? Color.parseColor("#F4F4F5") : Color.parseColor("#18181B");
                int hint = dark ? Color.parseColor("#9CA3AF") : Color.parseColor("#6B7280");
                int border = dark ? Color.parseColor("#2A2D36") : Color.parseColor("#D4D4D8");
                int pillHandleColor = dark ? Color.parseColor("#3F4350") : Color.parseColor("#CBD5E1");

                GradientDrawable sheetBg = new GradientDrawable();
                sheetBg.setColor(bg);
                float r = fullScreen ? 0f : dp(16);
                sheetBg.setCornerRadii(new float[]{r, r, r, r, 0f, 0f, 0f, 0f});
                sheetBg.setStroke(dp(1), border);
                sheetContainer.setBackground(sheetBg);

                GradientDrawable handleBg = new GradientDrawable();
                handleBg.setColor(pillHandleColor);
                handleBg.setCornerRadius(dp(2));
                dragHandlePill.setBackground(handleBg);

                sheetContainer.setPadding(0, 0, 0, 0);

                tabScroll.setBackgroundColor(barBg);
                toolbar.setBackgroundColor(barBg);
                findBar.setBackgroundColor(barBg);

                GradientDrawable omniDrawable = new GradientDrawable();
                omniDrawable.setColor(omniBg);
                omniDrawable.setCornerRadius(dp(16));
                omnibox.setBackground(omniDrawable);

                GradientDrawable findBg = new GradientDrawable();
                findBg.setColor(omniBg);
                findBg.setCornerRadius(dp(8));
                findInput.setBackground(findBg);
                findInput.setTextColor(fg);
                findInput.setHintTextColor(hint);

                urlInput.setTextColor(fg);
                urlInput.setHintTextColor(hint);

                devTools.applyTheme(dark);
                syncUi();
            }
        });
    }

    private int getStatusBarHeight() {
        int id = activity.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? activity.getResources().getDimensionPixelSize(id) : 0;
    }

    private void syncUi() {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                BrowserTab t = activeTab();
                int fg = darkTheme ? Color.parseColor("#E4E4E7") : Color.parseColor("#18181B");
                int muted = darkTheme ? Color.parseColor("#71717A") : Color.parseColor("#A1A1AA");
                int accent = Color.parseColor("#3B82F6");

                if (!urlInput.hasFocus()) {
                    urlInput.setText("about:blank".equals(t.url) ? "" : t.url);
                }

                boolean isHttps = t.url != null && t.url.startsWith("https://");
                BrowserIcons.apply(securityIcon,
                        isHttps ? BrowserIcons.Type.LOCK : BrowserIcons.Type.GLOBE,
                        isHttps ? Color.parseColor("#34D399") : muted, 13);

                BrowserIcons.apply(btnBack, BrowserIcons.Type.BACK,
                        t.webView.canGoBack() ? fg : muted, 18);
                BrowserIcons.apply(btnForward, BrowserIcons.Type.FORWARD,
                        t.webView.canGoForward() ? fg : muted, 18);
                BrowserIcons.apply(btnReload,
                        t.loading ? BrowserIcons.Type.STOP : BrowserIcons.Type.RELOAD, fg, 16);
                BrowserIcons.apply(btnDevice, t.preset.icon,
                        t.preset != DevicePreset.NATIVE ? accent : fg, 17);
                btnRotate.setVisibility(t.preset != DevicePreset.NATIVE ? View.VISIBLE : View.GONE);
                BrowserIcons.apply(btnRotate, BrowserIcons.Type.ROTATE,
                        t.landscape ? accent : fg, 15);
                BrowserIcons.apply(btnDevTools, BrowserIcons.Type.DEVTOOLS,
                        devTools.isVisible() ? accent : fg, 17);
                BrowserIcons.apply(btnMore, BrowserIcons.Type.MORE, fg, 18);
                BrowserIcons.apply(btnClose, BrowserIcons.Type.MINIMIZE, fg, 18);
                BrowserIcons.apply(btnFindPrev, BrowserIcons.Type.BACK, fg, 16);
                BrowserIcons.apply(btnFindNext, BrowserIcons.Type.FORWARD, fg, 16);
                BrowserIcons.apply(btnFindClose, BrowserIcons.Type.CLOSE, fg, 16);

                renderTabStrip();
            }
        });
    }

    public void expand() {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                expanded = true;
                sheetContainer.setVisibility(View.VISIBLE);
                sheetContainer.bringToFront();
                animateToHeight(targetExpandedHeight(), null);
                syncUi();
                notifyTopBarState();
            }
        });
    }

    public void minimize() {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                expanded = false;
                hideKeyboard(urlInput);
                animateToHeight(0, new Runnable() {
                    @Override
                    public void run() {
                        if (!expanded && !destroyed) {
                            sheetContainer.setVisibility(View.GONE);
                        }
                    }
                });
                notifyTopBarState();
            }
        });
    }

    public boolean handleBack() {
        if (!expanded) return false;
        if (findBar.getVisibility() == View.VISIBLE) {
            closeFindBar();
            return true;
        }
        if (devTools.isInspectMode()) {
            devTools.setInspectMode(false);
            return true;
        }
        if (devTools.isVisible()) {
            devTools.setVisible(false);
            syncUi();
            return true;
        }
        BrowserTab t = activeTab();
        if (t.webView.canGoBack()) {
            t.webView.goBack();
            return true;
        }
        minimize();
        return true;
    }

    public void destroy() {
        destroyed = true;
        if (portScannerThread != null) portScannerThread.interrupt();
        bridgeServer.stop();
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (heightAnimator != null) heightAnimator.cancel();
                    setSheetHeightImmediate(0);
                    hostRoot.removeView(sheetContainer);
                    for (BrowserTab t : tabs) {
                        t.webView.stopLoading();
                        t.webView.destroy();
                    }
                    tabs.clear();
                } catch (Exception e) {
                    Log.w(TAG, "Error destroying native browser", e);
                }
            }
        });
    }

    // ---- Bridge API methods ----

    public JSONObject open(final String url, final String mode) throws Exception {
        if (agentPaused) return new JSONObject().put("paused", true).put("message", "User paused agent browser control");
        showAgentActionHud("Opening browser...");
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                if ("full".equalsIgnoreCase(mode)) fullScreen = true;
                else if ("split".equalsIgnoreCase(mode)) fullScreen = false;
                expand();
                if (!TextUtils.isEmpty(url)) {
                    activeTab().webView.loadUrl(normalizeUrl(url));
                }
            }
        }, 5000);
        if (!TextUtils.isEmpty(url)) waitForLoad(4500);
        return getStatus();
    }

    public JSONObject close() throws Exception {
        runOnMainSync(new Runnable() {
            @Override public void run() { minimize(); }
        }, 3000);
        return getStatus();
    }

    public JSONObject navigate(final String url) throws Exception {
        if (agentPaused) return new JSONObject().put("paused", true).put("message", "User paused agent browser control");
        final String target = normalizeUrl(url);
        showAgentActionHud("Navigating...");
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                expand();
                activeTab().webView.loadUrl(target);
            }
        }, 5000);
        waitForLoad(5500);
        return getStatus();
    }

    public JSONObject history(final String action) throws Exception {
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                WebView wv = activeTab().webView;
                if ("back".equalsIgnoreCase(action) && wv.canGoBack()) wv.goBack();
                else if ("forward".equalsIgnoreCase(action) && wv.canGoForward()) wv.goForward();
                else wv.reload();
            }
        }, 5000);
        waitForLoad(3500);
        return getStatus();
    }

    public JSONObject setDesktopMode(final boolean desktop) throws Exception {
        return setDevicePreset(desktop ? "desktop" : "native", false);
    }

    public JSONObject setDevicePreset(final String presetName, final boolean landscape) throws Exception {
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                BrowserTab t = activeTab();
                if ("compact".equalsIgnoreCase(presetName)) t.preset = DevicePreset.COMPACT;
                else if ("tablet".equalsIgnoreCase(presetName)) t.preset = DevicePreset.TABLET;
                else if ("desktop".equalsIgnoreCase(presetName)) t.preset = DevicePreset.DESKTOP;
                else t.preset = DevicePreset.NATIVE;
                t.landscape = landscape;
                applyDeviceSettings(t);
                syncUi();
                t.webView.reload();
            }
        }, 4000);
        waitForLoad(4500);
        return getStatus();
    }

    public JSONObject setDevToolsVisible(final boolean show) throws Exception {
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                devTools.setVisible(show);
                syncUi();
            }
        }, 3000);
        return getStatus();
    }

    public JSONObject listTabs() throws Exception {
        final AtomicReference<JSONObject> ref = new AtomicReference<JSONObject>(new JSONObject());
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONArray arr = new JSONArray();
                    for (int i = 0; i < tabs.size(); i++) {
                        BrowserTab t = tabs.get(i);
                        arr.put(new JSONObject()
                                .put("index", i)
                                .put("id", t.id)
                                .put("url", t.url)
                                .put("title", t.title)
                                .put("active", i == activeTabIndex)
                                .put("preset", t.preset.name().toLowerCase(Locale.US))
                                .put("landscape", t.landscape)
                                .put("desktopMode", t.preset.desktopUa));
                    }
                    ref.set(new JSONObject().put("activeIndex", activeTabIndex).put("tabs", arr));
                } catch (JSONException ignored) {
                }
            }
        }, 3000);
        return ref.get();
    }

    public JSONObject newTab(final String url) throws Exception {
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                expand();
                createTab(url, true);
            }
        }, 5000);
        if (!TextUtils.isEmpty(url)) waitForLoad(4500);
        return listTabs();
    }

    public JSONObject switchTab(final int index) throws Exception {
        runOnMainSync(new Runnable() {
            @Override public void run() { selectTabIndex(index); }
        }, 3000);
        return listTabs();
    }

    public JSONObject closeTab(final int index) throws Exception {
        runOnMainSync(new Runnable() {
            @Override public void run() { closeTabIndex(index); }
        }, 3000);
        return listTabs();
    }

    public JSONObject getConsole() throws JSONException { return devTools.getConsoleJson(); }

    public JSONObject clearConsole() throws JSONException {
        devTools.clearConsole();
        return new JSONObject().put("cleared", true);
    }

    public JSONObject getNetwork() throws JSONException { return devTools.getNetworkJson(); }

    public JSONObject clearNetwork() throws JSONException {
        devTools.clearNetwork();
        return new JSONObject().put("cleared", true);
    }

    public JSONObject getStatus() throws Exception {
        final AtomicReference<JSONObject> ref = new AtomicReference<JSONObject>(new JSONObject());
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                BrowserTab t = activeTab();
                JSONObject o = new JSONObject();
                try {
                    String u = t.webView.getUrl();
                    String ti = t.webView.getTitle();
                    if (u != null) t.url = u;
                    if (ti != null && !ti.isEmpty()) t.title = ti;
                    JSONArray devArr = new JSONArray();
                    synchronized (activeDevPorts) {
                        for (int p : activeDevPorts) devArr.put(p);
                    }
                    o.put("visible", expanded);
                    o.put("fullScreen", fullScreen);
                    o.put("desktopMode", t.preset.desktopUa);
                    o.put("devicePreset", t.preset.name().toLowerCase(Locale.US));
                    o.put("landscape", t.landscape);
                    o.put("forceDark", t.forceDark);
                    o.put("devToolsVisible", devTools.isVisible());
                    o.put("detectedLocalhostPorts", devArr);
                    o.put("tabCount", tabs.size());
                    o.put("activeTabIndex", activeTabIndex);
                    o.put("url", t.url);
                    o.put("title", t.title);
                    o.put("canGoBack", t.webView.canGoBack());
                    o.put("canGoForward", t.webView.canGoForward());
                    o.put("width", t.webView.getWidth());
                    o.put("height", t.webView.getHeight());
                    o.put("engine", "android-webview");
                } catch (JSONException ignored) {
                }
                ref.set(o);
            }
        }, 4000);
        return ref.get();
    }

    public JSONObject readPage(int maxChars) throws Exception {
        showAgentHud("Agent reading page...");
        int clamped = Math.max(500, Math.min(30000, maxChars));
        String js = "(() => {"
                + "const makeSelector = (el) => {"
                + "  if (el.id) return '#' + CSS.escape(el.id);"
                + "  const name = el.getAttribute('name');"
                + "  if (name) return el.tagName.toLowerCase() + '[name=\"' + name.replace(/\"/g, '\\\\\"') + '\"]';"
                + "  const aria = el.getAttribute('aria-label');"
                + "  if (aria) return el.tagName.toLowerCase() + '[aria-label=\"' + aria.replace(/\"/g, '\\\\\"') + '\"]';"
                + "  const parts = []; let cur = el;"
                + "  for (let i = 0; i < 4 && cur && cur.nodeType === 1 && cur !== document.body; i++) {"
                + "    let tag = cur.tagName.toLowerCase(); let idx = 1; let sib = cur.previousElementSibling;"
                + "    while (sib) { if (sib.tagName === cur.tagName) idx++; sib = sib.previousElementSibling; }"
                + "    parts.unshift(tag + ':nth-of-type(' + idx + ')'); cur = cur.parentElement;"
                + "  } return parts.join(' > ');"
                + "};"
                + "const interactive = Array.from(document.querySelectorAll('a[href],button,input,textarea,select,[role=\"button\"]'))"
                + "  .filter(el => { const r = el.getBoundingClientRect(); return r.width > 0 && r.height > 0; })"
                + "  .slice(0, 60)"
                + "  .map(el => ({ tag: el.tagName.toLowerCase(), type: el.getAttribute('type') || undefined,"
                + "    text: (el.innerText || el.getAttribute('aria-label') || el.getAttribute('placeholder') || el.value || '').trim().slice(0, 80),"
                + "    href: el.getAttribute('href') || undefined, selector: makeSelector(el) }));"
                + "const text = (document.body ? document.body.innerText : '').replace(/\\s+\\n/g, '\\n').trim().slice(0, " + clamped + ");"
                + "return JSON.stringify({ url: location.href, title: document.title, text, interactive });"
                + "})()";
        String raw = evalJsRaw(js);
        if (raw == null || raw.isEmpty()) return new JSONObject().put("error", "Empty page result");
        return new JSONObject(raw);
    }

    public JSONObject click(String selector, Double x, Double y) throws Exception {
        if (agentPaused) return new JSONObject().put("paused", true).put("message", "User paused agent browser control");
        showAgentActionHud("Agent clicking...");
        if (!TextUtils.isEmpty(selector)) {
            String selJson = JSONObject.quote(selector);
            String js = "(() => {"
                    + "const el = document.querySelector(" + selJson + ");"
                    + "if (!el) return JSON.stringify({ found: false });"
                    + "el.scrollIntoView({ block: 'center', inline: 'center', behavior: 'smooth' });"
                    + "const prev = el.style.outline; el.style.outline = '2px solid #3B82F6'; setTimeout(() => { el.style.outline = prev; }, 650);"
                    + "el.focus && el.focus();"
                    + "el.click();"
                    + "return JSON.stringify({ found: true, tag: el.tagName, text: (el.innerText || el.value || '').trim().slice(0, 80) });"
                    + "})()";
            String raw = evalJsRaw(js);
            JSONObject res = raw != null ? new JSONObject(raw) : new JSONObject();
            if (!res.optBoolean("found", false)) {
                throw new Exception("Element not found for selector: " + selector);
            }
            return res;
        }
        final float fx = x != null ? x.floatValue() : 0f;
        final float fy = y != null ? y.floatValue() : 0f;
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                WebView wv = activeTab().webView;
                long now = SystemClock.uptimeMillis();
                MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, fx, fy, 0);
                MotionEvent up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, fx, fy, 0);
                wv.dispatchTouchEvent(down);
                wv.dispatchTouchEvent(up);
                down.recycle();
                up.recycle();
            }
        }, 4000);
        return new JSONObject().put("clicked", true).put("x", fx).put("y", fy);
    }

    public JSONObject typeText(String text, String selector, boolean pressEnter) throws Exception {
        if (agentPaused) return new JSONObject().put("paused", true).put("message", "User paused agent browser control");
        showAgentActionHud("Agent typing...");
        String textJson = JSONObject.quote(text != null ? text : "");
        String selJson = !TextUtils.isEmpty(selector) ? JSONObject.quote(selector) : "null";
        String js = "(() => {"
                + "const sel = " + selJson + ";"
                + "const el = sel ? document.querySelector(sel) : document.activeElement;"
                + "if (!el) return JSON.stringify({ ok: false, error: 'No target element' });"
                + "el.scrollIntoView && el.scrollIntoView({ block: 'center', behavior: 'smooth' });"
                + "const prev = el.style.outline; el.style.outline = '2px solid #3B82F6'; setTimeout(() => { el.style.outline = prev; }, 650);"
                + "el.focus && el.focus();"
                + "const val = " + textJson + ";"
                + "if ('value' in el) {"
                + "  const proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;"
                + "  const setter = Object.getOwnPropertyDescriptor(proto, 'value')?.set;"
                + "  if (setter) setter.call(el, (el.value || '') + val); else el.value = (el.value || '') + val;"
                + "  el.dispatchEvent(new Event('input', { bubbles: true }));"
                + "  el.dispatchEvent(new Event('change', { bubbles: true }));"
                + "} else if (el.isContentEditable) {"
                + "  document.execCommand('insertText', false, val);"
                + "}"
                + (pressEnter
                    ? "el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));"
                      + "el.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));"
                      + "if (el.form && el.form.requestSubmit) el.form.requestSubmit(); else if (el.form) el.form.submit();"
                    : "")
                + "return JSON.stringify({ ok: true });"
                + "})()";
        String raw = evalJsRaw(js);
        JSONObject res = raw != null ? new JSONObject(raw) : new JSONObject();
        if (!res.optBoolean("ok", false)) {
            throw new Exception(res.optString("error", "Failed to type text"));
        }
        return res;
    }

    public JSONObject scroll(double dx, double dy) throws Exception {
        if (agentPaused) return new JSONObject().put("paused", true).put("message", "User paused agent browser control");
        showAgentActionHud("Agent scrolling...");
        evalJsRaw("window.scrollBy({ left: " + dx + ", top: " + dy + ", behavior: 'smooth' }); 'ok'");
        return new JSONObject().put("scrolled", true).put("delta_x", dx).put("delta_y", dy);
    }

    public JSONObject evalJs(String expression) throws Exception {
        String wrapped = "(() => { try { const v = (" + expression + "); return JSON.stringify({ ok: true, result: v }); }"
                + " catch (e) { return JSON.stringify({ ok: false, error: String(e) }); } })()";
        String raw = evalJsRaw(wrapped);
        JSONObject res = raw != null ? new JSONObject(raw) : new JSONObject();
        if (!res.optBoolean("ok", false)) {
            throw new Exception(res.optString("error", "JS eval failed"));
        }
        return res;
    }

    public JSONObject captureScreenshot(final int quality) throws Exception {
        final AtomicReference<String> b64Ref = new AtomicReference<String>("");
        final AtomicReference<Integer> wRef = new AtomicReference<Integer>(0);
        final AtomicReference<Integer> hRef = new AtomicReference<Integer>(0);
        runOnMainSync(new Runnable() {
            @Override
            public void run() {
                WebView wv = activeTab().webView;
                int w = wv.getWidth();
                int h = wv.getHeight();
                if (w <= 0 || h <= 0) return;
                wRef.set(w);
                hRef.set(h);
                Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                wv.draw(canvas);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                int q = Math.max(30, Math.min(95, quality));
                bmp.compress(Bitmap.CompressFormat.JPEG, q, baos);
                bmp.recycle();
                b64Ref.set(Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP));
            }
        }, 5000);
        JSONObject out = getStatus();
        out.put("imageBase64", b64Ref.get());
        out.put("mimeType", "image/jpeg");
        out.put("width", wRef.get());
        out.put("height", hRef.get());
        return out;
    }

    private String evalJsRaw(final String script) throws Exception {
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<String> out = new AtomicReference<String>(null);
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (destroyed) {
                    latch.countDown();
                    return;
                }
                activeTab().webView.evaluateJavascript(script, new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        out.set(unquoteJsString(value));
                        latch.countDown();
                    }
                });
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new Exception("WebView JavaScript evaluation timed out");
        }
        return out.get();
    }

    private void waitForLoad(long maxWaitMs) {
        long deadline = System.currentTimeMillis() + maxWaitMs;
        try {
            Thread.sleep(300);
            while (System.currentTimeMillis() < deadline) {
                String state = evalJsRaw("document.readyState");
                if ("complete".equals(state) || "interactive".equals(state)) {
                    Thread.sleep(200);
                    break;
                }
                Thread.sleep(200);
            }
        } catch (Exception ignored) {
        }
    }

    private void runOnMainSync(final Runnable r, long timeoutMs) throws Exception {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
            return;
        }
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<Throwable> err = new AtomicReference<Throwable>(null);
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    r.run();
                } catch (Throwable t) {
                    err.set(t);
                } finally {
                    latch.countDown();
                }
            }
        });
        if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
            throw new Exception("UI thread action timed out");
        }
        if (err.get() != null) {
            throw new Exception(err.get().getMessage(), err.get());
        }
    }

    private static String unquoteJsString(String val) {
        if (val == null || "null".equals(val)) return null;
        if (val.length() >= 2 && val.startsWith("\"") && val.endsWith("\"")) {
            try {
                return new JSONObject("{\"v\":" + val + "}").getString("v");
            } catch (Exception ignored) {
                return val.substring(1, val.length() - 1);
            }
        }
        return val;
    }

    private static String normalizeUrl(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) return "about:blank";
        if (s.startsWith("http://") || s.startsWith("https://")
                || s.startsWith("about:") || s.startsWith("data:") || s.startsWith("file://")) {
            return s;
        }
        if (s.contains(" ") || !s.contains(".")) {
            return "https://www.google.com/search?q=" + s.replace(" ", "+");
        }
        if (s.startsWith("localhost") || s.startsWith("127.0.0.1")) {
            return "http://" + s;
        }
        return "https://" + s;
    }

    private void hideKeyboard(View v) {
        try {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Activity.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        } catch (Exception ignored) {
        }
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
