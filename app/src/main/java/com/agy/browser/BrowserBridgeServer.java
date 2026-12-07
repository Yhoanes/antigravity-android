package com.agy.browser;

import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight 127.0.0.1 HTTP JSON bridge for NativeBrowserController.
 * Authenticated via a per-launch random Bearer token stored in a 0600 file
 * inside the app's private files directory.
 */
final class BrowserBridgeServer {

    private static final String TAG = "BrowserBridgeServer";
    private static final String STATE_FILENAME = ".agy-browser-bridge.json";

    private final File filesDir;
    private final NativeBrowserController controller;
    private final String authToken;
    private final ExecutorService pool = Executors.newCachedThreadPool();

    private volatile boolean running = false;
    private ServerSocket serverSocket;
    private Thread acceptThread;

    BrowserBridgeServer(File filesDir, NativeBrowserController controller) {
        this.filesDir = filesDir;
        this.controller = controller;
        this.authToken = generateToken();
    }

    void start() {
        if (running) return;
        running = true;
        acceptThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    serverSocket = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
                    int port = serverSocket.getLocalPort();
                    writeStateFile(port);
                    Log.i(TAG, "Native browser bridge listening on 127.0.0.1:" + port);
                    while (running) {
                        final Socket client = serverSocket.accept();
                        pool.execute(new Runnable() {
                            @Override
                            public void run() {
                                handleClient(client);
                            }
                        });
                    }
                } catch (IOException e) {
                    if (running) {
                        Log.w(TAG, "Bridge server stopped: " + e.getMessage());
                    }
                }
            }
        }, "agy-browser-bridge");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    void stop() {
        running = false;
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
        }
        pool.shutdownNow();
        try {
            File f = new File(filesDir, STATE_FILENAME);
            if (f.exists()) {
                f.delete();
            }
        } catch (Exception ignored) {
        }
    }

    private void handleClient(Socket socket) {
        try {
            socket.setSoTimeout(15000);
            InputStream in = new BufferedInputStream(socket.getInputStream());
            OutputStream out = socket.getOutputStream();

            String requestLine = readLine(in);
            if (requestLine == null || requestLine.isEmpty()) {
                return;
            }
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) {
                writeJson(out, 400, new JSONObject().put("error", "Bad request"));
                return;
            }
            String method = parts[0].toUpperCase(Locale.US);
            String path = parts[1];
            int qIdx = path.indexOf('?');
            if (qIdx >= 0) {
                path = path.substring(0, qIdx);
            }

            Map<String, String> headers = new HashMap<String, String>();
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    headers.put(
                            line.substring(0, colon).trim().toLowerCase(Locale.US),
                            line.substring(colon + 1).trim());
                }
            }

            String auth = headers.get("authorization");
            if (!("Bearer " + authToken).equals(auth)) {
                writeJson(out, 401, new JSONObject().put("error", "Unauthorized"));
                return;
            }

            int contentLength = 0;
            if (headers.containsKey("content-length")) {
                try {
                    contentLength = Integer.parseInt(headers.get("content-length"));
                } catch (NumberFormatException ignored) {
                }
            }

            JSONObject body = new JSONObject();
            if (contentLength > 0 && contentLength < 1024 * 1024) {
                byte[] buf = new byte[contentLength];
                int read = 0;
                while (read < contentLength) {
                    int n = in.read(buf, read, contentLength - read);
                    if (n < 0) break;
                    read += n;
                }
                String raw = new String(buf, 0, read, StandardCharsets.UTF_8).trim();
                if (!raw.isEmpty()) {
                    body = new JSONObject(raw);
                }
            }

            JSONObject result = dispatch(method, path, body);
            writeJson(out, 200, result);
        } catch (Exception e) {
            try {
                writeJson(socket.getOutputStream(), 500,
                        new JSONObject().put("error", e.getMessage() != null ? e.getMessage() : e.toString()));
            } catch (Exception ignored) {
            }
        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private JSONObject dispatch(String method, String path, JSONObject body) throws Exception {
        if ("GET".equals(method) && "/status".equals(path)) {
            return controller.getStatus();
        }
        if ("/open".equals(path)) {
            return controller.open(body.optString("url", ""), body.optString("mode", ""));
        }
        if ("/close".equals(path)) {
            return controller.close();
        }
        if ("/navigate".equals(path)) {
            return controller.navigate(body.optString("url", "about:blank"));
        }
        if ("/history".equals(path)) {
            return controller.history(body.optString("action", "reload"));
        }
        if ("/read_page".equals(path)) {
            return controller.readPage(body.optInt("max_chars", 8000));
        }
        if ("/click".equals(path)) {
            Double x = body.has("x") ? body.optDouble("x") : null;
            Double y = body.has("y") ? body.optDouble("y") : null;
            return controller.click(body.optString("selector", ""), x, y);
        }
        if ("/type".equals(path)) {
            return controller.typeText(
                    body.optString("text", ""),
                    body.optString("selector", ""),
                    body.optBoolean("press_enter", false));
        }
        if ("/scroll".equals(path)) {
            return controller.scroll(
                    body.optDouble("delta_x", 0.0),
                    body.optDouble("delta_y", 400.0));
        }
        if ("/eval".equals(path)) {
            return controller.evalJs(body.optString("expression", "null"));
        }
        if ("/screenshot".equals(path)) {
            return controller.captureScreenshot(body.optInt("quality", 70));
        }
        if ("/console".equals(path)) {
            return controller.getConsole();
        }
        if ("/console/clear".equals(path)) {
            return controller.clearConsole();
        }
        if ("/network".equals(path)) {
            return controller.getNetwork();
        }
        if ("/network/clear".equals(path)) {
            return controller.clearNetwork();
        }
        if ("/devtools".equals(path)) {
            return controller.setDevToolsVisible(body.optBoolean("visible", true));
        }
        if ("/desktop_mode".equals(path)) {
            return controller.setDesktopMode(body.optBoolean("enabled", true));
        }
        if ("/device_preset".equals(path)) {
            return controller.setDevicePreset(
                    body.optString("preset", "native"),
                    body.optBoolean("landscape", false));
        }
        if ("/tabs".equals(path)) {
            return controller.listTabs();
        }
        if ("/tabs/new".equals(path)) {
            return controller.newTab(body.optString("url", "about:blank"));
        }
        if ("/tabs/switch".equals(path)) {
            return controller.switchTab(body.optInt("index", 0));
        }
        if ("/tabs/close".equals(path)) {
            return controller.closeTab(body.optInt("index", 0));
        }
        throw new Exception("Unknown endpoint: " + method + " " + path);
    }

    private void writeStateFile(int port) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("port", port);
            obj.put("token", authToken);
            obj.put("pid", android.os.Process.myPid());
            File f = new File(filesDir, STATE_FILENAME);
            FileOutputStream fos = new FileOutputStream(f);
            try {
                fos.write(obj.toString().getBytes(StandardCharsets.UTF_8));
            } finally {
                fos.close();
            }
            f.setReadable(false, false);
            f.setReadable(true, true);
            f.setWritable(false, false);
            f.setWritable(true, true);
        } catch (Exception e) {
            Log.w(TAG, "Failed to write bridge state file", e);
        }
    }

    private static void writeJson(OutputStream out, int code, JSONObject body) throws IOException {
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        String status = code == 200 ? "OK" : (code == 401 ? "Unauthorized" : "Error");
        String header = "HTTP/1.1 " + code + " " + status + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + bytes.length + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        out.write(bytes);
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') baos.write(b);
        }
        if (b == -1 && baos.size() == 0) return null;
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String generateToken() {
        byte[] raw = new byte[24];
        new SecureRandom().nextBytes(raw);
        StringBuilder sb = new StringBuilder(raw.length * 2);
        for (byte b : raw) {
            sb.append(String.format(Locale.US, "%02x", b & 0xff));
        }
        return sb.toString();
    }
}
