<div align="center">

  <br/>

  <img src="docs/assets/logo.png" alt="Antigravity for Android Logo" width="96" height="96" style="border-radius: 22px; margin-bottom: 12px;" />

  <h1 align="center">Antigravity for Android</h1>

  <p><font color="#7d8590">Standalone <b>Google Antigravity</b> autonomous coding IDE &amp; native <b>ARM64 Bionic</b> reverse-engineering APK for Android — engineered by <a href="https://github.com/Yhoanes"><b>Yhoanes</b></a> (zero PRoot/Termux virtualization overhead).</font></p>

  <p>
    <code>v2.43.4</code> &nbsp;&bull;&nbsp;
    <code>Android 7.0+</code> &nbsp;&bull;&nbsp;
    <code>ARM64 v8.0-A+</code> &nbsp;&bull;&nbsp;
    <code>Companion Host Mode (Direct WebRTC)</code> &nbsp;&bull;&nbsp;
    <code>Native Rust agy-box Engine</code> &nbsp;&bull;&nbsp;
    <code>Smart Android Marketplace</code> &nbsp;&bull;&nbsp;
    <code>USB-C OTG Bridge (ADB/UART)</code> &nbsp;&bull;&nbsp;
    <code>Craft Anything + Ghidra 12.1.4</code> &nbsp;&bull;&nbsp;
    <code>Live Voice Mode</code> &nbsp;&bull;&nbsp;
    <code>Multi-Language UI (31 Languages incl. AR RTL &amp; PT-BR)</code> &nbsp;&bull;&nbsp;
    <code>Backup &amp; Restore + OTA</code> &nbsp;&bull;&nbsp;
    <code>BY-NC / Apache 2.0</code>
  </p>

  <p>
    <a href="https://yhoanes.github.io/antigravity-android/"><b>Official Website &amp; Benchmarks</b></a> &nbsp;&bull;&nbsp;
    <a href="https://github.com/Yhoanes/antigravity-android/releases/latest"><b>Download Signed APK (v2.43.4)</b></a> &nbsp;&bull;&nbsp;
    <a href="https://github.com/Yhoanes/antigravity-android-plugins"><b>ARM64 Plugin Marketplace</b></a>
  </p>

  <!-- arm64-suite-badges -->
  <p align="center">
    <a href="https://yhoanes.github.io/antigravity-android/"><img src="https://img.shields.io/badge/Website-yhoanes.github.io-5e9eff?style=flat-square&amp;labelColor=0d1117" alt="Official Website" /></a>
    <a href="https://github.com/Yhoanes/antigravity-android/releases/latest"><img src="https://img.shields.io/github/v/release/Yhoanes/antigravity-android?label=APK%20Release&amp;color=34d399&amp;labelColor=0d1117&amp;style=flat-square" alt="Latest APK Release" /></a>
    <a href="https://discord.gg/BuMGkGCtBv"><img src="https://img.shields.io/badge/Discord-ARM64%20%26%20AI%20Lab-5865F2?style=flat-square&amp;logo=discord&amp;logoColor=white&amp;labelColor=0d1117" alt="Discord Community" /></a>
    <a href="https://yhoanes.github.io/#support"><img src="https://img.shields.io/badge/Sponsor-USDT%20%C2%B7%20Binance-4c8dff?style=flat-square&amp;logo=tether&amp;logoColor=white&amp;labelColor=0d1117" alt="Sponsor Project" /></a>
  </p>

  <br/>

  <!-- Hero Visual -->
  <img alt="Antigravity for Android v2.43.4 Standalone Autonomous Agent IDE Interface" src="docs/assets/hero_home.jpg" width="100%" style="border-radius: 14px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 12px 32px rgba(0, 0, 0, 0.35);" />
  <p align="center"><font size="2" color="#7d8590">Antigravity v2.43.4 autonomous agent workspace on Android with custom Orchestrator/Executor model selection, Gemini 4 (Neon/Carbon/Argon/Hydrogen), 31-language upstream UI (incl. العربية RTL &amp; Português (Brasil)), Termux-style Terminal Extra-Keys &amp; Live Voice Mode</font></p>

</div>

---

## Architectural Overview

**Antigravity for Android (`v2.43.4`)** by **[Yhoanes](https://github.com/Yhoanes)** brings Google's autonomous agentic coding engine (`Google Antigravity` IDE & CLI) and a full native binary reverse-engineering suite directly to Android phones and tablets as a standalone APK.

Unlike terminal-based chat wrappers or virtualized Linux containers (`PRoot`, `QEMU`, `chroot`, `Termux proot-distro`), Antigravity executes **natively inside Android userspace (Bionic)** within the application process. Powered by next-generation models (**Gemini 4 Neon**, **Gemini 4 Carbon**, **Gemini 4 Argon**, **Gemini 4 Hydrogen**, **Orchestrator (Neon)**, **Orchestrator (Carbon)**, **Orchestrator (Argon)**, **Gemini 3.8 Flash**, **Claude Opus 5.5**, **Claude Sonnet 5.5**, and **GPT-OSS 120B**), the agent autonomously inspects codebases, decompiles multi-architecture binaries, edits project trees, executes build tools, and validates results directly on physical mobile hardware.

> [!NOTE]
> **Bare-Metal Execution with Transparent Compatibility:** Processes run directly on the host CPU via a hybrid Bionic/Glibc loader without virtualization penalties, taking full advantage of UFS storage throughput and ARMv8.1-A+ Large System Extension (LSE) atomics (with transparent userspace `SIGILL` emulation for ARMv8.0-A CPUs via `liblse_compat.so`).

---

## Key Capabilities

<table width="100%" style="border-collapse: separate; border-spacing: 8px; border: none;">
  <tr>
    <td width="50%" valign="top" style="border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; padding: 16px;">
      <p><font size="4"><b>Companion Host Mode (Direct WebRTC)</b></font></p>
      <p><font color="#7d8590">Turn your Android phone or tablet into a <b>zero-WebView bare-metal local host</b> for the official <b>Google Antigravity Android app</b> (<code>Connected &middot; Direct &middot; 2.43.2</code>). Unloads Chromium WebViews (<code>WebViews: 0</code>), cuts UI RAM overhead, and switches back to the Full Workbench UI in 1 tap without restarting the engine.</font></p>
    </td>
    <td width="50%" valign="top" style="border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; padding: 16px;">
      <p><font size="4"><b>Autonomous Multi-Model Agent</b></font></p>
      <p><font color="#7d8590">End-to-end engineering with <b>Gemini 4 Neon/Carbon/Argon/Hydrogen</b>, <b>Claude 5.5</b>, and parallel subagents (<code>self</code>, <code>research</code>): task planning, multi-file refactoring, compilation, and automated diagnosis.</font></p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top" style="border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; padding: 16px;">
      <p><font size="4"><b>Smart Android Marketplace &amp; Video Studio</b></font></p>
      <p><font color="#7d8590">Live <b>Built for Android</b> OTA shelf featuring <b>AGY Video Studio</b> (<code>h264_mediacodec</code> GPU rendering, neural TTS &amp; CapCut drafts), <b>GitHub MCP</b> (91 tools), headless Chromium MCP, and Bionic Go DNS bridging (<code>libagy-go-dns.so</code>).</font></p>
    </td>
    <td width="50%" valign="top" style="border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; padding: 16px;">
      <p><font size="4"><b>Craft Anything + Ghidra 12.1.4 ARM64</b></font></p>
      <p><font color="#7d8590">1-tap auto-enabled reverse-engineering suite with <b>302+ MCP tools</b> in Rust plus on-demand native Android ARM64 <b>Ghidra 12.1.4</b> (<code>decompile</code> &amp; <code>sleigh</code>) for ELF, PE, Mach-O, APK/DEX, .NET, and WASM analysis.</font></p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top" style="border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; padding: 16px;">
      <p><font size="4"><b>Native Rust <code>agy-box</code> Runtime Engine</b></font></p>
      <p><font color="#7d8590">Single-binary Bionic ARM64 Rust accelerator: 4-thread parallel <code>pkg</code> (pure-Rust TLS + <code>.tar.xz/.zst</code>), zero-Python <code>agy-daemon</code> (<code>41 ms</code> <code>inotify</code>, <code>900 KB</code> heap), <code>112x</code> faster <code>agy-fix-paths</code>, Shizuku-free <code>agy-notify</code> (<code>&lt;55 ms</code>), and <code>398</code> zero-shell direct tool symlinks.</font></p>
    </td>
    <td width="50%" valign="top" style="border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; padding: 16px;">
      <p><font size="4"><b>Real-Time Voice, OTA &amp; Shizuku (Rish)</b></font></p>
      <p><font color="#7d8590">Bidirectional WebRTC/WebAudio voice sessions with native Bionic <code>webp_encoder</code>/<code>webm_encoder</code>, 1-tap GitHub Releases OTA updater, and universal Sui/Shizuku/Shizuku-fork Binder bridging (<code>rish</code>).</font></p>
    </td>
  </tr>
</table>

---

## Visual Feature Walkthrough

### 1. Companion Host Mode for the Official Google Antigravity App (Zero-WebView Direct WebRTC)

Google's official **Google Antigravity Android app** (`com.google.android.apps.antigravity`) offers a fast native mobile UI, but normally requires an always-on desktop PC or Mac to execute terminal commands, toolchains, and local MCP plugins. **Companion Host Mode** turns your Android phone or tablet itself into that local bare-metal host:

* **1-Tap Toggle in Settings &rarr; Environments &rarr; Remote Control:** Configure the official **Remote Control** switch and **Host Device Name**, then flip **Lightweight Host Mode (Unload WebView UI)** right inside the same card to immediately unload both WebViews (`WebViews: 0`) and mount the lightweight native Android control panel (`HostDashboardView`) — responsive across phones (single centered column) and tablets/foldables in landscape (balanced 2-column grid).
* **Direct Authenticated WebRTC (`Connected · Direct · 2.43.2`):** Powered by glibc `syscall()` seccomp interposition in `liblse_compat.so` (preventing Android `SIGSYS` `code 159` crashes on Remote Control V2's `timedcall` thread) and a binary patch in `pion/transport/v5/stdnet.(*Net).UpdateInterfaces` (bypassing Android 11–16 `AF_NETLINK` `EACCES` restrictions), delivering **`31–36 ms`** interactive message latency.
* **100% Reversible & Synchronized:** Tap **Switch to Full Interface** at any time to return to the full Workbench WebView UI without restarting `language_server` — conversations, projects, MCP servers, and toolchains stay seamlessly in sync across both apps.
* **Security & Power Hardening:** Automatically migrates template state to a unique per-device `installation_uuid` without invalidating OAuth login, blocks v2.43+ unified OAuth tokens & plugin secrets from SAF and Backup archives, resets `remoteControlEnabled=false` and preserves local device UUID on restore, enforces signature-level IPC (`INTERNAL_IPC`) and `FLAG_SECURE` pairing dialogs, and acquires `PARTIAL_WAKE_LOCK` strictly on demand during active agent/WebRTC turns.

<br/>

<img alt="Companion Host Mode Toggle in Settings" src="docs/assets/host_mode_settings.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">Native Lightweight Host Mode toggle inside Settings &rarr; Environments &rarr; Remote Control</font></p>

<br/>

<img alt="Zero-WebView Native Companion Host Mode Dashboard" src="docs/assets/host_mode_dashboard.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">Zero-WebView native Companion Host Dashboard (responsive 2-column landscape layout on tablet) showing live status, engine RAM, Remote Control switch, 1-tap launch to the official Google Antigravity app, and instant return to Full Interface</font></p>

<br/>

<table width="100%" style="border-collapse: separate; border-spacing: 10px; border: none;">
  <tr>
    <td width="50%" valign="top" style="border: none; padding: 0;">
      <img alt="Official Google Antigravity Android App Connected Direct" src="docs/assets/official_app_connected.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
      <p align="center"><font size="2" color="#7d8590">Official Google Antigravity app showing the Android device under <b>Connected machines</b> as <code>Connected &middot; Direct &middot; 2.43.2</code></font></p>
    </td>
    <td width="50%" valign="top" style="border: none; padding: 0;">
      <img alt="Live Session Running on Local Android Host in Official App" src="docs/assets/official_app_session.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
      <p align="center"><font size="2" color="#7d8590">Steering local ARM64 workspaces, Shizuku (<code>rish</code>), <code>pkg</code>, and MCP plugins directly from the official native Android app</font></p>
    </td>
  </tr>
</table>

<br/>

<img alt="Full Workbench UI Seamlessly Synced with Official App Session" src="docs/assets/host_mode_full_sync.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">Switching back to Full Interface restores the exact same local conversation with zero engine restart</font></p>

#### On-Device Memory & Latency Telemetry (`dumpsys meminfo` via Shizuku)

Measured live on **Xiaomi Pad 6 (`23043RP34G`, Android 14 / API 34)** while connected via **Direct WebRTC DataChannel**:

| Process / Component | Measured Memory | Active WebViews | Notes |
| :--- | :--- | :---: | :--- |
| **`com.agy` Host UI (Java)** | **31.7 MB** Private Anon (`127.8 MB` PSS after hot-switch) | **`0`** | On cold start in Host Mode, `WebViewFactory` is never loaded (`0` Chromium processes spawned) |
| **`language_server` (`libloader.so`)** | **37 MB** idle compacted / **208.7 MB** active RSS | — | Bare-metal Go + C++ agent engine (`173.7 MB` anon active, `31–36 ms` WebRTC turn latency) |
| **Sidecars &amp; MCPs (`swarm`, `craft-anything`, `agy-adb-mcp`)** | **~8 MB** resident RSS (idle) / **~48 MB** active | — | Zero-shell native Rust &amp; Node sidecars |
| **Official `com.google.android.apps.antigravity` (foreground)** | **295.6 MB** PSS (`83.9 MB` EGL / `191 MB` RSS) | **`0`** | Native Jetpack Compose client (`Connected &middot; Direct &middot; 2.43.2`) |
| **Full Workbench WebView Mode (comparison)** | **~680 – 1,050 MB** total (`com.agy` + Chromium renderer/GPU + engine) | **`1–2`** | Heavy desktop DOM/Skia WebView active inside `com.agy` |

> [!TIP]
> **Best RAM Savings:** Launching directly into **Companion Host Mode** skips `WebViewFactory` initialization completely (`0` Chromium renderer processes). Hot-switching from the Full Workbench UI destroys both `WebView` instances immediately (`WebViews: 0`), though Android's WebView runtime retains its cached spare renderer (`~108 MB` PSS) until the app process restarts.

<br/>

---

### 2. Next-Generation Models & Touch Reasoning Controls (`v2.33.0`)

Select between **Gemini 4 Carbon**, **Gemini 4 Argon**, **Gemini 4 Hydrogen**, **Orchestrator (Carbon)**, **Orchestrator (Argon)**, **Gemini 3.8 Flash**, **Claude Opus 5.5**, **Claude Sonnet 5.5**, and **GPT-OSS 120B**. Touch-engineered submenu patches allow effortless selection of reasoning effort levels (`Low`, `Medium`, `High`) on mobile and tablet screens without requiring desktop hover events.

<br/>

<img alt="Model Selector and Reasoning Effort Submenu" src="docs/assets/model_selector.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">v2.33.0 model selector with Gemini 4 (Carbon/Argon/Hydrogen), Orchestrator (Carbon/Argon), Claude 5.5, and touch-activated reasoning effort submenu</font></p>

<br/>

---

### 3. Native ARM64 Reverse Engineering: `Craft Anything` + `Ghidra 12.1.4`

Available in 1 tap from the **`Built for Android`** shelf in **Customizations &rarr; Marketplace** (auto-enabled upon installation), **`Craft Anything + Ghidra` (`v0.4.0-r8`)** combines two complementary reverse-engineering engines natively on ARM64:

* **Tier 1 — Instant Rust Binary & App Engine (`<50 MB` RAM, 0 Downloads):** Exposes **302 MCP tools** (`craft-anything-cli --deep mcp --all-tools`, compiled for `aarch64-linux-android` with 16 KB page alignment) for static binary triage (`ELF`, `PE`, `Mach-O`, `APK/DEX`, `.NET`, `WASM`, `Electron/JS`), function disassembly, fast pseudo-C decompilation, string/symbol indexing, game asset inspection, and structured clean-room rebuilding.
* **Tier 2 — On-Demand Native ARM64 Ghidra 12.1.4 (`craft-ghidra-setup`):** Pre-staged native Android Bionic ARM64 `decompile` and `sleigh` binaries paired with an automated 1-step installer (`craft-ghidra-setup`) that fetches `openjdk-21`, configures Java TLS `cacerts`, downloads & verifies **Ghidra 12.1.4 PUBLIC** (`SHA-256`), injects the ARM64 decompiler, configures SELinux-compatible dot-free temp directories (`$PREFIX/tmp/ghidra-*`), and exposes `analyzeHeadless` across the runtime.

<br/>

<img alt="Craft Anything + Ghidra 12.1.4 ARM64 Plugin Overview" src="docs/assets/craft_anything_overview.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">Craft Anything + Ghidra 12.1.4 ARM64 plugin overview and two-tier architecture</font></p>

<br/>

<img alt="Craft Anything 302 MCP Tools Enabled" src="docs/assets/craft_anything_mcp_tools.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">302 native MCP tools enabled for binary reverse engineering, call-graph recovery, and clean-room porting</font></p>

<br/>

<img alt="Live Reverse Engineering and Decompilation with Voice Readout" src="docs/assets/reverse_engineering_voice_demo.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">Real-world test: Craft Anything + Ghidra 12.1.4 ARM64 decompiling 32-bit Windows PE binaries (Warcraft III) directly on Android while narrating findings via Live Voice Chat</font></p>

<br/>

---

### 4. Real-Time Bidirectional Voice Chat (`v2.33.0`)

Speak directly with the autonomous agent in real time. Powered by native WebRTC/WebAudio microphone bridging (`RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`) and unlocked `v2.33.0` voice relay feature gates (`cascade-enable-voice`, `send_voice_button_variant`).

<br/>

<img alt="Antigravity Live Voice Chat" src="docs/assets/voice_chat_live.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">Active bidirectional voice session with floating live transcript and audio controls</font></p>

<br/>

---

### 5. Multi-Agent Workspace & Parallel Subagents

Designed for autonomous multi-agent workflows: project sidebar, parallel subagent orchestration (`self`, `research`), live task status tracking, and integrated workspace overview (`Review`, `Files`, `Terminal`, `Extensions`).

<br/>

<img alt="Antigravity Multi-Agent Workspace" src="docs/assets/workspace_subagents.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">Parallel subagent spawning and live status tracking inside the v2.33.0 workspace</font></p>

<br/>

---

### 6. Customizations & Smart Android Marketplace Fusion

Browse and install both **native Android ARM64 plugins** and **official Antigravity plugins** directly from **Customizations &rarr; Marketplace**:
* **`Built for Android` Shelf (Shelf #1):** Features 1-tap auto-enabled native ARM64 plugins hosted live via [`antigravity-android-plugins`](https://github.com/Yhoanes/antigravity-android-plugins) — including **`AGY Video Studio` (`v2.1.3`)** (GPU `h264_mediacodec` video studio, neural TTS, CapCut drafts & Shizuku), **`Craft Anything + Ghidra` (`v0.4.0-r8`, 302 MCP tools)**, **`GitHub` (`v2.1.1-android`, 91 MCP tools + Bionic OAuth bridge)**, **`Chrome DevTools` (`v1.10.4-android`)** (headless ARM64 Chromium MCP), and **`Android CLI` (`v1.0.16625373-android`)** (on-device Shizuku `rish` workflows).
* **Official Shelves:** **Google Workspace** (Docs, Sheets, Slides, Drive, Calendar, Gmail), **Build with Google** (Gemini API, Firebase, Science, Google Antigravity SDK), and partner integrations, automatically normalized for Bionic ARM64 (`libagy-go-dns.so` DNS fix & sidecar cleanup).

<br/>

<img alt="Customizations and Smart Android Marketplace" src="docs/assets/customizations_marketplace.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">Smart Android Marketplace Fusion showing the live <b>Built for Android</b> shelf (AGY Video Studio, Craft Anything + Ghidra, GitHub MCP, Chrome DevTools, Android CLI) directly above Google Workspace</font></p>

<br/>

---

### 7. Execution Policies, Interface Modes & Settings (`v2.33.0`)

Configure agent autonomy and workspace layout from **Settings**:
* **Interface Layout:** Switch between **Knowledge Work** (streamlined research/writing view) and **Software Engineering** (full IDE, terminal, and multi-agent controls).
* **Execution & Permissions:** Configure **Request Review** vs **Turbo** auto-execution, plan review policies, queued message delivery, and **Desktop Mode** viewport switching.

<br/>

<img alt="General Settings and Execution Policies" src="docs/assets/settings_general.jpg" width="100%" style="border-radius: 12px; border: 1px solid rgba(128, 128, 128, 0.2); box-shadow: 0 8px 24px rgba(0,0,0,0.25);" />
<p align="center"><font size="2" color="#7d8590">v2.33.0 General settings panel with Knowledge Work / Software Engineering modes and execution policies</font></p>

<br/>

---

### 8. Native Rust `agy-box` Engine &amp; Production Runtime Optimizations

Every layer of the Android Bionic runtime has been hardened for low latency, minimal RAM footprint, and zero storage bloat:

* **Native ARM64 Bionic Rust Multicall Engine (`agy-box` `v0.2.0`):** Linked solely against Android's `libc.so` and `libdl.so` (`3.52 MiB`), `agy-box` replaces shell/Python bottlenecks while retaining 100% automatic POSIX fallbacks (`libexec/` + `AGY_DISABLE_RUST_BOX=1`):
  * **4-Thread Parallel `pkg` (`rustls` + `.ar`/`.tar.{xz,gz,zst}`):** Exact Debian `dpkg vercmp` dependency resolution, parallel HTTPS downloads, and on-the-fly in-RAM prefix/shebang rewriting during extraction.
  * **Zero-Python `agy-daemon` (`41 ms` `inotify`, `900 KB` Heap):** Event-driven Linux `inotify` file watcher, HTTP webhook server, 5-field cron, GitHub PR/Issue poller, and battery monitor in **`4.32 MiB` RSS** (**~86% less RAM** than Python, working out-of-the-box before Python is installed).
  * **SIMD `agy-fix-paths` (`112x` Faster) &amp; Native `agy-notify` (`<55 ms`):** Multithreaded NEON `memchr` prefix/shebang fixer (`103 ms` vs `11,523 ms`) and Shizuku-free native Android `NotificationManager` IPC queue (`53 ms` `post`/`cancel`/`list` without waiting on `rish`).
  * **Zero-Shell Direct Runtime Bridges (`BRIDGE_FORMAT = 12`):** `398` `runtime/bin/<tool>` symlinks point directly to `agy-box`, injecting `LD_PRELOAD`, `LD_LIBRARY_PATH`, and `SSL_CERT_FILE` in C/Rust and `execve`-ing targets directly without spawning an intermediate `/system/bin/sh` process.
* **HTTP/2 &amp; WebSocket Stream Resume Guard (`agy:host-resume` &amp; `window-focus`):** Wraps `StreamAgentStateUpdates` and `JetboxSubscribeToSummaries` on envelope boundaries (`5-byte` gRPC-Web / Connect framing) and recycles stale background streams via clean status-0 trailer injection upon `MainActivity.onResume`, `visibilitychange`, or multi-window `window-focus`, re-synchronizing completed agent turns and sidebar spinner/summary states in `<1s` after switching apps or returning from OAuth browser redirects without extra background battery drain.
* **Direct Terminal Execution (`exebox` / `urpc.Fork` Bypass):** Binary-level patches in `liblanguage_server.so` (`initEscapeSbox`, `sbox_prep`, `resolveSandbox`, `isSandboxEnabled`, `ApplySettingsToConfig`) disable Linux desktop `CLONE_NEWUSER` / `seccomp` re-exec forks (`libloader.so: invalid argument`), allowing `run_command` to execute directly on Android whether `BypassSandbox` is `false` or `true`.
* **Loopback USB-C OTG Bridge (`UsbOtgBridgeServer`):** Localhost-only bridge (`127.0.0.1:45159` control API with Bearer token + TCP tunnels `45160..45198`) wrapping Android's `UsbManager` Bulk IN/OUT endpoints so unrooted `$PREFIX/bin/adb`, Fastboot, and USB-Serial UART clients (such as **AGY Device Hub**) can communicate directly over USB-C OTG cables.
* **Out-of-the-Box OpenJDK 21 &amp; Ghidra Support:** Pre-bundles the Java TLS truststore (`$PREFIX/etc/tls/certs/java/cacerts`), injects `JDK_JAVA_OPTIONS="-Duser.home=$HOME -Djava.io.tmpdir=$PREFIX/tmp"` across shells and runtime bridges, and uses self-safe glob patterns (`/data/[d]ata/...`) in fallback utilities.

---

### 9. Hardware Throughput & Diagnostics

Real-world test: the agent authored a custom Python I/O benchmark and executed multi-pass tests on physical storage. Sequential reads exceeded **1222 MB/s**, and random writes reached **84,395 IOPS**, proving native UFS throughput without emulation overhead.

| Operation | Block Size | Total Volume | Time (s) | Throughput (MB/s) | IOPS |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Sequential Write (`fsync`)** | 1 MB | 128 MB | 0.158 | 809.04 MB/s | 809 |
| **Sequential Read** | 1 MB | 128 MB | 0.105 | 1222.17 MB/s | 1,222 |
| **Random Write (`4K fsync`)** | 4 KB | 19.5 MB | 0.059 | 329.67 MB/s | 84,395 |
| **Random Read (`4K`)** | 4 KB | 19.5 MB | 0.337 | 58.00 MB/s | 14,848 |

---

## Installation & Getting Started

<table width="100%" style="border-collapse: separate; border-spacing: 8px; border: none;">
  <tr>
    <td width="33%" valign="top" style="border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; padding: 16px;">
      <p><font size="4"><b>1. Download APK</b></font></p>
      <p><font color="#7d8590">Releases are available under <a href="https://github.com/Yhoanes/antigravity-android/releases">Releases</a>:<br/><br/>
      &bull; <b><code>Antigravity-v2.43.4.apk</code></b> — production-signed RSA-4096 release with <b>upstream 2.43.1 engine &amp; Workbench</b>, official <b>31-language i18n</b> (<i>Settings &rarr; Appearance</i>, incl. Arabic <code>ar</code> RTL &amp; <code>pt-BR</code> Android UI via PR #41 by <code>@soyjoao</code>) + <b>Seasonal Touches</b>, official <b>Remote Control</b> paired with zero-WebView <b>Lightweight Host Mode</b> (<i>Settings &rarr; Environments</i>), <b>Termux-style Terminal Extra-Keys</b> (2-row bar with sticky 1-shot/locked <code>CTRL</code>/<code>ALT</code>, auto-repeat arrows/<code>PGUP</code>/<code>PGDN</code>, toggleable in <i>Settings &rarr; General &rarr; Chat Input Bar</i>, plus <code>/sdcard</code> symlink terminal resolution), Issue #42 <code>libagy-go-dns.so</code> fix (<code>libloader.so plugin-cli</code> &amp; dynamic glibc ARM64 ELFs + byte-checked preload sync + dangling bin symlink pruning), native Rust <code>agy-box</code> engine, universal Sui/Shizuku/Shizuku-fork Binder bridge, Android 7–10 seccomp <code>pidfd_open</code>/<code>copy_file_range</code>, ARMv8.0-A unmasked <code>SIGILL</code> + <code>SA_ONSTACK</code> compatibility &amp; kernel <code>CONFIG_USER_NS=n</code> support, hardened SAF <code>DocumentsProvider</code>, smart on-demand <code>PARTIAL_WAKE_LOCK</code> &amp; idle auto-stop power controls, bundled Bionic toolchain, loopback USB-C OTG bridge, Smart Android Marketplace, portable Backup &amp; Restore, and in-app OTA updater.<br/><br/>
      <i>Seamless 1-tap in-app OTA updates (<b>Restart to Update</b>) and in-place upgrades are supported across versions.</i></font></p>
    </td>
    <td width="33%" valign="top" style="border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; padding: 16px;">
      <p><font size="4"><b>2. Grant Permissions</b></font></p>
      <p><font color="#7d8590">Grant storage access (<code>MANAGE_EXTERNAL_STORAGE</code>) and microphone access for Live Voice Chat.<br/><br/>
      <i>(Optional)</i> Launch <b>Shizuku</b> and grant access for elevated ADB shell operations without root.</font></p>
    </td>
    <td width="33%" valign="top" style="border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; padding: 16px;">
      <p><font size="4"><b>3. Bootstrap &amp; Decompile</b></font></p>
      <p><font color="#7d8590">Install development toolchains or enable native Ghidra decompilation:<br/><br/>
      <code>pkg update &amp;&amp; pkg install git python nodejs</code><br/>
      <code>craft-ghidra-setup</code><br/><br/>
      Install <b>AGY Video Studio</b> or <b>Craft Anything + Ghidra</b> with <code>+</code> in <i>Customizations &rarr; Marketplace</i>.</font></p>
    </td>
  </tr>
</table>

---

## System Requirements

<table width="100%" style="border-collapse: separate; border-spacing: 0; border: 1px solid rgba(128, 128, 128, 0.2); border-radius: 12px; overflow: hidden;">
  <thead>
    <tr>
      <th style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);">Component</th>
      <th style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);">Minimum Requirements</th>
      <th style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);">Recommended Requirements</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);"><b>CPU Architecture</b></td>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);"><b>ARMv8.0-A+</b> (Cortex-A53, A55, Kryo, Snapdragon 685+)</td>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);"><b>ARMv8.2-A / ARMv9</b> (Snapdragon 8 Gen 1+, Dimensity, Tensor)</td>
    </tr>
    <tr>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);"><b>RAM</b></td>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);">4 GB LPDDR4X</td>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);">8 GB+ LPDDR5 / LPDDR5X (for Ghidra 12.1.4 headless analysis)</td>
    </tr>
    <tr>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);"><b>Free Storage</b></td>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);">2 GB (runtime core + Craft Anything Rust engine)</td>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);">8 GB+ UFS (OpenJDK 21, Ghidra 12.1.4, and toolchains)</td>
    </tr>
    <tr>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);"><b>Android Version</b></td>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);">Android 7.0 (API 24)</td>
      <td style="padding: 12px 16px; border-bottom: 1px solid rgba(128, 128, 128, 0.2);">Android 12 – 16+</td>
    </tr>
    <tr>
      <td style="padding: 12px 16px;"><b>Privileges</b></td>
      <td style="padding: 12px 16px;">Standard User</td>
      <td style="padding: 12px 16px;">Shizuku (Active ADB Service)</td>
    </tr>
  </tbody>
</table>

---

## Frequently Asked Questions (Google Antigravity on Android)

**Can I use Antigravity for Android as a local host for Google's official Antigravity Android app?**  
Yes. Enable **Remote Control** and **Lightweight Host Mode (Unload WebView UI)** under *Settings &rarr; Environments &rarr; Remote Control*. Antigravity for Android unloads its WebView UI (`WebViews: 0`) and keeps only the bare-metal ARM64 engine (`language_server`), Bionic Linux toolchain (`pkg`, `git`, `python`, `node`), Shizuku (`rish`), and MCP servers running locally, connecting over **Direct WebRTC DataChannel** (`Connected · Direct · 2.43.2`) to the official **Google Antigravity** mobile app. You can switch back to the full Workbench UI in 1 tap at any time without restarting the engine.

**How is Antigravity for Android different from running Antigravity CLI inside Termux or PRoot?**  
Unlike `proot-distro` or containerized wrappers that intercept every Linux syscall with heavy I/O overhead, **Antigravity for Android** runs natively inside Android userspace (`Bionic`/`Glibc` hybrid loader + single-binary Rust `agy-box` engine), delivering **1,222 MB/s** sequential reads, **84,395 IOPS** on physical UFS storage, full WebView Workbench UI (`v2.43.2`), Live Voice WebRTC, and 1-tap OTA updates in a standalone APK.

**Does Antigravity for Android require root access?**  
No. It runs out of the box as a standard unrooted user on **Android 7.0+ (`ARM64 v8.0-A+`)** thanks to binary-patched `exebox`/`seccomp` bypasses in `liblanguage_server.so` and `liblse_compat.so` atomics emulation. Optional **Shizuku (`rish`)** integration unlocks silent 1-tap APK upgrades and on-device ADB shell automation without rooting.

**Can it decompile ARM64, Windows PE, and Android APK binaries directly on a phone?**  
Yes. Installing **Craft Anything + Ghidra (`v0.4.0-r8`)** from *Customizations &rarr; Marketplace* activates **302 native ARM64 Rust MCP tools** immediately (`<50 MB` RAM, zero downloads) plus optional 1-command setup (`craft-ghidra-setup`) for native Android Bionic ARM64 **Ghidra 12.1.4** (`decompile` & `sleigh` + `OpenJDK 21`).

---

## Repository Structure

```text
antigravity-android/
├── app/        # Android Host, WebView, OnboardingSeeder, and process supervisors
├── build/      # Gradle-free deterministic build pipeline (aapt, javac, d8, apksigner)
├── bus/        # Modular shell bus, IPC helpers, and environment variable composers
├── config/     # Centralized environment configs (app.env, paths.env, tools.env)
├── core/       # Glibc runtime manifest, seed states, and native media encoders
├── docs/       # Architecture specifications, manuals, and high-res visual assets
├── env/        # Bionic toolchain, native Rust agy-box engine (env/rust/agy-box), TLS cacerts & pkg manager
├── patches/    # Low-level binary patches (Go pclntab, exebox/seccomp bypass, AArch64 gates)
├── plugins/    # Native Craft Anything MCP server + Ghidra 12.1.4 ARM64 plugin source
└── web/        # Workbench v2.43.4 (upstream 2.43.1) UI, 31-locale i18n, Termux Extra-Keys, Smart Marketplace Fusion, touch patches, and audio relay
```

---

## Acknowledgments & Attribution

This project builds upon the foundational Android Bionic host architecture originally created by [werdio325-png/antigravity-android](https://github.com/werdio325-png/antigravity-android), with major architectural upgrades and expansions in this repository (`v2.43.4`), including:

* **Companion Host Mode &amp; Direct WebRTC for Official Google Antigravity Mobile App:** Zero-WebView native Android `HostDashboardView` (responsive centered 1-column phone/portrait &amp; 2-column tablet landscape layout, loopback ConnectRPC `HostRpcClient`, 1-tap Settings toggle via `host-mode-bridge.js`, seamless hot-switch back to Full Interface without restarting `language_server`), glibc `syscall()` seccomp interposition in `liblse_compat.so` (eliminating `SIGSYS` `code 159` on Remote Control V2's `timedcall` thread), `pion/transport/v5/stdnet.(*Net).UpdateInterfaces` binary patch for Android 11–16 `AF_NETLINK` WebRTC ICE compatibility, smart activity-driven `PARTIAL_WAKE_LOCK` in `CoreServerService`, and full security hardening (unique per-device `installation_uuid` migration in `OnboardingSeeder`, v2.43+ unified OAuth token &amp; plugin-secret exclusions in `AgyDocumentsProvider` and `BackupManager`, `remoteControlEnabled=false` restore sanitization, signature-level `INTERNAL_IPC` permission, and `FLAG_SECURE` pairing dialogs).
* **Core Engine & Workbench Upgrade (`v2.43.4` / upstream `2.43.1`):** Updated ARM64 `language_server` (`2.43.1-4643048328658944`, `go1.28-20261211-RC00`), unlocked upstream **31-language `i18n`** in *Settings → Appearance* (30 upstream locales + Arabic `ar` RTL BiDi + Brazilian Portuguese `pt-BR` Android UI by `@soyjoao` in PR #41) with **Seasonal Touches** (`holidayFrost`), BaseUI Select non-modal/fixed/unmasked popup stability, and sidebar preservation across locale remounts; moved **Lightweight Host Mode (Unload WebView UI)** into official *Settings → Environments → Remote Control* (eliminating duplicate General cards); added **Termux-style Terminal Extra-Keys** (2-row quick-keys bar with sticky 1-shot/locked `CTRL`/`ALT`, auto-repeat arrows/`PGUP`/`PGDN`, toggleable in *Settings → General → Chat Input Bar*, and `/sdcard` symlink terminal list-key matching); and resolved **Issue #42** (`libagy-go-dns.so` handling `libloader.so plugin-cli` &amp; dynamic glibc ARM64 ELFs, byte-compare preload sync in `ShellBridgeInstaller`, and dangling `runtime/bin` symlink pruning). Previously introduced: built-in **New Preview** `<iframe>` side panel for `localhost` servers & **Enhanced File Viewer** `.html`/`.svg`/CSV preview, **Custom Marketplaces**, **Usage** dashboard in Settings, **Remote Agents** expanded to all personal Google Account plans, Android 10/11 AOSP WebView `dvh`/`vh` + ES2022+ polyfill compatibility, upstream 30-locale `web/i18n/` bundle synced with Android `AppLanguageManager`, expandable **Markdown table modal**, **Claude Code / external agent migration importer**, **Customizations `+ Add` menu**, plugin update checker & hooks caution list, **Queued messages** list/count & `CancelAgentTurn`, collapsible thinking blocks, native persistent memories, `GetUserQuotaSummary`, project archiving, sectioned Settings (**Preferences / Agent / System**), **image pinch zoom**, interactive in-chat automation cards, custom MCP server auth/headers, background task cancellation, universal Sui/Shizuku/Shizuku-fork Binder bridge (`ShizukuBinderClient` + `rish_agy.dex` with non-interactive stdin close, `RISH_TIMEOUT` / `--timeout` / `-n` guards & shutdown-hook cleanup), ARMv8.0-A `SIGILL` unmasking in `runtime.setsig`/`runtime.rtsigprocmask` + `SA_ONSTACK` pure-ARMv8.0 `liblse_compat.so`, Android 7–10 seccomp `SIGSYS` fixes for `pidfd_open` / `copy_file_range` / `faccessat2` / `fchmodat2`, `CONFIG_USER_NS=n` kernel detection in `exebox.userNamespacesBlocked`, Unix LF shebang enforcement + Android 14–16 read-only `rish_shizuku.dex`, background service command-output RAM retention fix, Agent Plugins 1.1.0 MCP & hook fixes, relative path permission rule fix, and `Gemini 4 Neon/Hydrogen` model metadata), redesigned **Model & Effort Selector**, **Banked resets vault**, **Rewind to before step**, **Archived Projects & Conversations**, collapsible **Plugins** sidebar & **Artifact Review Popup**, official plugin OAuth flow (`listPluginAuthProviders` + loopback redirect + `libagy-go-dns.so` auto-normalization) & built-in `pdfjs-dist` 4.10.38 WebWorker PDF viewer, **Gemini API Key (BYOK)** in *Settings → Models* with native in-app `Relaunch` (`CoreServerService.requestRelaunch`), **Interface Layout** selector (*Knowledge Work* / *Software Engineering*) & **Guided model selection**, smart on-demand `PARTIAL_WAKE_LOCK` + notification **Stop** action + configurable background idle shutdown & swipe-to-stop power controls in `CoreServerService`, Workbench `v2.43.4` UI bundle with direct Settings Automations list view, persisted Chat Input Bar toggles (hide Permissions selector / Voice mode button / Terminal Extra Keys), locale-aware `Google Sans` / `Inter` font preservation &amp; Arabic RTL Lexical composer caret fix in `zh-cn`/`zh-tw`/`ar`, install-stamped WebView disk caching for faster font/icon startup, hardened SAF `AgyDocumentsProvider` (`com.agy.documents`) for rootless external file access, continuing scheduled automations in the same conversation, **Hide name and email** account privacy toggle, personal-plan **context & quota indicator** setting, large-file path mention attachments, paginated 200-row Review pane, Live Voice call rating, custom **Orchestrator & Executor** model/effort selection, **Gemini 4 (Neon/Carbon/Argon/Hydrogen)** & **Claude 5.5**, 7-language Android native UI (`English`, `Español`, `Português (Brasil)`, `Русский`, `العربية`, `简体中文`, `繁體中文` + upstream 31-locale `i18n/`), Settings modal Skia OpenGL masked-surface & lazy tab mounting fixes, HTTP/2 & WebSocket `StreamAgentStateUpdates` + `JetboxSubscribeToSummaries` background resume guard (`agy:host-resume` & multi-window `window-focus` recovery), loopback `UsbOtgBridgeServer` (`127.0.0.1:45159`) for rootless USB-C OTG ADB/UART, dynamic `pclntab` `runtime.text` & `BL` resolution in binary patches, OAuth redirect & touch input trigger fixes, and native `webp_encoder` / `webm_encoder` binaries.
* **Smart Android Marketplace Fusion & `AGY Video Studio`:** Live OTA plugin fusion via [`antigravity-android-plugins`](https://github.com/Yhoanes/antigravity-android-plugins) (`Built for Android` shelf), native GPU `h264_mediacodec` video studio (`AGY Video Studio`), native 91-tool `GitHub MCP` server, headless ARM64 Chromium MCP (`Chrome DevTools`), on-device `android` CLI bridge, and 16 KB-aligned `libagy-go-dns.so` Bionic DNS resolution for Go plugin CLIs.
* **Native ARM64 Reverse Engineering (`Craft Anything` + `Ghidra 12.1.4`):** 302-tool Rust MCP server (`craft-anything-cli`), native Android Bionic ARM64 Ghidra `decompile` & `sleigh` binaries, and automated on-demand `craft-ghidra-setup` installer.
* **Native Rust `agy-box` Engine, In-App OTA Updater & Production Runtime Hardening:** Native ARM64 Rust multicall accelerator (`pkg` 4-thread parallel TLS/XZ installer, zero-Python `inotify` `agy-daemon`, `112x` faster `agy-fix-paths`, Shizuku-free `agy-notify` IPC, `398` zero-shell `BRIDGE_FORMAT = 12` symlinks), native `window.electronUpdater` 1-tap OTA updater, binary `exebox` / `urpc.Fork` sandbox bypass in `liblanguage_server.so`, and pre-bundled OpenJDK 21 `cacerts`.
* **Real-Time Voice Chat & ARMv8.0-A Compatibility (`liblse_compat.so`):** Native WebRTC/WebAudio microphone pipeline and custom `SIGILL` trap-and-emulate layer for `FEAT_LSE` atomics, `FEAT_RDM`, and `FEAT_FCMA` SIMD instructions.

---

## License, Copyright & Attribution Terms

**Copyright &copy; 2026 [Yhoanes](https://github.com/Yhoanes)** (`v2.29.0` – `v2.43.4` modifications, reverse-engineering suite integration, voice relay, runtime optimizations, documentation, and compiled APK distributions).

Pursuant to **Section 4 of the Apache License, Version 2.0**, all modifications, additions, and the derivative distribution in this repository are licensed under the **Non-Commercial &amp; Mandatory Attribution License** (see [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE)):

* **Mandatory Attribution (`BY`):** Any fork, redistribution, modified version, or binary/APK distribution **must** retain the [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE) files intact, credit **Yhoanes** as the author of the `v2.29.0` – `v2.43.4` engineering and expansions, and link back to [https://github.com/Yhoanes/antigravity-android](https://github.com/Yhoanes/antigravity-android).
* **Non-Commercial Use Only (`NC`):** Commercial sale, paid redistribution, paid bundling, or commercial monetization of this derivative work, its modifications, or its compiled APK binaries is **strictly prohibited** without prior written permission from **Yhoanes**.
* **Upstream Foundation:** The foundational Android Bionic host code derived from [werdio325-png/antigravity-android](https://github.com/werdio325-png/antigravity-android) remains licensed under the [Apache License 2.0](LICENSE).

<div align="center">
  <p><font color="#7d8590">Copyright &copy; 2026 <a href="https://github.com/Yhoanes">Yhoanes</a> &nbsp;&bull;&nbsp; <a href="LICENSE">Non-Commercial &amp; Attribution License</a> (Upstream base: <a href="LICENSE">Apache 2.0</a>)</font></p>
</div>
