// Injects a native-styled Browser toggle icon into Antigravity's top header bar
// cloning the exact sibling button classes, and exposes reliable __agSendToChat.
(function () {
  var BTN_ID = '__agy_native_browser_topbar_btn__';
  var DOT_ID = '__agy_native_browser_topbar_dot__';
  var state = { expanded: false, hasPage: false, devPorts: 0 };

  function updateVisual() {
    var btn = document.getElementById(BTN_ID);
    var dot = document.getElementById(DOT_ID);
    if (!btn) return;
    btn.style.color = state.expanded ? '#3b82f6' : '';
    if (dot) {
      if (state.devPorts > 0) {
        dot.style.display = 'block';
        dot.style.background = '#10b981';
      } else if (state.hasPage || state.expanded) {
        dot.style.display = 'block';
        dot.style.background = '#3b82f6';
      } else {
        dot.style.display = 'none';
      }
    }
  }

  function createButton(anchor) {
    var btn = document.createElement('button');
    btn.id = BTN_ID;
    btn.type = 'button';
    btn.title = 'In-App Browser';
    btn.setAttribute('aria-label', 'In-App Browser');
    // Match the exact classes and layout of sibling top-bar buttons
    if (anchor && anchor.className) {
      btn.className = anchor.className;
    }
    btn.style.position = 'relative';
    var anchorSvg = anchor ? anchor.querySelector('svg') : null;
    var svgSize = 18;
    if (anchorSvg) {
      var sr = anchorSvg.getBoundingClientRect();
      if (sr.width >= 14 && sr.width <= 24) {
        svgSize = Math.round(sr.width);
      }
    }
    btn.innerHTML =
      '<span style="position:relative;display:inline-flex;align-items:center;justify-content:center;line-height:0;">' +
      '<svg width="' + svgSize + '" height="' + svgSize + '" viewBox="0 0 24 24" fill="none" stroke="currentColor" ' +
      'stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" style="display:block;">' +
      '<circle cx="12" cy="12" r="9.5"></circle>' +
      '<line x1="2.5" y1="12" x2="21.5" y2="12"></line>' +
      '<path d="M12 2.5a14.5 14.5 0 0 1 3.8 9.5 14.5 14.5 0 0 1-3.8 9.5 14.5 14.5 0 0 1-3.8-9.5 14.5 14.5 0 0 1 3.8-9.5z"></path>' +
      '</svg>' +
      '<span id="' + DOT_ID + '" style="display:none;position:absolute;top:-2px;right:-2px;' +
      'width:5px;height:5px;border-radius:50%;background:#3b82f6;pointer-events:none;"></span>' +
      '</span>';
    btn.addEventListener('click', function (e) {
      e.preventDefault();
      e.stopPropagation();
      if (window.Android && typeof window.Android.toggleNativeBrowser === 'function') {
        window.Android.toggleNativeBrowser();
      }
    });
    return btn;
  }

  function findTopRightHost() {
    var buttons = document.querySelectorAll('header button, nav button, [role="banner"] button, button');
    var best = null;
    var bestRight = -1;
    var vw = window.innerWidth || 400;
    for (var i = 0; i < buttons.length; i++) {
      var b = buttons[i];
      if (b.id === BTN_ID) continue;
      var r = b.getBoundingClientRect();
      if (r.width >= 20 && r.width <= 56 && r.height >= 20 && r.height <= 56 && r.top >= 0 && r.top <= 68 && r.right > vw * 0.55) {
        if (r.right > bestRight) {
          bestRight = r.right;
          best = b;
        }
      }
    }
    return best;
  }

  function mountButton() {
    if (!window.Android || typeof window.Android.toggleNativeBrowser !== 'function') return;
    if (document.getElementById(BTN_ID)) {
      updateVisual();
      return;
    }
    var anchor = findTopRightHost();
    if (anchor && anchor.parentElement) {
      var btn = createButton(anchor);
      anchor.parentElement.insertBefore(btn, anchor);
      updateVisual();
    }
  }

  window.__agOnNativeBrowserState = function (expanded, hasPage, devPorts) {
    state.expanded = !!expanded;
    state.hasPage = !!hasPage;
    state.devPorts = Number(devPorts) || 0;
    mountButton();
    updateVisual();
  };

  window.__agSendToChat = function (text) {
    if (!text) return false;
    var candidates = [
      '[contenteditable="true"][role="textbox"]',
      '[data-lexical-editor="true"]',
      '.ProseMirror[contenteditable="true"]',
      '[contenteditable="true"]',
      'textarea'
    ];
    var el = null;
    for (var i = 0; i < candidates.length; i++) {
      var found = document.querySelectorAll(candidates[i]);
      for (var j = found.length - 1; j >= 0; j--) {
        var r = found[j].getBoundingClientRect();
        if (r.width > 40 && r.height > 16) {
          el = found[j];
          break;
        }
      }
      if (el) break;
    }
    if (!el) return false;

    el.focus();
    if (el.tagName === 'TEXTAREA') {
      var proto = HTMLTextAreaElement.prototype;
      var desc = Object.getOwnPropertyDescriptor(proto, 'value');
      var nextVal = (el.value ? el.value + '\n' : '') + text;
      if (desc && desc.set) desc.set.call(el, nextVal);
      else el.value = nextVal;
      el.dispatchEvent(new Event('input', { bubbles: true }));
      return true;
    }

    try {
      var sel = window.getSelection();
      var range = document.createRange();
      range.selectNodeContents(el);
      range.collapse(false);
      sel.removeAllRanges();
      sel.addRange(range);
      var prefix = el.innerText && el.innerText.trim().length > 0 ? '\n' : '';
      var payload = prefix + text;
      var beforeLen = (el.innerText || '').trim().length;

      // Dispatch a real ClipboardEvent('paste') so Lexical/ProseMirror updates its
      // internal EditorState, clears the placeholder, and enables the Send button.
      if (typeof DataTransfer === 'function' && typeof ClipboardEvent === 'function') {
        var dt = new DataTransfer();
        dt.setData('text/plain', payload);
        var pasteEvt = new ClipboardEvent('paste', {
          clipboardData: dt,
          bubbles: true,
          cancelable: true
        });
        el.dispatchEvent(pasteEvt);
        if ((el.innerText || '').trim().length > beforeLen) {
          return true;
        }
      }

      // Fallback: beforeinput insertText (do NOT use raw execCommand on Lexical)
      var biEvt = new InputEvent('beforeinput', {
        inputType: 'insertText',
        data: payload,
        bubbles: true,
        cancelable: true
      });
      el.dispatchEvent(biEvt);
      if ((el.innerText || '').trim().length > beforeLen) {
        return true;
      }
    } catch (_) {}
    return false;
  };

  var obs = new MutationObserver(function () {
    if (!document.getElementById(BTN_ID)) mountButton();
  });
  function boot() {
    mountButton();
    if (document.body) {
      obs.observe(document.body, { childList: true, subtree: true });
    }
  }
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', boot);
  } else {
    boot();
  }
  setInterval(mountButton, 2500);
})();
