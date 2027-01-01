#!/usr/bin/env bash
# Builds btcwatch.apk without Gradle and without any third-party library.
# Needs JDK 17+, ANDROID_HOME with platforms;android-35 and build-tools;35.0.0.
set -euo pipefail
cd "$(dirname "$0")"

BT="$ANDROID_HOME/build-tools/35.0.0"
JAR="$ANDROID_HOME/platforms/android-35/android.jar"
KEYSTORE="${KEYSTORE:-signing.keystore}"
KEYSTORE_PASS="${KEYSTORE_PASS:-android}"

rm -rf build
mkdir -p build/gen build/classes build/dex build/test

javac -encoding UTF-8 -d build/test src/app/btcwatch/Logic.java test/LogicTest.java
java -cp build/test app.btcwatch.LogicTest

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml --java build/gen -o build/unsigned.apk build/res.zip
javac -encoding UTF-8 -source 11 -target 11 -classpath "$JAR" -d build/classes \
    $(find src build/gen -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
jar uf build/unsigned.apk -C build/dex classes.dex
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk

# Android only installs updates that are signed with the same key: keep it.
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" \
        -alias key -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=BTC Watch"
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KEYSTORE_PASS" --out btcwatch.apk build/aligned.apk
echo "Done: btcwatch.apk"
