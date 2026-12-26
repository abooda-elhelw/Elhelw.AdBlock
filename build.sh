#!/bin/sh
set -e
JH=${JH:-/tmp/tc/jdk-17.0.21.1+2}
BT=${BT:-/tmp/sdk/build-tools/34.0.0}
PLAT=${PLAT:-/tmp/sdk/platforms/android-34/android.jar}
HERE=$(cd "$(dirname "$0")" && pwd)
OUT=$HERE/build
KEYS=${KEYS:-/workspace/keys}
rm -rf "$OUT"; mkdir -p "$OUT/classes"
"$JH/bin/javac" -encoding UTF-8 -source 8 -target 8 -nowarn -classpath "$PLAT" -d "$OUT/classes" $(find "$HERE/src" -name '*.java')
"$BT/d8" --lib "$PLAT" --min-api 21 --output "$OUT" $(find "$OUT/classes" -name '*.class')
"$BT/aapt2" compile --dir "$HERE/res" -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$PLAT" --manifest "$HERE/AndroidManifest.xml" -R "$OUT/res.zip" -A "$HERE/assets" --min-sdk-version 21 --target-sdk-version 33 --version-code 2 --version-name 1.0.1 --auto-add-overlay
python3 - "$OUT/base.apk" "$OUT/classes.dex" <<'PYDEX'
import sys, zipfile
apk, dex = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk, 'a', zipfile.ZIP_DEFLATED) as z:
    z.write(dex, 'classes.dex')
PYDEX
mkdir -p "$KEYS"
[ -f "$KEYS/elhelw-adblock.jks" ] || "$JH/bin/keytool" -genkeypair -keystore "$KEYS/elhelw-adblock.jks" -storetype PKCS12 -storepass adblock12345 -keypass adblock12345 -alias elhelw-adblock -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Elhelw AdBlock, O=Abooda, C=EG"
"$BT/zipalign" -f 4 "$OUT/base.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "$KEYS/elhelw-adblock.jks" --ks-pass pass:adblock12345 --key-pass pass:adblock12345 --v1-signing-enabled true --v2-signing-enabled true --out "$OUT/Elhelw.AdBlock-1.0.1.apk" "$OUT/aligned.apk"
echo "== verify"; "$BT/apksigner" verify --print-certs "$OUT/Elhelw.AdBlock-1.0.1.apk" | head -3
echo "== badging"; "$BT/aapt2" dump badging "$OUT/Elhelw.AdBlock-1.0.1.apk" | head -3
ls -lh "$OUT/Elhelw.AdBlock-1.0.1.apk"
