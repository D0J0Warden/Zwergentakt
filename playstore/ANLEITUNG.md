# Zwergentakt bei Google Play

Stand: 27. Dezember 2026. Google ändert die Formulare gelegentlich, im Zweifel gilt der Text in der Play Console.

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
| Zielgruppe | Ab 18 Jahren. Die App richtet sich an Eltern, nicht an Kinder. Die Rolle „Kind“ und ihre Ansicht fehlen in dieser Fassung (`TeamPage.choices`, `KidPage`). Selbst angelegte Rollen gibt es auch hier, sie sind allgemein gehalten, etwa für Babysitter. Keine Bilder oder Texte im Eintrag, die Kinder als Nutzer zeigen, sonst gälten die [Regeln für Familien](https://support.google.com/googleplay/android-developer/answer/9893335). |
| Einstufung | Fragebogen „Dienstprogramme“: keine Gewalt, kein Kauf. Ab 4.0 bei Kontakt oder Austausch zwischen Nutzern „Ja“, weil es Pinnwand und Abstimmungen gibt. Zusatz: nur im selbst eingeladenen Kreis, mit Regeln, Melden und Löschen. |
| Kategorie | Eltern (Parenting). Nicht „Medizin“. |
| Gesundheits-Apps | „Schlafanalyse“, „Ernährungs- und Gewichtskontrolle“ (Mahlzeiten, Gewicht, Wachstumskurven) und „Stressmanagement, Entspannung“ (Zeit für mich). Unter „Medizin“ und „Forschung am Menschen“ nichts. Das gilt nur für die Fassung ab 3.13, bei 3.12 und älter wäre es falsch. |
| Finanzen, Nachrichten, Behörden | Nein. Taschengeld ist nur eine Liste. Die App verlinkt öffentliche Quellen und steht in keiner Verbindung zu Behörden. Die Schulferien nennen auf ihrer Seite die Kultusministerkonferenz als Quelle mit Link. |
| Datensicherheit | Der Entwickler erhebt und teilt nichts. Einträge bleiben auf dem Handy. Dateien und Mails gehen nur auf Wunsch des Nutzers hinaus. |

## Begründung der Berechtigungen (englisch, zum Einfügen)

**USE_EXACT_ALARM**
> Parents set alarms and appointment reminders in the app (appointments, to-dos, waking from long naps). They must ring at the exact time the user chose, like in an alarm clock or calendar app.

**USE_FULL_SCREEN_INTENT**
> Used only for alarms set by the user. The alarm screen appears over the lock screen so it can be turned off or snoozed.

**Dienste im Vordergrund**: Ab 3.12 verwendet die App keine mehr, eine Erklärung mit Video ist dafür nicht nötig. Google zählt aber alle aktiven App-Bundles, auch in Testtracks ([Quelle](https://support.google.com/googleplay/android-developer/answer/9214102)). Ist 3.11 oder älter noch in einem Track aktiv, fragt die Play Console weiter danach. Dann 3.12 in diesen Track hochladen und voll ausrollen.

## Offene Risiken

- Seit 3.14 nennt die Fassung für Google Play unten im Reiter Orga die Bereiche, die es nur auf GitHub gibt (`Edition.FULL`, `MorePage.full`). Der Link führt zur Projektseite und nicht zur APK, denn Apps aus dem Play Store [dürfen keine Programme von anderswo laden](https://support.google.com/googleplay/android-developer/answer/9888379). Stört sich Google daran, `MorePage.full` nicht mehr aufrufen.
- Pinnwand und Abstimmungen sind [Inhalte von Nutzern](https://support.google.com/googleplay/android-developer/answer/9876937). Dafür gibt es Regeln vor dem ersten Beitrag, „Melden“, Löschen durch Eltern und das Entfernen von Handys.
- Google entscheidet selbst, ob eine App als „Medical“ gilt. Die Fassung ohne medizinische Teile soll das vermeiden, eine Zusage gibt es dafür nicht.
- `USE_EXACT_ALARM` erlaubt Google nur Apps, bei denen Wecker oder Kalender zum Kern gehören. Lehnt Google das ab, muss die App auf `SCHEDULE_EXACT_ALARM` umgestellt werden. Dann erlaubt jeder Nutzer den genauen Wecker einmal selbst.
- Tipps und alle Übersetzungen sollte vor einer öffentlichen Freigabe eine Fachkraft und je Sprache eine Muttersprachlerin oder ein Muttersprachler lesen.
- Ob in Deutschland ein Impressum nötig ist, hängt davon ab, ob die App geschäftsmäßig angeboten wird. Das bitte vorher klären.

## Bilder

`symbol-512.png` (weitere Größen in `symbol/`), `titelbild-1024x500.png` und die Bildschirmfotos in `bilder/`. Für Deutsch sind es 17, `de-1` bis `de-17`, alle mit erfundenen Einträgen.

Google Play nimmt höchstens acht Bilder für Handys. Die acht im Ordner `google-play/` sind dafür fertig, im Format 9:16 und nummeriert in der vorgeschlagenen Reihenfolge.
