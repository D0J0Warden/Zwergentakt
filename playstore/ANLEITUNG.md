# Zwergentakt bei Google Play

Stand: 2. Januar 2027, für Version 6.0 (in der App 6.0.40). Google ändert die Formulare gelegentlich, im Zweifel gilt der Text in der Play Console.

## Zwei Fassungen

Google nimmt medizinische Apps nur von [Organisationskonten](https://support.google.com/googleplay/android-developer/answer/10788890) an und hat 3.12 deshalb am 27. Dezember 2026 abgelehnt. Seit 3.13 gibt es darum zwei Fassungen mit gleicher Versionsnummer und gleichen Datendateien:

- **GitHub** (`Zwergentakt.apk`): vollständig wie bisher.
- **Google Play** (`Zwergentakt.aab`): ohne Krankheit, Medikamente, Temperatur, Impfkalender, Impfausweis, U-Untersuchungen, Hebamme, Bericht für die Praxis, Infos zu Krankheit und Unfall und ohne die Gesundheitsangaben der Notfallkarte. „Die ersten Wochen“ zeigt nur Ämter und Anträge. Vorhandene Einträge bleiben gespeichert, auch in Sicherung und gemeinsamem Profil.

Was fehlt, steht in `Edition.java`. In der Play Console nur die `.aab` hochladen, nie eine APK von GitHub.

## Reihenfolge

1. Entwicklerkonto anlegen: https://play.google.com/console/signup (einmalig 25 US-Dollar, Ausweisprüfung). Bei einem privaten Konto zeigt Google auf der Store-Seite Namen, Land und Mailadresse.
2. „App erstellen“: Name aus `texte.md`, Standardsprache Deutsch, App, kostenlos.
3. Datenschutzerklärung veröffentlichen (`PRIVACY.md`, `PRIVACY.en.md`), zum Beispiel über GitHub Pages, und die Adresse eintragen. Eine PDF-Datei nimmt Google nicht an.
4. „App-Inhalte“ mit den Angaben unten ausfüllen.
5. Geschlossener Test: `Zwergentakt.aab` hochladen. Neue private Konten brauchen mindestens 12 Tester, die 14 Tage am Stück angemeldet bleiben. Danach „Produktionszugriff“ beantragen.

**Paketname:** `app.zwergentakt`, lässt sich nach dem Anlegen nicht mehr ändern.

**Zum Schlüssel:** Google Play signiert die App selbst. Lässt man Google den Schlüssel erzeugen (Voreinstellung), kann die Version aus dem Play Store eine direkt installierte APK nicht aktualisieren. Dann einmal: Sicherung speichern, APK deinstallieren, aus dem Play Store installieren, Sicherung einlesen. Unter „Test“, „Interner Test“ lässt sich die App schon vor dem geschlossenen Test für bis zu 100 eigene Adressen aus dem Play Store installieren.

**Name im Store:** Vor der ersten Prüfung zeigt Google nur einen vorläufigen Namen, vermutlich den Paketnamen. Den Namen aus `texte.md` deshalb im Store-Eintrag speichern und unter „Veröffentlichungsübersicht“ zur Prüfung schicken. Im internen und geschlossenen Test findet man die App nicht über die Suche, sondern nur über den Teilnahme-Link. Quellen: [Tests einrichten](https://support.google.com/googleplay/android-developer/answer/9845334), [Sichtbarkeit](https://support.google.com/googleplay/android-developer/troubleshooter/3055329).

## Angaben unter „App-Inhalte“

| Punkt | Angabe |
|---|---|
| Werbung | Nein |
| App-Zugriff | Alle Funktionen ohne Anmeldung nutzbar. Das YouTube-Konto ist freiwillig. |
| Zielgruppe | Ab 18 Jahren. Die App richtet sich an Eltern, nicht an Kinder. Die Rolle „Kind“ und ihre Ansicht fehlen in dieser Fassung (`TeamPage.choices`, `KidPage`). Selbst angelegte Rollen gibt es auch hier, sie sind allgemein gehalten, etwa für Babysitter. Im Schattentheater fehlt das „Suchspiel“, weil dort das Kind selbst tippt (`Theater.OFFERED`). „Theater spielen“ ist dabei und als Vorführung durch die Eltern beschrieben. Keine Bilder oder Texte im Eintrag, die Kinder als Nutzer zeigen, sonst gälten die [Regeln für Familien](https://support.google.com/googleplay/android-developer/answer/9893335). |
| Einstufung | Fragebogen „Dienstprogramme“: keine Gewalt, kein Kauf. Ab 4.0 bei Kontakt oder Austausch zwischen Nutzern „Ja“, weil es Pinnwand und Abstimmungen gibt. Zusatz: nur im selbst eingeladenen Kreis, mit Regeln, Melden und Löschen. |
| Kategorie | Eltern (Parenting). Nicht „Medizin“. |
| Gesundheits-Apps | „Schlafanalyse“, „Ernährungs- und Gewichtskontrolle“ (Mahlzeiten, Gewicht, Wachstumskurven) und „Stressmanagement, Entspannung“ (Zeit für mich). Unter „Medizin“ und „Forschung am Menschen“ nichts. Das gilt nur für die Fassung ab 3.13, bei 3.12 und älter wäre es falsch. |
| Finanzfunktionen | Pflicht für jede App, auch ohne solche Funktionen ([Quelle](https://support.google.com/googleplay/android-developer/answer/13849271)). Angabe: „Meine App bietet keine Finanzfunktionen“. Der Budgetplaner ab 6.0 rechnet nur mit eigenen Einträgen: keine Bank, keine Zahlung, kein Kredit, keine Beratung. Googles Liste nennt Haushaltsbücher nicht. Vorsichtiger Weg, falls Google nachfragt: „Sonstiges“ mit genau dieser Beschreibung. |
| Nachrichten, Behörden | Nein. Taschengeld ist nur eine Liste. Die App verlinkt öffentliche Quellen und steht in keiner Verbindung zu Behörden. Die Schulferien nennen auf ihrer Seite die Kultusministerkonferenz als Quelle mit Link. |
| Datensicherheit | Siehe eigener Abschnitt unten. Seit 6.0 nicht mehr einfach „erhebt nichts“ angeben. |
| Händlerstatus | Für alle Konten Pflicht bis 1. Februar 2027, sonst drohen gesperrte Updates und die Entfernung aus dem Store ([Quelle](https://support.google.com/googleplay/android-developer/answer/17594752)). Ein Hobby ohne Einnahmen ist nach Googles Text eher „kein Händler“. Werden Teile der App kostenpflichtig, neu prüfen: Von privaten Händlern zeigt Google Anschrift und Telefonnummer. Entscheiden muss das der Inhaber des Kontos. |

## Datensicherheit

Google versteht unter „Erheben“ jede Übertragung vom Gerät, auch durch eingebaute Bausteine und durch einen Webview, dessen Inhalt die App bestimmt ([Quelle](https://support.google.com/googleplay/android-developer/answer/10787469)). Der Entwickler bekommt weiterhin nichts. Zwei freiwillige Funktionen übertragen trotzdem etwas an Google. Der vorsichtige Weg ist, sie anzugeben:

| Datenart | Warum | Angaben |
|---|---|---|
| Audio: Sprach- oder Tonaufnahmen | Sprechen statt tippen und „Auch über das Internet“ beim Mitschreiben laufen über die Spracherkennung des Handys, meist die von Google | erhoben, freiwillig, Zweck „App-Funktionen“. Nicht als „geteilt“, denn es geschieht nur auf Tipp und nach einem eigenen Hinweis mit Zustimmung |
| App-Aktivitäten, Geräte- oder andere IDs | Der eingebaute YouTube-Player überträgt sie an Google | erhoben, freiwillig, Zweck „App-Funktionen“ |

Nicht anzugeben: Fotos und Text aus Bildern (bleiben auf dem Handy), Einträge, Sicherungen und gemeinsame Dateien (gehen nur auf Wunsch an einen Ort, den der Nutzer wählt), Einladungen über andere Apps. „Daten werden bei der Übertragung verschlüsselt“: Ja. „Löschen lassen“: Der Entwickler hat keine Daten, Konten gibt es nicht.

## Neu in 6.0 und geprüft

- **Neue Berechtigungen:** vier für die direkte Übertragung zwischen zwei Geräten im WLAN: `NEARBY_WIFI_DEVICES` (Geräte in der Nähe, fragt ab Android 13 erst bei der Übergabe, mit `neverForLocation`), `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE` und `CHANGE_NETWORK_STATE` (alle drei ohne Nachfrage). Keine davon braucht eine Erklärung in der Play Console. Kamera und Mikrofon gab es schon. Kein Zugriff auf Kalender, Kontakte, Standort, alle Fotos oder alle Dateien.
- **Text aus Fotos:** läuft auf dem Gerät. In der Fassung für Google Play gehört der Impfausweis nicht dazu.
- **Einladung:** Die Nachricht nennt in der Fassung für Google Play den Store und die Projektseite, nie eine APK (`FamiliesPage.message`).
- **Einführungsvideo:** Es lädt auf Tipp von GitHub. Das ist eine Datei zum Ansehen und kein Programmcode. Für Google Play gibt es einen Schnitt ohne medizinische Szenen.
- **Notschalter:** Funktionen von außen anhalten kann nur die Fassung von GitHub. In der Fassung für Google Play schaltet allein der Nutzer.
- **YouTube:** Links zu Nutzungsbedingungen und Datenschutz stehen unter dem Player, wie es die [Regeln für Entwickler](https://developers.google.com/youtube/terms/developer-policies) verlangen. Beim Verlassen der App pausiert der Player.
- **Organisationen (Beta):** Angaben gehen nur auf Tipp des Nutzers und von sich aus nur als verschlüsselter QR-Code von Bildschirm zu Kamera, der Entwickler und Dritte können ihn nicht lesen. Nach Googles Text zur [Datensicherheit](https://support.google.com/googleplay/android-developer/answer/10787469) sind Ende-zu-Ende verschlüsselte und vom Nutzer ausgelöste Übertragungen nicht als „erhoben“ oder „geteilt“ anzugeben. In der Fassung für Google Play stehen keine Gesundheitsangaben zur Auswahl (`Edition.medical` in `LinkPage.facts`), empfangene werden dort nur als vorhanden gemeldet. Nutzer sind Eltern und Fachkräfte, die Zielgruppe bleibt ab 18 Jahren. Der Hinweis „Beta“ steht in Menü, Einrichtung und auf den Seiten.
- **Post von zu Hause (Beta, ab Werk aus):** Schaltet die Organisation es ein und stimmt die Familie zu, gehen dieselben Ende-zu-Ende verschlüsselten Briefe über die Nextcloud, den Matrix-Server oder eine Tor-Verbindung zum Gerät der Organisation. Lesen können sie nur Absender und Empfänger, deshalb ändert sich an den Angaben zur Datensicherheit nichts. Die [Regel zu Proxys](https://support.google.com/googleplay/android-developer/answer/16559646) betrifft Apps, die anderen einen Proxy anbieten. Tor ist hier ohne das Modul zum Weiterleiten gebaut und dient nur der eigenen Verbindung. Einen Dienst im Vordergrund gibt es nicht: Der Briefkasten arbeitet nur, solange sein Fenster offen ist. Vor jeder Veröffentlichung die beiden Google-Seiten noch einmal lesen.
- **Kalenderdateien (.ics) und Kalenderbild:** Die Datei wählt der Nutzer über die Dateiauswahl von Android, gelesen wird nur auf dem Gerät. Das Bild verschickt er selbst über „Teilen“. Keine neue Berechtigung, an den Angaben zur Datensicherheit ändert sich nichts. Auch beim Exportieren als `.ics` wählt der Nutzer den Speicherort, private Termine fehlen darin.
- **Essensplan für Zuhause:** Gerichte, Zutaten und eigene Rezepte, dazu auf einen Tipp die Zutaten einer Rezeptseite aus dem Internet (ein einzelner Aufruf ohne Daten über Nutzende), keine Gesundheitsangaben und keine Bewertung von Gerichten. Keine neue Berechtigung und keine neue Datenart für die Datensicherheit.
- **Vorlieben und Notizen:** Freie Notizen zu Kind und Familie wie Lieblingsessen oder Schuhgröße, nur auf dem Gerät und verschlüsselt in der Familiendatei. In der Fassung für Google Play fehlen der Vorschlag „Macht Angst“ und der Hinweis auf Allergien. Keine neue Berechtigung und keine neue Datenart.
- **Müllkalender:** Abholtage trägt der Nutzer ein oder wählt dafür eine Kalenderdatei aus. Kein Abruf aus dem Internet, kein Standort, keine neue Berechtigung und keine neue Datenart. Die Erinnerung nutzt die vorhandenen Benachrichtigungen. Die App gibt sich nicht als Angebot einer Stadt oder Behörde aus.
- **Eigene Schlüssel je Person:** Nur andere Verschlüsselung der gemeinsamen Datei, kein Dienst und keine Übertragung an den Entwickler. Übliche Verfahren (P-256, AES-256-GCM) aus Android.
- **Infoblatt:** „Zugriff und Übertragung“ steht in der App unter „Mehr“ und auf GitHub, der Store-Text nennt es.
- **Lokales Netzwerk:** Die App zielt auf Android 16 (API 36), wie es Google Play seit 31. August 2026 verlangt. Erst mit API 37 braucht die direkte Übertragung im WLAN die [Berechtigung `ACCESS_LOCAL_NETWORK`](https://developer.android.com/privacy-and-security/local-network-permission) und eine [Erklärung in der Play Console](https://support.google.com/googleplay/android-developer/answer/18100766). Vor dem Wechsel auf API 37 prüfen.
- **Fristen 2027, die nicht betreffen:** Kontakte, Standort, SMS, Abos und die Pflicht zur Verkleinerung ab 10 MB Programmcode (die App hat rund 2 MB). Ab 15. Februar 2027 gelten [Grenzen für den Speicherverbrauch](https://support.google.com/googleplay/android-developer/table/12921780), Warnungen dazu stehen in der Play Console.

## Begründung der Berechtigungen (englisch, zum Einfügen)

**USE_EXACT_ALARM**
> Parents set alarms and appointment reminders in the app (appointments, to-dos, waking from long naps). They must ring at the exact time the user chose, like in an alarm clock or calendar app.

**USE_FULL_SCREEN_INTENT**
> Used only for alarms set by the user. The alarm screen appears over the lock screen so it can be turned off or snoozed.

**Dienste im Vordergrund**: Ab 3.12 verwendet die App keine mehr, eine Erklärung mit Video ist dafür nicht nötig. Google zählt aber alle aktiven App-Bundles, auch in Testtracks ([Quelle](https://support.google.com/googleplay/android-developer/answer/9214102)). Ist 3.11 oder älter noch in einem Track aktiv, fragt die Play Console weiter danach. Dann 3.12 in diesen Track hochladen und voll ausrollen.

## Offene Risiken

- Die Wachstumskurven beruhen auf Tabellen der WHO. Deren Inhalte sind [ohne Rückfrage nur nicht kommerziell](https://www.who.int/about/policies/publishing/copyright) nutzbar. Bevor die App oder Teile davon Geld kosten, bei der WHO anfragen oder die Kurven herausnehmen.
- Seit 3.14 nennt die Fassung für Google Play unten im Reiter Orga die Bereiche, die es nur auf GitHub gibt (`Edition.FULL`, `MorePage.full`). Der Link führt zur Projektseite und nicht zur APK, denn Apps aus dem Play Store [dürfen keine Programme von anderswo laden](https://support.google.com/googleplay/android-developer/answer/9888379). Stört sich Google daran, `MorePage.full` nicht mehr aufrufen.
- Pinnwand und Abstimmungen sind [Inhalte von Nutzern](https://support.google.com/googleplay/android-developer/answer/9876937). Dafür gibt es Regeln vor dem ersten Beitrag, „Melden“, Löschen durch Eltern und das Entfernen von Handys.
- Google entscheidet selbst, ob eine App als „Medical“ gilt. Die Fassung ohne medizinische Teile soll das vermeiden, eine Zusage gibt es dafür nicht.
- `USE_EXACT_ALARM` erlaubt Google nur Apps, bei denen Wecker oder Kalender zum Kern gehören. Lehnt Google das ab, muss die App auf `SCHEDULE_EXACT_ALARM` umgestellt werden. Dann erlaubt jeder Nutzer den genauen Wecker einmal selbst.
- Tipps und alle Übersetzungen sollte vor einer öffentlichen Freigabe eine Fachkraft und je Sprache eine Muttersprachlerin oder ein Muttersprachler lesen.
- Ob in Deutschland ein Impressum nötig ist, hängt davon ab, ob die App geschäftsmäßig angeboten wird. Das bitte vorher klären.

## Bilder

`symbol-512.png` (weitere Größen in `symbol/`), `titelbild-1024x500.png` und die Bildschirmfotos in `bilder/`. Für Deutsch sind es 23, `de-1` bis `de-23`, alle mit erfundenen Einträgen und aus der Fassung von GitHub.

Google Play nimmt höchstens acht Bilder für Handys. Die acht im Ordner `google-play/` sind dafür fertig, im Format 9:16 und nummeriert in der vorgeschlagenen Reihenfolge. Sie zeigen die Fassung für Google Play ohne medizinische Teile. Dieselben Bildschirme einzeln liegen in `google-play/einzeln/`.
