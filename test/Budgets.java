package app.zwergentakt;

import java.time.*;
import java.util.*;

/** Budgetplaner: Monate, Regelmäßiges, Kategorien und wer ihn sehen darf. */
public class Budgets {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static Thing make(String kind, String id, int cents, String day) {
        Thing t = new Thing();
        t.kind = kind;
        t.id = t.title = id;
        t.count = cents;
        if (!day.isEmpty()) t.at = LocalDate.parse(day).toEpochDay();
        return t;
    }

    static long day(String s) {
        return LocalDate.parse(s).toEpochDay();
    }

    /** Tippt Zeichen für Zeichen ans Ende, < löscht das letzte. */
    static String type(String keys) {
        String s = "";
        for (char c : keys.toCharArray()) {
            String now = c == '<' ? s.substring(0, s.length() - 1) : s + c;
            s = Money.typed(s, now);
        }
        return s;
    }

    static void is(String have, String want) {
        check(have.equals(want), "„" + have + "“ statt „" + want + "“");
    }

    static void money() {
        is(type("5"), "5");
        is(type("1250"), "1.250");
        is(type("12500,5"), "12.500,5");
        is(type("12,509"), "12,50");
        is(type("12.5"), "12,5");
        is(type("1250.5"), "1.250,5");
        is(type(",5"), "0,5");
        is(type("007"), "7");
        is(type("1234567"), "12.345");
        is(type("1,,5"), "1,5");
        is(type("1250<<"), "12");
        is(type("1,5<<"), "1");
        // Mittendrin: den Tausenderpunkt löschen, eine Ziffer einfügen, ein Komma setzen, alles löschen, etwas einfügen.
        is(Money.typed("1.250", "1250"), "250");
        is(Money.typed("1.250", "1.2950"), "12.950");
        is(Money.typed("1.250", "1.2,50"), "12,50");
        is(Money.typed("1.250,00", ""), "");
        is(Money.typed("", "1250.00"), "1.250,00");
        is(Money.typed("", "1.250 €"), "1.250,00");
        is(Money.text(125000), "1.250,00");
        is(Money.text(5), "0,05");
        is(Money.text(0), "");
        for (String x : new String[] {"1.250=125000", "1.250,00=125000", "1,250.00=125000", "12.5=1250", "12,5 €=1250", "0,05=5", "12.345,67=1234567", "1.25=125", "1,234=-1", "123456=-1", "1.2.3=-1", "=-1", ",5=-1", "99.999,99=9999999"})
            check(Money.read(x.split("=")[0]) == Integer.parseInt(x.split("=")[1]), "gelesen " + x + ": " + Money.read(x.split("=")[0]));
        for (int c = 1; c < 9_999_999; c += 7919) check(Money.read(Money.text(c)) == c, "hin und zurück " + c);
        for (String lang : new String[] {"en", "fr", "pl", "cs", "ru", "uk", "ar", "pt", "es", "it", "nl", "tr"}) {
            T.lang = lang;
            for (int c : new int[] {5, 250, 99999, 125000, 1234567}) check(Money.read(Money.text(c)) == c, lang + " " + Money.text(c));
            check(Money.read(type("1250" + Money.point() + "5")) == 125050, lang + " getippt " + type("1250" + Money.point() + "5"));
        }
        T.lang = "de";
    }

    static void saved() {
        YearMonth nov = YearMonth.of(2026, 11), dec = nov.plusMonths(1);
        List<Thing> all = new ArrayList<>();
        Thing save = make(Thing.BUDGET, "s", 0, ""), food = make(Thing.BUDGET, "f", 5000, ""), pay = make(Thing.COST, "pay", 100000, "2026-12-01"), put = make(Thing.COST, "put", 10000, "2026-12-02"), shop = make(Thing.COST, "shop", 4000, "2026-12-03"), back = make(Thing.COST, "back", -500, "2026-12-04"), early = make(Thing.COST, "early", 2000, "2026-11-04");
        save.title = Budget.SAVE;
        pay.state = Budget.IN;
        put.log = "s";
        shop.log = back.log = "f";
        Collections.addAll(all, save, food, pay, put, shop, back, early);
        Budget.Month m = Budget.month(all, dec);
        check(m.out == 13500 && m.spent("f") == 3500 && m.rows.size() == 4, "Minus zieht ab: " + m.out);
        check(Budget.saved(all, m) == 96500, "Rest und Sparen: " + Budget.saved(all, m));
        check(Budget.saved(all, Budget.month(all, nov)) == 0, "ohne Einnahmen nichts verloren");
        check(Budget.first(all, dec).equals(nov) && Budget.first(new ArrayList<>(), dec).equals(dec), "erster Monat");
        back.state = Budget.IN;
        check(Budget.month(all, dec).in == 100000, "Minus gibt es nur bei Ausgaben");
    }

    public static void main(String[] args) {
        money();
        saved();
        YearMonth dec = YearMonth.of(2026, 12), jan = dec.plusMonths(1), feb = dec.plusMonths(2);
        List<Thing> all = new ArrayList<>();
        Thing food = make(Thing.BUDGET, "food", 50000, ""), rent = make(Thing.FIXED, "rent", 90000, "2026-01-31"), pay = make(Thing.FIXED, "pay", 250000, "2026-03-15");
        pay.state = Budget.IN;
        Thing tax = make(Thing.FIXED, "tax", 12000, "2026-11-10");
        tax.value = 3;
        Thing shop = make(Thing.COST, "shop", 4599, "2026-12-01"), last = make(Thing.COST, "last", 1, "2026-12-31"), old = make(Thing.COST, "old", 700, "2026-11-30"), gone = make(Thing.COST, "gone", 300, "2026-12-05");
        shop.log = "food";
        gone.log = "weg";
        Collections.addAll(all, food, rent, pay, tax, shop, last, old, gone);
        Budget.Month m = Budget.month(all, dec);
        check(m.in == 250000 && m.out == 90000 + 4599 + 1 + 300 && m.fixed == 90000 && m.left() == 155100, "Dezember " + m.in + " " + m.out);
        check(m.spent("food") == 4599 && m.spent("") == 90301, "je Kategorie, gelöschte zählt als ohne: " + m.spent(""));
        check(m.rows.size() == 5 && m.rows.get(0).day == day("2026-12-31") && m.rows.get(4).day == day("2026-12-01"), "neueste zuerst");
        check(Budget.due(rent, feb) == day("2027-02-28") && Budget.due(rent, YearMonth.of(2027, 3)) == day("2027-03-31"), "der 31. im Februar");
        check(Budget.due(rent, YearMonth.of(2025, 12)) < 0, "vor dem Beginn nicht");
        check(Budget.due(tax, dec) < 0 && Budget.due(tax, jan) < 0 && Budget.due(tax, feb) == day("2027-02-10"), "alle drei Monate");
        check(Budget.next(tax, dec) == day("2027-02-10") && Budget.next(rent, dec) == day("2026-12-31"), "nächstes Mal");
        Thing year = make(Thing.FIXED, "year", 5000, "2024-02-29");
        year.value = 12;
        check(Budget.due(year, feb) == day("2027-02-28") && Budget.due(year, jan) < 0 && Budget.next(year, dec) == day("2027-02-28"), "jedes Jahr ab dem 29. Februar");
        Budget.stop(rent, jan);
        check(Budget.due(rent, dec) > 0 && Budget.due(rent, jan) < 0 && Budget.running(all, dec).contains(rent) && !Budget.running(all, jan).contains(rent), "beendet ab Januar");
        check(Budget.older(rent, dec) && !Budget.older(make(Thing.FIXED, "x", 1, "2026-12-01"), dec), "älter als der Monat");
        Thing odd = make(Thing.FIXED, "odd", 100, "2026-12-01");
        odd.value = 0;
        odd.text = "kaputt";
        check(Budget.due(odd, jan) > 0, "unlesbares Ende läuft weiter");
        odd.at = Long.MAX_VALUE;
        check(Budget.due(odd, jan) < 0, "unmöglicher Tag");
        Thing big = make(Thing.COST, "big", Integer.MAX_VALUE, "2026-12-02"), big2 = make(Thing.COST, "big2", Integer.MAX_VALUE, "2026-12-02");
        check(Budget.month(Arrays.asList(big, big2), dec).out == 2L * Integer.MAX_VALUE, "kein Überlauf");

        // Wer darf was
        int area = Rights.BUDGET;
        check(Role.level(Role.PARENT, null, area) == Rights.EDIT, "Eltern ändern");
        for (int r : new int[] {Role.CARER, Role.CHILD, Role.VIEWER, Role.OWN}) check(Role.level(r, null, area) == Rights.HIDE && Rights.standard(r).levels[area] == Rights.HIDE, "zuerst verborgen: " + r);
        check(new Rights().levels[area] == Rights.HIDE && Rights.read("").levels[area] == Rights.HIDE && Rights.read("family=3\nboard=3").levels[area] == Rights.HIDE, "ältere Rollen geben nichts frei");
        for (int l : new int[] {Rights.HIDE, Rights.SEE, Rights.EDIT}) {
            Rights r = new Rights();
            r.set(area, l);
            r = Rights.read(r.text());
            check(r.levels[area] == l && r.opens(72) == l > 0 && r.shows("Budgetplaner") == l > 0, "Stufe " + l);
            for (String k : new String[] {Thing.BUDGET, Thing.COST, Thing.FIXED}) {
                Thing t = make(k, "t", 5, "2026-12-01");
                check(r.level(k) == l && Role.may(Role.OWN, r, "Oma", null, t) == (l == Rights.EDIT) && Role.may(Role.OWN, r, "Oma", t, null) == (l == Rights.EDIT) && Role.may(Role.OWN, r, "Oma", t, t) == (l == Rights.EDIT), "Ändern mit Stufe " + l + ": " + k);
            }
        }
        Store s = new Store(new android.content.Context(new android.content.SharedPreferences()), 0);
        s.role = Role.PARENT;
        check(s.sees(area) && s.opens(72) && s.shows("Budgetplaner"), "Eltern sehen ihn");
        for (int r : new int[] {Role.CARER, Role.CHILD, Role.VIEWER}) {
            s.role = r;
            check(!s.sees(area) && !s.opens(72) && !s.shows("Budgetplaner") && s.sees(Rights.SHOP) && s.opens(62), "Rolle " + r + " sieht nur den Budgetplaner nicht");
        }
        s.things.addAll(all);
        check(Find.all(s, ZoneId.of("Europe/Berlin")).isEmpty(), "Suche verrät nichts");
        s.role = Role.OWN;
        s.rights = new Rights();
        s.rights.set(area, Rights.SEE);
        check(s.sees(area) && !s.can(area) && !s.can(Thing.COST), "Freigegeben zum Ansehen");
        check(Rights.team(72) && Rights.team("Budgetplaner") && ParentLock.area(72).equals(ParentLock.BUDGET), "gehört zur Familie und hat eine eigene Sperre");
        s.forget(Budget::is);
        check(s.things.isEmpty(), "vergessen");
        System.out.println("Fehler: " + bad);
    }
}
