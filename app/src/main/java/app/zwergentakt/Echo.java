package app.zwergentakt;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Prüft den Abgleich über die gemeinsame Datei hin und zurück: Ein Handy fragt, die anderen antworten bei ihrem nächsten Abgleich.
 * Nur so zeigt sich, ob die Datei wirklich ankommt, denn Google Drive meldet das nicht.
 * Jedes Handy schreibt nur in seinen eigenen Eintrag: Thing.ECHO mit at = Zeit der Frage, log = Antworten, je Zeile Handy, Zeit der Frage und Zeit der Antwort.
 */
final class Echo {
    /** Ab dieser Version antwortet ein Handy. */
    static final int FIRST = 52;
    /** Bleibt eine Antwort so lange aus, stimmt wohl etwas nicht. */
    static final long LATE = SleepMath.DAY;
    private static final String ID = "echo-";

    private Echo() {}

    private static Thing of(List<Thing> things, String phone) {
        for (Thing t : things) if (t.kind.equals(Thing.ECHO) && t.id.equals(ID + phone)) return t;
        return null;
    }

    private static Thing own(List<Thing> things, String self) {
        Thing t = of(things, self);
        if (t != null) return t;
        t = new Thing();
        t.kind = Thing.ECHO;
        t.id = ID + self;
        things.add(t);
        return t;
    }

    /** Stellt die Frage an alle anderen. */
    static void ask(List<Thing> things, String self, long now) {
        own(things, self).at = now;
    }

    /** Zeit der letzten Frage, 0 = noch keine. */
    static long asked(List<Thing> things, String self) {
        Thing t = of(things, self);
        return t == null ? 0 : t.at;
    }

    /** Beantwortet neue Fragen. Eine beantwortete wird nicht noch einmal geschrieben, sonst ginge die Datei endlos hin und her. */
    static void answer(List<Thing> things, String self, long now) {
        StringBuilder b = new StringBuilder();
        for (Thing t : things) {
            if (!t.kind.equals(Thing.ECHO) || t.at == 0 || !t.id.startsWith(ID) || t.id.equals(ID + self)) continue;
            String phone = t.id.substring(ID.length());
            long before = answered(things, phone, self);
            b.append(b.length() == 0 ? "" : "\n").append(phone).append('\t').append(t.at).append('\t').append(before == 0 ? now : before);
        }
        if (b.length() > 0) own(things, self).log = b.toString();
    }

    /** Wann other die letzte Frage von self beantwortet hat, 0 = noch nicht. */
    static long answered(List<Thing> things, String self, String other) {
        Thing t = of(things, other);
        long asked = asked(things, self);
        if (t == null || asked == 0) return 0;
        for (String line : t.log.split("\n")) {
            String[] x = line.split("\t");
            if (x.length == 3 && x[0].equals(self) && x[1].equals(asked + "")) {
                try {
                    return Long.parseLong(x[2]);
                } catch (NumberFormatException e) {
                    return 0;
                }
            }
        }
        return 0;
    }

    /** Kennungen der Handys, deren Antwort noch fehlt. Ältere Versionen können nicht antworten. */
    static List<String> open(List<Thing> things, String self, Map<String, Phones.Phone> phones) {
        List<String> l = new ArrayList<>();
        for (Map.Entry<String, Phones.Phone> p : phones.entrySet()) {
            if (!p.getKey().equals(self) && p.getValue().code >= FIRST && answered(things, self, p.getKey()) == 0) l.add(p.getKey());
        }
        return l;
    }

    /** Ob alle anderen Handys antworten können und die letzte Frage beantwortet haben. Dann haben sie alles, was bis zu dieser Frage eingetragen war. */
    static boolean settled(List<Thing> things, String self, Map<String, Phones.Phone> phones) {
        if (asked(things, self) == 0 || !open(things, self, phones).isEmpty()) return false;
        boolean others = false;
        for (Map.Entry<String, Phones.Phone> p : phones.entrySet()) {
            if (p.getKey().equals(self) || p.getValue().code == 0) continue;
            if (p.getValue().code < FIRST) return false;
            others = true;
        }
        return others;
    }

    /** Fragt nach, ob ein neuer Stand angekommen ist. Eine offene Frage bleibt stehen, und öfter als alle gap wird nicht gefragt, denn jede Antwort überträgt die Datei. */
    static void renew(List<Thing> things, String self, Map<String, Phones.Phone> phones, long now, long gap) {
        if (settled(things, self, phones) && now - asked(things, self) >= gap) ask(things, self, now);
    }

    /** Fragt von selbst höchstens einmal am Tag und erst, wenn alle geantwortet haben. So bleibt sichtbar, seit wann jemand fehlt. */
    static void daily(List<Thing> things, String self, Map<String, Phones.Phone> phones, long now) {
        boolean others = false;
        for (Map.Entry<String, Phones.Phone> p : phones.entrySet()) others |= !p.getKey().equals(self) && p.getValue().code >= FIRST;
        long asked = asked(things, self);
        if (others && (asked == 0 || asked / SleepMath.DAY != now / SleepMath.DAY && open(things, self, phones).isEmpty())) ask(things, self, now);
    }
}
