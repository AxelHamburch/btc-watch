#!/usr/bin/env bash
# Builds btcwatch.apk without Gradle; the only third-party code is in third_party/.
# Needs JDK 17+, ANDROID_HOME with platforms;android-35 and build-tools;35.0.0.
set -euo pipefail
cd "$(dirname "$0")"

BT="$ANDROID_HOME/build-tools/35.0.0"
JAR="$ANDROID_HOME/platforms/android-35/android.jar"
KEYSTORE="${KEYSTORE:-signing.keystore}"
export KEYSTORE_PASS="${KEYSTORE_PASS:-android}"

rm -rf build
mkdir -p build/gen build/classes build/dex build/test build/assets
# the Apache License asks for a copy to go with the app
cp third_party/zxing/LICENSE build/assets/zxing-LICENSE.txt

javac -encoding UTF-8 -d build/test -sourcepath third_party/zxing/src \
    src/app/btcwatch/Logic.java src/app/btcwatch/Qr.java test/LogicTest.java
java -cp build/test app.btcwatch.LogicTest

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml --java build/gen -A build/assets -o build/unsigned.apk build/res.zip
javac -encoding UTF-8 -source 11 -target 11 -classpath "$JAR" -d build/classes \
    $(find src third_party build/gen -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
jar uf build/unsigned.apk -C build/dex classes.dex
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk

# Android only installs updates that are signed with the same key: keep it.
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -keystore "$KEYSTORE" -storepass:env KEYSTORE_PASS \
        -alias key -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=BTC Watch"
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --out btcwatch.apk build/aligned.apk
echo "Done: btcwatch.apk"
