mod cdp;
mod native_bridge;

use cdp::BrowserManager;
use serde_json::{json, Value};
use std::path::PathBuf;
use std::sync::Arc;
use tokio::io::{AsyncBufReadExt, AsyncWriteExt, BufReader};
use tokio::sync::Mutex;

const APP_URI: &str = "ui://agy-browser/app.html";
const APP_MIME: &str = "text/html;profile=mcp-app";
const DEFAULT_CHROME: &str = "/data/user/0/com.agy/files/runtime/bin/chrome";

struct Config {
    data_dir: PathBuf,
    app_html_path: PathBuf,
    chrome_path: String,
}

fn parse_config() -> Config {
    let mut data_dir = std::env::var("AGY_BROWSER_DATA_DIR")
        .map(PathBuf::from)
        .unwrap_or_else(|_| {
            let home = std::env::var("HOME")
                .unwrap_or_else(|_| "/data/user/0/com.agy/files".to_string());
            PathBuf::from(home).join(".gemini/antigravity-app/plugin_data/agy-browser")
        });

    let mut app_html_path = std::env::var("AGY_BROWSER_APP_HTML")
        .map(PathBuf::from)
        .unwrap_or_else(|_| {
            std::env::current_exe()
                .ok()
                .and_then(|p| p.parent().and_then(|d| d.parent()).map(|r| r.join("ui/app.html")))
                .unwrap_or_else(|| PathBuf::from("ui/app.html"))
        });

    let chrome_path = std::env::var("CHROME_PATH").unwrap_or_else(|_| DEFAULT_CHROME.to_string());

    let args: Vec<String> = std::env::args().collect();
    let mut i = 1;
    while i < args.len() {
        if let Some(v) = args[i].strip_prefix("--data-dir=") {
            data_dir = PathBuf::from(v);
        } else if args[i] == "--data-dir" && i + 1 < args.len() {
            i += 1;
            data_dir = PathBuf::from(&args[i]);
        } else if let Some(v) = args[i].strip_prefix("--app-html=") {
            app_html_path = PathBuf::from(v);
        } else if args[i] == "--app-html" && i + 1 < args.len() {
            i += 1;
            app_html_path = PathBuf::from(&args[i]);
        }
        i += 1;
    }

    Config {
        data_dir,
        app_html_path,
        chrome_path,
    }
}

fn tool_definitions() -> Value {
    json!([
        {
            "name": "browser_open",
            "title": "Browser",
            "description": "Open the live native in-app Android WebView browser. Optionally navigate to a URL or search query.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "url": { "type": "string", "description": "Optional URL or search query to open." },
                    "mode": { "type": "string", "enum": ["split", "full"], "description": "Optional layout mode (default split)." }
                }
            }
        },
        {
            "name": "browser_navigate",
            "title": "Navigate Browser",
            "description": "Navigate the live browser to a URL or search query and return the page title and URL.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "url": { "type": "string", "description": "URL (e.g. https://example.com or localhost:3000) or search query." }
                },
                "required": ["url"]
            }
        },
        {
            "name": "browser_read_page",
            "title": "Read Page",
            "description": "Read the current browser page's URL, title, visible text, and clickable/interactive elements with CSS selectors.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "max_chars": { "type": "integer", "description": "Maximum text characters to return (default 8000)." }
                }
            }
        },
        {
            "name": "browser_click",
            "title": "Click Element",
            "description": "Click an element on the current page by CSS selector or viewport (x, y) coordinates.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "selector": { "type": "string", "description": "CSS selector to click." },
                    "x": { "type": "number", "description": "Viewport X coordinate (used if selector is omitted)." },
                    "y": { "type": "number", "description": "Viewport Y coordinate (used if selector is omitted)." }
                }
            }
        },
        {
            "name": "browser_type",
            "title": "Type Text",
            "description": "Type text into the focused element or a specific CSS selector, optionally pressing Enter.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "text": { "type": "string", "description": "Text to type." },
                    "selector": { "type": "string", "description": "Optional CSS selector to focus first." },
                    "press_enter": { "type": "boolean", "description": "Press Enter after typing (default false)." }
                },
                "required": ["text"]
            }
        },
        {
            "name": "browser_scroll",
            "title": "Scroll Page",
            "description": "Scroll the current page vertically or horizontally.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "delta_y": { "type": "number", "description": "Vertical scroll delta in pixels (positive = down, negative = up)." },
                    "delta_x": { "type": "number", "description": "Horizontal scroll delta in pixels (default 0)." }
                },
                "required": ["delta_y"]
            }
        },
        {
            "name": "browser_eval",
            "title": "Evaluate JavaScript",
            "description": "Evaluate a JavaScript expression in the current page and return the JSON result.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "expression": { "type": "string", "description": "JavaScript expression to evaluate." }
                },
                "required": ["expression"]
            }
        },
        {
            "name": "browser_history",
            "title": "Browser History / Reload",
            "description": "Go back, go forward, or reload the current page.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "action": { "type": "string", "enum": ["back", "forward", "reload"] }
                },
                "required": ["action"]
            }
        },
        {
            "name": "browser_console",
            "title": "Browser Console Logs",
            "description": "Read or clear JavaScript console logs and errors from the native in-app browser.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "clear": { "type": "boolean", "description": "Set true to clear console logs." }
                }
            }
        },
        {
            "name": "browser_network",
            "title": "Browser Network Logs",
            "description": "Read or clear captured network requests and HTTP errors from the native in-app browser.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "clear": { "type": "boolean", "description": "Set true to clear network logs." }
                }
            }
        },
        {
            "name": "browser_tabs",
            "title": "Browser Tabs",
            "description": "List, open, switch, or close tabs in the native in-app browser.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "action": { "type": "string", "enum": ["list", "new", "switch", "close"] },
                    "url": { "type": "string", "description": "URL for action='new'." },
                    "index": { "type": "integer", "description": "Tab index for action='switch' or 'close'." }
                }
            }
        },
        {
            "name": "browser_desktop_mode",
            "title": "Browser Desktop/Mobile Mode",
            "description": "Switch the active tab between Desktop and Mobile viewport/User-Agent mode.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "enabled": { "type": "boolean", "description": "true for Desktop mode, false for Mobile mode." }
                },
                "required": ["enabled"]
            }
        }
    ])
}

async fn try_handle_native(name: &str, args: &Value) -> Option<Result<(String, Value), String>> {
    let (method, path) = match name {
        "browser_open" => ("POST", "/open"),
        "browser_navigate" => ("POST", "/navigate"),
        "browser_read_page" => ("POST", "/read_page"),
        "browser_click" => ("POST", "/click"),
        "browser_type" => ("POST", "/type"),
        "browser_scroll" => ("POST", "/scroll"),
        "browser_eval" => ("POST", "/eval"),
        "browser_history" => ("POST", "/history"),
        "browser_console" => {
            if args.get("clear").and_then(|v| v.as_bool()).unwrap_or(false) {
                ("POST", "/console/clear")
            } else {
                ("GET", "/console")
            }
        }
        "browser_network" => {
            if args.get("clear").and_then(|v| v.as_bool()).unwrap_or(false) {
                ("POST", "/network/clear")
            } else {
                ("GET", "/network")
            }
        }
        "browser_tabs" => match args.get("action").and_then(|v| v.as_str()).unwrap_or("list") {
            "new" => ("POST", "/tabs/new"),
            "switch" => ("POST", "/tabs/switch"),
            "close" => ("POST", "/tabs/close"),
            _ => ("GET", "/tabs"),
        },
        "browser_desktop_mode" => ("POST", "/desktop_mode"),
        _ => return None,
    };

    let res = native_bridge::try_call(method, path, args).await?;
    Some(res.map(|v| {
        let summary = match name {
            "browser_open" | "browser_navigate" => format!(
                "Native WebView at {} (title: \"{}\")",
                v.get("url").and_then(|x| x.as_str()).unwrap_or("about:blank"),
                v.get("title").and_then(|x| x.as_str()).unwrap_or("")
            ),
            "browser_read_page" | "browser_eval" => {
                serde_json::to_string_pretty(&v).unwrap_or_default()
            }
            _ => serde_json::to_string(&v).unwrap_or_else(|_| "ok".to_string()),
        };
        (summary, v)
    }))
}

async fn handle_tool_call(
    browser: &Arc<Mutex<BrowserManager>>,
    name: &str,
    args: &Value,
) -> Value {
    // Prefer the 120 FPS native Android WebView bridge when available in Antigravity APK
    if let Some(native_res) = try_handle_native(name, args).await {
        return match native_res {
            Ok((text, structured)) => json!({
                "content": [{ "type": "text", "text": text }],
                "structuredContent": structured,
                "isError": false
            }),
            Err(err) => json!({
                "content": [{ "type": "text", "text": format!("Error: {}", err) }],
                "structuredContent": { "error": err },
                "isError": true
            }),
        };
    }

    let res: Result<(String, Value), String> = match name {
        "browser_open" => {
            let mut b = browser.lock().await;
            let info = if let Some(url) = args.get("url").and_then(|v| v.as_str()).filter(|s| !s.trim().is_empty()) {
                b.navigate(url).await
            } else {
                b.get_page_info().await
            };
            info.map(|v| {
                let text = format!(
                    "Browser open at {} (title: \"{}\")",
                    v.get("url").and_then(|x| x.as_str()).unwrap_or("about:blank"),
                    v.get("title").and_then(|x| x.as_str()).unwrap_or("")
                );
                (text, v)
            })
        }
        "browser_navigate" => {
            let url = args.get("url").and_then(|v| v.as_str()).unwrap_or("about:blank");
            let mut b = browser.lock().await;
            b.navigate(url).await.map(|v| {
                let text = format!(
                    "Navigated to {} (title: \"{}\")",
                    v.get("url").and_then(|x| x.as_str()).unwrap_or(url),
                    v.get("title").and_then(|x| x.as_str()).unwrap_or("")
                );
                (text, v)
            })
        }
        "browser_read_page" => {
            let max_chars = args.get("max_chars").and_then(|v| v.as_u64()).unwrap_or(8000) as usize;
            let mut b = browser.lock().await;
            b.read_page(max_chars).await.map(|v| {
                let pretty = serde_json::to_string_pretty(&v).unwrap_or_default();
                (pretty, v)
            })
        }
        "browser_click" => {
            let mut b = browser.lock().await;
            if let Some(sel) = args.get("selector").and_then(|v| v.as_str()).filter(|s| !s.is_empty()) {
                b.click_selector(sel).await.map(|v| {
                    (format!("Clicked selector '{}': {}", sel, v), v)
                })
            } else {
                let x = args.get("x").and_then(|v| v.as_f64()).unwrap_or(0.0);
                let y = args.get("y").and_then(|v| v.as_f64()).unwrap_or(0.0);
                b.mouse_action("click", x, y, 0.0, 0.0, "left").await.map(|_| {
                    (format!("Clicked at ({}, {})", x, y), json!({ "clicked": true, "x": x, "y": y }))
                })
            }
        }
        "browser_type" => {
            let text = args.get("text").and_then(|v| v.as_str()).unwrap_or("");
            let selector = args.get("selector").and_then(|v| v.as_str());
            let press_enter = args.get("press_enter").and_then(|v| v.as_bool()).unwrap_or(false);
            let mut b = browser.lock().await;
            b.type_text(text, selector, press_enter).await.map(|_| {
                (format!("Typed {} characters", text.len()), json!({ "typed": true }))
            })
        }
        "browser_scroll" => {
            let delta_x = args.get("delta_x").and_then(|v| v.as_f64()).unwrap_or(0.0);
            let delta_y = args.get("delta_y").and_then(|v| v.as_f64()).unwrap_or(400.0);
            let mut b = browser.lock().await;
            let (w, h, _) = b.viewport();
            b.mouse_action("wheel", (w as f64) / 2.0, (h as f64) / 2.0, delta_x, delta_y, "none")
                .await
                .map(|_| (format!("Scrolled by ({}, {})", delta_x, delta_y), json!({ "scrolled": true })))
        }
        "browser_eval" => {
            let expr = args.get("expression").and_then(|v| v.as_str()).unwrap_or("null");
            let mut b = browser.lock().await;
            b.eval_js(expr).await.map(|v| {
                let text = serde_json::to_string_pretty(&v).unwrap_or_else(|_| "null".to_string());
                (text, json!({ "result": v }))
            })
        }
        "browser_history" => {
            let action = args.get("action").and_then(|v| v.as_str()).unwrap_or("reload");
            let mut b = browser.lock().await;
            let r = match action {
                "back" => b.back().await,
                "forward" => b.forward().await,
                _ => b.reload().await,
            };
            r.map(|v| (format!("History '{}' -> {}", action, v.get("url").and_then(|x| x.as_str()).unwrap_or("")), v))
        }
        "ui_frame" => {
            let quality = args.get("quality").and_then(|v| v.as_u64()).unwrap_or(65) as u8;
            let mut b = browser.lock().await;
            b.capture_frame(quality).await.map(|v| ("ok".to_string(), v))
        }
        "ui_navigate" => {
            let url = args.get("url").and_then(|v| v.as_str()).unwrap_or("about:blank");
            let mut b = browser.lock().await;
            match b.navigate(url).await {
                Ok(_) => b.capture_frame(65).await.map(|v| ("ok".to_string(), v)),
                Err(e) => Err(e),
            }
        }
        "ui_mouse" => {
            let action = args.get("action").and_then(|v| v.as_str()).unwrap_or("click");
            let x = args.get("x").and_then(|v| v.as_f64()).unwrap_or(0.0);
            let y = args.get("y").and_then(|v| v.as_f64()).unwrap_or(0.0);
            let delta_x = args.get("delta_x").and_then(|v| v.as_f64()).unwrap_or(0.0);
            let delta_y = args.get("delta_y").and_then(|v| v.as_f64()).unwrap_or(0.0);
            let button = args.get("button").and_then(|v| v.as_str()).unwrap_or("left");
            let mut b = browser.lock().await;
            match b.mouse_action(action, x, y, delta_x, delta_y, button).await {
                Ok(_) => {
                    if action == "click" || action == "dblclick" {
                        tokio::time::sleep(std::time::Duration::from_millis(120)).await;
                    }
                    b.capture_frame(65).await.map(|v| ("ok".to_string(), v))
                }
                Err(e) => Err(e),
            }
        }
        "ui_key" => {
            let key = args.get("key").and_then(|v| v.as_str());
            let text = args.get("text").and_then(|v| v.as_str());
            let modifiers = args.get("modifiers").and_then(|v| v.as_u64()).unwrap_or(0) as u32;
            let mut b = browser.lock().await;
            let step = if let Some(t) = text.filter(|s| !s.is_empty()) {
                b.type_text(t, None, false).await
            } else if let Some(k) = key.filter(|s| !s.is_empty()) {
                b.send_key(k, modifiers).await
            } else {
                Ok(())
            };
            match step {
                Ok(_) => {
                    tokio::time::sleep(std::time::Duration::from_millis(80)).await;
                    b.capture_frame(65).await.map(|v| ("ok".to_string(), v))
                }
                Err(e) => Err(e),
            }
        }
        "ui_viewport" => {
            let width = args.get("width").and_then(|v| v.as_u64()).unwrap_or(1024) as u32;
            let height = args.get("height").and_then(|v| v.as_u64()).unwrap_or(768) as u32;
            let mobile = args.get("mobile").and_then(|v| v.as_bool()).unwrap_or(width <= 520);
            let mut b = browser.lock().await;
            match b.set_viewport(width, height, mobile).await {
                Ok(_) => b.capture_frame(65).await.map(|v| ("ok".to_string(), v)),
                Err(e) => Err(e),
            }
        }
        "ui_history" => {
            let action = args.get("action").and_then(|v| v.as_str()).unwrap_or("reload");
            let mut b = browser.lock().await;
            let r = match action {
                "back" => b.back().await,
                "forward" => b.forward().await,
                _ => b.reload().await,
            };
            match r {
                Ok(_) => b.capture_frame(65).await.map(|v| ("ok".to_string(), v)),
                Err(e) => Err(e),
            }
        }
        other => Err(format!("Unknown tool: {}", other)),
    };

    match res {
        Ok((text, structured)) => json!({
            "content": [{ "type": "text", "text": text }],
            "structuredContent": structured,
            "isError": false
        }),
        Err(err) => json!({
            "content": [{ "type": "text", "text": format!("Error: {}", err) }],
            "structuredContent": { "error": err },
            "isError": true
        }),
    }
}

#[tokio::main]
async fn main() {
    let config = parse_config();
    let browser = Arc::new(Mutex::new(BrowserManager::new(
        config.data_dir.clone(),
        config.chrome_path.clone(),
    )));

    let stdin = tokio::io::stdin();
    let stdout = Arc::new(Mutex::new(tokio::io::stdout()));
    let mut lines = BufReader::new(stdin).lines();

    while let Ok(Some(line)) = lines.next_line().await {
        let trimmed = line.trim();
        if trimmed.is_empty() {
            continue;
        }
        let req: Value = match serde_json::from_str(trimmed) {
            Ok(v) => v,
            Err(_) => continue,
        };

        let id = req.get("id").cloned();
        let method = req.get("method").and_then(|v| v.as_str()).unwrap_or("").to_string();
        let params = req.get("params").cloned().unwrap_or(json!({}));

        // Notifications have no id
        if id.is_none() {
            continue;
        }
        let id = id.unwrap();

        let resp = match method.as_str() {
            "initialize" => {
                let proto = params
                    .get("protocolVersion")
                    .and_then(|v| v.as_str())
                    .unwrap_or("2025-03-26");
                json!({
                    "jsonrpc": "2.0",
                    "id": id,
                    "result": {
                        "protocolVersion": proto,
                        "capabilities": {
                            "tools": {},
                            "resources": {}
                        },
                        "serverInfo": {
                            "name": "agy-browser",
                            "version": "0.1.0"
                        }
                    }
                })
            }
            "ping" => json!({
                "jsonrpc": "2.0",
                "id": id,
                "result": {}
            }),
            "resources/list" => json!({
                "jsonrpc": "2.0",
                "id": id,
                "result": {
                    "resources": [
                        {
                            "uri": APP_URI,
                            "name": "AGY Browser",
                            "description": "Interactive live Chromium browser pane",
                            "mimeType": APP_MIME,
                            "_meta": {
                                "ui": {
                                    "prefersBorder": false
                                }
                            }
                        }
                    ]
                }
            }),
            "resources/read" => {
                let uri = params.get("uri").and_then(|v| v.as_str()).unwrap_or("");
                if uri == APP_URI {
                    match std::fs::read_to_string(&config.app_html_path) {
                        Ok(html) => json!({
                            "jsonrpc": "2.0",
                            "id": id,
                            "result": {
                                "contents": [
                                    {
                                        "uri": APP_URI,
                                        "mimeType": APP_MIME,
                                        "text": html,
                                        "_meta": {
                                            "ui": {
                                                "prefersBorder": false
                                            }
                                        }
                                    }
                                ]
                            }
                        }),
                        Err(e) => json!({
                            "jsonrpc": "2.0",
                            "id": id,
                            "error": {
                                "code": -32002,
                                "message": format!("Failed to read UI HTML at {}: {}", config.app_html_path.display(), e)
                            }
                        }),
                    }
                } else {
                    json!({
                        "jsonrpc": "2.0",
                        "id": id,
                        "error": {
                            "code": -32002,
                            "message": format!("Resource not found: {}", uri)
                        }
                    })
                }
            }
            "tools/list" => json!({
                "jsonrpc": "2.0",
                "id": id,
                "result": {
                    "tools": tool_definitions()
                }
            }),
            "tools/call" => {
                let tool_name = params.get("name").and_then(|v| v.as_str()).unwrap_or("");
                let tool_args = params.get("arguments").cloned().unwrap_or(json!({}));
                let result = handle_tool_call(&browser, tool_name, &tool_args).await;
                json!({
                    "jsonrpc": "2.0",
                    "id": id,
                    "result": result
                })
            }
            _ => json!({
                "jsonrpc": "2.0",
                "id": id,
                "error": {
                    "code": -32601,
                    "message": format!("Method not found: {}", method)
                }
            }),
        };

        let mut out = stdout.lock().await;
        let line_out = format!("{}\n", resp);
        if out.write_all(line_out.as_bytes()).await.is_err() {
            break;
        }
        let _ = out.flush().await;
    }
}
