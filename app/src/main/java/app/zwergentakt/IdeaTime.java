package app.zwergentakt;

/** Wann jemand eine Idee schicken kann: nach zwei Wochen, wenn die App etwas eingerichtet ist, und dann höchstens alle zwei Wochen. */
final class IdeaTime {
    static final int DAYS = 14, LEAST = 3;

    private IdeaTime() {}

    /** @param first erster Tag mit der App, wie today als epochDay */
    static boolean known(long first, long today, int configured) {
        return today - first >= DAYS && configured >= LEAST;
    }

    /** Ab diesem Tag geht die nächste, last 0 = noch keine. Eine zurückgestellte Uhr sperrt nicht länger als zwei Wochen. */
    static long next(long last, long today) {
        return last == 0 ? today : Math.min(last, today) + DAYS;
    }
}
