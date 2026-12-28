package app.zwergentakt;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.util.function.Consumer;
import java.util.function.Function;

/** Nimmt eine Sprachnotiz auf und speichert sie, ohne andere Angabe im Tagebuch. Auf Wunsch entsteht dabei auch der Text, siehe Scribe. */
final class Voice {
    static final String NAME = "Sprachnotiz";
    private static final int LIMIT = 5 * 60_000;
    /** Eine Sprachnachricht geht an alle Handys der Familie und bleibt deshalb kurz und klein. */
    static final int MESSAGE = 20_000;
    /** Läuft gerade; wird beendet und gespeichert, wenn die App in den Hintergrund geht. */
    private static Voice active;
    private static MediaPlayer player;
    private static File current;
    /** Meldet dem Knopf der laufenden Aufnahme, dass sie endet. */
    private static Runnable stopped;

    private final Activity a;
    /** Bekommt den Text der Aufnahme, ohne Text NAME. */
    private final Consumer<String> done;
    /** Legt den Eintrag mit diesem Text an und nennt den Platz für die Aufnahme, null = Tagebuch. */
    private final Function<String, File> place;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaRecorder recorder;
    private File file;
    private long start;
    private AlertDialog dialog;
    /** Nur beim Mitschreiben, sonst null. */
    private volatile Scribe scribe;
    private Tape tape;
    private TextView words;
    /** Die Aufnahme ist fertig, offen ist nur noch die Frage nach dem Text. */
    private boolean asking;
    /** Schreibt eine fertige Aufnahme auf. */
    private boolean reading;

    private final boolean message;

    private Voice(Activity a, Function<String, File> place, boolean message, Consumer<String> done) {
        this.a = a;
        this.message = message;
        this.place = place;
        this.done = done;
    }

    /** done läuft nach dem Speichern. Beim ersten Mal fragt Android nach dem Mikrofon, dann noch einmal tippen. */
    static void record(Activity a, Runnable done) {
        record(a, null, false, s -> done.run());
    }

    static void record(Activity a, Function<String, File> place, Runnable done) {
        record(a, place, false, s -> done.run());
    }

    /** Kurze Nachricht in eine Datei. */
    static void message(Activity a, File to, Consumer<String> done) {
        record(a, s -> to, true, done);
    }

    private static void record(Activity a, Function<String, File> place, boolean message, Consumer<String> done) {
        if (active != null) return;
        if (a.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, 2);
            return;
        }
        stopPlaying();
        ScribeForm.first(a, () -> {
            if (active == null) new Voice(a, place, message, done).begin();
        });
    }

    static void leave() {
        if (active != null && active.reading) active.drop();
        else if (active != null && active.asking) active.keep(NAME);
        else if (active != null) active.end(true, false);
        stopPlaying();
    }

    @SuppressWarnings("deprecation")
    private void begin() {
        try {
            file = Media.temp(a, ".m4a");
            boolean writes = Scribe.mode(a) != Scribe.OFF;
            if (writes) words = Ui.text(a, T.t("Hier erscheint gleich der Text."), 16, Ui.TEXT);
            // Zuerst das Mikrofon: Ist es belegt, soll auch die Erkennung nicht anlaufen.
            if (writes && Scribe.FED) {
                tape = new Tape(file, message, message ? MESSAGE : LIMIT, s -> {
                    if (scribe != null) scribe.hear(s);
                }, () -> handler.post(() -> end(true, true)));
            } else record();
            if (writes) scribe = Scribe.start(a, this::show);
        } catch (IOException | RuntimeException e) {
            if (recorder != null) recorder.release();
            android.widget.Toast.makeText(a, T.t("Das Mikrofon ist gerade nicht frei."), android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        active = this;
        start = SystemClock.elapsedRealtime();
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(T.t("Aufnahme läuft")).setMessage("0:00").setCancelable(false)
                .setPositiveButton(T.t("Fertig"), (d, w) -> end(true, true)).setNegativeButton(T.t("Verwerfen"), (d, w) -> end(false, false));
        if (words != null) b.setView(window(words));
        dialog = dim(b.show());
        tick();
    }

    /** Ein kleines Feld, das bei langem Text mitrollt. */
    private View window(TextView text) {
        ScrollView s = new ScrollView(a);
        text.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        s.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
        s.addView(text);
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 12), Ui.dp(a, 20), 0);
        box.addView(s, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 130)));
        return box;
    }

    private void show(String s) {
        if (active != this || s.isEmpty()) return;
        words.setText(s);
        ScrollView v = (ScrollView) words.getParent();
        if (v != null) v.post(() -> v.fullScroll(View.FOCUS_DOWN));
    }

    /** Hält das Display an. Im Nachtmodus bleibt auch der Dialog dunkel. */
    private AlertDialog dim(AlertDialog d) {
        WindowManager.LayoutParams p = d.getWindow().getAttributes();
        p.flags |= WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        p.screenBrightness = a.getWindow().getAttributes().screenBrightness;
        d.getWindow().setAttributes(p);
        return d;
    }

    /** Aufnahme ohne Mitschreiben. */
    @SuppressWarnings("deprecation")
    private void record() throws IOException {
        recorder = new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioSamplingRate(message ? 16000 : 44100);
        recorder.setAudioEncodingBitRate(message ? 24000 : 64000);
        recorder.setMaxDuration(message ? MESSAGE : LIMIT);
        recorder.setOnInfoListener((r, what, extra) -> {
            if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) end(true, true);
        });
        recorder.setOutputFile(file.getPath());
        recorder.prepare();
        recorder.start();
    }

    private void tick() {
        if (active != this || asking) return;
        long s = (SystemClock.elapsedRealtime() - start) / 1000;
        dialog.setMessage(String.format(java.util.Locale.GERMANY, "%d:%02d", s / 60, s % 60) + (message ? " / 0:" + MESSAGE / 1000 : ""));
        handler.postDelayed(this::tick, 500);
    }

    /** ask = nach dem Text fragen. Geht die App in den Hintergrund, bleibt es bei der Aufnahme. */
    private void end(boolean save, boolean ask) {
        if (active != this || asking) return;
        boolean good = stop() && save;
        dialog.dismiss();
        if (!good || !ask || scribe == null) {
            if (scribe != null) scribe.cancel();
            if (good) keep(NAME);
            else {
                active = null;
                file.delete();
            }
            return;
        }
        asking = true;
        dialog = dim(new AlertDialog.Builder(a).setTitle(T.t("Sprachnotiz")).setMessage(T.t("Der Text wird fertig …")).setCancelable(false).show());
        scribe.finish(this::ask);
    }

    private boolean stop() {
        if (tape != null) return tape.end();
        try {
            recorder.stop();
            return true;
        } catch (RuntimeException e) {
            // Zu kurz, es gibt noch keinen Ton.
            return false;
        } finally {
            recorder.release();
        }
    }

    private void ask(String text) {
        if (active != this) return;
        dialog.dismiss();
        if (text.isEmpty()) {
            String why = scribe.problem();
            keep(NAME);
            if (why.isEmpty()) android.widget.Toast.makeText(a, T.t("Kein Text erkannt. Die Aufnahme ist gespeichert."), android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        EditText e = area(text);
        dialog = dim(new AlertDialog.Builder(a).setTitle(T.t("Text übernehmen?")).setMessage(T.t("Lies ihn kurz durch, du kannst ihn noch ändern. Die Aufnahme wird in jedem Fall gespeichert."))
                .setView(window(e)).setCancelable(false)
                .setPositiveButton(T.t("Übernehmen"), (d, w) -> keep(e.getText().toString().trim()))
                .setNegativeButton(T.t("Nur die Aufnahme"), (d, w) -> keep(NAME)).show());
    }

    // ---------------------------------------------------------------- Text zu einer fertigen Aufnahme

    /** Ob sich eine fertige Aufnahme aufschreiben lässt. Im Browser hört die Erkennung nur dem Mikrofon zu. */
    static boolean reads(Activity a) {
        return Scribe.FED && !Scribe.modes(a).isEmpty();
    }

    /** keep bekommt den Text, wenn er übernommen wird, null = nur zeigen. */
    static void read(Activity a, File f, Consumer<String> keep) {
        if (active != null) return;
        stopPlaying();
        ScribeForm.need(a, () -> new Voice(a, null, false, keep).read(f));
    }

    private void read(File f) {
        words = Ui.text(a, T.t("Hier erscheint gleich der Text."), 16, Ui.TEXT);
        active = this;
        asking = reading = true;
        dialog = dim(new AlertDialog.Builder(a).setTitle(T.t(DiaryPage.WRITE)).setView(window(words)).setCancelable(false)
                .setNegativeButton(T.t("Abbrechen"), (d, w) -> drop()).show());
        scribe = Scribe.read(a, f, this::show, s -> {
            if (active != this) return;
            String text = s.text();
            drop();
            if (text.isEmpty()) {
                android.widget.Toast.makeText(a, s.problem().isEmpty() ? T.t("Kein Text erkannt.") : T.t("Das hat gerade nicht geklappt. Fehlt noch das Sprachpaket, lädt Android es jetzt. Versuche es später noch einmal."), android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            if (done == null) {
                new AlertDialog.Builder(a).setTitle(T.t("Sprachnachricht")).setMessage(text).setPositiveButton(T.t("Fertig"), null).show();
                return;
            }
            EditText e = area(text);
            new AlertDialog.Builder(a).setTitle(T.t("Text übernehmen?")).setView(window(e)).setCancelable(false)
                    .setPositiveButton(T.t("Übernehmen"), (d, w) -> {
                        String t = e.getText().toString().trim();
                        if (!t.isEmpty()) done.accept(t);
                    }).setNegativeButton(T.t("Abbrechen"), null).show();
        });
    }

    /** Beendet das Aufschreiben, die Aufnahme bleibt, wie sie ist. */
    private void drop() {
        active = null;
        scribe.cancel();
        dialog.dismiss();
    }

    private EditText area(String text) {
        EditText e = new EditText(a);
        e.setText(text);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(16);
        e.setBackground(null);
        return e;
    }

    private void keep(String text) {
        if (active != this) return;
        active = null;
        if (scribe != null) scribe.cancel();
        if (dialog.isShowing()) dialog.dismiss();
        String title = text.isEmpty() ? NAME : text;
        boolean kept = Media.keep(file, place == null ? diary(title) : place.apply(title));
        if (!message || !kept) android.widget.Toast.makeText(a, kept ? T.t("Sprachnotiz gespeichert") : T.t("Die Aufnahme konnte nicht gespeichert werden."), android.widget.Toast.LENGTH_SHORT).show();
        done.accept(title);
    }

    private File diary(String text) {
        Store s = new Store(a);
        Event e = new Event();
        e.type = Event.NOTE;
        e.at = System.currentTimeMillis();
        e.text = text;
        s.events.add(e);
        s.save();
        return Media.voice(a, s.id, e);
    }

    static boolean playing(File f) {
        return player != null && f.equals(current);
    }

    /** Spielt ab oder stoppt. changed läuft bei jedem Wechsel, auch am Ende. */
    static void play(File f, Runnable changed) {
        boolean same = playing(f);
        // Es läuft immer nur eine Aufnahme.
        if (player != null) {
            Runnable before = stopped;
            stopPlaying();
            before.run();
        }
        if (same) return;
        player = new MediaPlayer();
        current = f;
        stopped = changed;
        try {
            player.setDataSource(f.getPath());
            player.setOnCompletionListener(m -> {
                stopPlaying();
                changed.run();
            });
            player.prepare();
            player.start();
        } catch (IOException | RuntimeException e) {
            stopPlaying();
        }
        changed.run();
    }

    static void stopPlaying() {
        if (player != null) player.release();
        player = null;
    }
}
