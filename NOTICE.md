# Fremde Bestandteile

| Bestandteil | Verwendung | Lizenz |
|---|---|---|
| [ZXing core 3.6.0](https://github.com/zxing/zxing) (`libs/core-3.6.0.jar`) | Bar- und QR-Codes lesen und erzeugen | Apache-2.0, siehe `app/src/main/assets/licenses/Apache-2.0.txt` |
| [Tesseract OCR 5.5.1](https://github.com/tesseract-ocr/tesseract) (`native/`) | Text im Impfausweis erkennen | Apache-2.0, siehe `app/src/main/assets/licenses/Apache-2.0.txt` |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) (`assets/ocr/deu.traineddata`) | Deutsche Sprachdaten für Tesseract, unverändert | Apache-2.0, siehe oben |
| [Leptonica 1.85.0](https://github.com/DanBloomberg/leptonica) (`native/`) | Bildbearbeitung für Tesseract | BSD-2-Clause, siehe `app/src/main/assets/licenses/BSD-2-Clause-Leptonica.txt` |
| [Nunito](https://github.com/googlefonts/nunito) (`assets/fonts`) | Schrift, auf die benötigten Zeichen verkleinert | OFL-1.1, siehe `app/src/main/assets/licenses/OFL-1.1-Nunito.txt` |
| WHO Child Growth Standards (`Growth.java`) | Werte L, M und S der Wachstumskurven | Tabellen der Weltgesundheitsorganisation, übernommen aus [pygrowup 0.8.2](https://pypi.org/project/pygrowup/) von UNICEF, BSD-3-Clause, siehe `app/src/main/assets/licenses/BSD-3-Clause-pygrowup.txt`. WHO und UNICEF haben diese App weder geprüft noch empfohlen. |

Nur in der Fassung für Browser und Windows, alle Lizenztexte stehen in `desktop/licenses/Computer-Bausteine.txt` und in der App unter „Lizenzen“:

| Bestandteil | Verwendung | Lizenz |
|---|---|---|
| [TeaVM 0.14.1](https://github.com/konsoletyper/teavm) mit ThreeTen-Backport | übersetzt den Java-Code der App in JavaScript, Teile der Laufzeit sind enthalten | Apache-2.0, BSD-3-Clause |
| [tesseract.js 7 und tesseract.js-core 7](https://github.com/naptha/tesseract.js) | Text im Impfausweis erkennen | Apache-2.0 |
| libjpeg, libpng, zlib, libtiff, giflib, libwebp, OpenLibm, Emscripten | in tesseract.js-core enthalten | IJG, libpng, zlib, MIT, BSD, ISC |
| regenerator-runtime, bmp-js, is-url, zlibjs, idb-keyval, wasm-feature-detect | in tesseract.js enthalten | MIT, Apache-2.0 |
| [Tauri 2](https://github.com/tauri-apps/tauri) mit Erweiterungen | Fenster für Windows, alle Teile stehen in `desktop/windows/Lizenzen.txt` und neben dem installierten Programm | Apache-2.0, MIT, BSD, Unicode, einzelne Teile MPL-2.0 (unverändert) |
| [JSON-java 20240303](https://github.com/stleary/JSON-java) | Daten lesen und schreiben | Public Domain |

This software is based in part on the work of the Independent JPEG Group.

Tesseract und Leptonica baut `native/build.sh` aus dem unveränderten Quellcode, ohne die Bibliotheken für Bilddateien. Die Lizenztexte stehen auch in der App unter „Lizenzen“. Impfstoffnamen sind Marken ihrer Hersteller und dienen nur zum Wiedererkennen.
Symbole, Geräusche und Spieluhren sind selbst erzeugt. Die Tipps für Großeltern sind eigene Texte ohne fremde Vorlage. Tipps, Impfkalender und U-Untersuchungen sind in eigenen Worten nach den in der App verlinkten Quellen wiedergegeben.
YouTube, Tonie, Toniebox und Google Drive sind Marken ihrer Inhaber. Die App steht in keiner Verbindung zu ihnen.
