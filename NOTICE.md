# Fremde Bestandteile

| Bestandteil | Verwendung | Lizenz |
|---|---|---|
| [ZXing core 3.6.0](https://github.com/zxing/zxing) (`libs/core-3.6.0.jar`) | Bar- und QR-Codes lesen und erzeugen | Apache-2.0, siehe `app/src/main/assets/licenses/Apache-2.0.txt` |
| [Tesseract OCR 5.5.1](https://github.com/tesseract-ocr/tesseract) (`native/`) | Text aus Fotos erkennen, zum Beispiel Speiseplan, Elternbrief und in der Fassung von GitHub Impfausweis | Apache-2.0, siehe `app/src/main/assets/licenses/Apache-2.0.txt` |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) (`assets/ocr/deu.traineddata`) | Deutsche Sprachdaten für Tesseract, unverändert | Apache-2.0, siehe oben |
| [Leptonica 1.85.0](https://github.com/DanBloomberg/leptonica) (`native/`) | Bildbearbeitung für Tesseract | BSD-2-Clause, siehe `app/src/main/assets/licenses/BSD-2-Clause-Leptonica.txt` |
| [Tor 0.4.9.18](https://gitlab.torproject.org/tpo/core/tor) (`native/tor.sh`) | freiwillige direkte Leitung zwischen Familie und Einrichtung, ohne Weiterleiten für andere und ohne die Teile unter GPL oder LGPL gebaut | BSD-3-Clause, siehe `app/src/main/assets/licenses/BSD-3-Clause-Tor.txt` |
| [OpenSSL 3.5.4](https://github.com/openssl/openssl) (`native/tor.sh`) | Verschlüsselung für Tor | Apache-2.0, siehe oben |
| [libevent 2.1.12](https://github.com/libevent/libevent) (`native/tor.sh`) | Netzverbindungen für Tor | BSD-3-Clause, siehe `app/src/main/assets/licenses/BSD-3-Clause-libevent.txt` |
| [zlib 1.3.1](https://github.com/madler/zlib) (`native/tor.sh`) | Komprimierung für Tor | Zlib, siehe `app/src/main/assets/licenses/Zlib.txt` |
| [Nunito](https://github.com/googlefonts/nunito) (`assets/fonts`) | Schrift, auf die benötigten Zeichen verkleinert | OFL-1.1, siehe `app/src/main/assets/licenses/OFL-1.1-Nunito.txt` |
| WHO Child Growth Standards (`Growth.java`) | Werte L, M und S der Wachstumskurven | Tabellen der Weltgesundheitsorganisation, übernommen aus [pygrowup 0.8.2](https://pypi.org/project/pygrowup/) von UNICEF, BSD-3-Clause, siehe `app/src/main/assets/licenses/BSD-3-Clause-pygrowup.txt`. WHO und UNICEF haben diese App weder geprüft noch empfohlen. Die WHO erlaubt die Nutzung ihrer Inhalte ohne Rückfrage nur nicht kommerziell ([Regeln](https://www.who.int/about/policies/publishing/copyright)). |

Nur in der Fassung für Browser und Windows, alle Lizenztexte stehen in `desktop/licenses/Computer-Bausteine.txt` und in der App unter „Lizenzen“:

| Bestandteil | Verwendung | Lizenz |
|---|---|---|
| [TeaVM 0.14.1](https://github.com/konsoletyper/teavm) mit ThreeTen-Backport | übersetzt den Java-Code der App in JavaScript, Teile der Laufzeit sind enthalten | Apache-2.0, BSD-3-Clause |
| [tesseract.js 7 und tesseract.js-core 7](https://github.com/naptha/tesseract.js) | Text aus Fotos erkennen | Apache-2.0 |
| libjpeg, libpng, zlib, libtiff, giflib, libwebp, OpenLibm, Emscripten | in tesseract.js-core enthalten | IJG, libpng, zlib, MIT, BSD, ISC |
| regenerator-runtime, bmp-js, is-url, zlibjs, buffer, base64-js, ieee754, idb-keyval, wasm-feature-detect | in tesseract.js enthalten | MIT, BSD-3-Clause, Apache-2.0 |
| [Tauri 2](https://github.com/tauri-apps/tauri) mit Erweiterungen | Fenster für Windows, alle Teile stehen in `desktop/windows/Lizenzen.txt` und neben dem installierten Programm | Apache-2.0, MIT, BSD, Unicode, einzelne Teile MPL-2.0 (unverändert) |
| [JSON-java 20240303](https://github.com/stleary/JSON-java) | Daten lesen und schreiben | Public Domain |

This software is based in part on the work of the Independent JPEG Group.

Tesseract und Leptonica baut `native/build.sh` aus dem unveränderten Quellcode, ohne die Bibliotheken für Bilddateien. Die Lizenztexte stehen auch in der App unter „Lizenzen“. Impfstoffnamen sind Marken ihrer Hersteller und dienen nur zum Wiedererkennen.
Symbole, Geräusche und Spieluhren sind selbst erzeugt. Die Tipps für Großeltern sind eigene Texte ohne fremde Vorlage. Tipps, Impfkalender und U-Untersuchungen sind in eigenen Worten nach den in der App verlinkten Quellen wiedergegeben.
Schulferien stammen unverändert aus der Übersicht der Kultusministerkonferenz (Stand in der App). Feiertage berechnet die App nach den Gesetzen der Länder, Stand Januar 2027. Beides ohne Gewähr. Rezepte liefert die App nicht mit: Auf Tipp liest sie Name, Personen und Zutaten der einen Seite, die jemand angibt, und speichert den Link dazu.
Auch der Kaufratgeber ist in eigenen Worten nach den dort verlinkten Quellen geschrieben und nennt keine Produkte. Einführungsvideo, Werbebild und Aufkleber zeigen nur die App, eigene Zeichnungen und die Schrift Nunito.
Tor ist eine Marke von The Tor Project, Inc., Nextcloud eine Marke der Nextcloud GmbH, Matrix eine Marke der Matrix.org Foundation. Zwergentakt ist mit ihnen nicht verbunden und wird von ihnen weder geprüft noch empfohlen. Die Programme für Nextcloud und Matrix sind nicht enthalten, die App spricht nur deren offene Schnittstellen an.
Android, Google Play, Google Drive, YouTube, YouTube Music, Chrome, Wear OS, WhatsApp, Spotify, Amazon Music, Windows, Edge, iPhone, GitHub, Tonie und Toniebox sind Marken ihrer Inhaber. Sie dienen nur zur Beschreibung, die App steht in keiner Verbindung zu ihnen.
