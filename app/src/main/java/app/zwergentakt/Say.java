package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Trennt mehrere Ansagen hintereinander nach festen Regeln: an jeder Sprechpause, an „und“ und Komma, vor einer Menge und auf Deutsch auch nach bekannten Waren.
 * Die Spracherkennung liefert keine Satzzeichen, eine Pause meldet sie aber als eigenen Abschnitt. Der Text bleibt vor dem Speichern änderbar.
 */
final class Say {
    /** Wer nach einer Pause so weiterspricht oder davor so aufhört, war noch nicht fertig. Je Sprache in der Reihenfolge von T.CODES: Anfang, Ende. */
    private static final String[][] GLUE = {
            {"mit|ohne|aus|für|von|vom|um|am|im|in|an|auf|bis|ab|zum|zur|bei|nach|oder|und|weil|dass|damit|sondern", "mit|ohne|aus|für|von|vom|um|am|im|in|an|auf|bis|ab|zum|zur|bei|nach|oder|und|weil|dass|damit|der|die|das|den|dem|ein|eine|einen|einem|einer|zu"},
            {"with|without|from|for|of|at|on|in|until|by|to|or|and|because", "with|without|from|for|of|at|on|in|until|by|to|or|and|because|the|a|an"},
            {"avec|sans|de|du|des|pour|à|au|aux|en|dans|jusqu'à|ou|et", "avec|sans|de|du|des|pour|à|au|aux|en|dans|jusqu'à|ou|et|le|la|les|un|une"},
            {"con|sin|de|del|para|a|al|en|hasta|o|y", "con|sin|de|del|para|a|al|en|hasta|o|y|el|la|los|las|un|una"},
            {"con|senza|di|del|della|per|a|al|alle|in|fino|o|e", "con|senza|di|del|della|per|a|al|alle|in|fino|o|e|il|la|lo|i|gli|le|un|una"},
            {"z|ze|bez|dla|od|do|na|w|we|o|po|lub|i", "z|ze|bez|dla|od|do|na|w|we|o|po|lub|i"},
            {"s|se|bez|pro|od|do|na|v|ve|po|nebo|a", "s|se|bez|pro|od|do|na|v|ve|po|nebo|a"},
            {"met|zonder|van|voor|om|op|in|aan|tot|bij|naar|of|en", "met|zonder|van|voor|om|op|in|aan|tot|bij|naar|of|en|de|het|een"},
            {"com|sem|de|do|da|para|a|ao|às|em|no|na|até|ou|e", "com|sem|de|do|da|para|a|ao|às|em|no|na|até|ou|e|o|os|as|um|uma"},
            {"ile|için|kadar|veya|ve", "ve|veya|bir"},
            {"з|із|без|для|від|до|на|в|у|о|або|і|й|та", "з|із|без|для|від|до|на|в|у|о|або|і|й|та"},
            {"с|со|без|для|от|до|на|в|во|о|или|и", "с|со|без|для|от|до|на|в|во|о|или|и"},
            {"مع|بدون|من|في|على|إلى|حتى|أو|ثم", "مع|بدون|من|في|على|إلى|حتى|أو|ثم|و"}};
    /** Gesprochene Mengen. „ein“ fehlt nicht: „Milch eine Gurke“ sind zwei Sachen. */
    private static final String[] NUMBERS = {"ein|eine|einen|zwei|drei|vier|fünf|sechs|sieben|acht|neun|zehn|zwölf|halbes|halben|paar", "a|an|one|two|three|four|five|six|seven|eight|nine|ten|twelve|half", "un|une|deux|trois|quatre|cinq|six|sept|huit|neuf|dix|douze",
            "un|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|doce", "un|una|due|tre|quattro|cinque|sei|sette|otto|nove|dieci|dodici", "jeden|jedna|jedno|dwa|dwie|trzy|cztery|pięć|sześć|siedem|osiem|dziewięć|dziesięć", "jeden|jedna|jedno|dva|dvě|tři|čtyři|pět|šest|sedm|osm|devět|deset",
            "een|twee|drie|vier|vijf|zes|zeven|acht|negen|tien|twaalf", "um|uma|dois|duas|três|quatro|cinco|seis|sete|oito|nove|dez|doze", "bir|iki|üç|dört|beş|altı|yedi|sekiz|dokuz|on", "один|одна|одне|два|дві|три|чотири|п'ять|шість|сім|вісім|дев'ять|десять",
            "один|одна|одно|два|две|три|четыре|пять|шесть|семь|восемь|девять|десять", "واحد|واحدة|اثنان|ثلاثة|ثلاث|أربعة|أربع|خمسة|خمس|ستة|ست|سبعة|سبع|ثمانية|تسعة|عشرة"};
    /** Nach diesen Wörtern gehört eine Zahl zur Sache davor: „Windeln Größe 4“, „LSF 50“. */
    private static final Set<String> BEFORE = words("größe|groesse|gr|nummer|nr|stärke|faktor|lsf|typ|stufe|mal|à|je|seite|seiten|kapitel|klasse|aufgabe|aufgaben|lektion|übung|page|pages|chapter|exercise|class|mit|für|ab|um|bis|von|auf|in|size|number|no|type|spf|stage|with|for|from|at|by|taille|talla|taglia|rozmiar|velikost|maat|tamanho|beden|розмір|размер|مقاس|noch|not");
    private static final Set<String> SIZES = words("größe|gr|stufe|lsf|typ");
    /** Folgt das auf eine Zahl, beschreibt sie die Sache davor: „Milch 3,5 Prozent“. */
    private static final Set<String> AFTER = words("prozent|%|uhr|percent|o'clock|monate|monaten|jahre|jahren|months|years|lagig|euro|€|cent");
    private static final Set<String> UNITS = words("g|gramm|kg|kilo|kilogramm|l|liter|ml|milliliter|pfund|packung|packungen|pack|päckchen|flasche|flaschen|dose|dosen|glas|gläser|becher|tüte|tüten|beutel|bund|stück|kiste|kisten|kasten|rolle|rollen|netz|tafel|tafeln|gram|grams|litre|litres|liters|bottle|bottles|bag|bags|can|cans|box|boxes|pack|packs");
    /** Deutsche Waren und Sachen zum Packen, auch als letzter Teil: „Hafermilch“, „Vollkornbrot“. Danach fängt etwas Neues an. */
    private static final Set<String> GOODS = words("milch|brot|brötchen|toast|toastbrot|butter|margarine|käse|quark|joghurt|jogurt|sahne|schmand|frischkäse|mozzarella|wurst|würstchen|schinken|salami|hackfleisch|fleisch|hähnchen|fisch|fischstäbchen|lachs|thunfisch|tofu|eier"
            + "|nudeln|spaghetti|reis|mehl|zucker|salz|pfeffer|essig|haferflocken|müsli|cornflakes|honig|marmelade|nutella|ketchup|senf|mayonnaise|tomatenmark|linsen|bohnen|erbsen|mais|kichererbsen|backpulver|hefe|puderzucker"
            + "|apfel|äpfel|birnen|bananen|banane|orangen|mandarinen|trauben|weintrauben|erdbeeren|himbeeren|heidelbeeren|blaubeeren|kiwi|kiwis|melone|zitrone|zitronen|ananas|mango|avocado|avocados|obst|gemüse|salat|gurke|gurken|tomate|tomaten|paprika|zucchini|brokkoli|blumenkohl|karotten|möhren|kartoffeln|zwiebel|zwiebeln|knoblauch|pilze|champignons|spinat|lauch|kürbis"
            + "|wasser|mineralwasser|saft|apfelsaft|orangensaft|limo|cola|bier|wein|kaffee|kakao|tee|schokolade|kekse|chips|gummibärchen|eis|kuchen|pudding|nüsse|mandeln|pizza|pommes"
            + "|windeln|feuchttücher|taschentücher|toilettenpapier|klopapier|küchenrolle|küchenpapier|waschmittel|spülmittel|weichspüler|spülmaschinentabs|müllbeutel|müllsäcke|alufolie|frischhaltefolie|backpapier|batterien|seife|shampoo|duschgel|zahnpasta|zahnbürste|zahnbürsten|deo|sonnencreme|pflaster|creme|babybrei|brei|gläschen|schnuller|hundefutter|katzenfutter|katzenstreu"
            + "|handtuch|handtücher|badehose|badeanzug|bikini|schlafanzug|unterwäsche|unterhosen|socken|strümpfe|t-shirts|hosen|hose|jacke|regenjacke|gummistiefel|sandalen|hausschuhe|mütze|sonnenhut|sonnenbrille|kuscheltier|ladekabel|reisepass|ausweis|trinkflasche|brotdose|taschenlampe|schlafsack|kissen|bettwäsche");
    /** Zu kurz, um auch als letzter Teil eines Wortes zu gelten: „Reis“ steckt in „Kreis“. */
    private static final int LONG = 5;
    private static final Set<String> TAILS = words("milch|brot|käse|wurst|saft|öl|wasser|butter|nudeln|soße|suppe|salat|papier|tücher|beutel|creme|futter|flocken|tee|mehl");
    /** Zwei Wörter, die zusammen eine Sache sind, auch wenn die Erkennung sie trennt. */
    private static final Set<String> PAIRS = words("milch reis|milch schokolade|milch brötchen|milch pulver|butter kekse|butter milch|butter brezeln|butter croissant|käse kuchen|käse brötchen|reis waffeln|reis milch|reis nudeln|apfel saft|apfel mus|apfel schorle|apfel essig|apfel kuchen|eis tee|eis würfel|eis kaffee|tee beutel|toast brot|kaffee filter|kaffee bohnen|kaffee pads|kaffee sahne|kakao pulver|tomaten mark|tomaten soße|tomaten saft|kartoffel chips|orangen saft|trauben saft|zitronen saft|honig melone|wasser melone|wasser eis|mais mehl|mais waffeln|mandeln gemahlen|wein essig|wein trauben|zucker watte|salz stangen|pizza teig|pizza käse|pudding pulver|obst salat|nudeln salat|gurke salat|fisch stäbchen|kuchen teig|schokolade kekse|sahne joghurt|paprika pulver|knoblauch pulver|zwiebel ringe|kissen bezug|creme fraîche|creme fraiche|hefe teig|bananen chips|kürbis kerne|bohnen kaffee");
    /** Steht vor einer Liste und gehört nicht dazu. */
    private static final String LEAD = "(?iu)^(?:(?:wir|ich)\\s+(?:brauchen|brauche|benötigen|benötige)(?:\\s+(?:noch|auch))?|es fehlen|es fehlt|bitte|außerdem|auch noch|dann noch|und dann|noch|we need|i need|please|also)\\s+(?=\\S)";

    private Say() {}

    private static Set<String> words(String s) {
        return new HashSet<>(Arrays.asList(s.split("\\|")));
    }

    private static int lang(String code) {
        return Math.max(0, Arrays.asList(T.CODES).indexOf(code));
    }

    // ---------------------------------------------------------------- Pausen

    /** Hängt einen Abschnitt der Erkennung an. Eine Pause mitten im Satz zählt nicht, sonst beginnt eine neue Zeile. */
    static String join(String before, String next, String lang) {
        String a = before.trim(), b = next.trim();
        if (a.isEmpty() || b.isEmpty()) return a + b;
        String[] glue = GLUE[lang(lang)];
        boolean on = b.replace('’', '\'').matches("(?isu)(?:" + glue[0] + ")(?:\\s.*|$)") || a.replace('’', '\'').matches("(?isu)(?:.*\\s)?(?:" + glue[1] + ")") || a.endsWith(",") || a.endsWith(":");
        return a + (on ? " " : "\n") + (on ? b : Team.upper(b));
    }

    /** Abschnitte, die schon jeder in einer Zeile stehen, wie sie der Browser liefert. */
    static String parts(String s, String lang) {
        String out = "";
        for (String x : s.split("\n")) out = join(out, x, lang);
        return out;
    }

    /** Für einzeilige Felder: Pausen spielen keine Rolle. */
    static String flat(String s) {
        return s.trim().replaceAll("\\s*\\n\\s*", " ");
    }

    // ---------------------------------------------------------------- Listen

    /** Waren und andere Sachen, je Zeile eine. */
    static List<String> things(String s, String lang) {
        List<String> out = new ArrayList<>();
        for (String x : Team.spoken(s, lang)) {
            for (String y : apart(x, lang)) {
                String t = y.trim(), old;
                do {
                    old = t;
                    t = t.replaceFirst(LEAD, "").trim();
                } while (!t.equals(old));
                t = t.replaceFirst("(?<=\\p{L}{2})[.]$", "");
                if (!t.isEmpty()) out.add(Team.upper(t));
            }
        }
        return out;
    }

    private static String low(String s) {
        return s.toLowerCase(Locale.ROOT).replace('’', '\'').replaceAll("[.,;:!?]+$", "");
    }

    private static List<String> apart(String s, String lang) {
        String[] w = s.trim().split("\\s+");
        Set<String> numbers = words(NUMBERS[lang(lang)]);
        List<String> out = new ArrayList<>();
        int from = 0;
        for (int i = 1; i < w.length; i++) {
            if (!cut(w, from, i, numbers, lang.equals("de"))) continue;
            out.add(String.join(" ", Arrays.copyOfRange(w, from, i)));
            from = i;
        }
        out.add(String.join(" ", Arrays.copyOfRange(w, from, w.length)));
        return out;
    }

    private static boolean number(String w, Set<String> numbers) {
        return numbers.contains(w) || w.matches("\\d{1,4}(?:[.,]\\d{1,2})?(?:x|×|g|kg|ml|l)?");
    }

    /** Ob vor dem Wort i etwas Neues beginnt. */
    private static boolean cut(String[] w, int from, int i, Set<String> numbers, boolean german) {
        String last = low(w[i - 1]), now = low(w[i]), next = i + 1 < w.length ? low(w[i + 1]) : "";
        if (number(now, numbers)) {
            // Am Ende oder vor einer Einheit ohne Sache dahinter gehört die Menge zu dem, was schon dasteht.
            if (next.isEmpty() || AFTER.contains(next) || UNITS.contains(next) && i + 2 >= w.length) return false;
            // „noch zwei“ und „mal drei“ sind keine eigene Sache, „zwei halbe“ auch nicht.
            if (BEFORE.contains(last) || number(last, numbers) || UNITS.contains(last) && i - from < 3) return false;
            return true;
        }
        // „Windeln Größe 4 Feuchttücher“
        if (german && i - from >= 3 && last.matches("\\d{1,3}") && SIZES.contains(low(w[i - 2])) && Character.isUpperCase(w[i].charAt(0)) && !UNITS.contains(now)) return true;
        if (!german || !good(last)) return false;
        if (PAIRS.contains(last + " " + now) || UNITS.contains(now) || SIZES.contains(now)) return false;
        if (Character.isUpperCase(w[i].charAt(0))) return true;
        // „Milch frische Eier“: Das Eigenschaftswort gehört zur nächsten Sache. „Joghurt mit Erdbeeren“ und „Tomaten passiert“ bleiben ganz.
        return !next.isEmpty() && Character.isUpperCase(w[i + 1].charAt(0)) && now.matches("\\p{L}{3,}(?:e|en|es|er)") && !now.matches(GLUE[0][1]) && !now.matches(GLUE[0][0]);
    }

    private static boolean good(String w) {
        if (GOODS.contains(w)) return true;
        for (String t : TAILS) if (w.endsWith(t) && w.length() >= t.length() + 3) return true;
        for (String t : GOODS) if (t.length() > LONG && w.endsWith(t) && w.length() >= t.length() + 3) return true;
        return false;
    }
}
