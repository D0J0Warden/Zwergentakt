package app.zwergentakt;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Tipps aus öffentlichen Quellen, eigene Zusammenfassung, und die Termine der U-Untersuchungen. */
final class Guide {
    static final class Tip {
        final int from, to;
        final String title, text, source, url;

        /** from und to in Monaten, to ausschließlich. */
        Tip(int from, int to, String title, String text, String source, String url) {
            this.from = from;
            this.to = to;
            this.title = title;
            this.text = text;
            this.source = source;
            this.url = url;
        }
    }

    private static final String LGL = "Bayerisches Landesamt für Gesundheit", BI = "Bundesinstitut für Öffentliche Gesundheit";

    static final String SAFE = "https://www.lgl.bayern.de/gesundheit/praevention/kindergesundheit/sicherer_babyschlaf/",
            SLEEP = "https://shop.bioeg.de/pdf/11041100.pdf",
            FEVER = "https://www.kindergesundheit-info.de/fileadmin/user_upload/kindergesundheit-info.de/Infografiken/Infografiken_als_PDF/Fieber-bei-Kindern_BIOEG_kindergesundheit-info.pdf";

    static final String SHAKE = "Niemals schütteln";
    private static final Tip[] EVERY = {
            new Tip(0, 12, "Auf dem Rücken schlafen", "Lege dein Baby zum Schlafen immer auf den Rücken, auch tagsüber. Das ist der wichtigste Schutz vor dem plötzlichen Kindstod. Wach darf dein Baby unter Aufsicht gern auf dem Bauch liegen.", LGL, SAFE),
            new Tip(0, 12, "Eigenes Bett im Elternzimmer", "Im ersten Jahr schläft dein Baby am sichersten im eigenen Bett bei euch im Zimmer, auf einer festen Matratze. Schlaft nicht zusammen auf dem Sofa.", LGL, SAFE),
            new Tip(0, 12, "Schlafsack statt Decke", "Ein passender Schlafsack ist sicherer als eine Decke. Kissen, Nestchen und dicke Decken gehören nicht ins Bett.", LGL, SAFE),
            new Tip(0, 24, "Nicht zu warm", "Im Schlafzimmer reichen im Winter etwa 18 Grad. Fühle im Nacken oder zwischen den Schulterblättern: warm und trocken ist richtig, verschwitzt ist zu warm.", LGL, SAFE),
            new Tip(0, 24, "Rauchfrei", "Halte die Umgebung deines Babys rauchfrei. Rauch gehört zu den größten Risiken für den plötzlichen Kindstod.", LGL, SAFE),
            new Tip(1, 12, "Schnuller zum Schlafen", "Bei Babys, die regelmäßig einen Schnuller nehmen, scheint er das Risiko zu senken. Biete ihn an, sobald sich das Stillen eingespielt hat.", LGL, SAFE),
            new Tip(0, 36, "Müdigkeit erkennen", "Gähnt dein Baby oder dreht den Kopf weg, ist Zeit fürs Bett. Übermüdet fällt das Einschlafen schwerer.", BI, SLEEP),
            new Tip(0, 48, "Gleiche Zeit, gleicher Ort", "Lege dein Kind möglichst zur gleichen Zeit, am gleichen Ort und mit demselben Ritual schlafen.", BI, SLEEP),
            new Tip(0, 4, "Tag und Nacht lernen", "Nach etwa vier bis sechs Wochen wird der Schlaf regelmäßiger. Feste Zeiten für Essen, Spielen und Spazierengehen helfen dabei.", BI, SLEEP),
            new Tip(0, 12, "Nachts aufwachen ist normal", "In den ersten sechs Monaten wachen Babys nachts normalerweise auf. Durchschlafen heißt in diesem Alter höchstens sechs bis acht Stunden am Stück.", BI, SLEEP),
            new Tip(1, 12, "Erst mal danebensetzen", "Liegt dein Baby unruhig im Bett, warte mit dem Hochnehmen ruhig einen Moment. Setz dich dazu, halte eine kleine Hand oder streichle den Kopf.", BI, SLEEP),
            new Tip(3, 48, "Abends ruhig werden", "Tagsüber viel freies Spiel, kurz vor dem Schlafen nichts Aufregendes mehr.", BI, SLEEP),
            new Tip(0, 3, "Fieber in den ersten drei Monaten", "Ab etwa 38 Grad gehört ein so junges Baby in ärztliche Behandlung. Warte damit nicht ab.", BI, FEVER),
            new Tip(3, 72, "Mit Fieber zum Kinderarzt", "Unter zwei Jahren, wenn das Fieber länger als einen Tag dauert, danach ab drei Tagen. Früher bei Durchfall, Erbrechen, Ausschlag, Teilnahmslosigkeit, nach einem Fieberkrampf oder wenn du dir Sorgen machst.", BI, FEVER),
            new Tip(3, 72, "Was bei Fieber hilft", "Oft zu trinken geben, nicht zu warm einpacken, regelmäßig messen und viel Nähe. Fiebersenkende Mittel nur nach Absprache mit der Ärztin oder dem Arzt.", BI, FEVER),
            new Tip(0, 24, SHAKE, "Schütteln ist für Babys lebensgefährlich. Wird dir das Schreien zu viel, lege dein Baby sicher ins Bett, geh kurz aus dem Zimmer und hol dir Hilfe. Sag das auch Großeltern und Babysittern.", LGL, "https://www.lgl.bayern.de/gesundheit/praevention/kindergesundheit/schuetteltrauma/index.htm"),
    };

    /** Die Tipps dieser Fassung. */
    static final List<Tip> TIPS = new ArrayList<>(Arrays.asList(EVERY));

    static {
        if (!Edition.medical) TIPS.removeIf(t -> t.url.equals(FEVER));
    }

    /** Passt der Tipp zum Alter? Bei Frühgeborenen genügt eines von beiden, damit kein Sicherheitstipp zu früh verschwindet. */
    static boolean fits(Tip t, SleepMath.Settings s, long now, java.time.ZoneId z) {
        double born = SleepMath.months(s.birthDay, now, z), age = SleepMath.age(s, now, z);
        return born >= t.from && age < t.to;
    }

    /** Übersicht der Kinder-Richtlinie mit Link zur jeweils neuen Fassung. */
    static final String RULES_URL = "https://www.g-ba.de/richtlinien/15/";
    static final String CHECKUP_URL = "https://www.g-ba.de/institution/themenschwerpunkte/frueherkennung/kinder/";
    static final String[] CHECKUPS = {"U2", "U3", "U4", "U5", "U6", "U7", "U7a", "U8", "U9"};
    /** Lebensmonate von und bis, ab U4. */
    private static final int[][] MONTHS = {{3, 4}, {6, 7}, {10, 12}, {21, 24}, {34, 36}, {46, 48}, {60, 64}};

    private Guide() {}

    /** Zeitraum {von, bis}, beide Tage eingeschlossen. Der erste Lebensmonat beginnt mit der Geburt. */
    static LocalDate[] checkup(int i, LocalDate birth) {
        if (i == 0) return new LocalDate[] {birth.plusDays(2), birth.plusDays(9)};
        if (i == 1) return new LocalDate[] {birth.plusDays(21), birth.plusDays(34)};
        int[] m = MONTHS[i - 2];
        return new LocalDate[] {birth.plusMonths(m[0] - 1), birth.plusMonths(m[1]).minusDays(1)};
    }

    /** Lebensmonate der Toleranzgrenzen nach § 2 der Kinder-Richtlinie, ab U4. Bei U4 kommt ein halber Monat dazu. */
    private static final int[][] TOLERANCE = {{2, 4}, {5, 8}, {9, 14}, {20, 27}, {33, 38}, {43, 50}, {58, 66}};
    static final String TOLERANCE_URL = "https://www.g-ba.de/downloads/62-492-4251/Kinder-RL_2026-06-18_iK-2026-08-20.pdf";

    /** Zeitraum mit Toleranz {von, bis}, beide Tage eingeschlossen. */
    static LocalDate[] tolerance(int i, LocalDate birth) {
        if (i == 0) return new LocalDate[] {birth.plusDays(2), birth.plusDays(13)};
        if (i == 1) return new LocalDate[] {birth.plusDays(14), birth.plusDays(55)};
        int[] m = TOLERANCE[i - 2];
        LocalDate end = birth.plusMonths(m[1]).minusDays(1);
        return new LocalDate[] {birth.plusMonths(m[0] - 1), i == 2 ? end.plusDays(15) : end};
    }

    /** Lage eines Tages: 0 zu früh, 1 Toleranz davor, 2 im Zeitraum, 3 Toleranz danach, 4 zu spät. */
    static int phase(int i, LocalDate birth, LocalDate day) {
        LocalDate[] w = checkup(i, birth), t = tolerance(i, birth);
        return day.isBefore(t[0]) ? 0 : day.isBefore(w[0]) ? 1 : !day.isAfter(w[1]) ? 2 : !day.isAfter(t[1]) ? 3 : 4;
    }
}
