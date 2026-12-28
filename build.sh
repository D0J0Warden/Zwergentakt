#!/bin/bash
# Baut die APK direkt mit dem Android SDK (platforms;android-36, build-tools;36.0.0) und JDK 17+.
# Es entstehen zwei Fassungen: build/Zwergentakt.apk vollständig für GitHub, build/Zwergentakt-Play.apk und das Bundle
# für Google Play ohne medizinische Teile (siehe Edition.java).
# ANDROID_HOME: Pfad zum SDK. KEYSTORE/KEYSTORE_PASS: Signaturschlüssel.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?}" "${KEYSTORE:?}" "${KEYSTORE_PASS:?}"
export KEYSTORE_PASS
# Texterkennung einmal aus dem Quellcode bauen, braucht das Android NDK, CMake und Ninja.
[ -f app/src/main/jniLibs/x86_64/libocr.so ] || native/build.sh
ANDROID_JAR=$ANDROID_HOME/platforms/android-36/android.jar
PATH=$ANDROID_HOME/build-tools/36.0.0:$PATH
M=app/src/main
CODE=53 NAME=5.5
rm -rf build && mkdir -p build
aapt2 compile --dir $M/res -o build/res.zip
# Die Texterkennung braucht nur der Impfausweis.
cp -r $M/assets build/assets-play && rm -r build/assets-play/ocr build/assets-play/licenses/BSD-2-Clause-Leptonica.txt

# Nur die Fassung von GitHub aktualisiert sich selbst. Google Play verbietet das, dort fehlen Rechte und Programmteile dafür ganz.
sed -e '/android.permission.INTERNET"/r app/src/github/rechte.xml' -e '/android:theme="@style\/AppTheme">/r app/src/github/dienste.xml' $M/AndroidManifest.xml > build/AndroidManifest.xml
[ "$(grep -c 'REQUEST_INSTALL_PACKAGES\|".Updates' build/AndroidManifest.xml)" = 3 ]

# fassung <Ordner> <mit medizinischen Teilen> <Assets> <Ziel> <Quellen> <Manifest>
fassung() {
  local B=build/$1
  mkdir -p $B/{gen/app/zwergentakt,classes,dex}
  echo "package app.zwergentakt; final class BuildEdition { static final boolean MEDICAL = $2; }" > $B/gen/app/zwergentakt/BuildEdition.java
  aapt2 link -I "$ANDROID_JAR" --manifest $6 -A "$3" --java $B/gen \
    --min-sdk-version 26 --target-sdk-version 36 --version-code $CODE --version-name $NAME \
    -o $B/base.apk build/res.zip
  javac --release 8 -Xlint:-options -cp "$ANDROID_JAR:$(ls libs/*.jar)" -d $B/classes $(find $M/java app/src/$5/java $B/gen -name '*.java')
  d8 --release --min-api 26 --lib "$ANDROID_JAR" --output $B/dex $(find $B/classes -name '*.class') libs/*.jar
  (cd $B/dex && zip -q ../base.apk classes.dex)
  if [ "$2" = true ]; then
    mkdir -p $B/native && cp -r $M/jniLibs $B/native/lib
    (cd $B/native && zip -qr ../base.apk lib)
  fi
  zipalign -f -p 4 $B/base.apk $B/aligned.apk
  apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --min-sdk-version 26 --out "$4" $B/aligned.apk
  apksigner verify --min-sdk-version 26 "$4"
}
fassung voll true $M/assets build/Zwergentakt.apk github build/AndroidManifest.xml
fassung play false build/assets-play build/Zwergentakt-Play.apk play $M/AndroidManifest.xml

# Bundle für Google Play, nur wenn BUNDLETOOL auf bundletool.jar zeigt (https://github.com/google/bundletool).
[ -n "${BUNDLETOOL:-}" ] || exit 0
aapt2 link --proto-format -I "$ANDROID_JAR" --manifest $M/AndroidManifest.xml -A build/assets-play \
  --min-sdk-version 26 --target-sdk-version 36 --version-code $CODE --version-name $NAME \
  -o build/proto.apk build/res.zip
mkdir -p build/module && (cd build/module && unzip -q ../proto.apk && mkdir -p manifest dex && mv AndroidManifest.xml manifest/ && cp ../play/dex/classes.dex dex/ && zip -qr ../module.zip .)
# Alle Sprachen bleiben im Paket, damit die Sprache in der App umstellbar ist.
echo '{"optimizations":{"splitsConfig":{"splitDimension":[{"value":"LANGUAGE","negate":true}]}}}' > build/bundle.json
java -jar "$BUNDLETOOL" build-bundle --modules=build/module.zip --config=build/bundle.json --output=build/Zwergentakt.aab
jarsigner -keystore "$KEYSTORE" -storepass:env KEYSTORE_PASS -sigalg SHA256withRSA -digestalg SHA-256 build/Zwergentakt.aab "$(keytool -list -keystore "$KEYSTORE" -storepass:env KEYSTORE_PASS 2>/dev/null | grep -m1 PrivateKeyEntry | cut -d, -f1)" > /dev/null
java -jar "$BUNDLETOOL" validate --bundle=build/Zwergentakt.aab > /dev/null
