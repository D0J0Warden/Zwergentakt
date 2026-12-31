package app.zwergentakt;

import java.util.*;

/** Mehrere Ansagen hintereinander. */
public class Says {
    static int bad;

    static void is(String name, Object got, String want) {
        boolean ok = got.toString().equals(want);
        if (!ok) bad++;
        System.out.println(ok ? "ok " + name : "FEHLER " + name + "\n  ist  " + got + "\n  soll " + want);
    }

    static String de(String s) {
        return String.join("|", Say.things(s, "de"));
    }

    static String en(String s) {
        return String.join("|", Say.things(s, "en"));
    }

    static String talk(String lang, String... parts) {
        String out = "";
        for (String p : parts) out = Say.join(out, p, lang);
        return out.replace("\n", "|");
    }

    public static void main(String[] args) {
        is("gebogener Apostroph", talk("fr", "Dentiste", "jusqu’à midi", "Coiffeur"), "Dentiste jusqu’à midi|Coiffeur");
        is("ohne Pause", de("Milch Brot Butter Eier"), "Milch|Brot|Butter|Eier");
        is("Mengen", de("2 Milch 3 Brötchen zwei Gurken"), "2 Milch|3 Brötchen|Zwei Gurken");
        is("Einheiten", de("500 g Hackfleisch 2 Liter Milch eine Packung Nudeln"), "500 g Hackfleisch|2 Liter Milch|Eine Packung Nudeln");
        is("Komma in Zahlen", de("1,5 Liter Milch und Hundefutter"), "1,5 Liter Milch|Hundefutter");
        is("Prozent", de("Milch 3,5 Prozent Brot"), "Milch 3,5 Prozent Brot");
        is("Größe", de("Windeln Größe 4 Feuchttücher"), "Windeln Größe 4|Feuchttücher");
        is("Menge am Ende", de("Mineralwasser 2 Kisten"), "Mineralwasser 2 Kisten");
        is("Zusammengesetzt", de("Hafermilch Vollkornbrot Olivenöl Salatgurke"), "Hafermilch|Vollkornbrot|Olivenöl|Salatgurke");
        is("Paare", de("Milch Schokolade Käse Kuchen Eis Tee"), "Milch Schokolade|Käse Kuchen|Eis Tee");
        is("Eigenschaft", de("Milch frische Eier rote Paprika"), "Milch|Frische Eier|Rote Paprika");
        is("Zusatz", de("Joghurt mit Erdbeeren und Tomaten passiert"), "Joghurt mit Erdbeeren|Tomaten passiert");
        is("Marke bleibt", de("Philadelphia Frischkäse"), "Philadelphia Frischkäse");
        is("Unbekanntes bleibt", de("Haribo Goldbären"), "Haribo Goldbären");
        is("Vorspann", de("Wir brauchen noch Milch und bitte auch noch Brot"), "Milch|Brot");
        is("Pausen", de("Milch\nzwei Brote\nSand für den Sandkasten"), "Milch|Zwei Brote|Sand für den Sandkasten");
        is("Aufgaben", de("Müll rausbringen\nTisch decken und Zimmer aufräumen"), "Müll rausbringen|Tisch decken|Zimmer aufräumen");
        is("Lernthemen", de("Brüche Seite 12 Aufgabe 3\nUmfang"), "Brüche Seite 12 Aufgabe 3|Umfang");
        is("getippt mit Punkt", de("Bio-Milch. "), "Bio-Milch");
        is("leer", de(" \n "), "");
        is("en", en("two milk three eggs and bread"), "Two milk|Three eggs|Bread");
        is("en ohne deutsche Waren", en("orange juice butter"), "Orange juice butter");
        is("tr", String.join("|", Say.things("iki süt üç ekmek", "tr")), "İki süt|Üç ekmek".replace("İ", "I"));
        is("Pause trennt", talk("de", "Milch", "Brot"), "Milch|Brot");
        is("Pause im Satz", talk("de", "Kinderturnen", "am Freitag um", "16 Uhr", "Oma anrufen"), "Kinderturnen am Freitag um 16 Uhr|Oma anrufen");
        is("Pause englisch", talk("en", "milk", "with vanilla", "bread"), "milk with vanilla|Bread");
        is("Browser", Say.parts("Milch\nund Brot\nEier", "de").replace("\n", "|"), "Milch und Brot|Eier");
        is("flach", Say.flat("Oma\nanrufen "), "Oma anrufen");
        for (String c : T.CODES) for (String x : new String[] {"Test", "2 Test 3 Test", "a", ""}) {
            Say.things(x, c);
            Say.join(x, x, c);
        }
        String t = Say.join(Say.join("", "Mama Zahnarzt am Freitag um 10 Uhr", "de"), "Kinderturnen am 12.3. um 16 Uhr", "de");
        List<Split.Part> l = Split.parts(t, Split.DATE, java.time.LocalDate.of(2026, 12, 30), null, new ArrayList<>());
        is("Termine", l.size() + " " + l.get(0).text + " " + l.get(1).text, "2 Mama Zahnarzt um 10 Uhr Kinderturnen um 16 Uhr");
        System.out.println(bad == 0 ? "ok alles" : "Fehler: " + bad);
    }
}
