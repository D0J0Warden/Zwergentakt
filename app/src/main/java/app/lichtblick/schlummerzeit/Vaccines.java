package app.lichtblick.schlummerzeit;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Impfungen bis zum Schulalter nach dem Impfkalender 2026 der STIKO. Gerechnet wird immer ab dem Geburtstag. */
final class Vaccines {
    static final String URL = "https://shop.bioeg.de/pdf/11128029.pdf";

    static final class Dose {
        /** Kennung in den gespeicherten Daten, bleibt fest. */
        final String key;
        final String name, note;
        final LocalDate from;
        /** Danach nur noch nach Rücksprache mit der Praxis, null = ohne Grenze. */
        LocalDate until;

        Dose(String key, String name, String note, LocalDate from) {
            this.key = key;
            this.name = name;
            this.note = note;
            this.from = from;
        }
    }

    private Vaccines() {}

    static List<Dose> of(SleepMath.Settings s) {
        LocalDate b = LocalDate.ofEpochDay(s.birthDay);
        boolean early = SleepMath.early(s);
        List<Dose> l = new ArrayList<>();
        // Geboren von April bis September: im Herbst vor der ersten RSV-Saison, sonst gleich nach der Geburt.
        boolean summer = b.getMonthValue() >= 4 && b.getMonthValue() <= 9;
        l.add(new Dose("I-rsv", "RSV-Schutz", summer ? "Einmal, von September bis November" : "Einmal, möglichst bald nach der Geburt, etwa zur U2",
                summer ? LocalDate.of(b.getYear(), 9, 1) : b));
        String gap = "Mindestens 4 Wochen Abstand";
        l.add(new Dose("I-rota1", "Rotaviren, 1. Dosis", "Schluckimpfung, nur in den ersten Lebensmonaten", b.plusWeeks(6)));
        l.add(new Dose("I-rota2", "Rotaviren, 2. Dosis", gap, b.plusWeeks(10)));
        l.add(new Dose("I-rota3", "Rotaviren, 3. Dosis", gap + ". Je nach Impfstoff nicht nötig", b.plusWeeks(14)));
        String six = "Sechsfach (Tetanus, Diphtherie, Keuchhusten, Hib, Polio, Hepatitis B)";
        l.add(new Dose("I-six1", six + ", 1. Dosis", "", b.plusMonths(2)));
        l.add(new Dose("I-pneu1", "Pneumokokken, 1. Dosis", "", b.plusMonths(2)));
        l.add(new Dose("I-menb1", "Meningokokken B, 1. Dosis", "", b.plusMonths(2)));
        if (early) {
            l.add(new Dose("I-sixe", six + ", Zusatzdosis", "Für Frühgeborene", b.plusMonths(3)));
            l.add(new Dose("I-pneue", "Pneumokokken, Zusatzdosis", "Für Frühgeborene", b.plusMonths(3)));
        }
        l.add(new Dose("I-six2", six + ", 2. Dosis", "", b.plusMonths(4)));
        l.add(new Dose("I-pneu2", "Pneumokokken, 2. Dosis", "", b.plusMonths(4)));
        l.add(new Dose("I-menb2", "Meningokokken B, 2. Dosis", "", b.plusMonths(4)));
        String half = "Mindestens 6 Monate nach der Dosis davor";
        l.add(new Dose("I-six3", six + ", letzte Dosis", half, b.plusMonths(11)));
        l.add(new Dose("I-pneu3", "Pneumokokken, letzte Dosis", half, b.plusMonths(11)));
        l.add(new Dose("I-mmrv1", "Masern, Mumps, Röteln und Windpocken, 1. Dosis", "Vor dem Start in der Kita auch ab 9 Monaten möglich", b.plusMonths(11)));
        l.add(new Dose("I-menb3", "Meningokokken B, 3. Dosis", half, b.plusMonths(12)));
        l.add(new Dose("I-mmrv2", "Masern, Mumps, Röteln und Windpocken, 2. Dosis", "", b.plusMonths(15)));
        l.add(new Dose("I-tdap", "Auffrischung Tetanus, Diphtherie, Keuchhusten", "Mit 5 bis 6 Jahren", b.plusYears(5)));
        // Rotavirus-Impfstoffe sind nur für die ersten Monate zugelassen, je nach Impfstoff bis zur 24. oder 32. Woche.
        for (Dose d : l) if (d.key.startsWith("I-rota")) d.until = b.plusWeeks(24);
        l.sort((x, y) -> x.from.compareTo(y.from));
        return l;
    }
}
