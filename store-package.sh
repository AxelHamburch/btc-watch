#!/usr/bin/env bash
# Packs the APK of the latest GitHub release and the store page into one ZIP for slot.
# Runs in Git Bash on Windows; before a new version, update store/notes.md.
set -euo pipefail
cd "$(dirname "$0")"
REPO=AxelHamburch/btc-watch

release=$(curl -fsS "https://api.github.com/repos/$REPO/releases/latest")
tag=$(sed -n 's/.*"tag_name": "\([^"]*\)".*/\1/p' <<< "$release" | head -1)
digest=$(sed -n 's/.*"digest": "sha256:\([^"]*\)".*/\1/p' <<< "$release" | head -1)
curl -fsSL -o btcwatch.apk "https://github.com/$REPO/releases/download/$tag/btcwatch.apk"
echo "$digest *btcwatch.apk" | sha256sum -c -

out="btc-watch-$tag-zapstore.zip"
rm -f "$out"
# Windows' own tar writes ZIP files; uncompressed, slot can read the APK right out of the package
"$SYSTEMROOT/System32/tar.exe" -a -c -f "$out" --options zip:compression=store \
    zapstore.yaml btcwatch.apk store/icon.png store/notes.md store/images
echo "Done: $out"
