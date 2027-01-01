# BTC Watch

Schlanke Android-App, die den Stand einzelner Bitcoin-Adressen anzeigt. Nur Beobachten, keine Schlüssel.

- Adressen mit Bezeichnung hinterlegen, jede mit eigenem Guthaben (inklusive unbestätigter Beträge)
- Abfrage einmal beim Start und über den Button „Aktualisieren“
- Adresse antippen: kopieren, umbenennen, löschen oder im Explorer des gewählten Servers öffnen
- Liste automatisch alphabetisch nach Bezeichnung sortiert
- „Optionen“: Server wählen, Adressen als JSON exportieren und importieren, Sprache (Deutsch/Englisch)
- Server: Blockstream (Standard), mempool.space oder eine eigene Esplora-API
- Adresse per QR-Code einscannen; die Bilder werden nur auf dem Gerät ausgewertet und nicht gespeichert
- Keine Google-Dienste. Berechtigungen: Internet und Kamera (nur fürs Scannen, wird erst dann abgefragt)
- Einziger Fremdcode: der QR-Leser aus ZXing (Apache 2.0) in `third_party/zxing`

Der gewählte Server sieht die abgefragten Adressen und deine IP-Adresse.

## Export-Format

    [
      { "label": "Tresor", "address": "bc1q…" }
    ]

Beim Import überschreibt die Datei die Bezeichnung vorhandener Adressen, neue kommen dazu, gelöscht wird nichts.

## APK bauen

Auf GitHub: Jeder Push startet den Workflow „Build APK“. Mit eingerichtetem Signaturschlüssel legt er für
jede neue Version (`versionCode` und `versionName` in `AndroidManifest.xml` erhöhen) die APK unter
„Releases“ ab. Ohne Schlüssel liegt sie nur beim Lauf unter „Artifacts“.

Lokal (JDK 17 und Android-SDK mit `platforms;android-35`, `build-tools;35.0.0`):

    bash build.sh

## Signaturschlüssel

Android installiert Updates nur, wenn sie mit demselben Schlüssel signiert sind. Einmalig einrichten (Windows):

    powershell -ExecutionPolicy Bypass -File create-key.ps1

Dann auf GitHub unter Settings → Secrets and variables → Actions zwei Secrets anlegen:

- `KEYSTORE_BASE64`: Inhalt der Zwischenablage
- `KEYSTORE_PASS`: das gewählte Passwort

Schlüsseldatei und Passwort sichern und nie ins Repository einchecken. Gehen sie verloren, sind Updates nur
nach Deinstallieren möglich, und die Adressliste geht dabei verloren.

## Lizenz

MIT, `third_party/zxing` Apache License 2.0
