# Zwergentakt bei Google Play

Stand: 26. Dezember 2026. Google ändert die Formulare gelegentlich, im Zweifel gilt der Text in der Play Console.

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
| Zielgruppe | Ab 18 Jahren. Die App richtet sich an Eltern, nicht an Kinder. |
| Einstufung | Fragebogen „Dienstprogramme“: keine Gewalt, keine Inhalte von Nutzern, kein Kauf |
| Kategorie | Eltern (Parenting). Nicht „Medizin“. |
| Gesundheits-Apps | Ankreuzen, was zutrifft: Schlafverwaltung sowie Tagebuch zu Krankheit und Medikamenten. Kein Medizinprodukt, keine Diagnose, keine Dosisberechnung. „Infos zu Krankheit und Unfall“ ist eine allgemeine Informationssammlung, die keine Einträge auswertet. |
| Finanzen, Nachrichten, Behörden | Nein. Die App gibt Empfehlungen von STIKO und G-BA mit Quellenlink wieder und steht in keiner Verbindung zu Behörden. |
| Datensicherheit | Der Entwickler erhebt und teilt nichts. Einträge bleiben auf dem Handy. Dateien und Mails gehen nur auf Wunsch des Nutzers hinaus. |

## Begründung der Berechtigungen (englisch, zum Einfügen)

**USE_EXACT_ALARM**
> Parents set alarms and appointment reminders in the app (doctor's appointments, medicine, waking from long naps). They must ring at the exact time the user chose, like in an alarm clock or calendar app.

**USE_FULL_SCREEN_INTENT**
> Used only for alarms set by the user. The alarm screen appears over the lock screen so it can be turned off or snoozed.

**FOREGROUND_SERVICE_MEDIA_PLAYBACK**
> Plays lullabies, noise and the user's own music files with a sleep timer while the screen is off.

**FOREGROUND_SERVICE_SPECIAL_USE**
> Keeps the camera LED on as a night light until the timer set by the user ends. A visible notification with an "off" button is shown the whole time. No other service type covers this.

Für die Vordergrunddienste verlangt Google je ein kurzes Video: Geräusch mit Timer starten und Bildschirm sperren; LED mit Timer einschalten und über die Benachrichtigung ausschalten.

## Offene Risiken

- Google entscheidet selbst, ob eine App als „Medical“ gilt. Dafür verlangt es ein [Organisationskonto](https://support.google.com/googleplay/android-developer/answer/10788890). Die App ist deshalb als Tagebuch mit Informationssammlung gebaut und beschrieben. Eine Zusage gibt es dafür nicht.
- Google verlangt eine öffentlich erreichbare Datenschutzerklärung mit Kontakt. In `PRIVACY.md` und `PRIVACY.en.md` fehlt noch eine Kontaktadresse.
- `USE_EXACT_ALARM` erlaubt Google nur Apps, bei denen Wecker oder Kalender zum Kern gehören. Lehnt Google das ab, muss die App auf `SCHEDULE_EXACT_ALARM` umgestellt werden. Dann erlaubt jeder Nutzer den genauen Wecker einmal selbst.
- Impfkalender, Tipps und alle Übersetzungen sollte vor einer öffentlichen Freigabe eine Fachkraft und je Sprache eine Muttersprachlerin oder ein Muttersprachler lesen.
- Ob in Deutschland ein Impressum nötig ist, hängt davon ab, ob die App geschäftsmäßig angeboten wird. Das bitte vorher klären.

## Bilder

`symbol-512.png` (weitere Größen in `symbol/`), `titelbild-1024x500.png` und die Bildschirmfotos in `bilder/`. Für Deutsch sind es 17, `de-1` bis `de-17`, alle mit erfundenen Einträgen.

Google Play nimmt höchstens acht Bilder für Handys. Die acht im Ordner `google-play/` sind dafür fertig, im Format 9:16 und nummeriert in der vorgeschlagenen Reihenfolge.
