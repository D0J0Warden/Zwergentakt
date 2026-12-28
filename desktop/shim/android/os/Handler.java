package android.os;

import java.util.ArrayList;
import java.util.List;

import web.Js;

/** Aufgaben laufen immer nacheinander in der Seite, auch wenn sie aus einem Thread kommen. */
public class Handler {
    private static final class Task {
        Runnable r;
        int id;
    }

    private final List<Task> tasks = new ArrayList<>();

    public Handler() {}

    public Handler(Looper l) {}

    public final boolean post(Runnable r) {
        return postDelayed(r, 0);
    }

    public final boolean postDelayed(Runnable r, long ms) {
        Task t = new Task();
        t.r = r;
        tasks.add(t);
        t.id = Js.later(() -> {
            tasks.remove(t);
            r.run();
        }, Math.max(0, Math.min(ms, Integer.MAX_VALUE)));
        return true;
    }

    public final void removeCallbacks(Runnable r) {
        for (Task t : new ArrayList<>(tasks)) if (t.r == r) {
            Js.cancel(t.id);
            tasks.remove(t);
        }
    }

    public final void removeCallbacksAndMessages(Object token) {
        for (Task t : tasks) Js.cancel(t.id);
        tasks.clear();
    }
}
