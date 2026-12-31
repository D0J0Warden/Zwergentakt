# Zwergentakt – Die App von Klein bis Groß

## 👀 Vorschau: Das ist neu in Version 6.0

Eine Minute, ohne Ton: die wichtigsten Neuerungen seit 5.8, vom Kalender mit privaten Terminen bis zum Schattentheater für die Nacht. Ein Tipp auf das Bild lädt das Video (1 MB), danach öffnen und ansehen.

<a href="https://github.com/D0J0Warden/Zwergentakt/raw/main/video/Vorschau-6.0.mp4"><img src="video/vorschau-6.0.jpg" width="240" alt="Video mit den Neuerungen in Version 6.0 herunterladen"></a>

Version 6.0 gibt es noch nicht zum Herunterladen, und bis dahin kann sich etwas ändern. Aktuell ist das [neueste Release](https://github.com/D0J0Warden/Zwergentakt/releases/latest). Familie und Einträge im Video sind erfunden.

**English:** Version 6.0 is on its way. [Download the one-minute preview](https://github.com/D0J0Warden/Zwergentakt/raw/main/video/Vorschau-6.0-EN.mp4) of the main new features (1 MB, no sound). Some features are made for Germany.

---

**Zwergentakt – Die App von Klein bis Groß** ist eine Android-App für den Familienalltag ab Android 8, ohne Werbung der App selbst. Paketname `app.zwergentakt`. Bis Version 1.20 hieß sie Schlummerzeit und hatte einen anderen Paketnamen. Der Umzug geht über „Sicherung speichern“ in der alten und „Sicherung einlesen“ in der neuen App, Fotos und Sprachnotizen über ihre eigene Datei. NFC-Sticker müssen neu beschrieben werden.

Was sich je Version geändert hat, steht in [CHANGELOG.md](CHANGELOG.md). Warum manches so gelöst ist, zum Beispiel warum sich die App bei Google Play von der auf GitHub unterscheidet, steht in den [Fragen und Antworten](FAQ.md).

**Einführungsvideo** (knapp 3 Minuten, ohne Ton): die ersten Schritte, ein gemeinsames Profil über Google Drive, Sicherung, Smartwatch und Schule. Ein Tipp auf das Bild oder auf [Video herunterladen](https://github.com/D0J0Warden/Zwergentakt/raw/main/video/Zwergentakt-Einfuehrung.mp4) lädt es (3 MB), danach öffnen und ansehen.

<a href="https://github.com/D0J0Warden/Zwergentakt/raw/main/video/Zwergentakt-Einfuehrung.mp4"><img src="video/vorschau.jpg" width="200" alt="Einführungsvideo herunterladen"></a>

Das Video zeigt Version 5.8 in der vollständigen Fassung von GitHub mit erfundenen Einträgen. Google Drive und Uhr sind vereinfacht gezeichnet.

**Am Computer:** Zwergentakt gibt es als Windows-App (MSI) und als Datei für den Browser, beide hängen am [neuesten Release](https://github.com/D0J0Warden/Zwergentakt/releases/latest). Für den vollen Funktionsumfang im Browser:

| Browser | Was geht |
| --- | --- |
| **Chrome, Edge** | alles |
| **Brave** | alles, sobald unter `brave://flags/#file-system-access-api` die „File System Access API“ auf „Enabled“ steht und Brave neu gestartet ist |
| **Firefox, Safari** | ohne gemeinsame Datei für die Familie und ohne automatische Sicherung in einen Ordner |

**Baby**

<img src="playstore/bilder/de-1-heute.png" width="200" alt="Seite Heute mit Bogen">
<img src="playstore/bilder/de-2-tagebuch.png" width="200" alt="Tagebuch">
<img src="playstore/bilder/de-4-statistik.png" width="200" alt="Statistik">
<img src="playstore/bilder/de-6-hebamme.png" width="200" alt="Hebamme">

**Kleinkind**

<img src="playstore/bilder/de-14-kleinkind-heute.png" width="200" alt="Seite Heute für ein Kleinkind">
<img src="playstore/bilder/de-15-toepfchen.png" width="200" alt="Töpfchen mit Stickern">
<img src="playstore/bilder/de-16-bildkarten.png" width="200" alt="Bildkarten für den Morgen">
<img src="playstore/bilder/de-5-todo.png" width="200" alt="To-do-Liste">

**Schulkind**

<img src="playstore/bilder/de-8-schulkind-heute.png" width="200" alt="Seite Heute für ein Schulkind">
<img src="playstore/bilder/de-9-aufgaben-sterne.png" width="200" alt="Aufgaben, Sterne und Belohnungen">
<img src="playstore/bilder/de-10-hausaufgaben.png" width="200" alt="Hausaufgaben und Arbeiten">
<img src="playstore/bilder/de-11-stundenplan.png" width="200" alt="Stundenplan mit Packliste">

Die Bilder zeigen erfundene Einträge und die vollständige Fassung von GitHub. Bei Google Play fehlen die medizinischen Teile, siehe [Änderungen](CHANGELOG.md). Weitere liegen in [playstore/bilder](playstore/bilder), das Symbol in [playstore/symbol](playstore/symbol).

- **Schlaf**: Einschlafen und Aufwachen antippen, die App schätzt das nächste Schlaffenster und die Bettzeit. Grundlage sind Wachzeiten nach Alter ([Cleveland Clinic](https://health.clevelandclinic.org/wake-windows-by-age), ab 12 Monaten fortgeschrieben), angepasst an eigene Einträge. Die Wachzeit ist nur ein Richtwert, auch nach der Nacht: Dauer des letzten Schlafs und übliche Uhrzeit rechnen mit, je nachdem, was bei diesem Kind verlässlicher ist (`SleepMath.Rhythm`). Neuere Tage zählen mehr. `test/R.java` vergleicht Vorhersage und Verlauf an erfundenen Kindern. Erinnerung vor dem Fenster.
- **Aufwachzeit**: geschätzt aus eigenen Schläfchen zur gleichen Tageszeit und den letzten Morgen (Median, 14 Tage), mit üblicher Abweichung. Ab vier Einträgen, vorher ein Richtwert.
- **Vorrat** (`Stock`, `Pantry`, `StockPage`): Inventar mit Bestand, Tagesverbrauch und Reichweite, Muttermilch mit Haltbarkeit nach der Nationalen Stillkommission, Einkaufsliste, Bar- und QR-Codes, druckbare Etiketten.
- **Festhalten** (`KeepPage`, `Media`, `Voice`): Übergabe, Wochenrückblick, Zahnkalender, Album, Sprachnotizen. Fotos und Aufnahmen bleiben auf dem Handy.
- **Nachtmodus** mit bis zu fünf frei gewählten und angeordneten Feldern, Hinweis bei zu langen Schläfchen und auf Wunsch ein leises Geräusch kurz vor dem erwarteten Aufwachen.
- **Musik**: YouTube-Videos und Playlists im offiziellen eingebetteten Player mit Timer, zehn selbst erzeugte Geräusche und Spieluhren ohne Internet, Timer für andere Apps.
- **YouTube-Konto** (optional): liest eigene Playlists über die YouTube Data API, mit eigener OAuth-Client-ID vom Typ „TV und Geräte mit begrenzter Eingabe“.
- **Kreativ-Tonie**: speichert Geräusche als M4A zum Hochladen in der mytonies-App. Eine offizielle Tonie-Schnittstelle für fremde Apps wurde nicht gefunden.
- **Eigene Musik**: Musikdateien vom Handy, mit Timer. Sie spielen wie die Geräusche nur bei offener App, der Bildschirm bleibt dann an (`Sounds`). Der Timer für andere Apps und die LED (`Torch`) enden über einen Wecker (`OffReceiver`), deshalb braucht die App keinen Dienst im Vordergrund.
- **NFC-Sticker**: beschreibt leere Sticker mit `zwergentakt://tag/<id>`. Auflegen startet Musik, Schlaf oder Licht auf dem Handy, nochmal auflegen beendet es. Die Toniebox selbst erkennt ein Handy nicht als Figur.
- **Tagebuch**: Mahlzeiten, Windeln, Krankheit, Temperatur, Medikamente, Notizen. An Kranktagen werden Wachzeiten mit 0,85 gerechnet (eigene Schätzung) und nicht zum Lernen benutzt.
- **Stimmung**: nach dem Aufwachen eines von vier Emojis antippen, ausgewertet in der Statistik.
- **Abgleich**: mehrere Handys gleichen Schlaf, Tagebuch, Termine und Angaben zum Kind über eine geteilte Datei ab (zum Beispiel in Google Drive). Die neuere Änderung gewinnt, überlappender Schlaf wird zusammengefasst. Kein eigener Server.
- **Einträge mit einem Tipp**: Auf Wunsch ganz ohne Angaben (Trinken, Stillen, Windel, Essen). Sonst Flasche mit der letzten Menge, Stilluhr für links und rechts, Windeln, jeweils mit Rückgängig. Flasche und Windeln auch über Widget und NFC-Sticker.
- **Trinken**: Menge am Tag, üblicher Abstand (Median der letzten sieben Tage, Tag und Nacht getrennt) und voraussichtlich nächste Mahlzeit.
- **Termine**: für U-Untersuchungen und Eigenes, mit Notiz, Wiederholung, Absage, Benachrichtigung oder Wecker. Ein Termin kann eine U-Untersuchung und mehrere Impfungen umfassen, danach hakt ein Tipp alles ab. Bis zu acht Erinnerungen je Termin, frei bis 60 Tage vorher. Die U-Untersuchungen zeigen Zeitraum und Toleranz nach § 2 der [Kinder-Richtlinie](https://www.g-ba.de/downloads/62-492-4251/Kinder-RL_2026-06-18_iK-2026-08-20.pdf).
- **Zeit für mich** (`Me`, `MePage`): Auszeit für Eltern. Ideen passend zur Zeit, auf Wunsch nach der Schlafvorhersage, stiller Timer, Atempause, Auszeiten je Person in dieser Woche. Alle Texte sind selbst geschrieben.
- **Impfausweis** (`PassPage`, `PassReader`, `Ocr`): Seite fotografieren, Impfstoff, Charge und Datum mit Tesseract auf dem Handy lesen, prüfen und speichern. Nichts wird ungeprüft übernommen.
- **Lernen aus kurzen Antworten** (`Learn`, `AskCard`): höchstens zwei Fragen am Tag (Tiefschlaf, geweckt, Einschlafen). Geweckte Schlafzeiten zählen nicht zur üblichen Dauer, ab vier Beobachtungen passt sich die Tiefschlaf-Schätzung an, dazu ein Rückblick auf die Genauigkeit. Eigene Stimmungsfrage, wenn der Schlaf in 24 Stunden klar von der Empfehlung abweicht. Die Gewichte sind eigene Annahmen. Schlafzeichen: South Tees Hospitals NHS.
- **Mitteilung bei Tiefschlaf** (`Reminders.glance`): freiwillig, lautlos, weckt kurz das Display.
- **Die ersten Wochen und Hebamme** (`Weeks`, `WeeksPage`): was normal ist, Warnzeichen, Behördengänge mit Fristen, Fragen und Notizen für den Besuch (auch als Sprachaufnahme, nur auf dem Handy), Zahlen auf einen Blick. Jede Angabe nennt ihre Quelle.
- **Infos zu Krankheit und Unfall** (`Where`, `WherePage`): reine Informationssammlung zum Nachlesen, für alle gleich. Die Seite nutzt weder Alter noch Einträge und bewertet nichts. Eigene Zusammenfassung von kindergesundheit-info.de, gesund.bund.de und gesundheitsinformation.de, bei Verbrennungen zusätzlich gesundheit.gv.at.
- **Album und Fotobuch** (`AlbumPage`, `AlbumBook`, `Album`, `PdfBook`): Fotos mit Ereignis, Geschichte und Aufnahmetag, mehrere auf einmal. Das Fotobuch entsteht auf dem Handy als PDF in A4, quadratisch oder als Heft zum Falten auf A4. `PdfBook` schreibt die Datei selbst, weil `PdfDocument` Fotos unkomprimiert ablegt.
- **Hobbys** (`Hobby`, `HobbyPage`): Monatskalender, Termine mit Wiederholung und Erinnerung, je Hobby eine Packliste. Die Haken gelten bis zum nächsten Termin, was noch fehlt, steht auf „Heute“ und in der Erinnerung. Ein Termin gehört zum Hobby, wenn er genauso heißt.
- **Familien** (`Homes`, `Person`, `FamiliesPage`, `Circle`, `Sync`): Eine Familie hat Kinder, Personen (auch ohne Handy), Pinnwand, Aufgaben, Listen und Rollen. Je Familie gibt es eine gemeinsame Datei. Ein Kind kann in mehreren Familien sein, zum Beispiel in Patchwork-Familien. Jede Person hat einen eigenen Code für ein Handy, der sich einzeln zurücknehmen lässt. Alle Handys brauchen dafür Version 5.0. Alle Kinder stehen zum Wechseln oben auf den Seiten (`KidsBar`).
- **Rollen** (`Role`, `TeamPage`, `KidPage`): Eltern, Großeltern und Betreuung, Kind, Nur ansehen, dazu selbst angelegte Rollen, alle mit einer eigenen Stufe für jede der 52 Kategorien (`Rights`). Die Rolle gehört zum Handy und steht in der gemeinsamen Datei, `Store.limit` nimmt unerlaubte Änderungen zurück. Das schützt vor Versehen und ist keine Verschlüsselung. Die Rolle „Kind“ mit eigener Ansicht gibt es nur in der Fassung von GitHub, weil sich die Fassung für Google Play nur an Erwachsene richtet.
- **Familie** (`Team`, `TeamPage`): Pinnwand, Aufgabenverteilung (im Wechsel, wer Zeit hat oder feste Tage je Person), Einkaufslisten je Geschäft und Abstimmungen. Abgeschlossene Einkäufe stehen 14 Tage im Verlauf, mit Datum und wer abgehakt hat. Alle Einkaufslisten zusammen zeigt ein Fenster zum Abhaken (`Shopping`), das sich bei Neuem auch von selbst öffnet. Vor dem ersten Beitrag stehen kurze Regeln, Beiträge lassen sich melden und von Eltern löschen.
- **Betreuung** (`Hand`, `HandPage`): Kinder an Babysitter, Tagesmutter oder Großeltern übergeben, beide Seiten bestätigen. Je Betreuung gibt es eine eigene Datei mit einem Auszug, nur solange die Kinder dort sind. Welche Bereiche er enthält, legen die Eltern fest.
- **Benachrichtigungen** (`Notes`): Neues an der Pinnwand, bei Abstimmungen, Einkaufslisten und Übergaben, je Handy einstellbar. Im Hintergrund prüft die App etwa alle 15 Minuten oder seltener, ohne Google-Bausteine.
- **Elternabende und Fristen** (`ParentPage`): Termine mit Fragen und Notizen, dazu Unterschriften, Beträge und Anmeldungen mit letztem Tag. Nur die Rolle Eltern ändert sie.
- **Alle Kinder** (`AllPage`): Termine, Wunschlisten, Kita und Schule aller Kinder auf einer Seite, über „Alle“ neben den Namen.
- **Schule** (`SchoolPage`, `Holidays`, `Exams`): Speiseplan, Schulferien je Kind nach den Veröffentlichungen der [Kultusministerkonferenz](https://www.kmk.org/service/ferienregelung.html) (Stand 9.10.2025, bis Sommer 2028, ohne Gewähr), Klassenarbeiten und Prüfungen mit Lernplan und Noten. Zwergentakt gehört zu keiner Behörde.
- **Smartwatch** (`WatchForm`, `SleepNote`): auf Wunsch eine Mitteilung je Kind mit „Eingeschlafen“, „Aufgewacht“ und „Vor 10 Min“. Uhren, die Mitteilungen mit Tasten übernehmen, brauchen keine eigene App. Ohne Google-Bausteine.
- **Eigene Kacheln** (`Tile`, `TilePage`): selbst benannte Knöpfe mit Bild und Text, die einen Eintrag ins Tagebuch schreiben. Gespeichert als Notiz, damit ältere Versionen sie lesen.
- **To-do-Liste** (früher tägliche Häkchen, `Life.rhythm`): täglich, an Wochentagen, 1- bis 6-mal pro Woche oder einmalig, je To-do bis zu fünf Uhrzeiten für die Erinnerung. Mehrmals pro Woche verteilt die App selbst. Ältere Apps zeigen alle To-dos täglich.
- **Medikamente**: Erinnerung im selbst eingetragenen Abstand, mit „Gegeben“ wieder eintragen. Dosen berechnet die App nicht.
- **Bericht**: PDF für die Kinderarztpraxis über 7, 14 oder 30 Tage.
- **Errechneter Termin**: bei mehr als drei Wochen zu früh geborenen Kindern zählt für Schlaf, Tipps und Fieber bis zum zweiten Geburtstag das korrigierte Alter ([AAP](https://www.healthychildren.org/English/ages-stages/baby/preemie/Pages/Corrected-Age-For-Preemies.aspx)).
- **Nur ein Tipp**: Mahlzeiten und Windeln trägt ein Tipp ohne weitere Angaben ein, langes Drücken öffnet die Angaben. Das ist der Standard bei neuen Installationen und in den Einstellungen umstellbar.
- **Heute nach Wunsch**: Unter Bogen und Schlafknopf steht nur, was einen Stern hat. In den Reitern Orga und Mehr stehen Favoriten ebenso oben.
- **Was festgehalten wird** (`Track`, `TrackPage`): sieben Bereiche von Schlaf bis Schule zum Antippen, in den Einstellungen und im Guide. Ohne Auswahl ist alles dabei. Schlaf lässt sich zusätzlich je Kind ausschalten (`Track.sleeps`), ab 6 Jahren fehlt er ohne Einträge von selbst. Gilt nur auf dem eigenen Handy.
- **Menüs anpassen** (`Menus`, `MenuPage`): Heute, Tagebuch und Orga nach Alter empfohlen (Baby, Kleinkind, Kindergartenkind, Schulkind) oder selbst gewählt und geordnet. Die Altersgrenzen einzelner Punkte stehen in `Life.AGES`, beides sind eigene Annahmen.
- **Gewünschte Schlafenszeit**: freiwillig. Gerechnet wird mit der Wachzeit, der Wunsch verschiebt das Ergebnis höchstens um 20 Minuten.
- **Timer für YouTube, YouTube Music, Spotify und Amazon Music**: startet den Timer, öffnet die App und pausiert die Musik danach. Geht auch für andere Musik-Apps.
- **Spotify und Amazon Music** (`MusicLink`): Links lassen sich über „Teilen“ oder Einfügen merken und öffnen sich mit Timer in der jeweiligen App. Gespielt wird nur dort, ohne Konto in Zwergentakt.
- **Abendschlaf**: Dauert ein Schläfchen ab vier Stunden vor der Bettzeit deutlich länger als sonst, rechnet die App ab einer Stunde vor der Bettzeit mit der Nacht. Endgültig als Nacht zählt es, wenn es bis eine Stunde nach der Bettzeit dauert (`SleepMath.mark`).
- **Krankheit in einem Formular**: Tage, Symptome, höchste Temperatur und Maßnahmen zum Antippen.
- **Abgleich im Hintergrund**: etwa alle 5 Minuten (`SyncJob` stellt nach jedem Lauf den nächsten), im Mobilfunk nur, wenn sich die Datei geändert hat, sonst höchstens alle 30 Minuten (`Sync.spare`), nach einem Funkloch gleich danach (`SyncJob`). Wischen von oben nach unten gleicht sofort ab (`PullSync`), nach 10 Minuten ohne Abgleich erscheint über den Reitern ein Hinweis (`SyncBar`). Hält Google Drive die Datei bis zum nächsten WLAN zurück, hilft „Abgleich im Mobilfunk“ (`MobileForm`). Dazu ein Hinweis, wenn ein anderes Handy eine andere Version hat. Alte Handys lassen sich aus der Liste entfernen (`Phones.remove`), sonst verschwinden sie nach drei bis vier Tagen. Jedes Handy nennt dort auch den Tag seiner letzten Sicherung (`Phones.backups`), der Hinweis „Noch keine Sicherung“ zeigt ihn.
- **Quellen**: prüft wöchentlich, ob sich Gesetze (Fristen nach der Geburt), Impfkalender, Richtlinie und Tipps geändert haben. Bei Gesetzen zählt jede Änderung (`SourceMark.exact`), sonst erst eine größere. Die App weist darauf hin. Inhalte ändert die App nie ungeprüft. Nach jedem Vergleich `Sources.CHECKED` setzen.
- **Rückmeldung**: freiwillige Statistik als Mail-Entwurf, ohne Namen, Notizen und Gesundheitsdaten.
- **Reiter Orga**: Termine, Impfungen, Zähne, Inventar, Musik, Nachtdienst und mehr.
- **Menü Mehr**: Suche, Favoriten und zugeklappte Gruppen. **Einstellungen** (`SettingsPage`, `Fold`): alles zum Einrichten auf einer Seite, nach Themen zum Aufklappen, gilt sofort. Die Suche unter „Mehr“ findet jeden Punkt.
- **Bereiche** (`Need`, `NeedPage`): Bei der Einrichtung und in den Einstellungen wählt die Familie, welche Themen sie nutzt. Ohne Auswahl ist alles dabei.
- **Sprechen statt tippen** (`Speech`): nutzt die Spracheingabe, die das Handy oder der Browser mitbringt, ohne eigenen Baustein und ohne Ton zu speichern. **Sprachnachrichten** an der Pinnwand liegen als kurze Aufnahme in der Familiendatei.
- **An andere Familien senden** (`SendForm`, `Team.invite`): Termine und Nachrichten der Pinnwand gehen mit einem Tipp in eine andere Familie auf demselben Handy und lassen sich dort in den Kalender übernehmen.
- **Aufnahmen mitschreiben** (`Scribe`, `Tape`, `Listen`): wandelt Sprachnotizen und Sprachnachrichten auf Wunsch schon beim Sprechen in Text um, mit der Spracherkennung von Android (ab 13), Chrome oder Edge, ohne eigenen Baustein.
- **Ohne die App zu öffnen**: Kachel in den Schnelleinstellungen, Kurzbefehle am App-Symbol, auf Wunsch der laufende Schlaf auf dem Sperrbildschirm.
- **Baby weint**: zeigt Wachzeit, letzte Mahlzeit und Windel, merkt sich, was geholfen hat. Gespeichert als Notiz mit Kennung, damit ältere Versionen es lesen.
- **Nachtdienst**: abwechselnd oder nach Wochentag, einzelne Nächte tauschbar, für alle in der Familie.
- **Leicht- und Tiefschlaf**: Schätzung nach Alter und Schlafdauer (`Phases`), keine Messung, in den Einstellungen abschaltbar. Zykluslänge und Anteile: Louis u. a. 1997 (https://pubmed.ncbi.nlm.nih.gov/9381053/), unter 3 Monaten Grigg-Damberger 2016 (https://pmc.ncbi.nlm.nih.gov/articles/PMC4773630), ab 2 Jahren Lopp u. a. 2017 (https://pmc.ncbi.nlm.nih.gov/articles/PMC5584621). Der Beginn des Tiefschlafs im Zyklus ist eine eigene Annahme.
- **Schlaf über Mitternacht**: Ein Tag endet mit der Nacht, nicht um 0 Uhr (`Stats.today`). Zeiten über Mitternacht stehen mit Datum.
- **Sprachen** (`T`, `App`, `assets/lang`): Deutsch, Englisch, Französisch, Spanisch, Italienisch, Polnisch, Tschechisch, Niederländisch, Portugiesisch, Türkisch, Ukrainisch, Russisch und Arabisch (von rechts nach links), umstellbar in den Einstellungen. Der deutsche Text im Quelltext ist der Schlüssel. Gespeichert wird immer Deutsch, damit sich Handys mit verschiedenen Sprachen ein Profil teilen können. Die Übersetzungen sind maschinell entstanden und nicht von Muttersprachlern geprüft.
- **Verschlüsselung** (`Vault`, `Keys`, `VaultForm`): Sicherungen und gemeinsame Dateien sind verschlüsselt (AES-256-GCM, zufälliger Schlüssel je Datei). Ihn öffnen „Schlösser“ in der Datei: Passwort (PBKDF2, 600.000 Runden) mit Wiederherstellungscode für den Fall, dass es vergessen wird, die eigenen Codes der Personen oder, ohne beides, ein offenes Schloss, das jede Zwergentakt-App kennt. Lesbare Dateien von früher lassen sich weiter einlesen. Gemeinsame Dateien von früher werden erst nach einem Tipp auf „Verschlüsseln“ umgestellt, weil dann alle Handys Version 3.2 brauchen.
- **Notfallkarte teilen** (`EmergencyCard`): als PDF mit Karten zum Ausschneiden, als Bild im Scheckkartenformat oder als Nachricht. Eigene Felder mit Name und Angabe stehen wahlweise vorn oder hinten auf der Karte. Der Knopf „Idee senden“ (`IdeaForm`, `IdeaTime`) erscheint nach 14 Tagen Nutzung.
- **Wieso kostet die App nichts?** (`StartPage.why`): die Geschichte hinter der App, unter Mehr.
- **Fragen und Antworten** (`StartPage.faq`, [FAQ.md](FAQ.md)): warum manches so gelöst ist. Beide Stellen gemeinsam ändern.
- **Abgleich prüfen** (`Echo`, `Sync.reach`): Ein Handy fragt über die gemeinsame Datei, die anderen antworten beim nächsten Abgleich. Von selbst höchstens einmal am Tag.
- **Updates von GitHub** (`app/src/github`, `Updates`): nur in der Fassung von GitHub und erst nach einem Ja. Prüft Herkunft, Größe, Prüfsumme und Paketname, die Signatur prüft Android. Browser und Windows haben eine eigene Fassung (`desktop/app`, `host.js`, `desktop/windows/src/update.rs`): Sie vergleicht die SHA-256-Summe mit der aus dem Release und lädt nur aus diesem Repository. In `app/src/play` steht dafür eine leere Klasse, Rechte und Programmteile fehlen dort ganz, denn Google Play erlaubt Updates nur über den Store.
- **Notfall-Patch** (`app/src/github`, `Rescue`): nur in der Fassung von GitHub, von Anfang an eingeschaltet, abschaltbar. Liest zu den gewählten Uhrzeiten (`Checks`, höchstens zwei, sonst 20 Uhr) `release/notfall.json`, normal steht dort `{}`. Prüft zusätzlich Prüfsumme und Unterschrift, sichert vorher alle Einträge. Aufbau der Datei: [release/LIESMICH.md](release/LIESMICH.md).
- **Abgleich im Hintergrund** (`SyncJob`, `Sync.secure`, `AwakeForm`): Beim Verlassen der App sichert ein kurzer Auftrag den letzten Eintrag, falls Android die App vorher anhält. Auf Handys, die Apps im Hintergrund bremsen, öffnet die App nur deren Einstellungen, ohne eigene Berechtigung dafür, wie es Google Play verlangt.
- **Wunschliste** (`LifePage`, `Life.wishes`): bis zu drei Wünsche je Anlass, mit Lieblingswunsch und Teilen als Nachricht.
- **Elternsperre** (`ParentLock`): freiwillig, PIN oder Fingerabdruck für ausgewählte Bereiche dieses Handys. Hält Kinder fern, verschlüsselt nichts. Eine vergessene PIN lässt sich mit der Bildschirmsperre des Handys ersetzen.
- **Arbeitsmodus** (`Work`, `WorkMode`): ein Tipp oben auf „Heute“ hält dieses Handy still, auf Wunsch von selbst nach Arbeitstagen und Uhrzeit. Gilt nur lokal. Verpasstes kommt danach gesammelt.
- **Guide** (`StartPage`, `Tour`, `Spots`): führt durch die echten Seiten, rahmt die wichtige Stelle ein und erklärt sie, später auch über „Diese Seite erklären“. Er fragt beim ersten Start, ob er genutzt werden soll. Erst die Frage, ob eine Familie eingerichtet, einer Familie beigetreten oder betreut wird, dann das Einrichten in wenigen Schritten und Themen zum Ausprobieren (zum Beispiel Einstellungen, Impfkalender, Notfallkarte, To-do-Liste, Familie, Rollen, Pinnwand, Betreuung): kurz erklärt und auf der echten Seite ausprobiert, unten hakt eine Leiste die Aufgabe ab. Mit Frage nach täglicher Sicherung und Erinnerung. Alles lässt sich überspringen. Wer die App schon nutzt, findet sie unter Mehr. Ohne Sicherung weist die Seite Heute ab zehn Einträgen darauf hin, bis man ablehnt.
- **Familienalltag** (`Thing`, `Life`, `LifePage`): Notfallkarte, To-do-Liste, Abpumpen mit Stoppuhr, Töpfchen mit Stickern, Bildkarten, Sanduhr (`KidActivity`), Wörter und Sprüche, Kita (auch als PDF oder Scheckkarte zum Teilen, mit Fotos von Dokumenten), Stundenplan mit Packliste, Hausaufgaben und Arbeiten, Aufgaben und Sterne, Taschengeld, Medienzeit. Alles ist Teil von Sicherung und gemeinsamer Datei.
- **Anzeige nach Alter**: Orga und Heute zeigen, was zum Alter passt (`Life.AGES`, eigene Einteilung). Ganz unten im Reiter Orga lässt sich alles einblenden, die Suche unter Mehr findet immer alles.
- **Ohne Schläfchen**: Steht in 14 Tagen kein Schläfchen im Verlauf, rechnet die App nur noch die Nacht nach der üblichen Uhrzeit. Das gilt ab zweieinhalb Jahren mit mindestens fünf eingetragenen Nächten, ab fünf Jahren sofort.
- **Karte für erste Male** (`MilestoneCard`): Meilenstein als Bild mit Foto, Alter und Datum teilen.
- **Aussehen**: dunkles Navy, runde Schrift (Nunito) und Flächen. `Look` ordnet Einträgen Emojis zu, das Babygesicht zeigt, ob das Kind schläft.
- **Schriftgröße**: normal, groß oder sehr groß.
- **Abendritual**: eigene Schritte zum Abhaken, abends auf „Heute“ (mit Stern).
- **Nachtschlaf**: freiwillige Dauer, bestimmt zur Hälfte das errechnete Aufwachen am Morgen.
- **Tage durchblättern**: Pfeile über dem Bogen zeigen sieben vergangene und sieben berechnete kommende Tage.
- **Mehrere Kinder**: jedes mit eigenen Einträgen, Erinnerungen und eigenen Personen. Sicherungen enthalten alle Kinder oder nur eines, beim Einlesen bleiben andere Kinder erhalten (`BackupForm`). Musik, Timer und Sticker gelten für das ganze Handy.
- **Impfkalender**: STIKO 2026 ([Quelle](https://shop.bioeg.de/pdf/11128029.pdf)), zum Abhaken und mit Terminen.
- **Wachstum**: Gewicht, Größe und Kopfumfang mit Perzentilen nach den WHO Child Growth Standards (LMS-Werte, 0 bis 60 Monate).
- **Was beim Schlafen hilft**: vergleicht ab 14 Nächten Wachzeit, Bettzeit, Tagschlaf und Musik mit dem längsten Schlaf am Stück. Gezeigt werden nur deutliche Unterschiede.
- **Zeitumstellung und Reise**: verschiebt die Bettzeit in Schritten von 15 oder 30 Minuten.
- **Beikost-Liste** und **Babysitter-Ansicht** zum Teilen.
- **YouTube im Hintergrund**: Der eingebettete Player darf laut [Richtlinie III.I.9](https://developers.google.com/youtube/terms/developer-policies) nicht im Hintergrund spielen. Lieder lassen sich deshalb wahlweise in der YouTube-App öffnen, die das mit Premium kann, mit Timer.
- **Statistik**: 7, 14 oder 30 Tage mit Durchschnitten, Woche auf einen Blick, mehrere Tage nachtragen.
- **Mehr**: Nachtlicht und LED mit Timer, Widget, Tipps mit Quellen, Seite „Für Oma und Opa“ mit eigenen Texten, U-Untersuchungen, CSV-Export, Sicherung, tägliche automatische Sicherung in einen Ordner, 7 bis 30 Tage aufbewahrt.

Schlafdaten bleiben auf dem Handy, außer man exportiert oder teilt sie selbst.

Die Texterkennung baut `native/build.sh` beim ersten Mal selbst, dafür `ANDROID_NDK` auf ein Android NDK (r28) zeigen lassen und CMake und Ninja installieren.

Bauen: `ANDROID_HOME=… KEYSTORE=… KEYSTORE_PASS=… ./build.sh`. Es entstehen zwei Fassungen: `build/Zwergentakt.apk` ist vollständig, `build/Zwergentakt-Play.apk` kommt für Google Play ohne medizinische Teile aus (`Edition`). Mit `BUNDLETOOL=…/bundletool.jar` entsteht daraus zusätzlich das Bundle, siehe `playstore/ANLEITUNG.md`. Für ein Update `CODE` in `build.sh` erhöhen und denselben Schlüssel verwenden.

Browser-App (`desktop`): `desktop/build.sh` übersetzt denselben Java-Code mit [TeaVM](https://teavm.org) in JavaScript, die benutzten Android-Klassen sind in `desktop/shim` mit HTML nachgebaut. `desktop/single.py` packt alles in eine einzige HTML-Datei zum Doppelklicken. Vorher einmal `build.sh` ausführen, weil Texte und Symbole von dort kommen.

Web-App (`desktop/seite.mjs`), vorbereitet, aber derzeit pausiert und nicht öffentlich: zerlegt die fertige Browser-Datei in einzelne Dateien und ergänzt, was zum Einrichten auf dem Startbildschirm nötig ist. `.github/workflows/pages.yml` probiert sie in Safaris Browserkern aus und stellt sie auf GitHub Pages bereit, sobald Pages im Repository eingeschaltet ist. **Hinweis zu iOS:** Auf iPhone und iPad gibt es noch keinen Abgleich mit der Familie und keine Erinnerungen, solange die App zu ist.

Windows-Programm (`desktop/windows`): ein kleines Fenster mit [Tauri](https://tauri.app) um dieselbe Browser-App. Es liest und schreibt nur Dateien, die vorher im Dateidialog gewählt wurden. `.github/workflows/windows.yml` baut das MSI aus `release/Zwergentakt-Browser-<Version>.html`, installiert es auf einem Windows-Rechner von GitHub und probiert es aus. Das MSI ist nicht signiert, Windows warnt deshalb beim ersten Start der Installation.

Releases: Liegt eine neue, fertig signierte `Zwergentakt-<Version>.apk` im Ordner `release`, legt GitHub nach dem Übernehmen des Pull Requests das Release mit dem passenden Abschnitt aus `CHANGELOG.md` selbst an (`.github/workflows/release.yml`). Der Signaturschlüssel liegt nicht auf GitHub.
Rechentests: `test/V.java`, `S.java`, `Y.java`, `D.java`, `M.java`, `N.java`, `G.java`, `W.java`, `K.java`, `A.java`, `I.java`, `H.java`, `Q.java`, `R.java`, `Family.java`, `Safe.java`, `P.java`, `E.java`, `Visits.java`, `Families.java`, `Circles.java`, `Teams.java` und `L.java` (Sprachen) (org.json nötig), zusammen mit SleepMath, Synth, Stats, YouTube und YouTubeApi übersetzen.

## Fremde Software

`libs/core-3.6.0.jar` ist ZXing (https://github.com/zxing/zxing), Apache License 2.0. Es liest und erzeugt die Codes auf dem Handy.

## Lizenz

Der Quellcode ist für alle einsehbar („source available“). Du darfst die App kostenlos nutzen und unverändert weitergeben. Änderungen, eigene Apps daraus und der Verkauf sind nicht erlaubt. Maßgeblich ist die [Zwergentakt-Lizenz](LICENSE), sie beruht auf der PolyForm Strict License 1.0.0. Eine Zusage, dass alle Funktionen dauerhaft kostenlos bleiben, gibt es nicht: Spätere Versionen können Funktionen ändern oder nur gegen Bezahlung anbieten. Was bis dahin damit gemacht wurde, bleibt erhalten. Versionen bis 4.0 bleiben unter der GNU GPL 3. Fremde Bestandteile stehen in [NOTICE.md](NOTICE.md), der Datenschutz in [PRIVACY.md](PRIVACY.md).

Die App ist kein Medizinprodukt. Sie diagnostiziert, behandelt, heilt und verhindert keine Krankheiten und ersetzt keine ärztliche Beratung.
