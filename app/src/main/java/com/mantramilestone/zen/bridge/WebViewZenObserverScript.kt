package com.mantramilestone.zen.bridge

/**
 * Injected once the web app finishes loading.
 * Provides instant 2-way synchronization between the hosted Lovable web app and native Android:
 * 1. Auto-detects Fullscreen API transitions (fullscreenchange / webkitfullscreenchange).
 * 2. Auto-detects SPA route or DOM Zen Mode transitions (data-zen-mode, /zen path, hold-to-exit button).
 * 3. Receives native -> web state broadcasts via `window.__onNativeZenState(state)` and
 *    re-emits them as `window.dispatchEvent(new CustomEvent('mantra-zen-state', { detail: state }))`.
 */
object WebViewZenObserverScript {
    val SCRIPT: String = """
        (function() {
          if (window.__mantraZenBridgeHooked) return;
          window.__mantraZenBridgeHooked = true;

          var lastDetectedZen = false;

          function notifyNativeZen(active) {
            if (active === lastDetectedZen) return;
            lastDetectedZen = active;
            try {
              if (!window.AndroidBridge) return;
              if (active) {
                window.AndroidBridge.enterZenMode(null);
              } else {
                window.AndroidBridge.exitZenMode();
              }
            } catch (e) {}
          }

          function detectZenFromDomOrRoute() {
            var isFullscreen = !!(document.fullscreenElement || document.webkitFullscreenElement);
            var hasZenAttr = !!document.querySelector('[data-zen-mode="true"], [data-zen="true"], .zen-mode-active');
            var isZenRoute = /\/zen(\b|\/|\?|#|$)/i.test(window.location.pathname + window.location.hash);
            var hasHoldExit = false;
            var buttons = document.querySelectorAll('button');
            for (var i = 0; i < buttons.length; i++) {
              var txt = (buttons[i].textContent || '').toLowerCase();
              if (txt.indexOf('hold') !== -1 && txt.indexOf('exit') !== -1) {
                hasHoldExit = true;
                break;
              }
            }
            return isFullscreen || hasZenAttr || isZenRoute || hasHoldExit;
          }

          function syncZenNow() {
            notifyNativeZen(detectZenFromDomOrRoute());
          }

          // 1. Fullscreen API listeners
          document.addEventListener('fullscreenchange', syncZenNow);
          document.addEventListener('webkitfullscreenchange', syncZenNow);

          // 2. SPA history listeners
          var origPush = history.pushState;
          history.pushState = function() {
            var res = origPush.apply(this, arguments);
            setTimeout(syncZenNow, 60);
            return res;
          };
          var origReplace = history.replaceState;
          history.replaceState = function() {
            var res = origReplace.apply(this, arguments);
            setTimeout(syncZenNow, 60);
            return res;
          };
          window.addEventListener('popstate', function() { setTimeout(syncZenNow, 60); });

          // 3. Lightweight debounced DOM MutationObserver for Zen overlay mount/unmount
          var debounceTimer = null;
          var observer = new MutationObserver(function() {
            if (debounceTimer) clearTimeout(debounceTimer);
            debounceTimer = setTimeout(syncZenNow, 120);
          });
          if (document.body) {
            observer.observe(document.body, {
              childList: true,
              subtree: true,
              attributes: true,
              attributeFilter: ['data-zen-mode', 'data-zen', 'class']
            });
          }

          // 4. Native -> Web instant state receiver
          window.__onNativeZenState = function(state) {
            window.__mantraZenState = state;
            if (state && typeof state.isZenActive === 'boolean') {
              lastDetectedZen = state.isZenActive;
            }
            window.dispatchEvent(new CustomEvent('mantra-zen-state', { detail: state }));
          };

          window.dispatchEvent(new CustomEvent('mantra-zen-native-ready', {
            detail: window.AndroidBridge ? JSON.parse(window.AndroidBridge.getNativeStateJson()) : null
          }));
        })();
    """.trimIndent()
}
