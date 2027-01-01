# BTC Watch

Minimal watch-only Bitcoin address viewer for Android. UI text is German.

Scope decided by the owner: single addresses, one query at app start plus an "Aktualisieren" button.
No background updates, no notifications, no confirmation status. Blockstream is the default server
(mempool.space has been causing trouble for the owner).

Plain Java, no Gradle, no third-party libraries. `build.sh` builds and runs `test/LogicTest.java`.
`.github/workflows/build.yml` builds the APK on GitHub.
