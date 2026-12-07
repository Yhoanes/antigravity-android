use serde_json::{json, Value};
use std::path::PathBuf;
use std::time::Duration;
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpStream;

struct BridgeInfo {
    port: u16,
    token: String,
}

fn load_bridge_info() -> Option<BridgeInfo> {
    let home = std::env::var("HOME").unwrap_or_else(|_| "/data/user/0/com.agy/files".to_string());
    let path = PathBuf::from(home).join(".agy-browser-bridge.json");
    let text = std::fs::read_to_string(path).ok()?;
    let val: Value = serde_json::from_str(&text).ok()?;
    let port = val.get("port")?.as_u64()? as u16;
    let token = val.get("token")?.as_str()?.to_string();
    Some(BridgeInfo { port, token })
}

/// Calls the Android NativeBrowserController localhost HTTP bridge if running.
/// Returns `None` if no native bridge is active (caller should fall back to Chromium CDP).
pub async fn try_call(method: &str, path: &str, body: &Value) -> Option<Result<Value, String>> {
    let info = load_bridge_info()?;
    let mut stream = match tokio::time::timeout(
        Duration::from_millis(800),
        TcpStream::connect(("127.0.0.1", info.port)),
    )
    .await
    {
        Ok(Ok(s)) => s,
        _ => return None, // Stale state file or bridge not running -> fall back to CDP
    };

    let body_bytes = if method == "POST" {
        body.to_string().into_bytes()
    } else {
        Vec::new()
    };

    let req = format!(
        "{method} {path} HTTP/1.1\r\nHost: 127.0.0.1:{port}\r\nAuthorization: Bearer {token}\r\nContent-Type: application/json\r\nContent-Length: {len}\r\nConnection: close\r\n\r\n",
        method = method,
        path = path,
        port = info.port,
        token = info.token,
        len = body_bytes.len(),
    );

    if stream.write_all(req.as_bytes()).await.is_err() {
        return Some(Err("Failed to write request to native WebView bridge".to_string()));
    }
    if !body_bytes.is_empty() && stream.write_all(&body_bytes).await.is_err() {
        return Some(Err("Failed to write body to native WebView bridge".to_string()));
    }

    let mut resp_buf = Vec::new();
    match tokio::time::timeout(Duration::from_secs(15), stream.read_to_end(&mut resp_buf)).await {
        Ok(Ok(_)) => {}
        _ => return Some(Err("Timed out reading response from native WebView bridge".to_string())),
    }

    let resp_str = String::from_utf8_lossy(&resp_buf);
    let (head, resp_body) = match resp_str.split_once("\r\n\r\n") {
        Some(pair) => pair,
        None => return Some(Err("Malformed HTTP response from native WebView bridge".to_string())),
    };

    let status_ok = head.starts_with("HTTP/1.1 200") || head.starts_with("HTTP/1.0 200");
    let parsed: Value = serde_json::from_str(resp_body.trim())
        .unwrap_or_else(|_| json!({ "raw": resp_body.trim() }));

    if !status_ok {
        let err = parsed
            .get("error")
            .and_then(|v| v.as_str())
            .unwrap_or("Native WebView bridge returned error")
            .to_string();
        return Some(Err(err));
    }

    Some(Ok(parsed))
}
