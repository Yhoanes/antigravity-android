# Native In-App Browser Roadmap (`com.agy.browser`)

This document tracks the implemented v1 baseline and planned enhancements for a full native 60-120 FPS Android `WebView` browser integrated into Antigravity for Android.

## Implemented (v1)
- Native Android `WebView` sheet overlay (`NativeBrowserController.java`) with split-screen (62%) and full-screen toggle
- Toolbar: Back, Forward, Reload, URL/search omnibox, Split/Full toggle, Mobile/Desktop UA toggle, Minimize to floating pill, Close
- Thin animated loading progress bar (`WebChromeClient.onProgressChanged`)
- Dark/light theme sync with `ThemeManager` and Android Back button navigation
- Authenticated localhost HTTP JSON bridge (`BrowserBridgeServer.java` on `127.0.0.1`, Bearer token in `0600` `.agy-browser-bridge.json`)
- Endpoints: `/status`, `/open`, `/close`, `/navigate`, `/history`, `/read_page`, `/click`, `/type`, `/scroll`, `/eval`, `/screenshot`
- Automatic routing from the Rust `agy-browser` MCP server (native WebView first, headless Chromium CDP fallback)

## Next Priority: On-Device DevTools
1. **Console & Error Capture**
   - Hook `WebChromeClient.onConsoleMessage` to buffer `log`, `info`, `warn`, `error`, and uncaught exceptions with timestamps and source line numbers.
   - Expose `GET /console` and `POST /console/clear` on the bridge + `browser_console` MCP tool.
2. **Network Request Inspector**
   - Log request URLs, HTTP methods, resource types, and HTTP/SSL errors via `WebViewClient.shouldInterceptRequest` and `onReceivedHttpError`.
   - Expose `GET /network` on the bridge + `browser_network` MCP tool.
3. **1-Tap Mobile DevTools Drawer**
   - Add a DevTools toggle button in the toolbar (`</>`) opening a collapsible bottom drawer with **Console**, **Network**, **Elements/DOM**, and **Storage (Cookies / localStorage / sessionStorage)** tabs (or optional bundled offline Eruda script).
   - Enable `WebView.setWebContentsDebuggingEnabled(true)` in debug builds for `chrome://inspect`.

## Full Browser Experience Features
4. **Multi-Tab Management**
   - Tab strip / tab switcher with `+` New Tab, Close Tab, active tab highlight, and proper `target="_blank"` handling (opening new tabs instead of overwriting the current page).
   - Expose `/tabs` endpoints (`list`, `new`, `switch`, `close`) so the agent can work across multiple tabs.
5. **Draggable Split-Screen Handle**
   - Replace the fixed 62% split height with a smooth drag handle at the top of the sheet so the user can resize the browser freely between 25% and 100% height.
6. **Persistent Entry Point in Antigravity UI**
   - Add a clean "Browser" button to Antigravity's top bar or sidebar (via `AndroidBridge.openNativeBrowser()`) so the user can open the browser manually at any time without asking the agent first.
7. **Downloads, File Uploads & Permissions**
   - Wire `WebChromeClient.onShowFileChooser` (reuse `MainActivity`'s file picker) and `DownloadListener` (reuse `FileDownloader`).
   - Handle geolocation, clipboard, and camera/mic permission prompts cleanly via `onPermissionRequest`.
8. **Page Utilities**
   - Find in page (`webView.findAllAsync` / `findNext`)
   - Share / Copy URL / Open in external Chrome button
   - Bookmarks & recent history autocomplete in the omnibox
   - Pull-to-refresh gesture
   - "Send page to chat" button that injects the current URL, title, or selected text directly into the Antigravity chat composer.
9. **Agent Ergonomics**
   - `browser_wait_for` (wait for CSS selector, text, or network idle)
   - Element bounding-box overlay highlight when the agent clicks or types so the user can visually follow what the agent is doing in real time.
   - Built-in auto-registration of the `agy-browser` MCP server inside `antigravity-android` so users get the native browser out of the box with zero manual plugin setup.
