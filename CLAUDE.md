# BTC Watch

Minimal watch-only Bitcoin address viewer for Android. UI text is in
`res/values/strings.xml` (English, default) and `res/values-de/strings.xml` (German): always change both.

Scope decided by the owner: single addresses, one query at app start plus an "Aktualisieren" button.
No background updates, no notifications, no confirmation status. Blockstream is the default server
(mempool.space has been causing trouble for the owner).

Plain Java, no Gradle. The only third-party code is an unmodified QR reading subset of ZXing in
`third_party/zxing`; add nothing else without asking the owner. `build.sh` builds and runs `test/LogicTest.java`.
`.github/workflows/build.yml` builds the APK on GitHub and publishes a release per new `versionName`
(raise `versionCode` too). Signing key: secrets `KEYSTORE_BASE64` and `KEYSTORE_PASS`, never in the repository.

Zapstore: `zapstore.yaml` and `store/` hold the store page, `bash store-package.sh` packs the latest release for slot.
Update `store/notes.md` with each version. Never publish with a new signing key.
