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
        if (l == null) e.remove("key").remove("salt").remove("rounds");
        else e.putString("key", Vault.text(l.key)).putString("salt", Vault.text(l.salt)).putInt("rounds", l.rounds);
        e.apply();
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

    private static List<String> codes(Context c) {
        List<String> l = new ArrayList<>();
        for (int id : Children.ids(c)) if (!Sync.code(c, id).isEmpty() && !Sync.locked(c, id)) l.add(Sync.code(c, id));
        return l;
    }

    /** Sicherungen öffnet dann der Einladungscode statt eines Passworts. */
    static boolean invited(Context c) {
        return !codes(c).isEmpty();
    }

    /** Ein Passwort geht vor. Ohne Passwort zählt der Einladungscode, ohne beides bleibt die Sicherung für jede App lesbar. */
    private static List<Vault.Lock> locks(Context c) {
        List<Vault.Lock> l = new ArrayList<>();
        if (password(c)) l.add(lock(c));
        else for (String code : codes(c)) l.add(Vault.code(code));
        if (l.isEmpty()) l.add(Vault.open());
        return l;
    }

    static String seal(Context c, String backup) {
        return Vault.seal(Store.APP, backup, locks(c));
    }

    static String open(Context c, String text) throws org.json.JSONException, Vault.Locked {
        Set<String> all = new LinkedHashSet<>(codes(c));
        all.addAll(prefs(c).getStringSet("codes", new LinkedHashSet<>()));
        return Vault.open(text, all, lock(c));
    }
}
