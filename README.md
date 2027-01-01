# <img src="docs/icon.svg" width="36" alt=""> BTC Watch

Minimalist Android app that shows the balance of individual Bitcoin addresses. Watch-only, no keys.

<table>
  <tr>
    <td rowspan="2"><img src="docs/list.png" width="260" alt="Address list with balances"></td>
    <td valign="top"><img src="docs/add.png" width="220" alt="Add an address, also by QR code"></td>
    <td valign="top"><img src="docs/options.png" width="220" alt="Options"></td>
  </tr>
  <tr>
    <td valign="top"><img src="docs/server.png" width="220" alt="Choose the server"></td>
    <td valign="top"><img src="docs/about.png" width="220" alt="About the app"></td>
  </tr>
</table>

The labels and addresses in the picture are made up.

<a href="https://zapstore.dev/apps/app.btcwatch"><img src="docs/get-it-on-zapstore.png" height="58" alt="Get it on Zapstore"></a>

Zapstore needs Android 10 or newer. For Android 8 and 9, or without a store:
**[download the latest APK](https://github.com/AxelHamburch/btc-watch/releases/latest)**.
Both are signed with the same key, so you can switch between them at any time.

## Features

- Save addresses with a label, each with its own balance (including unconfirmed amounts)
- Queries the server once at app start and whenever you tap "Refresh"
- Tap an address to copy, rename or delete it, or to open it in the explorer of the chosen server
- List sorted alphabetically by label
- Add addresses by QR code; images are only processed on the device and never stored
- Export and import addresses as JSON
- Server: Blockstream (default), mempool.space or your own Esplora API
- English and German
- No Google services. Permissions: internet and camera (only for scanning, requested on first use)
- Only third-party code: the QR reader from ZXing (Apache 2.0) in `third_party/zxing`

The chosen server sees the addresses you query and your IP address.

## Export format

```json
[
  { "label": "Safe", "address": "bc1q…" }
]
```

An import overwrites the labels of addresses you already have and adds new ones. Nothing is deleted.
The file is not encrypted.

## Building the APK

On GitHub, every push starts the "Build APK" workflow. Once the signing key is set up, it publishes the APK
under "Releases" for each new version (raise `versionCode` and `versionName` in `AndroidManifest.xml`).
Without the key, the APK is only available under "Artifacts" of the run.

Locally (JDK 17 and the Android SDK with `platforms;android-35` and `build-tools;35.0.0`):

    bash build.sh

## Signing key

Android only installs updates signed with the same key. One-time setup (Windows, needs Git for Windows):

    powershell -ExecutionPolicy Bypass -File create-key.ps1

Then create two secrets on GitHub under Settings → Secrets and variables → Actions:

- `KEYSTORE_BASE64`: content of the clipboard
- `KEYSTORE_PASS`: the password you chose

Back up the key file and the password, and never commit them. If they are lost, updates require uninstalling
the app first, which deletes the address list (export it before).

## License

MIT, `third_party/zxing` Apache License 2.0
