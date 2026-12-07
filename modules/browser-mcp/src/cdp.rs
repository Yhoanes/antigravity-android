use futures_util::{SinkExt, StreamExt};
use serde_json::{json, Value};
use std::collections::HashMap;
use std::path::PathBuf;
use std::process::Stdio;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Arc;
use std::time::Duration;
use tokio::io::{AsyncBufReadExt, AsyncReadExt, AsyncWriteExt, BufReader};
use tokio::net::TcpStream;
use tokio::process::{Child, Command};
use tokio::sync::{mpsc, oneshot, Mutex};
use tokio_tungstenite::tungstenite::Message;

pub(crate) struct CdpConnection {
    tx: mpsc::UnboundedSender<String>,
    pending: Arc<Mutex<HashMap<u64, oneshot::Sender<Result<Value, String>>>>>,
    next_id: AtomicU64,
}

impl CdpConnection {
    async fn send(&self, method: &str, params: Value) -> Result<Value, String> {
        let id = self.next_id.fetch_add(1, Ordering::Relaxed);
        let (resp_tx, resp_rx) = oneshot::channel();
        {
            let mut map = self.pending.lock().await;
            map.insert(id, resp_tx);
        }
        let payload = json!({
            "id": id,
            "method": method,
            "params": params,
        })
        .to_string();

        if self.tx.send(payload).is_err() {
            let mut map = self.pending.lock().await;
            map.remove(&id);
            return Err("CDP WebSocket channel closed".to_string());
        }

        match tokio::time::timeout(Duration::from_secs(20), resp_rx).await {
            Ok(Ok(res)) => res,
            Ok(Err(_)) => Err("CDP response channel dropped".to_string()),
            Err(_) => {
                let mut map = self.pending.lock().await;
                map.remove(&id);
                Err(format!("CDP command '{}' timed out", method))
            }
        }
    }
}

pub struct BrowserManager {
    data_dir: PathBuf,
    chrome_path: String,
    child: Option<Child>,
    conn: Option<Arc<CdpConnection>>,
    viewport_width: u32,
    viewport_height: u32,
    is_mobile: bool,
}

impl Drop for BrowserManager {
    fn drop(&mut self) {
        if let Some(mut child) = self.child.take() {
            let _ = child.start_kill();
        }
    }
}

impl BrowserManager {
    pub fn new(data_dir: PathBuf, chrome_path: String) -> Self {
        Self {
            data_dir,
            chrome_path,
            child: None,
            conn: None,
            viewport_width: 1024,
            viewport_height: 768,
            is_mobile: false,
        }
    }

    pub fn viewport(&self) -> (u32, u32, bool) {
        (self.viewport_width, self.viewport_height, self.is_mobile)
    }

    async fn is_alive(&mut self) -> bool {
        if let Some(child) = &mut self.child {
            match child.try_wait() {
                Ok(Some(_)) => {
                    self.child = None;
                    self.conn = None;
                    return false;
                }
                Ok(None) => return self.conn.is_some(),
                Err(_) => {
                    self.child = None;
                    self.conn = None;
                    return false;
                }
            }
        }
        false
    }

    pub async fn ensure_connected(&mut self) -> Result<Arc<CdpConnection>, String> {
        if self.is_alive().await {
            if let Some(conn) = &self.conn {
                if conn.send("Runtime.evaluate", json!({"expression": "1"})).await.is_ok() {
                    return Ok(Arc::clone(conn));
                }
            }
        }

        // Clean up any stale child
        if let Some(mut child) = self.child.take() {
            let _ = child.kill().await;
        }
        self.conn = None;

        let profile_dir = self.data_dir.join("chrome-profile");
        let _ = std::fs::create_dir_all(&profile_dir);

        let mut cmd = Command::new(&self.chrome_path);
        cmd.args([
            "--headless=new",
            "--remote-debugging-port=0",
            "--remote-allow-origins=*",
            &format!("--user-data-dir={}", profile_dir.display()),
            &format!("--window-size={},{}", self.viewport_width, self.viewport_height),
            "--disable-background-networking",
            "--disable-sync",
            "--no-first-run",
            "--no-default-browser-check",
            "--hide-scrollbars",
            "about:blank",
        ])
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::piped())
        .kill_on_drop(true);

        let mut child = cmd
            .spawn()
            .map_err(|e| format!("Failed to spawn Chrome ({}): {}", self.chrome_path, e))?;

        let stderr = child
            .stderr
            .take()
            .ok_or_else(|| "Failed to capture Chrome stderr".to_string())?;

        // Read stderr until we see "DevTools listening on ws://127.0.0.1:<port>/..."
        let (port_tx, port_rx) = oneshot::channel::<u16>();
        tokio::spawn(async move {
            let mut reader = BufReader::new(stderr).lines();
            let mut tx_opt = Some(port_tx);
            while let Ok(Some(line)) = reader.next_line().await {
                if let Some(idx) = line.find("DevTools listening on ws://") {
                    let rest = &line[idx + "DevTools listening on ws://".len()..];
                    // rest looks like "127.0.0.1:41234/devtools/browser/..."
                    if let Some(host_port) = rest.split('/').next() {
                        if let Some(port_str) = host_port.rsplit(':').next() {
                            if let Ok(port) = port_str.parse::<u16>() {
                                if let Some(tx) = tx_opt.take() {
                                    let _ = tx.send(port);
                                }
                            }
                        }
                    }
                }
            }
        });

        let port = tokio::time::timeout(Duration::from_secs(15), port_rx)
            .await
            .map_err(|_| "Timed out waiting for Chromium DevTools port".to_string())?
            .map_err(|_| "Chromium exited before opening DevTools port".to_string())?;

        // Discover the page WebSocket URL via HTTP GET /json
        let ws_url = fetch_page_ws_url(port).await?;

        let (ws_stream, _) = tokio_tungstenite::connect_async(&ws_url)
            .await
            .map_err(|e| format!("Failed to connect CDP WebSocket {}: {}", ws_url, e))?;

        let (mut ws_write, mut ws_read) = ws_stream.split();
        let (tx, mut rx) = mpsc::unbounded_channel::<String>();
        let pending: Arc<Mutex<HashMap<u64, oneshot::Sender<Result<Value, String>>>>> =
            Arc::new(Mutex::new(HashMap::new()));

        // Writer task
        tokio::spawn(async move {
            while let Some(msg) = rx.recv().await {
                if ws_write.send(Message::Text(msg)).await.is_err() {
                    break;
                }
            }
        });

        // Reader task
        let pending_reader = Arc::clone(&pending);
        tokio::spawn(async move {
            while let Some(Ok(msg)) = ws_read.next().await {
                if let Message::Text(text) = msg {
                    if let Ok(val) = serde_json::from_str::<Value>(&text) {
                        if let Some(id) = val.get("id").and_then(|v| v.as_u64()) {
                            let mut map = pending_reader.lock().await;
                            if let Some(sender) = map.remove(&id) {
                                if let Some(err) = val.get("error") {
                                    let _ = sender.send(Err(err.to_string()));
                                } else {
                                    let _ = sender.send(Ok(val.get("result").cloned().unwrap_or(Value::Null)));
                                }
                            }
                        }
                    }
                }
            }
            // Fail any remaining pending calls
            let mut map = pending_reader.lock().await;
            for (_, sender) in map.drain() {
                let _ = sender.send(Err("CDP WebSocket disconnected".to_string()));
            }
        });

        let conn = Arc::new(CdpConnection {
            tx,
            pending,
            next_id: AtomicU64::new(1),
        });

        // Enable Page & Runtime domains and apply viewport
        let _ = conn.send("Page.enable", json!({})).await;
        let _ = conn.send("Runtime.enable", json!({})).await;
        let _ = conn
            .send(
                "Emulation.setDeviceMetricsOverride",
                json!({
                    "width": self.viewport_width,
                    "height": self.viewport_height,
                    "deviceScaleFactor": 1,
                    "mobile": self.is_mobile,
                }),
            )
            .await;

        self.child = Some(child);
        self.conn = Some(Arc::clone(&conn));
        Ok(conn)
    }

    pub async fn set_viewport(&mut self, width: u32, height: u32, mobile: bool) -> Result<(), String> {
        let w = width.clamp(320, 1920);
        let h = height.clamp(320, 1600);
        self.viewport_width = w;
        self.viewport_height = h;
        self.is_mobile = mobile;
        let conn = self.ensure_connected().await?;
        conn.send(
            "Emulation.setDeviceMetricsOverride",
            json!({
                "width": w,
                "height": h,
                "deviceScaleFactor": 1,
                "mobile": mobile,
            }),
        )
        .await?;
        Ok(())
    }

    pub async fn navigate(&mut self, raw_url: &str) -> Result<Value, String> {
        let url = normalize_url(raw_url);
        let conn = self.ensure_connected().await?;
        let res = conn.send("Page.navigate", json!({ "url": url })).await?;
        if let Some(err_text) = res.get("errorText").and_then(|v| v.as_str()) {
            return Err(format!("Navigation failed: {}", err_text));
        }
        // Wait briefly for initial paint/DOM
        self.wait_for_ready(&conn, Duration::from_secs(6)).await;
        self.get_page_info().await
    }

    async fn wait_for_ready(&self, conn: &CdpConnection, max_wait: Duration) {
        let start = tokio::time::Instant::now();
        tokio::time::sleep(Duration::from_millis(250)).await;
        while start.elapsed() < max_wait {
            if let Ok(val) = conn
                .send(
                    "Runtime.evaluate",
                    json!({
                        "expression": "document.readyState",
                        "returnByValue": true
                    }),
                )
                .await
            {
                let state = val
                    .pointer("/result/value")
                    .and_then(|v| v.as_str())
                    .unwrap_or("");
                if state == "complete" || state == "interactive" {
                    // Small extra settle time for paint
                    tokio::time::sleep(Duration::from_millis(200)).await;
                    break;
                }
            }
            tokio::time::sleep(Duration::from_millis(200)).await;
        }
    }

    pub async fn get_page_info(&mut self) -> Result<Value, String> {
        let conn = self.ensure_connected().await?;
        let hist = conn
            .send("Page.getNavigationHistory", json!({}))
            .await
            .unwrap_or(Value::Null);
        let current_idx = hist
            .get("currentIndex")
            .and_then(|v| v.as_i64())
            .unwrap_or(0);
        let entries_len = hist
            .get("entries")
            .and_then(|v| v.as_array())
            .map(|a| a.len() as i64)
            .unwrap_or(0);

        let info = conn
            .send(
                "Runtime.evaluate",
                json!({
                    "expression": "JSON.stringify({ url: location.href, title: document.title, readyState: document.readyState })",
                    "returnByValue": true
                }),
            )
            .await
            .ok()
            .and_then(|v| v.pointer("/result/value").and_then(|s| s.as_str()).map(|s| s.to_string()))
            .and_then(|s| serde_json::from_str::<Value>(&s).ok())
            .unwrap_or_else(|| json!({ "url": "about:blank", "title": "", "readyState": "complete" }));

        Ok(json!({
            "url": info.get("url").and_then(|v| v.as_str()).unwrap_or("about:blank"),
            "title": info.get("title").and_then(|v| v.as_str()).unwrap_or(""),
            "readyState": info.get("readyState").and_then(|v| v.as_str()).unwrap_or("complete"),
            "canGoBack": current_idx > 0,
            "canGoForward": current_idx + 1 < entries_len,
            "width": self.viewport_width,
            "height": self.viewport_height,
            "mobile": self.is_mobile,
        }))
    }

    pub async fn capture_frame(&mut self, quality: u8) -> Result<Value, String> {
        let conn = self.ensure_connected().await?;
        let shot = conn
            .send(
                "Page.captureScreenshot",
                json!({
                    "format": "jpeg",
                    "quality": quality.clamp(25, 95),
                    "fromSurface": true
                }),
            )
            .await?;

        let data = shot
            .get("data")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .to_string();
        let mut info = self.get_page_info().await?;
        if let Some(obj) = info.as_object_mut() {
            obj.insert("imageBase64".to_string(), Value::String(data));
            obj.insert("mimeType".to_string(), Value::String("image/jpeg".to_string()));
        }
        Ok(info)
    }

    pub async fn back(&mut self) -> Result<Value, String> {
        let conn = self.ensure_connected().await?;
        let hist = conn.send("Page.getNavigationHistory", json!({})).await?;
        let idx = hist.get("currentIndex").and_then(|v| v.as_u64()).unwrap_or(0);
        if idx > 0 {
            if let Some(entry_id) = hist
                .pointer(&format!("/entries/{}/id", idx - 1))
                .and_then(|v| v.as_i64())
            {
                conn.send("Page.navigateToHistoryEntry", json!({ "entryId": entry_id }))
                    .await?;
                self.wait_for_ready(&conn, Duration::from_secs(4)).await;
            }
        }
        self.get_page_info().await
    }

    pub async fn forward(&mut self) -> Result<Value, String> {
        let conn = self.ensure_connected().await?;
        let hist = conn.send("Page.getNavigationHistory", json!({})).await?;
        let idx = hist.get("currentIndex").and_then(|v| v.as_u64()).unwrap_or(0);
        if let Some(entry_id) = hist
            .pointer(&format!("/entries/{}/id", idx + 1))
            .and_then(|v| v.as_i64())
        {
            conn.send("Page.navigateToHistoryEntry", json!({ "entryId": entry_id }))
                .await?;
            self.wait_for_ready(&conn, Duration::from_secs(4)).await;
        }
        self.get_page_info().await
    }

    pub async fn reload(&mut self) -> Result<Value, String> {
        let conn = self.ensure_connected().await?;
        conn.send("Page.reload", json!({})).await?;
        self.wait_for_ready(&conn, Duration::from_secs(5)).await;
        self.get_page_info().await
    }

    pub async fn mouse_action(
        &mut self,
        action: &str,
        x: f64,
        y: f64,
        delta_x: f64,
        delta_y: f64,
        button: &str,
    ) -> Result<(), String> {
        let conn = self.ensure_connected().await?;
        match action {
            "click" => {
                conn.send(
                    "Input.dispatchMouseEvent",
                    json!({
                        "type": "mousePressed",
                        "x": x,
                        "y": y,
                        "button": button,
                        "clickCount": 1
                    }),
                )
                .await?;
                conn.send(
                    "Input.dispatchMouseEvent",
                    json!({
                        "type": "mouseReleased",
                        "x": x,
                        "y": y,
                        "button": button,
                        "clickCount": 1
                    }),
                )
                .await?;
            }
            "dblclick" => {
                conn.send(
                    "Input.dispatchMouseEvent",
                    json!({
                        "type": "mousePressed",
                        "x": x,
                        "y": y,
                        "button": button,
                        "clickCount": 2
                    }),
                )
                .await?;
                conn.send(
                    "Input.dispatchMouseEvent",
                    json!({
                        "type": "mouseReleased",
                        "x": x,
                        "y": y,
                        "button": button,
                        "clickCount": 2
                    }),
                )
                .await?;
            }
            "down" => {
                conn.send(
                    "Input.dispatchMouseEvent",
                    json!({
                        "type": "mousePressed",
                        "x": x,
                        "y": y,
                        "button": button,
                        "clickCount": 1
                    }),
                )
                .await?;
            }
            "up" => {
                conn.send(
                    "Input.dispatchMouseEvent",
                    json!({
                        "type": "mouseReleased",
                        "x": x,
                        "y": y,
                        "button": button,
                        "clickCount": 1
                    }),
                )
                .await?;
            }
            "move" => {
                conn.send(
                    "Input.dispatchMouseEvent",
                    json!({
                        "type": "mouseMoved",
                        "x": x,
                        "y": y
                    }),
                )
                .await?;
            }
            "wheel" => {
                conn.send(
                    "Input.dispatchMouseEvent",
                    json!({
                        "type": "mouseWheel",
                        "x": x,
                        "y": y,
                        "deltaX": delta_x,
                        "deltaY": delta_y
                    }),
                )
                .await?;
            }
            other => return Err(format!("Unsupported mouse action: {}", other)),
        }
        Ok(())
    }

    pub async fn click_selector(&mut self, selector: &str) -> Result<Value, String> {
        let conn = self.ensure_connected().await?;
        let sel_json = serde_json::to_string(selector).unwrap_or_else(|_| "\"\"".to_string());
        let expr = format!(
            r#"(() => {{
                const el = document.querySelector({sel});
                if (!el) return JSON.stringify({{ found: false }});
                el.scrollIntoView({{ block: 'center', inline: 'center' }});
                const r = el.getBoundingClientRect();
                return JSON.stringify({{
                    found: true,
                    x: r.left + r.width / 2,
                    y: r.top + r.height / 2,
                    tag: el.tagName,
                    text: (el.innerText || el.value || '').trim().slice(0, 80)
                }});
            }})()"#,
            sel = sel_json
        );
        let val = conn
            .send(
                "Runtime.evaluate",
                json!({ "expression": expr, "returnByValue": true }),
            )
            .await?;
        let parsed: Value = val
            .pointer("/result/value")
            .and_then(|v| v.as_str())
            .and_then(|s| serde_json::from_str(s).ok())
            .ok_or_else(|| "Failed to locate selector".to_string())?;

        if !parsed.get("found").and_then(|v| v.as_bool()).unwrap_or(false) {
            return Err(format!("Element not found for selector: {}", selector));
        }

        let x = parsed.get("x").and_then(|v| v.as_f64()).unwrap_or(0.0);
        let y = parsed.get("y").and_then(|v| v.as_f64()).unwrap_or(0.0);
        self.mouse_action("click", x, y, 0.0, 0.0, "left").await?;
        tokio::time::sleep(Duration::from_millis(200)).await;
        Ok(parsed)
    }

    pub async fn type_text(
        &mut self,
        text: &str,
        selector: Option<&str>,
        press_enter: bool,
    ) -> Result<(), String> {
        let conn = self.ensure_connected().await?;
        if let Some(sel) = selector {
            let sel_json = serde_json::to_string(sel).unwrap_or_else(|_| "\"\"".to_string());
            let expr = format!(
                r#"(() => {{
                    const el = document.querySelector({sel});
                    if (!el) return false;
                    el.scrollIntoView({{ block: 'center' }});
                    el.focus();
                    return true;
                }})()"#,
                sel = sel_json
            );
            let res = conn
                .send(
                    "Runtime.evaluate",
                    json!({ "expression": expr, "returnByValue": true }),
                )
                .await?;
            let ok = res.pointer("/result/value").and_then(|v| v.as_bool()).unwrap_or(false);
            if !ok {
                return Err(format!("Element not found for selector: {}", sel));
            }
        }
        if !text.is_empty() {
            conn.send("Input.insertText", json!({ "text": text })).await?;
        }
        if press_enter {
            self.send_key("Enter", 0).await?;
        }
        Ok(())
    }

    pub async fn send_key(&mut self, key: &str, modifiers: u32) -> Result<(), String> {
        let conn = self.ensure_connected().await?;
        let (code, vk) = key_metadata(key);
        let text = if key.len() == 1 {
            key
        } else if key == "Enter" {
            "\r"
        } else {
            ""
        };
        conn.send(
            "Input.dispatchKeyEvent",
            json!({
                "type": "keyDown",
                "key": key,
                "code": code,
                "windowsVirtualKeyCode": vk,
                "nativeVirtualKeyCode": vk,
                "text": text,
                "unmodifiedText": text,
                "modifiers": modifiers
            }),
        )
        .await?;
        conn.send(
            "Input.dispatchKeyEvent",
            json!({
                "type": "keyUp",
                "key": key,
                "code": code,
                "windowsVirtualKeyCode": vk,
                "nativeVirtualKeyCode": vk,
                "modifiers": modifiers
            }),
        )
        .await?;
        Ok(())
    }

    pub async fn read_page(&mut self, max_chars: usize) -> Result<Value, String> {
        let conn = self.ensure_connected().await?;
        let expr = format!(
            r#"(() => {{
                const makeSelector = (el) => {{
                    if (el.id) return '#' + CSS.escape(el.id);
                    const name = el.getAttribute('name');
                    if (name) return el.tagName.toLowerCase() + '[name="' + name.replace(/"/g, '\\"') + '"]';
                    const aria = el.getAttribute('aria-label');
                    if (aria) return el.tagName.toLowerCase() + '[aria-label="' + aria.replace(/"/g, '\\"') + '"]';
                    const parts = [];
                    let cur = el;
                    for (let i = 0; i < 4 && cur && cur.nodeType === 1 && cur !== document.body; i++) {{
                        let tag = cur.tagName.toLowerCase();
                        let sibIdx = 1;
                        let sib = cur.previousElementSibling;
                        while (sib) {{
                            if (sib.tagName === cur.tagName) sibIdx++;
                            sib = sib.previousElementSibling;
                        }}
                        parts.unshift(tag + ':nth-of-type(' + sibIdx + ')');
                        cur = cur.parentElement;
                    }}
                    return parts.join(' > ');
                }};
                const interactive = Array.from(document.querySelectorAll('a[href], button, input, textarea, select, [role="button"]'))
                    .filter(el => {{
                        const r = el.getBoundingClientRect();
                        return r.width > 0 && r.height > 0;
                    }})
                    .slice(0, 60)
                    .map(el => ({{
                        tag: el.tagName.toLowerCase(),
                        type: el.getAttribute('type') || undefined,
                        text: (el.innerText || el.getAttribute('aria-label') || el.getAttribute('placeholder') || el.value || '').trim().slice(0, 80),
                        href: el.getAttribute('href') || undefined,
                        selector: makeSelector(el)
                    }}));
                const text = (document.body ? document.body.innerText : '').replace(/\s+\n/g, '\n').trim().slice(0, {max_chars});
                return JSON.stringify({{
                    url: location.href,
                    title: document.title,
                    text,
                    interactive
                }});
            }})()"#,
            max_chars = max_chars.clamp(500, 30000)
        );
        let val = conn
            .send(
                "Runtime.evaluate",
                json!({ "expression": expr, "returnByValue": true }),
            )
            .await?;
        let s = val
            .pointer("/result/value")
            .and_then(|v| v.as_str())
            .ok_or_else(|| "Empty page read result".to_string())?;
        serde_json::from_str(s).map_err(|e| format!("Failed to parse page snapshot: {}", e))
    }

    pub async fn eval_js(&mut self, expression: &str) -> Result<Value, String> {
        let conn = self.ensure_connected().await?;
        let res = conn
            .send(
                "Runtime.evaluate",
                json!({
                    "expression": expression,
                    "returnByValue": true,
                    "awaitPromise": true
                }),
            )
            .await?;
        if let Some(exc) = res.get("exceptionDetails") {
            return Err(format!("JavaScript exception: {}", exc));
        }
        Ok(res.pointer("/result/value").cloned().unwrap_or(Value::Null))
    }
}

fn normalize_url(raw: &str) -> String {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return "about:blank".to_string();
    }
    if trimmed.starts_with("http://")
        || trimmed.starts_with("https://")
        || trimmed.starts_with("about:")
        || trimmed.starts_with("data:")
        || trimmed.starts_with("file://")
    {
        return trimmed.to_string();
    }
    if trimmed.contains(' ') || !trimmed.contains('.') {
        let encoded = trimmed.replace(' ', "+");
        return format!("https://www.google.com/search?q={}", encoded);
    }
    if trimmed.starts_with("localhost") || trimmed.starts_with("127.0.0.1") {
        return format!("http://{}", trimmed);
    }
    format!("https://{}", trimmed)
}

fn key_metadata(key: &str) -> (&'static str, u32) {
    match key {
        "Enter" => ("Enter", 13),
        "Backspace" => ("Backspace", 8),
        "Tab" => ("Tab", 9),
        "Escape" => ("Escape", 27),
        "ArrowUp" => ("ArrowUp", 38),
        "ArrowDown" => ("ArrowDown", 40),
        "ArrowLeft" => ("ArrowLeft", 37),
        "ArrowRight" => ("ArrowRight", 39),
        "Delete" => ("Delete", 46),
        "Home" => ("Home", 36),
        "End" => ("End", 35),
        "PageUp" => ("PageUp", 33),
        "PageDown" => ("PageDown", 34),
        " " => ("Space", 32),
        _ => ("", 0),
    }
}

async fn fetch_page_ws_url(port: u16) -> Result<String, String> {
    for _ in 0..20 {
        if let Ok(mut stream) = TcpStream::connect(("127.0.0.1", port)).await {
            let req = format!(
                "GET /json HTTP/1.1\r\nHost: 127.0.0.1:{}\r\nConnection: close\r\n\r\n",
                port
            );
            if stream.write_all(req.as_bytes()).await.is_ok() {
                let mut buf = Vec::new();
                let read_res = tokio::time::timeout(Duration::from_secs(2), async {
                    let mut tmp = [0u8; 4096];
                    loop {
                        match stream.read(&mut tmp).await {
                            Ok(0) => break,
                            Ok(n) => {
                                buf.extend_from_slice(&tmp[..n]);
                                // Stop as soon as we have a complete JSON array body
                                if let Some((_, body)) = String::from_utf8_lossy(&buf).split_once("\r\n\r\n") {
                                    let trimmed = extract_json_array(body);
                                    if serde_json::from_str::<Vec<Value>>(trimmed).is_ok() {
                                        break;
                                    }
                                }
                            }
                            Err(_) => break,
                        }
                    }
                })
                .await;
                let _ = read_res;
                let resp = String::from_utf8_lossy(&buf);
                if let Some((_, body)) = resp.split_once("\r\n\r\n") {
                    let json_str = extract_json_array(body);
                    if let Ok(targets) = serde_json::from_str::<Vec<Value>>(json_str) {
                        for t in targets {
                            if t.get("type").and_then(|v| v.as_str()) == Some("page") {
                                if let Some(url) =
                                    t.get("webSocketDebuggerUrl").and_then(|v| v.as_str())
                                {
                                    return Ok(url.to_string());
                                }
                            }
                        }
                    }
                }
            }
        }
        tokio::time::sleep(Duration::from_millis(150)).await;
    }
    Err(format!(
        "Could not find a page target on Chromium DevTools port {}",
        port
    ))
}

fn extract_json_array(body: &str) -> &str {
    if let (Some(start), Some(end)) = (body.find('['), body.rfind(']')) {
        if start <= end {
            return &body[start..=end];
        }
    }
    body.trim()
}
