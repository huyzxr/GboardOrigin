<div align="center">

<img src="docs/banner.svg" alt="GboardOrigin" width="100%" />

**The real Gboard, with a glass look and rounded keys**

🌐 [Tiếng Việt](README.md) · **English**

[Download the newest version](https://github.com/huyzxr/GboardOrigin/releases/latest)

</div>

GboardOrigin is an LSPosed module that changes how Gboard looks. The keyboard is still Google's Gboard, so glide typing, voice typing, translation, GIFs, the clipboard, one-handed mode and the floating keyboard all stay.

## What it does

- A rounded glass panel that blurs what is behind the keyboard, with adjustable transparency.
- Light and dark colours, following the phone or chosen by you.
- The Inter font, with all Vietnamese letters.
- **A real hook check:** open the keyboard inside the app and the part running in Gboard answers, with Gboard's version.
- **A button to force stop Gboard** in the app (needs root), which then chooses Gboard as the keyboard again.
- Tells you about new versions each time you open the app.

## Requirements

- Android 12 or later, root, and an LSPosed that supports libxposed API 101 or later.
- Gboard (`com.google.android.inputmethod.latin`) as the keyboard in use.

## Installation

1. Get the APK from the [release page](https://github.com/huyzxr/GboardOrigin/releases/latest) and install it.
2. In LSPosed, turn on **GboardOrigin** with **Gboard** as its scope.
3. Open GboardOrigin and tap **Force stop Gboard**. The first time, allow root for the app in your root manager. Without it, the app opens Gboard's page in the phone's settings, where you can tap Force stop yourself; choose Gboard again if the phone switches to another keyboard.
4. Tap **Check now**. You are done when it says **The module runs inside Gboard**.

To get the old look back, turn the module off in LSPosed and force stop Gboard.

## How it works

The module writes theme packages in Gboard's own format and tells Gboard which one to use. The glass panel is drawn behind the keyboard. Only Android's methods are hooked, not Gboard's own, because those change their names with every version.

The module neither reads nor sends what you type. The app uses the network only to ask GitHub for a new version and for the author's picture. Root is used only when you tap the force stop button.

## Limits

- The theme packages were made for Gboard 18.8.3. Other versions may show some wrong colours.
- When the phone has blur switched off, for example to save battery, the panel is a plain colour.

## Building

```bash
./build.sh
```

You need the Android SDK (build-tools 36.0.0, platforms 28 and 36; set `ANDROID_SDK_ROOT`), `aapt2`, Java 17 or later and Python 3. Without a signing key, `build.sh` makes a new one.

## Author

[@huyzxr](https://github.com/huyzxr) · [MIT licence](LICENSE) · [Third-party parts](NOTICE)

Colours and shapes follow BetterUi Keyboard. This project does not belong to Google.
