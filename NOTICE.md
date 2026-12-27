# Fremde Bestandteile

| Bestandteil | Verwendung | Lizenz |
|---|---|---|
| [ZXing core 3.6.0](https://github.com/zxing/zxing) (`libs/core-3.6.0.jar`) | Bar- und QR-Codes lesen und erzeugen | Apache-2.0, siehe `app/src/main/assets/licenses/Apache-2.0.txt` |
| [Tesseract OCR 5.5.1](https://github.com/tesseract-ocr/tesseract) (`native/`) | Text im Impfausweis erkennen | Apache-2.0, siehe `app/src/main/assets/licenses/Apache-2.0.txt` |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) (`assets/ocr/deu.traineddata`) | Deutsche Sprachdaten für Tesseract, unverändert | Apache-2.0, siehe oben |
| [Leptonica 1.85.0](https://github.com/DanBloomberg/leptonica) (`native/`) | Bildbearbeitung für Tesseract | BSD-2-Clause, siehe `app/src/main/assets/licenses/BSD-2-Clause-Leptonica.txt` |
| [Nunito](https://github.com/googlefonts/nunito) (`assets/fonts`) | Schrift, auf die benötigten Zeichen verkleinert | OFL-1.1, siehe `app/src/main/assets/licenses/OFL-1.1-Nunito.txt` |
| WHO Child Growth Standards (`Growth.java`) | Werte L, M und S der Wachstumskurven | © Weltgesundheitsorganisation. Die WHO veröffentlicht dieselben Tabellen in ihrem Paket [anthro](https://github.com/WorldHealthOrganization/anthro) unter GPL-3. Die WHO hat diese App weder geprüft noch empfohlen. |

Tesseract und Leptonica baut `native/build.sh` aus dem unveränderten Quellcode, ohne die Bibliotheken für Bilddateien. Die Lizenztexte stehen auch in der App unter „Lizenzen“. Impfstoffnamen sind Marken ihrer Hersteller und dienen nur zum Wiedererkennen.
Symbole, Geräusche und Spieluhren sind selbst erzeugt. Die Tipps für Großeltern sind eigene Texte ohne fremde Vorlage. Tipps, Impfkalender und U-Untersuchungen sind in eigenen Worten nach den in der App verlinkten Quellen wiedergegeben.
YouTube, Tonie, Toniebox und Google Drive sind Marken ihrer Inhaber. Die App steht in keiner Verbindung zu ihnen.
