package app.zwergentakt;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/** Kleine Bilder zu Einträgen: ein Emoji in einem weichen, farbigen Kreis. Sie schmücken nur und werden nicht vorgelesen. */
final class Look {
    static final int CORAL = 0x40FF9B7A, MINT = 0x403DB5A0, SKY = 0x405AA9FF, SUN = 0x40FFD166, LILAC = 0x40B79CFF;
    private static final Map<String, Object[]> ALL = new HashMap<>();

    private static void put(int color, String... pairs) {
        for (int i = 0; i < pairs.length; i += 2) ALL.put(pairs[i], new Object[] {pairs[i + 1], color});
    }

    static {
        put(CORAL, "Flasche", "🍼", "Trinken", "🍼", "Stillen", "🤱", "Essen", "🥣", "Beikost-Liste", "🥕", "Baby weint", "🤗", "Weinen", "🤗", "Familie", "👨‍👩‍👧", "Album", "📷",
                "Familie gemeinsam", "👨‍👩‍👧", "Kita und Betreuung", "🧸", "Familie und Elternsperre", "👨‍👩‍👧", "Hilfe und Tipps", "💡", "Stimmung", "😊", "Beikost", "🥣", "Krankheit", "🤒", "Temperatur", "🌡️");
        put(SKY, "Windel", "🧷", "Windel nass", "💧", "Windel voll", "💩", "Sicherung speichern", "💾", "Sicherung einlesen", "📂", "Automatische Sicherung", "🔄", "Daten und Sicherung", "💾",
                "Fotos und Sprachnotizen speichern", "🖼️", "Als Tabelle exportieren (CSV)", "📊", "Kachel in den Schnelleinstellungen", "📱", "Smartwatch", "⌚", "Widget auf den Startbildschirm", "📱", "App-Symbol auf den Startbildschirm", "📱",
                "Gemeinsames Profil", "🔗", "Passwort für Sicherungen", "🔑", "Wiederherstellungscode", "🛟", "Elternsperre", "🔒", "Arbeitsmodus", "💼", "Scannen", "🔍");
        put(MINT, "Termine und Gesundheit", "📅", "Haushalt und Alltag", "🧺", "Termine und U-Untersuchungen", Edition.medical ? "🩺" : "📅", "Impfkalender", "💉", "Impfausweis", "📒", "Zahnkalender", "🦷", "Wachstumskurven", "📏", "Bericht für die Kinderarztpraxis", "📋", "Vorrat und Inventar", "🧺", "Favoritenleiste", "⭐", "Einstellungen", "⚙️", "Menüs anpassen", "🎛️", "Medikament", "💊", "Größe", "📏", "Gewicht", "📏", "Kopfumfang", "📏", "Zahn", "🦷", "Meilenstein", "🎉",
                "Über die App", "💛", "Bedienung und Sprache", "👆", "Was ihr seht", "👁️", "Quellen", "📚", "Tipps", "💡", "Für Oma und Opa", "👵", "Zeit für mich", "🛋️", "Tipp des Tages", "💡", "Mehr eintragen", "✏️", "Notiz", "🎙️", "Hinweise", "🔔", "Ablauf", "🕒");
        put(LILAC, "Musik und Geräusche", "🎵", "Musik", "🎵", "Musik für die Toniebox", "🎶", "Abendritual", "🛁", "Nachtdienst", "🦉", "Nachtmodus", "🦉", "Nachtmodus anpassen", "🎛️", "Nacht und Sticker", "🦉", "NFC-Sticker", "🏷️",
                "Schläfchen", "🧸", "Nachtschlaf", "💤", "Nacht", "💤", "Kind und Schlaf", "👶", "Spielen und Rituale", "🎨", "Welche Bereiche braucht ihr?", "🧭", "Was möchtet ihr festhalten?", "✏️");
        put(CORAL, "Gibt es einen Haken?", "🤔", "Die ersten Wochen", "🐣", "Hebamme", "🤲", "Infos zu Krankheit und Unfall", "📖", "Guide", "👋", "Neu in Zwergentakt", "📣", "Idee senden", "💡", "Wunschliste", "🎁", AboutPage.NAME, "💝", "Geschenkliste", "🛍️", "Wieso kostet die App nichts?", "💛", "Fragen und Antworten", "💬", "Datenschutzerklärung", "🔐", "Nur eine Unterstützung", "🤍", "Notfallkarte", "🆘", "Kita", "🧸", "Aufgaben und Sterne", "⭐", "Schule und Taschengeld", "🎒");
        put(SKY, "Abpumpen", "🍼", "Töpfchen", "🚽", "Hausaufgaben und Arbeiten", "📝", "Medienzeit", "📺", "Klassenarbeiten und Prüfungen", "🎓", "Schulferien", "🏖️", Feast.NAME, "🎉", "Elternabende und Fristen", "🗓️");
        put(SUN, "Beta-Module", "🧪", "Weitere Bereiche", "🗂️", "App anpassen", "🎛️", "Mehr entdecken", "🔎", "Familienpinnwand", "📌", "Speiseplan", "🍝", DinnerPage.NAME, "🍲", BinPage.NAME, "🗑️");
        put(MINT, "Aufgabenverteilung", "🧹");
        put(SKY, "Alle Termine", "🗓️", "Einträge durchsuchen", "🔎", "Papierkorb", "🗑️", "Reise-Packlisten", "🧳", "Budgetplaner", "💶", "Kaufratgeber", "🧐", "Energiesparen", "🔋", "Notschalter", "🧯", "Lesbare Kopie (JSON)", "🧾", "YouTube-Konto trennen", "🔌", "Lizenzen", "📄", Film.TITLE, "🎬");
        put(CORAL, "Einladung annehmen", "💌", Place.FAMILY, "📲");
        put(MINT, Place.NAME, "🏫", ShieldPage.NAME, "🛡️", LimitsPage.NAME, "🚦");
        put(LILAC, "Morgens wach gegen", "🌞", "Gewünschte Schlafenszeit", "🛏️", "Leicht- und Tiefschlaf schätzen", "😴", "Kurze Fragen zum Schlaf", "❓", "Sprache", "🌍", "Schriftgröße", "🔠",
                "App-Sperre", "🔐", "Aufnahmen mitschreiben", "📝", "Bei Stille aufhören", "🤫", "Mahlzeiten und Windeln eintragen", "🍼", "Wochenrückblick am Sonntag", "🗓️");
        put(LILAC, "Abstimmungen", "🗳️", "Einkaufslisten", "🛒", "Rollen", "👥");
        put(MINT, "Eigene Kacheln", "🧩", "To-do-Liste", "✅", "Stundenplan", "🎒", "Hobbys", "⚽", "Taschengeld", "💰");
        put(LILAC, "Wörter und Sprüche", "💬", "Bildkarten", "🖼️", "Sanduhr", "⏳");
        put(SUN, "Nachtlicht", "💡", "Licht", "💡", "Aufwachen", "🌞", "Zeitumstellung und Reise", "✈️", "Übergabe", "🤝", "Babysitter-Ansicht", "🧑‍🍼", "Betreuung", "🧸", "Benachrichtigungen", "🔔", "Benachrichtigungen und Erinnerungen", "🔔", "Handy und Geräte", "📱", "Feste und Andenken", "📷", "Wochenrückblick", "🗓️", "Kinder", "🧒", "Rückmeldung zum Testen", "💌");
    }

    private Look() {}

    /** Ein Emoji im Kreis für Zeilen, die keinen eigenen Menüpunkt haben. Dasselbe Emoji bekommt immer dieselbe Farbe. */
    static View sign(Context c, String emoji, int dp) {
        int[] colors = {CORAL, MINT, SKY, SUN, LILAC};
        return circle(c, emoji, colors[emoji.codePointAt(0) % colors.length], dp);
    }

    /** Überschrift einer Einstellung mit kleinem Bild davor. */
    static LinearLayout heading(Context c, String emoji, String text) {
        LinearLayout row = Ui.row(c);
        lead(row, sign(c, emoji, 32));
        row.addView(Ui.text(c, text, 16, Ui.TEXT), Ui.share(c, 0));
        return row;
    }

    /** Das Emoji mit Abstand vor einem Knopftext, leer ohne passendes Bild. */
    static String mark(String name) {
        Object[] o = ALL.get(name);
        return o == null || !drawable((String) o[0]) ? "" : o[0] + "  ";
    }

    /** Ältere Handys kennen neuere Emojis nicht und zeigten nur ein leeres Kästchen. */
    static boolean drawable(String emoji) {
        return new android.graphics.Paint().hasGlyph(emoji);
    }

    /** null, wenn es kein passendes Bild gibt. Der deutsche Name ist der Schlüssel. */
    static View badge(Context c, String name, int dp) {
        Object[] o = ALL.get(name);
        // Überall, wo die App zuhört, steht dasselbe farbige Mikrofon.
        if (o != null && o[0].equals("🎙️")) return mic(c, dp);
        return o == null ? null : circle(c, (String) o[0], (Integer) o[1], dp);
    }

    /** Bild zu einem Eintrag im Tagebuch. */
    static View badge(Context c, Event e) {
        if (Done.is(e)) return badge(c, Done.job(e) ? "Aufgabenverteilung" : "To-do-Liste", 36);
        if (Calm.is(e)) return badge(c, "Weinen", 36);
        if (Tile.is(e)) return circle(c, Tile.emoji(e), SUN, 36);
        switch (e.type) {
            case Event.BOTTLE:
                return badge(c, "Flasche", 36);
            case Event.NURSING:
                return badge(c, "Stillen", 36);
            case Event.FOOD:
                return badge(c, "Essen", 36);
            case Event.DIAPER:
                return badge(c, "Windel", 36);
            case Event.TOOTH:
                return badge(c, "Zahnkalender", 36);
            case Event.WEIGHT:
            case Event.HEIGHT:
            case Event.HEAD:
                return badge(c, "Wachstumskurven", 36);
            case Event.TEMPERATURE:
                return circle(c, "🌡️", CORAL, 36);
            case Event.MEDICINE:
                return circle(c, "💊", MINT, 36);
            case Event.SICK:
                return circle(c, "🤒", CORAL, 36);
            case Event.MILESTONE:
                return circle(c, "🎉", SUN, 36);
            default:
                return circle(c, "✏️", SKY, 36);
        }
    }

    /** Bild einer eigenen Kachel. */
    static View badge(Context c, Thing tile) {
        return circle(c, Tile.emoji(tile), SUN, 36);
    }

    private static View mic(Context c, int dp) {
        ImageView v = new ImageView(c);
        v.setImageResource(R.drawable.ic_mic);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int pad = Ui.dp(c, dp * 0.2f);
        v.setPadding(pad, pad, pad, pad);
        v.setImageTintList(android.content.res.ColorStateList.valueOf(Ui.ON_ACCENT));
        v.setBackground(Ui.box(c, Ui.ACCENT, dp / 2f));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(c, dp), Ui.dp(c, dp));
        p.setMarginEnd(Ui.dp(c, 12));
        v.setLayoutParams(p);
        return v;
    }

    static View circle(Context c, String emoji, int color, int dp) {
        if (!drawable(emoji)) return null;
        TextView v = new TextView(c);
        v.setText(emoji);
        // In dp statt sp: Der Kreis wächst nicht mit der Schriftgröße mit.
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, dp * 0.5f);
        v.setTextColor(0xFFFFFFFF);
        v.setGravity(Gravity.CENTER);
        v.setIncludeFontPadding(false);
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        d.setColor(color);
        v.setBackground(d);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(c, dp), Ui.dp(c, dp));
        p.setMarginEnd(Ui.dp(c, 12));
        v.setLayoutParams(p);
        return v;
    }

    /** Setzt das Bild vor den Inhalt einer Zeile. */
    static void lead(LinearLayout row, View badge) {
        if (badge != null) row.addView(badge, 0);
    }

    /** Das Babygesicht, mit offenen oder geschlossenen Augen. */
    static ImageView baby(Context c, boolean asleep) {
        ImageView i = new ImageView(c);
        i.setImageResource(asleep ? R.drawable.baby_asleep : R.drawable.baby_awake);
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return i;
    }
}
