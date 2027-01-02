package app.zwergentakt;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Wann eine gemeinsame Datei auf das Format .zwergenfile umgestellt werden darf: erst, wenn alle Handys der Familie es lesen können. */
final class Move {
    /** So lange wartet die Umstellung auf jemanden, der eingeladen ist, aber noch nicht dabei. */
    private static final long INVITED = 7 * SleepMath.DAY;

    private Move() {}

    /**
     * Namen von allen, auf die noch zu warten ist.
     * @param versions zuletzt bekannte Versionsnummer je Handy, auch von solchen, die sich lange nicht gemeldet haben
     */
    static List<String> behind(List<Thing> things, Map<String, Integer> versions, Map<String, Phones.Phone> phones, String self, long now) {
        return behind(things, versions, phones, self, now, Zwergenfile.FIRST);
    }

    /** Auf wen die Familie noch wartet, bis jede Person ihren eigenen Schlüssel hat, siehe Guard. Eingeladene ohne Handy halten nichts auf. */
    static List<String> keyless(List<Thing> things, Map<String, Integer> versions, Map<String, Phones.Phone> phones, String self, long now) {
        Set<String> out = new LinkedHashSet<>(behind(things, versions, phones, self, now, Guard.FIRST));
        for (Thing t : Person.all(things)) {
            String name = t.title.isEmpty() ? T.t("Anderes Handy") : t.title;
            if (t.count == Person.INVITED) out.remove(name);
            if (t.count == Person.JOINED && !Pact.valid(Person.pub(t)) && out.stream().noneMatch(x -> x.startsWith(name))) out.add(name);
        }
        return new ArrayList<>(out);
    }

    private static List<String> behind(List<Thing> things, Map<String, Integer> versions, Map<String, Phones.Phone> phones, String self, long now, int first) {
        Set<String> out = new LinkedHashSet<>(), seen = new LinkedHashSet<>();
        for (Thing t : Person.all(things)) {
            String phone = Person.phone(t), name = t.title.isEmpty() ? T.t("Anderes Handy") : t.title;
            seen.add(phone);
            if (t.count == Person.INVITED && now - t.mod < INVITED) out.add(name);
            if (t.count != Person.JOINED || phone.equals(self)) continue;
            Phones.Phone p = phones.get(phone);
            int code = p != null && p.code != 0 ? p.code : versions.getOrDefault(phone, 0);
            if (code < first) out.add(p == null || p.code == 0 ? name : T.t("{0} (Version {1})", name, p.version));
        }
        // Handys aus der Zeit vor Version 5.0 haben noch keinen Platz in der Familie.
        for (Map.Entry<String, Phones.Phone> e : phones.entrySet()) {
            Phones.Phone p = e.getValue();
            if (!seen.contains(e.getKey()) && !e.getKey().equals(self) && p.code != 0 && p.code < first) out.add(T.t("{0} (Version {1})", p.name.isEmpty() ? T.t("Anderes Handy") : p.name, p.version));
        }
        if (Person.key(things) != null) out.add(T.t("Anderes Handy"));
        return new ArrayList<>(out);
    }
}
