#!/bin/bash
# Baut die Browser-App aus denselben Quellen wie die Android-App.
# Braucht: JDK 17+, TeaVM 0.14.1 (Ordner $TV), android.jar ($ANDROID_JAR), Ordner build/voll/gen und build/assets des Android-Baus.
set -e
cd "$(dirname "$0")"
TV=${TV:-/tmp/tv} SZ=${SZ:-/root/sz} ANDROID_JAR=${ANDROID_JAR:-/tmp/tv/android-stubs.jar} B=${B:-/tmp/desk}
[ -f "$ANDROID_JAR" ] || { mkdir -p /tmp/tv/stub; (cd /tmp/tv/stub && unzip -qo "$(ls /opt/sdk/platforms/*/android.jar | tail -1)" 'android/*' && jar cf ../android-stubs.jar android); }
rm -rf $B/src $B/shim $B/app; mkdir -p $B/src $B/shim $B/app $B/web
cp -r $SZ/app/src/main/java/. $SZ/app/src/play/java/. $B/src/
cp $SZ/app/src/github/java/app/zwergentakt/{Version,Checks,ChecksForm}.java $B/src/app/zwergentakt/
cp $SZ/build/voll/gen/app/zwergentakt/*.java $B/src/app/zwergentakt/
cp $SZ/app/src/main/AndroidManifest.xml $B/manifest.xml
[ "$ONLY" = theater ] && sed -i '0,/<activity/s//<activity android:name=".TheaterTest" android:exported="false" \/>\n        <activity/' $B/manifest.xml
python3 adapt.py $B/src $B/manifest.xml $SZ/build.sh
cp -r app/. $B/src/
# ONLY=theater: Testdatei, die gleich das Nachtlicht mit dem Schattentheater öffnet und eigene Daten hat.
[ "$ONLY" = theater ] && cp test/TheaterTest.java $B/src/app/zwergentakt/ && sed -i 's/new Intent(null, MainActivity.class)/new Intent(null, TheaterTest.class)/' $B/src/app/zwergentakt/Main.java
L="$TV/json-20240303.jar:$SZ/libs/core-3.6.0.jar:$(ls $TV/lib/teavm-{jso,jso-apis,interop,classlib,platform,core}-0*.jar | tr '\n' ':')"
javac --release 17 -nowarn -Xmaxerrs 400 -encoding UTF-8 -cp "$L:$ANDROID_JAR" -d $B/app $(find shim $B/src -name '*.java') 2>&1 | grep -v "Picked up\|^Note" || true
mkdir -p $B/lib && rm -f $B/lib/*
cp $TV/lib/*.jar $TV/json-20240303.jar $SZ/libs/core-3.6.0.jar $ANDROID_JAR $B/lib/
cp web/* $B/web/ && mkdir -p $B/web/ocr && cp ${OCR:-web-ocr}/* $B/web/ocr/
[ "$ONLY" = theater ] && sed -i "s/indexedDB.open('zwergentakt'/indexedDB.open('zwergentakt-schattentheater'/; s/locks.request('zwergentakt'/locks.request('zwergentakt-schattentheater'/" $B/web/host.js && sed -i 's#<title>Zwergentakt</title>#<title>Schattentheater (Test)</title>#' $B/web/index.html
mkdir -p $B/web/assets && cp -r $SZ/app/src/main/assets/. $B/web/assets/
[ -d $SZ/build/assets ] && cp -r $SZ/build/assets/. $B/web/assets/
cp licenses/* $B/web/assets/licenses/
python3 icons.py $SZ/app/src/main/res $B/web
# Eigene Klassen stehen vorn: eine Klasse aus ZXing ist hier ersetzt.
java -Xmx3g -cp "$TV/lib/*" Build.java $B/web ${SMALL:-false} $B/app $(ls $B/lib/*.jar) 2>&1 | grep -v "Picked up"
python3 schneller.py $B/web/app.js

[ "${SMALL:-false}" = true ] && ${ESBUILD:-/tmp/esb/node_modules/.bin/esbuild} $B/web/app.js --minify-whitespace --minify-identifiers --target=chrome100,firefox100,safari15 --allow-overwrite --outfile=$B/web/app.js --log-level=warning || true
