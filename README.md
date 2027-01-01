# BTC Watch

Schlanke Android-App, die den Stand einzelner Bitcoin-Adressen anzeigt. Nur Beobachten, keine Schlüssel.

- Adressen mit Bezeichnung hinterlegen, jede mit eigenem Guthaben (inklusive unbestätigter Beträge)
- Abfrage einmal beim Start und über den Button „Aktualisieren“
- Server: Blockstream (Standard), mempool.space oder eine eigene Esplora-API
- Keine Fremdbibliotheken, keine Google-Dienste, einzige Berechtigung: Internet

Der gewählte Server sieht die abgefragten Adressen und deine IP-Adresse.

## APK bauen

Auf GitHub: Nach jedem Push baut der Workflow „Build APK“ die Datei. Sie liegt beim Lauf unter „Artifacts“.

Lokal (JDK 17 und Android-SDK mit `platforms;android-35`, `build-tools;35.0.0`):

    bash build.sh

## Signaturschlüssel

Ohne `signing.keystore` erzeugt `build.sh` einen neuen Schlüssel. Auf GitHub ist das bei jedem Lauf so:
Eine neue APK lässt sich dann nur nach Deinstallieren der alten installieren, die Adressliste geht dabei
verloren. Für Updates einen festen Schlüssel verwenden und nie ins Repository einchecken.

## Lizenz

MIT
