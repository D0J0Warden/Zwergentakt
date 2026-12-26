package app.zwergentakt;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** Welche automatischen Sicherungen alt genug zum Löschen sind. Je Datei steht in der Liste „Adresse Datum“, die neueste zuletzt. */
final class BackupAge {
    static final int[] DAYS = {7, 14, 21, 30};
    /** So viele bleiben immer, auch wenn die App lange nicht benutzt wurde. */
    private static final int LEAST = 3;

    private BackupAge() {}

    static String entry(String uri, LocalDate day) {
        return uri + " " + day;
    }

    static String uri(String entry) {
        int i = entry.indexOf(' ');
        return i < 0 ? entry : entry.substring(0, i);
    }

    /** Einträge aus Versionen vor 3.3 haben kein Datum. Damals gab es höchstens eine Datei am Tag, also zählt die Reihenfolge. */
    static List<String> dated(List<String> files, LocalDate today) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < files.size(); i++) l.add(day(files.get(i)) == null ? entry(uri(files.get(i)), today.minusDays(files.size() - 1 - i)) : files.get(i));
        return l;
    }

    /** Was gelöscht werden darf. files hat überall ein Datum. */
    static List<String> old(List<String> files, LocalDate today, int days) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < files.size() - LEAST; i++) if (day(files.get(i)).isBefore(today.minusDays(days - 1))) l.add(files.get(i));
        return l;
    }

    private static LocalDate day(String entry) {
        int i = entry.indexOf(' ');
        try {
            return i < 0 ? null : LocalDate.parse(entry.substring(i + 1));
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
