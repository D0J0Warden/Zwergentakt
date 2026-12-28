package app.zwergentakt;

/** Versionen wie 5.5 oder V5.10 vergleichen. */
final class Version {
    private Version() {}

    static String of(String tag) {
        String s = tag.trim().replaceFirst("^[vV]", "");
        if (!s.matches("\\d{1,4}(\\.\\d{1,4})*")) throw new IllegalArgumentException(tag);
        return s;
    }

    static int compare(String a, String b) {
        String[] x = of(a).split("\\."), y = of(b).split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = (i < x.length ? Integer.parseInt(x[i]) : 0) - (i < y.length ? Integer.parseInt(y[i]) : 0);
            if (d != 0) return d;
        }
        return 0;
    }
}
