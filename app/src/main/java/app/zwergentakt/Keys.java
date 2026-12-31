package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Die Schlüssel auf diesem Handy: Einladungscodes der gemeinsamen Profile und das freiwillige Passwort für Sicherungen.
 * Das Passwort selbst wird nie gespeichert, nur der daraus berechnete Schlüssel für die automatische Sicherung.
 * Zum Passwort gehört ein Wiederherstellungscode, der dieselben Sicherungen öffnet, ähnlich der PUK einer SIM-Karte.
 */
final class Keys {
    private Keys() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("vault", Context.MODE_PRIVATE);
    }

    static boolean password(Context c) {
        return !prefs(c).getString("key", "").isEmpty();
    }

    static void password(Context c, Vault.Lock l) {
        SharedPreferences.Editor e = prefs(c).edit().putBoolean("asked", true);
        if (l == null) e.remove("key").remove("salt").remove("rounds").remove("recovery").remove("kept");
        else e.putString("key", Vault.text(l.key)).putString("salt", Vault.text(l.salt)).putInt("rounds", l.rounds);
        e.apply();
        if (l != null && recovery(c).isEmpty()) newRecovery(c);
    }

    /** Leer ohne Passwort und bei Passwörtern aus Version 3.2, bis der Code zum ersten Mal angezeigt wird. */
    static String recovery(Context c) {
        return prefs(c).getString("recovery", "");
    }

    /** Frühere Codes bleiben gemerkt, sie öffnen weiter die Sicherungen von damals. */
    static void newRecovery(Context c) {
        String code = Vault.newCode();
        prefs(c).edit().putString("recovery", code).remove("kept").apply();
        remember(c, code);
    }

    /** Ob der Wiederherstellungscode nach eigener Angabe außerhalb der App abgelegt ist. */
    static boolean kept(Context c) {
        return prefs(c).getBoolean("kept", false);
    }

    static void kept(Context c, boolean on) {
        prefs(c).edit().putBoolean("kept", on).apply();
    }

    private static Vault.Lock lock(Context c) {
        SharedPreferences p = prefs(c);
        if (!password(c)) return null;
        return new Vault.Lock(Vault.PASSWORD, Base64.getDecoder().decode(p.getString("salt", "")), p.getInt("rounds", 0), Base64.getDecoder().decode(p.getString("key", "")));
    }

    /** Ob die Frage nach einem Passwort schon beantwortet ist. */
    static boolean asked(Context c) {
        return prefs(c).getBoolean("asked", false) || password(c) || invited(c);
    }

    static void noPassword(Context c) {
        prefs(c).edit().putBoolean("asked", true).apply();
    }

    /** Merkt sich auch frühere Codes, damit sich ältere Sicherungen auf diesem Handy ohne Nachfrage öffnen. */
    static void remember(Context c, String code) {
        Set<String> all = new LinkedHashSet<>(prefs(c).getStringSet("codes", new LinkedHashSet<>()));
        all.add(code);
        prefs(c).edit().putStringSet("codes", all).apply();
    }

    /** Alle Codes, die dieses Handy kennt. */
    static Set<String> known(Context c) {
        Set<String> all = new LinkedHashSet<>(codes(c));
        all.addAll(prefs(c).getStringSet("codes", new LinkedHashSet<>()));
        return all;
    }

    /** Ohne Passwort öffnet jeder der verschiedenen Einladungscodes die Sicherung mit allen Kindern. */
    static boolean mixed(Context c) {
        return !password(c) && codes(c).size() > 1;
    }

    private static List<String> codes(Context c) {
        Set<String> l = new LinkedHashSet<>();
        // Das Team einer Organisation soll die eigene Sicherung nicht öffnen können.
        for (int f : Sync.active(c)) if (!Homes.org(c, f) && !Sync.code(c, f).isEmpty() && !Sync.locked(c, f)) l.add(Sync.code(c, f));
        return new ArrayList<>(l);
    }

    /** Sicherungen öffnet dann der Einladungscode statt eines Passworts. */
    static boolean invited(Context c) {
        return !codes(c).isEmpty();
    }

    /** Ein Passwort geht vor. Ohne Passwort zählt der Einladungscode, ohne beides bleibt die Sicherung für jede App lesbar. */
    private static List<Vault.Lock> locks(Context c, List<String> codes) {
        List<Vault.Lock> l = new ArrayList<>();
        if (password(c)) {
            // Dieselbe Art Schloss wie bei der Einladung, damit auch Version 3.2 den Code annimmt. Steht vorn, weil es schneller geprüft ist.
            if (!recovery(c).isEmpty()) l.add(Vault.code(recovery(c)));
            l.add(lock(c));
        } else for (String code : codes) l.add(Vault.code(code));
        if (l.isEmpty()) l.add(Vault.open());
        return l;
    }

    static String seal(Context c, String backup) {
        return Zwergenfile.seal(Store.APP, password(c) ? backup : Place.closed(backup), locks(c, codes(c)));
    }

    /** Sicherung mit nur einem Kind: Codes anderer Kinder öffnen sie nicht. */
    static String seal(Context c, String backup, int child) {
        List<String> codes = new ArrayList<>();
        for (int f : Homes.of(c, child)) if (!Sync.code(c, f).isEmpty() && !Sync.locked(c, f)) codes.add(Sync.code(c, f));
        return Zwergenfile.seal(Store.APP, backup, locks(c, codes));
    }

    static String open(Context c, String text) throws org.json.JSONException, Vault.Locked {
        return Vault.open(text, known(c), lock(c));
    }
}
