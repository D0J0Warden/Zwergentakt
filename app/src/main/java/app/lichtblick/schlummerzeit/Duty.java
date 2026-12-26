package app.lichtblick.schlummerzeit;

import org.json.JSONArray;
import org.json.JSONException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Wer nachts dran ist: abwechselnd oder nach Wochentag, einzelne Nächte lassen sich tauschen. */
final class Duty {
    static final int MOST = 4;
    final List<String> names = new ArrayList<>();
    boolean weekly;
    /** In dieser Nacht ist die erste Person dran, danach geht es reihum. */
    private long start;
    /** Nummer der Person für Montag bis Sonntag. */
    final int[] week = new int[7];
    /** Getauschte Nächte: epochDay und Nummer der Person. */
    private final Map<Long, Integer> swaps = new TreeMap<>();

    /** Eine Nacht gehört bis zum Mittag zum Vortag. */
    static long night(long now, ZoneId z) {
        LocalDateTime t = Instant.ofEpochMilli(now).atZone(z).toLocalDateTime();
        return t.toLocalDate().toEpochDay() - (t.getHour() < 12 ? 1 : 0);
    }

    boolean on() {
        return names.size() > 1;
    }

    private int planned(long day) {
        int i = weekly ? week[LocalDate.ofEpochDay(day).getDayOfWeek().getValue() - 1] : (int) Math.floorMod(day - start, (long) names.size());
        return i < names.size() ? i : 0;
    }

    private int index(long day) {
        Integer s = swaps.get(day);
        return s != null && s < names.size() ? s : planned(day);
    }

    String who(long day) {
        return names.get(index(day));
    }

    boolean swapped(long day) {
        return index(day) != planned(day);
    }

    /** Die nächste Person übernimmt nur diese Nacht. */
    void swap(long day, long today) {
        int next = (index(day) + 1) % names.size();
        if (next == planned(day)) swaps.remove(day);
        else swaps.put(day, next);
        swaps.keySet().removeIf(d -> d < today - 1);
    }

    /** Neue Namen beginnen heute von vorn, dieselben behalten ihren Plan. */
    void set(List<String> list, long today) {
        if (list.equals(names)) return;
        if (list.size() != names.size()) {
            start = today;
            swaps.clear();
            for (int i = 0; i < week.length; i++) week[i] = list.isEmpty() ? 0 : i % list.size();
        }
        names.clear();
        names.addAll(list);
    }

    String text() {
        if (names.isEmpty()) return "";
        JSONArray days = new JSONArray(), changed = new JSONArray();
        for (int i : week) days.put(i);
        for (Map.Entry<Long, Integer> e : swaps.entrySet()) changed.put(new JSONArray().put(e.getKey().longValue()).put(e.getValue().intValue()));
        return new JSONArray().put(new JSONArray(names)).put(weekly).put(start).put(days).put(changed).toString();
    }

    void read(String text) throws JSONException {
        Duty d = new Duty();
        if (!text.isEmpty()) {
            JSONArray a = new JSONArray(text), n = a.getJSONArray(0), w = a.getJSONArray(3), s = a.getJSONArray(4);
            for (int i = 0; i < Math.min(MOST, n.length()); i++) d.names.add(n.getString(i));
            d.weekly = a.getBoolean(1);
            d.start = a.getLong(2);
            for (int i = 0; i < week.length; i++) d.week[i] = Math.max(0, Math.min(MOST - 1, w.getInt(i)));
            for (int i = 0; i < s.length(); i++) d.swaps.put(s.getJSONArray(i).getLong(0), Math.max(0, s.getJSONArray(i).getInt(1)));
        }
        names.clear();
        names.addAll(d.names);
        weekly = d.weekly;
        start = d.start;
        System.arraycopy(d.week, 0, week, 0, week.length);
        swaps.clear();
        swaps.putAll(d.swaps);
    }
}
