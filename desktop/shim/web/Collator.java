package web;

import java.util.Comparator;
import java.util.Locale;

public final class Collator implements Comparator<Object> {
    private final String lang;

    private Collator(String lang) {
        this.lang = lang;
    }

    public static Collator getInstance(Locale l) {
        return new Collator(l.getLanguage());
    }

    @Override
    public int compare(Object a, Object b) {
        return Js.compare(a.toString(), b.toString(), lang);
    }
}
