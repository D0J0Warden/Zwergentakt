package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Ein allgemeiner Eintrag für alles außer Schlaf, Tagebuch, Terminen und Vorrat. Was die Felder bedeuten, steht bei der Art. */
final class Thing extends Item {
    /** To-do: value = Rhythmus, siehe Life.rhythm, at = letzter Tag eines einmaligen, log = erledigte Tage, text = Uhrzeiten der Erinnerung wie „07:30,18:45“, state = Stunde der ersten für Apps vor 3.3, 0 = keine. */
    static final String HABIT = "habit";
    /** Töpfchen: at = Zeit, state = 0 Pipi, 1 groß, 2 daneben. */
    static final String POTTY = "potty";
    /** Bildkarten: text = Schritte, je Zeile ein Emoji und der Name. */
    static final String ROUTINE = "routine";
    /** Wort oder Spruch: title, at = Zeit, text = was dabei war. */
    static final String WORD = "word", QUOTE = "quote";
    /** Kita. Mitbringen: count = 1 fehlt noch. Schließtage: at = erster Tag, count = Anzahl. Abholen: text = Telefon. */
    static final String PACK = "pack", CLOSED = "closed", PICKUP = "pickup";
    /** Foto oder Dokument aus der Kita: title, at = Tag. Das Bild liegt nur auf dem Handy, siehe Media. */
    static final String PAPER = "paper";
    /** Schultag, je Wochentag einer: state = 1 bis 7, text = Stunden, log = einpacken, beides zeilenweise. */
    static final String SCHOOL = "school";
    /** Hausaufgabe oder Arbeit: at = fällig am, state = 0 Hausaufgabe, ab 1 Arbeit oder Prüfung, siehe Exams, count = 1 erledigt, log = Lernthemen, value = Note in Zehnteln. */
    static final String TASK = "task";
    /** Kleine Aufgabe: value = Sterne, count = wie oft insgesamt, log = Tage, state = 1 entfernt. Belohnung: value = Sterne, count = wie oft eingelöst,
     * log = je Zeile Zeitpunkt, Leerzeichen und wer es war, state = 1 nur einmal einlösbar. Bis Version 5.8 ohne log und state. */
    static final String CHORE = "chore", REWARD = "reward";
    /** Geld in Cent: count, at = Zeit. Regelmäßiges Taschengeld: count je Woche, at = nächster Tag. */
    static final String MONEY = "money", ALLOWANCE = "allowance";
    /** Medienzeit: count = Minuten, at = Tag. Grenze am Tag: count = Minuten, 0 = keine. */
    static final String MEDIA = "media", LIMIT = "limit";
    /** Wunsch: title, text = Anlass, log = Größe, Farbe oder Link, state = 1 Lieblingswunsch. */
    static final String WISH = "wish";
    /** Hobby: text = Ort oder Notiz, log = was gebraucht wird, je Zeile eine Sache, mit „✓ “ davor eingepackt für den Tag at. Termine siehe Hobby. */
    static final String HOBBY = "hobby";
    /** Foto im Album: title = Bildunterschrift, text = Ereignis, log = Geschichte dazu, at = Tag, state = 1 ganze Seite im Fotobuch. Das Bild liegt nur auf dem Handy, siehe Media. */
    static final String MEMORY = "memory";
    /** Eigene Idee für die Auszeit: title, count = Minuten, 0 = passt immer. Genommene Auszeit: title = wer, count = Minuten, at = Tag. */
    static final String TREAT = "treat", PAUSE = "pause";
    /** Impfung aus dem Impfausweis: title = Kennung aus Vaccines oder freier Name, text = Impfstoff, log = Charge, at = Tag. Foto einer Seite: at = Tag, das Bild liegt nur auf dem Handy, siehe Media. */
    static final String SHOT = "shot", PASS = "pass";
    /** Kurze Antwort zum Schlaf, siehe Learn: title = Thema, text = Kennung des Schlafs, state = Antwort, count = Schätzung der App in dem Moment plus 1, at = Zeit.
     * Stimmung nach zu wenig (count 1) oder zu viel Schlaf (count 2): state = Stimmung nach Mood, log = Grund. */
    static final String CHECK = "check";
    /** Erledigtes aus den ersten Wochen: title = Aufgabe aus Weeks, at = Zeit. */
    static final String FIRST = "first";
    /** Hebamme: title = Name, text = Telefon. Frage an sie: title, count = 1 geklärt. Notiz zum Besuch: title, at = Zeit.
     * Eine Aufnahme zu Frage oder Notiz liegt nur auf dem Handy, siehe Media. */
    static final String MIDWIFE = "midwife", QUESTION = "question", ADVICE = "advice";
    /** Eigene Kachel, siehe Tile: title = Name, text = steht jedes Mal dabei, log = Emoji, count = 1 fragt vorher nach dem Text, state = 1 nur im Tagebuch. */
    static final String TILE = "tile";
    /** Pinnwand: title = Text, at = Zeit, state = 1 oben angeheftet, value = letzter Tag, 0 = bleibt, count = 1 gemeldet, log = von wem gemeldet und davor ein Termin, siehe Team.invite,
     * text = Ton einer Sprachnachricht als Base64. */
    static final String PIN = "pin";
    /** Aufgabe für jemanden aus der Familie, siehe Team: text = Personen, je Zeile eine, Rhythmus wie bei HABIT in value, at und log, count = wie oft erledigt,
     * state = Aufteilung aus Team. Bei Team.FIXED stehen nach dem Namen ein Tabulator und die Wochentage der Person als Bits. */
    static final String JOB = "job";
    /** Abstimmung: title = Frage, text = Möglichkeiten, je Zeile eine, at = letzter Tag, 0 = offen, state = 1 beendet, count = 1 gemeldet, log = von wem.
     * Stimme: title = Kennung der Abstimmung, text = Person, state = Nummer der Möglichkeit. */
    static final String POLL = "poll", VOTE = "vote";
    /** Elternabend: title, at = Zeit, text = Ort und in der zweiten Zeile, wer hingeht, log = Fragen und Notizen. */
    static final String EVENING = "evening";
    /** Frist für Eltern: title, at = letzter Tag, state = Art aus ParentPage.TYPES, value = Betrag in Cent, text = wer sich kümmert, count = 1 erledigt. */
    static final String DUE = "due";
    /** Einkaufsliste der Familie: title = was, log = Name der Liste, state = 1 gekauft, at = wann gekauft, text = wer es abgehakt hat,
     * value = 1 im Verlauf. */
    static final String SHOP = "shop";
    /** Rolle eines Handys, siehe Role: title = Name der Person, state = Rolle. */
    static final String ROLE = "role";
    /** Selbst angelegte Rolle, siehe Rights: title = Name, log = Bereiche mit Stufe. Bei ROLE mit state Role.OWN steht ihre Kennung in text. */
    static final String RIGHTS = "rights";
    /** Eine Familie, siehe Homes: title = Name. Eine Person darin, siehe Person. Der frühere gemeinsame Code: title = Code, count = Handys damals, at = seit wann. */
    static final String HOME = "home", PERSON = "person", KEY = "key";
    /** Übergabe von Kindern an eine Betreuung, siehe Hand: title = wer betreut, text = Name der Eltern, log = Kinder und Bereiche, state = Stand, at = seit wann. */
    static final String CARE = "care";
    /** Frage und Antwort zwischen den Handys, siehe Echo. */
    static final String ECHO = "echo";
    /** Einrichtung eines Handys zum Übernehmen, siehe Setup. */
    static final String SETUP = "setup";
    /** Essen in Kita oder Schule: at = Tag, title = Gericht, text = Notiz. */
    static final String MEAL = "meal";
    /** Essen zu Hause, siehe DinnerPage: at = Tag, title = Gericht, state = Mahlzeit, text = Notiz, log = Zutaten, je Zeile eine. */
    static final String DINNER = "dinner";
    /** Tonne im Müllkalender der Familie, siehe Bins: title, state = Art, value = alle so viele Wochen, 0 = nur einzelne Tage, at = erster Tag,
     * log = je Zeile „+Tag“ zusätzlich oder „-Tag“ ausgefallen, count = zuletzt rausgestellt für diesen Tag, text = Name in der Kalenderdatei,
     * in der zweiten Zeile der Abfallkalender, leer = der erste. */
    static final String BIN = "bin";
    /** Rezept der Familie, siehe Recipe: title, count = Personen, 0 = ohne Angabe, log = Zutaten, je Zeile eine, text = Zubereitung. */
    static final String RECIPE = "recipe";
    /** Schulferien: Bundesland, je Kind eines, text = Kürzel aus Holidays. Eigene freie Tage: title, at = erster Tag, count = Anzahl. */
    static final String LAND = "land", OFF = "off";
    /** Zeile der Notfallkarte: text. Selbst angelegte haben title, at = angelegt, state = 1 für die Rückseite. */
    static final String INFO = "info";
    /** Notiz zum Kind oder zu einer Person der Familie, siehe AboutPage: title = Überschrift, text, state = 1 auch für die Betreuung. Bei einer Person steht in log ihre Kennung. */
    static final String LIKES = "likes", TRAIT = "trait";
    /** Eine Reise: title = Ziel, at = erster Tag, count = Tage, state = Wetter, text = Extras. GEAR ist eine Sache dafür: log = Kennung der Reise, text = für wen, count = Menge, state = 1 eingepackt, value = Platz in der Liste. */
    static final String TRIP = "trip", GEAR = "gear";
    /** Termin der Familie, siehe Dates: title, at = Beginn, text = für wen, je Zeile ein Name, leer = alle, count = Nummer aus Alarm.REPEATS, state = 1 abgesagt, 2 erledigt,
     * log = Minuten vorher erinnern wie „120,1440“, davor „!“ für den Wecker, ab der zweiten Zeile die Notiz. */
    static final String DATE = "date";
    /** Geburtstag in der Familie, siehe Birthdays: title = Name, at = Tag der Geburt, state = 1, wenn das Jahr nicht bekannt ist, log = Tage vorher erinnern wie „0,1“, ab der zweiten Zeile die Notiz. */
    static final String BIRTH = "birth";
    /** Geschenk für ein Kind, siehe GiftPage: title, text = Anlass, state = 0 Idee, 1 besorgt, 2 verschenkt, count = Cent, log = wer es schenkt, ab der zweiten Zeile die Notiz. */
    static final String GIFT = "gift";
    /** Budgetplaner der Familie, siehe Budget. Kategorie: title, count = Cent im Monat, 0 = ohne Grenze. Einzelner Betrag: title = wofür, count = Cent, at = Tag,
     * state = 1 Einnahme, log = Kennung der Kategorie. Regelmäßiger Betrag: dazu value = alle so viele Monate, at = erster Tag, text = letzter Tag oder leer. */
    static final String BUDGET = "budget", COST = "cost", FIXED = "fixed";

    /** Beta, siehe Place. In der Ablage einer Organisation: sie selbst (log = Schlüsselpaar), eine Gruppe (title, text = Icon), ein Kind (title, text = Kennung der Gruppe, log = Angaben und Schlüssel der Familie, count = 1 soll gelöscht werden),
     * ein Dokument (state = Art, count = 1 mit Antwort, log = für wen und wann) und eine Antwort (title = Kind, log = Dokument, state = 1 ja, 2 nein). */
    static final String ORG = "org", GROUP = "group", PUPIL = "pupil", SHEET = "sheet", REPLY = "reply";
    /** In der Familie: Verbindung zu einer Organisation (text = ihr Schlüssel, log = eigenes Schlüsselpaar) und ein Dokument von ihr (state = eigene Antwort). */
    static final String LINK = "link", LETTER = "letter";
    /** Rückreise zum Plan in Shift: at = Tag, text = der Plan, zu dem sie gehört. Ein eigener Eintrag, weil Apps vor 6.0 unbekannte Angaben im Profil weglassen, unbekannte Arten aber behalten. */
    static final String RETURN = "return";
    /** Anfrage an die Eltern, den Kalender zu exportieren, siehe Asks: log = „erster,letzter Tag“, at = gefragt, state = Antwort, value = Zeit der Antwort. */
    static final String ASK = "ask";

    String kind = "", title = "", text = "", log = "";
    /** Zeitpunkt in Millisekunden oder Tag als epochDay, je nach Art. */
    long at;
    double value;
    int count, state;

    /** Schreibt ein Handy von selbst über sich, niemand hat es eingetragen. */
    boolean own() {
        return kind.equals(ECHO) || kind.equals(SETUP);
    }

    String content() {
        return kind + "|" + title + "|" + text + "|" + log + "|" + at + "|" + value + "|" + count + "|" + state;
    }

    static JSONArray json(List<Thing> list) throws JSONException {
        JSONArray a = new JSONArray();
        for (Thing x : list) {
            JSONObject o = new JSONObject().put("kind", x.kind).put("at", x.at).put("id", x.id).put("mod", x.mod).put("by", x.by);
            if (!x.title.isEmpty()) o.put("title", x.title);
            if (!x.text.isEmpty()) o.put("text", x.text);
            if (!x.log.isEmpty()) o.put("log", x.log);
            if (x.value != 0) o.put("value", x.value);
            if (x.count != 0) o.put("count", x.count);
            if (x.state != 0) o.put("state", x.state);
            if (x.secret) o.put("secret", true);
            a.put(o);
        }
        return a;
    }

    /** Unbekannte Arten bleiben erhalten, damit ein Handy mit älterer App sie nicht löscht. */
    static List<Thing> read(JSONArray a) throws JSONException {
        List<Thing> l = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            Thing x = new Thing();
            x.kind = o.getString("kind");
            x.title = o.optString("title", "");
            x.text = o.optString("text", "");
            x.log = o.optString("log", "");
            x.at = o.getLong("at");
            x.value = o.optDouble("value", 0);
            x.count = o.optInt("count", 0);
            x.state = o.optInt("state", 0);
            if (Double.isNaN(x.value) || Double.isInfinite(x.value)) throw new JSONException("Wert");
            // Feste Listen werden damit angesprochen.
            if (x.kind.equals(SCHOOL) && (x.state < 1 || x.state > 7) || x.kind.equals(POTTY) && (x.state < 0 || x.state > 2) || x.kind.equals(HABIT) && (x.state < 0 || x.state > 23) || x.kind.equals(ROLE) && !Role.valid(x.state)) throw new JSONException("Angabe");
            x.id = o.optString("id", "");
            x.mod = o.optLong("mod", 0);
            x.by = o.optString("by", "");
            x.secret = o.optBoolean("secret", false);
            l.add(x);
        }
        return l;
    }
}
