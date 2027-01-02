# Releases und Notfall-Patch

`release.sh` legt nach dem Übernehmen eines Pull Requests das Release zur APK in diesem Ordner an.

**Knöpfe in der README**: Jedes Release enthält je Gerät genau eine Datei, mit Version im Namen, dazu die winzige `stand.json`, in der die Handys nach Updates sehen. Die Knöpfe zeigen direkt auf diese Dateien, etwa `releases/download/V6.0.32/Zwergentakt-6.0.32.apk`. Deshalb bei jeder neuen Version die sechs Links in der README mit ändern.

**Einführungsvideo**: Die App lädt es vom Tag ihrer eigenen Version (`V<Version>/video/…`), Testversionen ohne Tag von `main`. Die vier Dateien in `video/` müssen deshalb schon vor dem Übernehmen zur neuen Version passen.

**Entwurf vorab**: Unter „Actions“ erst „Release“, dann „Windows“ mit „Run workflow“ auf dem Zweig der neuen Version starten. Es entsteht ein Entwurf mit allen Dateien, den nur Berechtigte sehen. Nach dem Übernehmen bringt `release.sh` ihn auf den übernommenen Stand, danach wird er wie sonst veröffentlicht.

**Entwurf nach dem Übernehmen**: Steht in der Überschrift im CHANGELOG `Entwurf`, etwa `## 6.0 (31.12.2026, Entwurf)`, bleibt das Release auch mit allen Dateien unsichtbar. Es wird öffentlich, sobald das Wort per Pull Request verschwindet oder jemand im Entwurf auf „Publish release“ tippt. So lange führen die Knöpfe in der README auf die Seite des neuesten Releases.

**Vorabversion**: Steht in der Überschrift im CHANGELOG `Vorabversion`, etwa `## 5.8 (29.12.2026, Vorabversion)`, entsteht ein Pre-Release. Updates in der App und der Link `releases/latest` bleiben dann bei der letzten normalen Version. Sobald das Wort per Pull Request verschwindet, wird daraus das normale Release.

**Notfall-Patch**: Nur für schwere Fehler, etwa wenn Einträge verloren gehen können oder die App nicht mehr startet. Die Fassung von GitHub liest `notfall.json` ein- oder zweimal am Tag, sonst um 20 Uhr. Normal steht darin `{}`. Im Notfall:

```json
{
  "version": "5.7.1",
  "since": "5.7",
  "sha256": "Prüfsumme von Zwergentakt-5.7.1.apk",
  "reason": { "de": "Beim Löschen konnten Einträge verloren gehen.", "en": "Deleting could lose entries." }
}
```

- `since` ist die älteste betroffene Version. Handys davor und ab `version` bleiben in Ruhe.
- `reason` kann alle Sprachen der App enthalten, sonst gilt Englisch, dann Deutsch.
- Die App nimmt nur eine APK mit dieser Prüfsumme und derselben Unterschrift wie die installierte App an.
- Ist der Fehler Vergangenheit, kommt wieder `{}` hinein.
