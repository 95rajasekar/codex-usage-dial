#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
B="${TOOLS:-${ANDROID_HOME:-}/build-tools/36.0.0}"
A="${ANDROID_JAR:-${ANDROID_HOME:-}/platforms/android-36/android.jar}"
D="${BUILD:-$PWD/build}"
mkdir -p "$D"/{gen,classes}
"$B/aapt2" compile --dir res -o "$D/res.zip"
"$B/aapt2" link -I "$A" -o "$D/base.apk" --manifest AndroidManifest.xml --java "$D/gen" "$D/res.zip"
sources=()
while IFS= read -r -d "" f; do sources+=("$f"); done < <(find java "$D/gen" -name "*.java" -print0)
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -bootclasspath "$A" -classpath "$B/core-lambda-stubs.jar" -d "$D/classes" "${sources[@]}"
classes=()
while IFS= read -r -d "" f; do classes+=("$f"); done < <(find "$D/classes" -name "*.class" -print0)
"$B/d8" --min-api 26 --release --lib "$A" --output "$D" "${classes[@]}"
(cd "$D"; zip -q base.apk classes.dex)
"$B/zipalign" -f 4 "$D/base.apk" "$D/aligned.apk"
if [ ! -f "$D/local.p12" ]; then
 umask 077
 keytool -genkeypair -keystore "$D/local.p12" -storepass:env SIGN_PASS -alias dial -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Usage Dial personal build"
fi
"$B/apksigner" sign --ks "$D/local.p12" --ks-pass env:SIGN_PASS --out "$D/UsageDial.apk" "$D/aligned.apk"
"$B/apksigner" verify --verbose "$D/UsageDial.apk"
