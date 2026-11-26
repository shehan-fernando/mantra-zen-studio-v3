# Mantra Zen — Auto-Built Android App (No Android Studio Needed)

Native Kotlin + Jetpack Compose wrapper for `https://mantra-milestone-keeper.lovable.app` with Truecaller-safe, silence-only Zen Mode protection, instant bidirectional web-to-native syncing, deep links, and automated GitHub Actions APK builds.

## Build & Download Your APK via GitHub (Zero Local Setup)

1. Create a new repository on [GitHub](https://github.com/new) (e.g., `mantra-zen-android`).
2. Unzip `MantraZenAndroid.zip` and upload all files inside `MantraZenAndroid/` (including the hidden `.github/workflows/build-apk.yml` folder) to your repository.
3. Open the **Actions** tab on GitHub — the **Build Mantra Zen APK** workflow runs automatically (takes ~2–3 minutes).
4. Once green, download **`MantraZen-installable.apk`** directly from:
   - The **Releases** tab (`Mantra Zen — Latest Auto-Build APK`), **or**
   - The **Artifacts** section at the bottom of the Actions run.
5. Open the `.apk` on your Android phone and install it.

## How Truecaller Coexistence Works

- **Truecaller stays your permanent default Call Screening app.** This app never replaces `ROLE_CALL_SCREENING`.
- **During Zen Mode only:**
  - Android DND silences all rings, vibrations, and popups.
  - Non-allowed cellular calls are **silenced only** while Truecaller continues to identify and log them quietly.
  - Calls from your **allowed emergency contact** (cellular or WhatsApp / WhatsApp Business) temporarily lift DND so they ring through, then re-engage Zen DND when the call ends.
- **On exiting Zen Mode:** Your original DND policy is restored automatically.

## Deep Links & Instant Syncing

- **Web Links:** `https://mantra-milestone-keeper.lovable.app/*` opens directly in Mantra Zen.
- **Custom Shortcuts:** `mantrazen://zen`, `mantrazen://exit`, `mantrazen://settings`, `mantrazen://permissions`.
- **Automatic Sync:** Bridges Fullscreen API, SPA route changes, DOM Zen state, and `window.AndroidBridge` calls in both directions. See `LOVABLE_BRIDGE_INTEGRATION.md` for an optional copy-and-paste Lovable prompt.
