package app.zwergentakt;

import java.time.ZoneId;
import java.util.*;

/** Eigene Kacheln: Eintrag, Text, Umbenennen, Tabelle und Sicherung. */
public class Tiles {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static Thing tile(String name, String text) {
        Thing t = new Thing();
        t.kind = Thing.TILE;
        t.title = name;
        t.text = text;
        t.log = "🌳";
        t.id = name;
        return t;
    }

    public static void main(String[] a) throws Exception {
        Thing t = tile("Spaziergang", "im Park");
        Event e = Tile.event(t, t.text, 1000);
        check(e.type == Event.NOTE && Tile.is(e) && !Calm.is(e), "Art");
        check(e.name().equals("Spaziergang") && e.detail().equals("im Park") && Tile.emoji(e).equals("🌳"), "Name und Text");
        check(e.text.equals("Spaziergang: im Park"), "lesbar für ältere Versionen");
        Tile.words(e, " ");
        check(e.detail().isEmpty() && e.text.equals("Spaziergang"), "ohne Text");
        e.text = "von Hand";
        check(e.detail().equals("von Hand"), "in einer älteren Version geändert");
        Event note = new Event();
        note.type = Event.NOTE;
        note.text = "Kachel|x";
        check(!Tile.is(note) && note.name().equals("Notiz"), "Notiz bleibt Notiz");
        note.note = "Kachel|";
        check(!Tile.is(note), "unvollständig");

        check(Tile.clean("  Bad|\n Abend ").equals("Bad Abend"), "Name ohne Trennzeichen");
        String many = String.join("", Collections.nCopies(40, "🌳"));
        check(Tile.clean(many).codePointCount(0, Tile.clean(many).length()) == Tile.LENGTH && !Character.isHighSurrogate(Tile.clean(many).charAt(Tile.clean(many).length() - 1)), "Länge");

        Thing only = tile("Tee", "");
        only.state = 1;
        List<Thing> things = Arrays.asList(t, only, new Thing());
        check(Tile.all(things).size() == 2 && Tile.home(things).size() == 1, "Heute und Tagebuch");
        List<Event> all = Arrays.asList(Tile.event(t, "", 1), Tile.event(only, "", 2), note);
        check(Tile.of(t, all).size() == 1, "Zählen");
        List<Thing> back = Thing.read(Thing.json(things));
        check(back.get(0).content().equals(t.content()) && back.get(1).state == 1, "Sicherung");
        Edition.medical = false;
        check(Edition.visible(all).size() == 3, "auch in der Fassung für Google Play");
        Edition.medical = true;
        System.out.println("Fehler: " + bad);
    }
}
