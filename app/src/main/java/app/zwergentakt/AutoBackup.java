package app.zwergentakt;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.OutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Schreibt beim Benutzen der App einmal am Tag eine Sicherung in einen gewählten Ordner und löscht eigene ältere nach der gewählten Zeit. */
final class AutoBackup {
    private static final int FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;

    private AutoBackup() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("backup", Context.MODE_PRIVATE);
    }

    static boolean active(Context c) {
        return !prefs(c).getString("folder", "").isEmpty();
    }

    static String state(Context c) {
        if (!active(c)) return T.t("Einmal am Tag in einen Ordner deiner Wahl, bleibt auch beim Löschen der App erhalten");
        if (prefs(c).getBoolean("failed", false)) return T.t("Die letzte Sicherung ist fehlgeschlagen. Bitte wähle den Ordner neu.");
        String last = prefs(c).getString("last", "");
        return last.isEmpty() ? T.t("Eingeschaltet") : T.t("Zuletzt am {0}. Sicherungen bleiben {1} Tage erhalten.", LocalDate.parse(last).format(T.date("d.M.yyyy")), days(c));
    }

    /** Tag der letzten Sicherung, automatisch oder von Hand, als epochDay, 0 = noch keine. */
    static long saved(Context c) {
        String last = prefs(c).getString("last", "");
        // Vor Version 3.8.1 stand der Tag nur hier.
        return Math.max(prefs(c).getLong("saved", 0), last.isEmpty() || !active(c) ? 0 : LocalDate.parse(last).toEpochDay());
    }

    static void savedByHand(Context c) {
        prefs(c).edit().putLong("saved", LocalDate.now().toEpochDay()).apply();
    }

    /** So viele Tage bleiben Sicherungen erhalten. */
    static int days(Context c) {
        return prefs(c).getInt("days", BackupAge.DAYS[0]);
    }

    static void days(Context c, int days) {
        prefs(c).edit().putInt("days", days).apply();
    }

    static void start(Context c, Uri folder, Store store) {
        c.getContentResolver().takePersistableUriPermission(folder, FLAGS);
        prefs(c).edit().putString("folder", folder.toString()).remove("last").remove("files").remove("failed").apply();
        run(c, store);
    }

    static void stop(Context c) {
        String folder = prefs(c).getString("folder", "");
        // Schon gespeicherte Sicherungen bleiben im Ordner liegen.
        prefs(c).edit().clear().putInt("days", days(c)).putLong("saved", saved(c)).apply();
        try {
            c.getContentResolver().releasePersistableUriPermission(Uri.parse(folder), FLAGS);
        } catch (SecurityException ignored) {
            // Das Recht war schon entzogen.
        }
    }

    /** Sichert gleich noch einmal, etwa mit einem neuen Passwort. */
    static void again(Context c, Store store) {
        prefs(c).edit().remove("last").apply();
        run(c, store);
    }

    static void run(Context context, Store store) {
        Context c = context.getApplicationContext();
        SharedPreferences p = prefs(c);
        String today = LocalDate.now().toString();
        // Ohne die Rolle Eltern ruht sie, der Ordner bleibt gemerkt.
        if (!active(c) || !Children.saves(c) || today.equals(p.getString("last", "")) || store.sleeps.isEmpty() && store.events.isEmpty() && !Children.several(c)) return;
        String text = Keys.seal(c, Children.backup(c));
        // Sofort merken, damit nicht zwei Läufe zugleich schreiben.
        p.edit().putString("last", today).apply();
        new Thread(() -> {
            try {
                ContentResolver r = c.getContentResolver();
                Uri tree = Uri.parse(p.getString("folder", ""));
                Uri dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
                Uri file = DocumentsContract.createDocument(r, dir, Zwergenfile.TYPE, "Zwergentakt " + today + Zwergenfile.END);
                try (OutputStream out = r.openOutputStream(file, "wt")) {
                    out.write(Zwergenfile.bytes(text));
                }
                String old = p.getString("files", "");
                List<String> files = new ArrayList<>(old.isEmpty() ? new ArrayList<>() : Arrays.asList(old.split("\n")));
                files.add(BackupAge.entry(file.toString(), LocalDate.parse(today)));
                files = BackupAge.dated(files, LocalDate.parse(today));
                for (String x : BackupAge.old(files, LocalDate.parse(today), days(c))) {
                    try {
                        DocumentsContract.deleteDocument(r, Uri.parse(BackupAge.uri(x)));
                    } catch (java.io.IOException | RuntimeException ignored) {
                        // Schon von Hand gelöscht.
                    }
                    files.remove(x);
                }
                p.edit().putString("files", String.join("\n", files)).putLong("saved", LocalDate.parse(today).toEpochDay()).remove("failed").apply();
            } catch (java.io.IOException | RuntimeException e) {
                p.edit().putBoolean("failed", true).remove("last").apply();
            }
        }).start();
    }
}
