package com.agy.browser;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Zero-setup auto-installer for the bundled agy-browser MCP plugin & agent rules.
 * Runs once on a background thread at app launch so every Antigravity conversation
 * (in both com.agy and com.agy.dev) automatically has native browser_* MCP tools.
 */
final class BrowserPluginInstaller {

    private static final String TAG = "BrowserPluginInstaller";

    private BrowserPluginInstaller() {}

    static void ensureInstalledAsync(final Context context) {
        final Context appCtx = context.getApplicationContext();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    install(appCtx);
                } catch (Exception e) {
                    Log.w(TAG, "Auto-install of agy-browser plugin skipped: " + e.getMessage());
                }
            }
        }, "agy-browser-plugin-install");
        t.setDaemon(true);
        t.start();
    }

    private static void install(Context context) throws Exception {
        AssetManager am = context.getAssets();
        // Verify bundled binary exists in APK assets
        try {
            InputStream test = am.open("browser/agy-browser");
            test.close();
        } catch (Exception e) {
            return; // Not bundled in this build
        }

        File filesDir = context.getFilesDir();
        String home = filesDir.getAbsolutePath();
        File pluginDir = new File(filesDir, ".gemini/config/plugins/agy-browser");
        File binDir = new File(pluginDir, "bin");
        File uiDir = new File(pluginDir, "ui");
        File rulesDir = new File(pluginDir, "rules");
        File assetsDir = new File(pluginDir, "assets");
        binDir.mkdirs();
        uiDir.mkdirs();
        rulesDir.mkdirs();
        assetsDir.mkdirs();

        File binFile = new File(binDir, "agy-browser");
        File tmpBin = new File(binDir, "agy-browser.tmp");
        copyAsset(am, "browser/agy-browser", tmpBin);
        tmpBin.setExecutable(true, false);
        if (!tmpBin.renameTo(binFile)) {
            binFile.delete();
            tmpBin.renameTo(binFile);
        }
        binFile.setExecutable(true, false);

        try {
            copyAsset(am, "browser/app.html", new File(uiDir, "app.html"));
        } catch (Exception ignored) {
        }

        String pluginJson = "{\n"
                + "  \"name\": \"agy-browser\",\n"
                + "  \"displayName\": \"AGY Browser\",\n"
                + "  \"version\": \"0.4.0\",\n"
                + "  \"description\": \"Built-in native 120 FPS Android WebView browser + on-device DevTools MCP integration.\",\n"
                + "  \"license\": \"MIT\",\n"
                + "  \"logo\": \"assets/logo.svg\"\n"
                + "}\n";
        writeString(new File(pluginDir, "plugin.json"), pluginJson);

        String mcpJson = "{\n"
                + "  \"mcpServers\": {\n"
                + "    \"browser\": {\n"
                + "      \"command\": \"" + home + "/.gemini/config/plugins/agy-browser/bin/agy-browser\",\n"
                + "      \"args\": [\n"
                + "        \"--data-dir=" + home + "/.gemini/antigravity-app/plugin_data/agy-browser\",\n"
                + "        \"--app-html=" + home + "/.gemini/config/plugins/agy-browser/ui/app.html\"\n"
                + "      ]\n"
                + "    }\n"
                + "  }\n"
                + "}\n";
        writeString(new File(pluginDir, "mcp_config.json"), mcpJson);

        String logoSvg = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"#FFFFFF\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\">"
                + "<circle cx=\"12\" cy=\"12\" r=\"10\"/>"
                + "<line x1=\"2\" y1=\"12\" x2=\"22\" y2=\"12\"/>"
                + "<path d=\"M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z\"/>"
                + "</svg>\n";
        writeString(new File(assetsDir, "logo.svg"), logoSvg);

        String rulesMd = "# Native In-App Browser Rules (AGY Browser)\n\n"
                + "Antigravity for Android includes a native 120 FPS Android WebView split-screen browser via the `agy-browser_browser` MCP server.\n\n"
                + "- Use `browser_open` / `browser_navigate` to open websites or `localhost` dev servers directly inside the app's split-screen browser.\n"
                + "- Use `browser_read_page`, `browser_click`, `browser_type`, `browser_scroll`, `browser_eval`, and `browser_history` to inspect and interact with pages.\n"
                + "- Use `browser_console` and `browser_network` to read live JS errors, console logs, and `fetch`/`XHR` API responses.\n"
                + "- Use `browser_tabs` to manage multiple tabs and `browser_desktop_mode` to switch between Mobile and Desktop layouts.\n";
        writeString(new File(rulesDir, "AGENTS.md"), rulesMd);

        Log.i(TAG, "Installed built-in agy-browser MCP plugin into " + pluginDir.getAbsolutePath());
    }

    private static void copyAsset(AssetManager am, String assetPath, File dst) throws Exception {
        InputStream in = am.open(assetPath);
        try {
            FileOutputStream out = new FileOutputStream(dst);
            try {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }

    private static void writeString(File dst, String content) throws Exception {
        FileOutputStream out = new FileOutputStream(dst);
        try {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        } finally {
            out.close();
        }
    }
}
