package app.zwergentakt;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Lernt aus kurzen Antworten der Eltern, damit die Vorhersagen besser zum eigenen Kind passen. Ohne Android-Klassen, damit es
 * sich auf dem PC testen lässt. Wie stark eine Antwort zählt, sind eigene Annahmen, dafür gibt es keine Studie.
 */
final class Learn {
    /** Woran Eltern tiefen und leichten Schlaf erkennen. */
    static final String URL = "https://www.southtees.nhs.uk/services/children-and-young-people/specialty/neonatal/family-guide/different-baby-states/";
    /** Themen der Fragen, stehen im Titel des Eintrags. */
    static final String DEEP = "deep", WOKE = "woke", SETTLE = "settle", MOOD = "mood";
    /** Gründe nach einem Tag mit zu wenig oder zu viel Schlaf, stehen so in den Daten. */
    static final String[] REASONS = {"Zahnt", "Krank", "Viel erlebt", "Unterwegs", "Schläfchen fiel aus", "Nichts Besonderes"};
    /** So viele Minuten Abstand zur Empfehlung sind noch keine Frage wert. */
    private static final int NEAR = 30;
    /** Antworten: tief oder leicht, von selbst oder geweckt, leicht eingeschlafen, mit Geduld oder überdreht. */
    static final int IS_DEEP = 0, IS_LIGHT = 1, ALONE = 0, WOKEN = 1, EASY = 0, SLOW = 1, WIRED = 2;
    /** So viele Fragen kommen in 24 Stunden höchstens. */
    static final int A_DAY = 2;
    /** Vorher bleibt es beim Durchschnitt, einzelne Antworten können Zufall sein. */
    static final int ENOUGH = 4;
    /** Ältere Beobachtungen passen nicht mehr zum Alter. */
    private static final long USED = 60 * SleepMath.DAY;
    /** Unscharfe Grenze zwischen den Phasen in Minuten. */
    private static final double SOFT = 4;

    private Learn() {}

    /** Die Frage, die jetzt weiterhilft, oder null. */
    static String ask(List<Thing> things, List<SleepMath.Sleep> sleeps, SleepMath.Settings s, boolean phases, long now, ZoneId z) {
        if (sleeps.isEmpty()) return null;
        SleepMath.Sleep last = sleeps.get(sleeps.size() - 1);
        if (last.id.isEmpty()) return null;
        int today = 0;
        long woke = 0, settle = 0;
        for (Thing t : Life.of(things, Thing.CHECK)) {
            if (t.text.equals(last.id) && t.title.equals(DEEP) == (last.end == 0)) return null;
            if (t.title.equals(MOOD)) continue;
            if (t.at > now - SleepMath.DAY) today++;
            if (t.title.equals(WOKE)) woke = Math.max(woke, t.at);
            if (t.title.equals(SETTLE)) settle = Math.max(settle, t.at);
        }
        if (today >= A_DAY) return null;
        if (last.end == 0) {
            long slept = now - last.start;
            return phases && slept >= 4 * SleepMath.MIN && of(s, last, z).known(slept) ? DEEP : null;
        }
        if (now - last.end > 60 * SleepMath.MIN || last.end - last.start < 20 * SleepMath.MIN) return null;
        return woke > settle ? SETTLE : WOKE;
    }

    static Phases of(SleepMath.Settings s, SleepMath.Sleep x, ZoneId z) {
        return new Phases(SleepMath.age(s, x.start, z), SleepMath.isNight(x, s, z), s);
    }

    static Thing answer(String topic, int answer, SleepMath.Sleep x, SleepMath.Settings s, long now, ZoneId z) {
        Thing t = new Thing();
        t.kind = Thing.CHECK;
        t.title = topic;
        t.text = x.id;
        t.at = now;
        t.state = answer;
        // Was die App in diesem Moment geschätzt hat, für die Trefferquote.
        if (topic.equals(DEEP)) t.count = of(s, x, z).deep(now - x.start) ? IS_DEEP + 1 : IS_LIGHT + 1;
        return t;
    }

    /** Übernimmt alle Antworten in die Angaben, mit denen gerechnet wird. */
    static void apply(List<Thing> things, List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z) {
        s.scale = 1;
        s.later = 0;
        s.woken.clear();
        s.onset.clear();
        List<double[]> seen = new ArrayList<>();
        for (Thing t : Life.of(things, Thing.CHECK)) {
            if (t.at < now - USED) continue;
            SleepMath.Sleep x = null;
            for (int i = sleeps.size() - 1; x == null && i >= 0; i--) if (sleeps.get(i).id.equals(t.text)) x = sleeps.get(i);
            if (x == null) continue;
            if (t.title.equals(WOKE) && t.state == WOKEN && x.end != 0) s.woken.add(x.end);
            if (t.title.equals(SETTLE)) s.onset.put(x.start, t.state);
            // Nachträglich geänderte Zeiten zählen mit, eine Beobachtung nach dem Aufwachen nicht.
            long slept = t.at - x.start;
            if (t.title.equals(DEEP) && slept >= 0 && (x.end == 0 || t.at < x.end)) seen.add(new double[] {slept, SleepMath.age(s, x.start, z), SleepMath.isNight(x, s, z) ? 1 : 0, t.state});
        }
        if (seen.size() >= ENOUGH) fit(seen, s);
    }

    /** Sucht Zykluslänge und Beginn des Tiefschlafs, die am besten zu den Beobachtungen passen, ohne sich weit vom Durchschnitt zu entfernen. */
    private static void fit(List<double[]> seen, SleepMath.Settings s) {
        double best = Double.MAX_VALUE;
        for (int a = -5; a <= 5; a++) {
            for (int b = -4; b <= 8; b++) {
                double scale = 1 + a * 0.05, later = b * 0.025, cost = Math.pow((scale - 1) / 0.12, 2) / 2 + Math.pow(later / 0.1, 2) / 2;
                // Erst ein deutlicher Unterschied zählt, sonst folgte die App dem Zufall.
                if (a != 0 || b != 0) cost += 3;
                for (double[] x : seen) {
                    Phases p = new Phases(x[1], x[2] == 1, scale, later);
                    if (!p.known((long) x[0])) continue;
                    long in = (long) x[0] % p.cycle;
                    // Eltern erkennen die Phase nicht immer richtig, deshalb gilt nie mehr als 80 Prozent Sicherheit.
                    // Wie weit innerhalb (positiv) oder außerhalb des geschätzten Tiefschlafs?
                    double inside = Math.min(in - p.from, p.to - in) / (double) SleepMath.MIN, deep = 0.2 + 0.6 / (1 + Math.exp(-inside / SOFT));
                    cost -= Math.log(x[3] == IS_DEEP ? deep : 1 - deep);
                }
                if (cost < best - 1e-9) {
                    best = cost;
                    s.scale = scale;
                    s.later = later;
                }
            }
        }
    }

    /**
     * Gesamtschlaf der letzten 24 Stunden in Millisekunden, wenn er klar neben der Empfehlung liegt und heute noch niemand
     * die Stimmung dazu angetippt hat, sonst 0. Nachts und im Schlaf wird nicht gefragt.
     */
    static long unusual(List<Thing> things, List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z) {
        if (!SleepMath.fullDay(sleeps, now) || sleeps.get(sleeps.size() - 1).end == 0 || SleepMath.isNight(now, s, z)) return 0;
        for (Thing t : Life.of(things, Thing.CHECK)) if (t.title.equals(MOOD) && day(t.at, z) == day(now, z)) return 0;
        long slept = SleepMath.lastDay(sleeps, now);
        int[] need = SleepMath.dailySleep(SleepMath.age(s, now, z));
        return slept < (need[0] * 60 - NEAR) * SleepMath.MIN || slept > (need[1] * 60 + NEAR) * SleepMath.MIN ? slept : 0;
    }

    private static long day(long t, ZoneId z) {
        return java.time.Instant.ofEpochMilli(t).atZone(z).toLocalDate().toEpochDay();
    }

    static Thing mood(int mood, long slept, SleepMath.Settings s, long now, ZoneId z) {
        Thing t = new Thing();
        t.kind = Thing.CHECK;
        t.title = MOOD;
        t.at = now;
        t.state = mood;
        t.count = slept < SleepMath.dailySleep(SleepMath.age(s, now, z))[0] * 60 * SleepMath.MIN ? 1 : 2;
        return t;
    }

    /** Die eben angetippte Stimmung, zu der noch ein Grund fehlt, oder null. */
    static Thing open(List<Thing> things, long now) {
        for (Thing t : Life.of(things, Thing.CHECK)) if (t.title.equals(MOOD) && t.log.isEmpty() && t.at <= now && now - t.at < 10 * SleepMath.MIN) return t;
        return null;
    }

    /** Wie oft es nach zu wenig (kind 1) oder zu viel Schlaf (kind 2) welche Stimmung und welchen Grund gab, die Gründe hinter den vier Stimmungen. */
    static int[] moods(List<Thing> things, int kind, long from) {
        int[] n = new int[Mood.NAMES.length + REASONS.length];
        for (Thing t : Life.of(things, Thing.CHECK)) {
            if (!t.title.equals(MOOD) || t.count != kind || t.at < from || t.state < 1 || t.state >= Mood.NAMES.length) continue;
            n[0]++;
            n[t.state]++;
            int reason = java.util.Arrays.asList(REASONS).indexOf(t.log);
            if (reason >= 0) n[Mood.NAMES.length + reason]++;
        }
        return n;
    }

    /** {richtig geschätzt, beantwortet} beim Tiefschlaf. */
    static int[] hits(List<Thing> things, long now) {
        int[] n = new int[2];
        for (Thing t : Life.of(things, Thing.CHECK)) {
            if (!t.title.equals(DEEP) || t.count == 0 || t.at < now - USED) continue;
            n[1]++;
            if (t.state == t.count - 1) n[0]++;
        }
        return n;
    }

    /** Rückblick auf die letzten zwei Wochen: Wie viele Minuten lag die Vorhersage daneben? {Einschlafen, Anzahl, Aufwachen, Anzahl}. */
    static double[] review(List<SleepMath.Sleep> sleeps, SleepMath.Settings s, long now, ZoneId z) {
        double[] r = new double[4];
        for (int i = 0; i < sleeps.size(); i++) {
            SleepMath.Sleep x = sleeps.get(i);
            if (x.end == 0 || x.start < now - 14 * SleepMath.DAY) continue;
            boolean night = SleepMath.isNight(x, s, z);
            SleepMath.Sleep next = i + 1 < sleeps.size() ? sleeps.get(i + 1) : null;
            boolean again = night && next != null && SleepMath.isNight(next, s, z) && next.start - x.end < 6 * 60 * SleepMath.MIN;
            // Die App kannte damals nur, was bis dahin eingetragen war.
            List<SleepMath.Sleep> known = new ArrayList<>(sleeps.subList(0, i));
            SleepMath.Sleep running = new SleepMath.Sleep(x.start, 0);
            known.add(running);
            if (!again && !s.woken.contains(x.end) && x.end - x.start >= 15 * SleepMath.MIN) {
                SleepMath.Forecast f = SleepMath.forecast(known, s, x.start, z);
                // Ganz am Anfang kennt die App nur Tabellenwerte, das sagt nichts über ihre Vorhersage.
                if (f.wakeSamples >= ENOUGH) {
                    r[2] += Math.abs(f.wakeAt - x.end) / (double) SleepMath.MIN;
                    r[3]++;
                }
            }
            if (next == null || again) continue;
            running.end = x.end;
            SleepMath.Forecast f = SleepMath.forecast(known, s, x.end, z);
            // Sehr lange Lücken sind meist vergessene Einträge.
            if (f.samples < ENOUGH || f.plan.isEmpty() || next.start - x.end > f.max * 1.4 * SleepMath.MIN) continue;
            r[0] += Math.abs(f.plan.get(0).at - next.start) / (double) SleepMath.MIN;
            r[1]++;
        }
        for (int i = 0; i < 4; i += 2) if (r[i + 1] > 0) r[i] /= r[i + 1];
        return r;
    }
}
