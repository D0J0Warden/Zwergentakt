package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ein Rezept aus einer fremden Seite oder aus kopiertem Text. Übernommen werden nur Name, Personen und Zutaten.
 * Anleitung und Bilder gehören der Seite, dorthin führt der Link.
 */
final class WebRecipe {
    private static final int ROWS = 80, LONG = 120, DEEP = 12;
    private static final Pattern LINK = Pattern.compile("https?://[^\\s<>\"„“]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATA = Pattern.compile("<script[^>]{0,200}application/ld\\+json[^>]{0,200}>(.*?)</script", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern OLD = Pattern.compile("itemprop=[\"']?(?:recipeIngredient|ingredients)[\"']?[^>]{0,300}>(.*?)</(?:li|p|tr|div|span)>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern TITLE = Pattern.compile("<title[^>]{0,200}>(.*?)</title", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final String[] GOODS = {"zutaten", "ingredients", "ingrédients", "ingredientes", "ingredienti", "ingrediënten", "składniki", "suroviny", "ингредиенты", "інгредієнти", "malzemeler", "المكونات", "المقادير"};
    private static final String[] STEPS = {"zubereitung", "anleitung", "arbeitsschritte", "schritt 1", "so geht", "und so geht", "nährwerte", "instructions", "directions", "method", "preparation", "préparation", "preparación", "elaboración", "preparazione", "procedimento", "preparação", "modo de", "bereiding", "przygotowanie", "sposób", "postup", "приготовление", "приготування", "hazırlanışı", "yapılışı", "طريقة"};
    private static final Pattern PEOPLE = Pattern.compile("(?:^|\\D)(\\d{1,2})\\s*(?:portion|person|serving|people|personne|persona|porcion|porzion|pessoa|porç|porc|osob|os[oó]b|порц|чел|люд|kişi|أشخاص)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern BARE = Pattern.compile("[\\d.,/½¼¾⅓⅔\\s-]+(?:g|kg|mg|ml|cl|dl|l|el|tl|prise|prisen|stück|stk\\.?|bund|dose|dosen|becher|pck\\.?|päckchen|packung|zehe|zehen|scheiben?|tbsp|tsp|cups?|oz|lb)?", Pattern.CASE_INSENSITIVE);

    String name = "", link = "";
    int people;
    final List<String> goods = new ArrayList<>();

    private WebRecipe() {}

    /** Der erste Link in einem Text, immer als https, oder leer. */
    static String link(String text) {
        Matcher m = LINK.matcher(text == null ? "" : text);
        if (!m.find()) return "";
        String s = m.group().replaceFirst("[.,;:!?)\\]]+$", "");
        return "https://" + s.substring(s.indexOf("://") + 3);
    }

    /** Nur öffentliche Seiten, keine Geräte im eigenen Netz. */
    static boolean open(String link) {
        Matcher m = Pattern.compile("https://([^/?#]+).*").matcher(link);
        if (!m.matches()) return false;
        String host = m.group(1).toLowerCase(java.util.Locale.ROOT);
        return host.matches("[^@:\\[\\]]+\\.[^@:\\[\\].\\d][^@:\\[\\].]*") && !host.matches(".*\\.(local|lan|home|internal|localhost|box)");
    }

    /** Aus dem Quelltext einer Seite. Ohne Zutaten ist goods leer. */
    static WebRecipe page(String html, String link) {
        WebRecipe r = new WebRecipe();
        r.link = link;
        Matcher m = DATA.matcher(html);
        while (r.goods.isEmpty() && m.find()) {
            try {
                JSONObject o = find(new JSONTokener(m.group(1).trim()).nextValue(), 0);
                // Was hinter einer Anmeldung oder Bezahlschranke liegt, bleibt dort.
                if (o != null && locked(o)) return r;
                if (o != null) r.take(o);
            } catch (JSONException e) {
                // Manche Seiten haben fehlerhafte Angaben, dann zählt der nächste Block.
            }
        }
        if (r.goods.isEmpty()) {
            m = OLD.matcher(html);
            while (m.find()) r.add(plain(m.group(1)));
        }
        if (r.goods.isEmpty()) {
            WebRecipe t = text(html.replaceAll("(?is)<(script|style|noscript|svg)\\b.*?</\\1>", " ").replaceAll("(?i)</?(br|li|p|div|tr|h\\d|section|ul|ol|table)\\b[^>]*>", "\n").replaceAll("<[^>]*>", " "), link);
            r.goods.addAll(t.goods);
            r.people = t.people;
        }
        if (r.name.isEmpty() && (m = TITLE.matcher(html)).find()) r.name = cut(plain(m.group(1)).split(" [|–—-] ")[0]);
        return r;
    }

    /** Aus kopiertem Text: was unter „Zutaten“ steht, sonst alle Zeilen mit Mengen. */
    static WebRecipe text(String text, String link) {
        WebRecipe r = new WebRecipe();
        r.link = link;
        List<String> rows = new ArrayList<>();
        for (String s : text.split("\n")) if (!(s = plain(s)).isEmpty()) rows.add(s);
        int from = -1;
        for (int i = 0; i < rows.size() && from < 0; i++) if (starts(rows.get(i), GOODS) && rows.get(i).length() < 60) from = i;
        Matcher m = PEOPLE.matcher(text);
        if (m.find()) r.people = people(m.group(1));
        if (from > 0 && from < 6 && LINK.matcher(rows.get(0)).find() == false) r.name = cut(rows.get(0));
        String open = "";
        for (int i = from + 1; i < rows.size(); i++) {
            String s = rows.get(i);
            if (from >= 0 && starts(s, STEPS)) break;
            if (LINK.matcher(s).find() || PEOPLE.matcher(s).find() && s.length() < 30) continue;
            // In Tabellen stehen Menge und Zutat oft in zwei Zeilen.
            if (BARE.matcher(s).matches()) {
                open = s;
                continue;
            }
            if (!open.isEmpty()) s = open + " " + s;
            open = "";
            if (from >= 0 || (double) Recipe.split(s)[0] > 0) r.add(s);
        }
        return r;
    }

    /** Was im Feld „Zubereitung“ steht: nur, woher das Rezept kommt. */
    String source() {
        return link.isEmpty() ? "" : T.t("Quelle: {0}", link);
    }

    private static boolean locked(JSONObject o) {
        String free = o.optString("isAccessibleForFree").toLowerCase(java.util.Locale.ROOT);
        return free.equals("false") || free.endsWith("/false");
    }

    private void take(JSONObject o) {
        name = cut(plain(o.optString("name")));
        Object n = o.opt("recipeYield");
        if (n instanceof JSONArray) n = ((JSONArray) n).opt(0);
        Matcher m = Pattern.compile("\\d{1,3}").matcher(n == null ? "" : n.toString());
        if (m.find()) people = people(m.group());
        Object l = o.has("recipeIngredient") ? o.opt("recipeIngredient") : o.opt("ingredients");
        if (l instanceof JSONArray) for (int i = 0; i < ((JSONArray) l).length(); i++) add(plain(((JSONArray) l).optString(i)));
        else if (l instanceof String) for (String s : ((String) l).split("\n")) add(plain(s));
    }

    private void add(String s) {
        s = cut(s);
        if (!s.isEmpty() && goods.size() < ROWS && !goods.contains(s)) goods.add(s);
    }

    private static JSONObject find(Object x, int deep) {
        if (deep > DEEP) return null;
        if (x instanceof JSONArray) {
            for (int i = 0; i < ((JSONArray) x).length(); i++) {
                JSONObject o = find(((JSONArray) x).opt(i), deep + 1);
                if (o != null) return o;
            }
        } else if (x instanceof JSONObject) {
            JSONObject o = (JSONObject) x;
            Object type = o.opt("@type");
            if (type != null && type.toString().matches("(?s)(?:.*\\W)?Recipe(?:\\W.*)?")) return o;
            for (String k : new String[] {"@graph", "mainEntity", "mainEntityOfPage", "itemListElement"}) {
                JSONObject in = find(o.opt(k), deep + 1);
                if (in != null) return in;
            }
        }
        return null;
    }

    private static int people(String n) {
        int p = Integer.parseInt(n);
        return p < 1 || p > Recipe.MOST ? 0 : p;
    }

    private static boolean starts(String s, String[] words) {
        String t = s.toLowerCase(java.util.Locale.ROOT);
        for (String w : words) if (t.startsWith(w)) return true;
        return false;
    }

    private static String cut(String s) {
        return s.length() > LONG ? s.substring(0, LONG).trim() : s;
    }

    /** Ohne Auszeichnung, Sonderzeichen ausgeschrieben, Aufzählungszeichen weg. */
    static String plain(String s) {
        s = s.replaceAll("<[^>]*>", " ");
        Matcher m = Pattern.compile("&(#x?[0-9a-fA-F]{1,6}|[a-zA-Z]{2,8}\\d{0,2});").matcher(s);
        StringBuilder b = new StringBuilder();
        int at = 0;
        while (m.find()) {
            b.append(s, at, m.start()).append(sign(m.group(1), m.group()));
            at = m.end();
        }
        s = b.append(s.substring(at)).toString();
        return s.replaceAll("[\\s\\u00a0\\u2000-\\u200f\\u202f\\u2060\\ufeff]+", " ").replaceFirst("^[ •·▪▢□☐●○*–-]+(?=\\D|\\d)", "").trim();
    }

    private static String sign(String name, String all) {
        if (name.startsWith("#")) {
            try {
                int c = name.charAt(1) == 'x' || name.charAt(1) == 'X' ? Integer.parseInt(name.substring(2), 16) : Integer.parseInt(name.substring(1));
                return c < 32 || c > 0x10ffff || c >= 0xd800 && c < 0xe000 ? " " : new String(Character.toChars(c));
            } catch (NumberFormatException e) {
                return all;
            }
        }
        String[] known = {"amp", "&", "lt", "<", "gt", ">", "quot", "\"", "apos", "'", "nbsp", " ", "auml", "ä", "ouml", "ö", "uuml", "ü", "Auml", "Ä", "Ouml", "Ö", "Uuml", "Ü", "szlig", "ß", "eacute", "é", "egrave", "è", "agrave", "à", "ccedil", "ç", "ntilde", "ñ", "frac12", "½", "frac14", "¼", "frac34", "¾", "ndash", "–", "mdash", "–", "deg", "°"};
        for (int i = 0; i < known.length; i += 2) if (known[i].equals(name)) return known[i + 1];
        return all;
    }
}
