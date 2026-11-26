# Instant Sync Bridge for Your Lovable Web App

The Android app already auto-detects Zen Mode via Fullscreen API, URL changes, and DOM observation—so it works immediately without changing your web app.

To add **native-aware UI** inside your Lovable web app (instant sync when tapping Zen Mode, showing your saved emergency contact, or opening Android's native Contact Picker from inside the web app), paste the prompt below directly into **Lovable**:

---

## Copy-and-Paste Prompt for Lovable

```text
Add a lightweight React hook `src/hooks/useAndroidZenBridge.ts` to connect our Mantra Counter web app with the native Android wrapper (`window.AndroidBridge`):

1. Detect `isNativeApp = Boolean(window.AndroidBridge?.isNativeApp?.())`.
2. Listen to the `mantra-zen-state` and `mantra-zen-native-ready` window CustomEvents to keep `nativeState` (`isZenActive`, `contactName`, `contactPhone`, `allCorePermissionsGranted`) synced in real time.
3. When entering Zen Mode in the web app, call `window.AndroidBridge?.enterZenMode(null)` and set `data-zen-mode="true"` on the Zen Mode root container.
4. When exiting Zen Mode (after the 2-second hold), call `window.AndroidBridge?.exitZenMode()` and remove `data-zen-mode`.
5. If `isNativeApp` is true, show a subtle "Zen Shield" pill inside Zen settings that calls `window.AndroidBridge?.openNativeZenSettings()` to pick the allowed emergency contact or review Android permissions.
```
