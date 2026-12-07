# `agy-browser` MCP Server

Native ARM64 Rust MCP server bridging Antigravity agent tools (`browser_open`, `browser_navigate`, `browser_read_page`, `browser_click`, `browser_type`, `browser_scroll`, `browser_eval`, `browser_history`, `browser_console`, `browser_network`, `browser_tabs`, `browser_desktop_mode`) to the in-app Android `WebView` (`com.agy.browser.BrowserBridgeServer`), with automatic fallback to local Chromium CDP when the native bridge is not running.

## Building

```bash
cd modules/browser-mcp
cargo build --release
```

When `modules/browser-mcp/target/release/agy-browser` is present, `modules/builder/05_stage_assets.py` automatically stages it into `assets/browser/agy-browser`, and `BrowserPluginInstaller` installs it into `.gemini/config/plugins/agy-browser/` on app launch.
