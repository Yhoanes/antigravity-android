/**
 * core/host-mode-bridge.js - mounts the "Companion Host Mode" settings section
 * inside Settings -> Application (#agy-settings-host-section) directly beneath
 * #agy-settings-power-section, allowing users to unload the heavy WebView UI
 * and run Antigravity for Android as a lightweight local engine for the
 * official Google Antigravity mobile app.
 */

var cachedHostSettings = {
  hostMode: false,
  remoteControlEnabled: false,
  hostname: 'android-local-host',
  officialAppInstalled: false
};
var hostModeEntering = false;

function styleHostModeSwitch(btn, checked) {
  if (typeof stylePowerSwitch === 'function') {
    stylePowerSwitch(btn, checked);
    return;
  }
  if (!btn) return;
  var on = !!checked;
  setAttrIfChanged(btn, 'aria-checked', on ? 'true' : 'false');
  setCssIfChanged(btn, [
    'width:38px',
    'height:22px',
    'border-radius:9999px',
    'padding:2px',
    'display:inline-flex',
    'align-items:center',
    'direction:ltr',
    'cursor:pointer',
    'flex-shrink:0',
    'transition:background-color 150ms ease,border-color 150ms ease',
    on ? 'background:#3b82f6;border:1px solid #3b82f6' : 'background:rgba(128,128,128,0.28);border:1px solid rgba(128,128,128,0.35)'
  ].join(';'));
  var thumb = btn.firstChild;
  if (thumb && thumb.nodeType === 1) {
    setCssIfChanged(thumb, [
      'display:block',
      'width:16px',
      'height:16px',
      'border-radius:9999px',
      'background:#ffffff',
      'box-shadow:0 1px 2px rgba(0,0,0,0.35)',
      'transition:transform 150ms ease',
      on ? 'transform:translateX(16px)' : 'transform:translateX(0)'
    ].join(';'));
  }
}

function readNativeHostSettings() {
  try {
    if (window.Android && typeof window.Android.getHostModeSettingsJson === 'function') {
      var raw = window.Android.getHostModeSettingsJson();
      if (raw) {
        var parsed = JSON.parse(raw);
        if (parsed && typeof parsed === 'object') {
          cachedHostSettings = {
            hostMode: !!parsed.hostMode,
            remoteControlEnabled: !!parsed.remoteControlEnabled,
            hostname: parsed.hostname ? String(parsed.hostname) : 'android-local-host',
            officialAppInstalled: !!parsed.officialAppInstalled
          };
        }
      }
    }
  } catch (e) {
    warn('hostMode.getSettings', e);
  }
  return cachedHostSettings;
}

function saveNativeHostDeviceName(rawName) {
  var clean = String(rawName || '').trim();
  if (!clean) return cachedHostSettings.hostname;
  try {
    if (window.Android && typeof window.Android.setHostDeviceName === 'function') {
      var saved = window.Android.setHostDeviceName(clean);
      if (saved) {
        cachedHostSettings.hostname = String(saved);
      }
    }
  } catch (e) {
    warn('hostMode.setDeviceName', e);
  }
  return cachedHostSettings.hostname;
}

function renderSettingsHostModeSection() {
  if (typeof document === 'undefined') return;
  var container = document.getElementById('agy-application-settings-anchor');
  if (!container) return;

  var powerSec = document.getElementById('agy-settings-power-section');
  var toolbarSec = document.getElementById('agy-settings-toolbar-section');
  var sec = document.getElementById('agy-settings-host-section');

  if (!sec) {
    sec = document.createElement('div');
    sec.id = 'agy-settings-host-section';
    sec.className = 'space-y-2';

    var hdrWrap = document.createElement('div');
    hdrWrap.className = 'flex flex-col gap-1';
    var hdrRow = document.createElement('div');
    hdrRow.className = 'flex items-center justify-between';
    var h3 = document.createElement('h3');
    h3.id = 'agy-settings-host-h3';
    h3.className = 'm-0 font-medium';
    h3.textContent = 'Companion Host Mode';
    hdrRow.appendChild(h3);
    hdrWrap.appendChild(hdrRow);

    var card = document.createElement('div');
    card.className = 'agy-card bg-transparent rounded-xl border border-border overflow-hidden divide-y divide-border';

    // Row 1: Companion Host Mode native toggle switch (matches Power & Application switches)
    var enterRow = document.createElement('div');
    enterRow.className = 'py-2.5 px-3 w-full bg-transparent flex justify-between gap-4 items-center';

    var enterLeft = document.createElement('div');
    enterLeft.className = 'flex-1 min-w-[180px] flex flex-col gap-0.5';
    var enterTitle = document.createElement('span');
    enterTitle.id = 'agy-host-enter-title';
    enterTitle.textContent = 'Local Host for Google Antigravity';
    var enterDesc = document.createElement('span');
    enterDesc.id = 'agy-host-enter-desc';
    enterDesc.className = 'text-sm text-muted-foreground';
    enterDesc.textContent = 'Close the WebView UI to free RAM and run only the local engine for the official Google Antigravity Android app.';
    enterLeft.appendChild(enterTitle);
    enterLeft.appendChild(enterDesc);

    var enterRight = document.createElement('div');
    enterRight.className = 'shrink-0';
    var enterToggle = document.createElement('button');
    enterToggle.id = 'agy-toggle-host-mode';
    enterToggle.type = 'button';
    enterToggle.setAttribute('role', 'switch');
    enterToggle.setAttribute('data-testid', 'agy-toggle-host-mode');
    enterToggle.setAttribute('aria-labelledby', 'agy-host-enter-title');
    var enterThumb = document.createElement('span');
    enterThumb.setAttribute('aria-hidden', 'true');
    enterToggle.appendChild(enterThumb);
    enterToggle.addEventListener('click', function() {
      if (hostModeEntering) return;
      hostModeEntering = true;
      styleHostModeSwitch(enterToggle, true);
      var inp = document.getElementById('agy-host-name-input');
      var nameVal = inp && inp.value ? String(inp.value).trim() : '';
      setTimeout(function() {
        try {
          if (window.Android && typeof window.Android.enterHostMode === 'function') {
            window.Android.enterHostMode(nameVal);
            setTimeout(function() {
              hostModeEntering = false;
              renderSettingsHostModeSection();
            }, 2500);
            return;
          }
        } catch (e) {
          warn('hostMode.enter', e);
        }
        hostModeEntering = false;
        renderSettingsHostModeSection();
      }, 160);
    });
    enterRight.appendChild(enterToggle);
    enterRow.appendChild(enterLeft);
    enterRow.appendChild(enterRight);
    card.appendChild(enterRow);

    // Row 2: Host Device Name input
    var nameRow = document.createElement('div');
    nameRow.className = 'py-2.5 px-3 w-full bg-transparent flex flex-wrap justify-between gap-3 items-center';

    var nameLeft = document.createElement('div');
    nameLeft.className = 'flex-1 min-w-[190px] flex flex-col gap-0.5';
    var nameTitle = document.createElement('span');
    nameTitle.id = 'agy-host-name-title';
    nameTitle.textContent = 'Host Device Name';
    var nameDesc = document.createElement('span');
    nameDesc.id = 'agy-host-name-desc';
    nameDesc.className = 'text-sm text-muted-foreground';
    nameDesc.textContent = 'Device label shown in the official Google Antigravity app when connecting.';
    nameLeft.appendChild(nameTitle);
    nameLeft.appendChild(nameDesc);

    var nameRight = document.createElement('div');
    nameRight.className = 'shrink-0';
    var nameInput = document.createElement('input');
    nameInput.id = 'agy-host-name-input';
    nameInput.type = 'text';
    nameInput.maxLength = 48;
    nameInput.setAttribute('data-testid', 'agy-host-name-input');
    nameInput.setAttribute('data-no-i18n', '1');
    nameInput.setAttribute('spellcheck', 'false');
    nameInput.className = 'px-2.5 py-1.5 rounded-lg text-xs font-mono bg-secondary text-secondary-foreground border border-border outline-none';
    nameInput.style.cssText = 'width:176px;';
    nameInput.addEventListener('change', function() {
      var saved = saveNativeHostDeviceName(nameInput.value);
      if (saved && nameInput.value !== saved) {
        nameInput.value = saved;
      }
    });
    nameInput.addEventListener('keydown', function(ev) {
      if (ev && ev.key === 'Enter') {
        nameInput.blur();
      }
    });
    nameRight.appendChild(nameInput);
    nameRow.appendChild(nameLeft);
    nameRow.appendChild(nameRight);
    card.appendChild(nameRow);

    sec.appendChild(hdrWrap);
    sec.appendChild(card);
  }

  var prevAnchor = (powerSec && powerSec.parentElement === container)
    ? powerSec
    : ((toolbarSec && toolbarSec.parentElement === container) ? toolbarSec : null);
  var desiredNext = prevAnchor ? prevAnchor.nextSibling : null;
  if (sec.parentElement !== container || (prevAnchor && sec.previousSibling !== prevAnchor)) {
    container.insertBefore(sec, desiredNext);
  }

  var st = readNativeHostSettings();
  setTextIfChanged(document.getElementById('agy-settings-host-h3'), 'Companion Host Mode');
  setTextIfChanged(document.getElementById('agy-host-enter-title'), 'Local Host for Google Antigravity');
  setTextIfChanged(document.getElementById('agy-host-enter-desc'), 'Close the WebView UI to free RAM and run only the local engine for the official Google Antigravity Android app.');
  setTextIfChanged(document.getElementById('agy-host-name-title'), 'Host Device Name');
  setTextIfChanged(document.getElementById('agy-host-name-desc'), 'Device label shown in the official Google Antigravity app when connecting.');
  styleHostModeSwitch(document.getElementById('agy-toggle-host-mode'), hostModeEntering || st.hostMode);

  var inputEl = document.getElementById('agy-host-name-input');
  if (inputEl && document.activeElement !== inputEl && inputEl.value !== st.hostname) {
    inputEl.value = st.hostname;
  }
}
