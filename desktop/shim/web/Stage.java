package web;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;

import app.zwergentakt.Names;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Hält die offenen Bildschirme und Dialoge und verteilt, was auf dem Handy Android macht. */
public final class Stage {
    public static Application app;
    private static final Context ROOT = new Context();
    private static final List<Activity> pages = new ArrayList<>();
    private static final List<Dialog> dialogs = new ArrayList<>();
    private static final Thread MAIN = Thread.currentThread();
    private static boolean looking = true;

    private Stage() {}

    /** Ob der Aufruf aus einem eigenen Thread kommt. Nur dort darf gewartet werden. */
    public static boolean inside() {
        return Thread.currentThread() != MAIN;
    }

    public static void run(Application a, Intent first) {
        app = a;
        a.attach(ROOT);
        a.onCreate();
        start(first, -1);
        Js.back(Stage::back);
        Js.focus(true, () -> {
            looking = Js.focused();
            tell(looking);
        });
        // Wecker überstehen das Neuladen nicht, die App stellt sie wie nach dem Einschalten des Handys neu.
        Js.later(() -> send(new Intent(Intent.ACTION_BOOT_COMPLETED, null, a, Names.boot())), 500);
    }

    public static Activity top() {
        return pages.isEmpty() ? null : pages.get(pages.size() - 1);
    }

    public static boolean focused(Activity a) {
        return a == top() && dialogs.isEmpty();
    }

    private static void tell(boolean on) {
        Activity a = top();
        if (a != null && dialogs.isEmpty()) a.onWindowFocusChanged(on);
    }

    private static void show(Activity a, Bundle state) {
        a.attach(ROOT);
        if (app.calls != null) app.calls.onActivityCreated(a, state);
        a.create(state);
        if (a.isFinishing()) return;
        Js.add(Js.body(), a.box().el, -1);
    }

    private static void begin(Activity a) {
        Js.mark(a.box().el, "gone", false);
        if (app.calls != null) app.calls.onActivityStarted(a);
        a.started();
        Js.mark(Js.body(), "dark", false);
    }

    private static void end(Activity a) {
        Js.mark(a.box().el, "gone", true);
        a.stopped();
        if (app.calls != null) app.calls.onActivityStopped(a);
    }

    public static void send(Intent i) {
        BroadcastReceiver r = Names.receiver(i.page());
        if (r != null) r.onReceive(app, i);
    }

    public static void start(Intent i, int request) {
        if (i.page() == null) {
            outside(i, request);
            return;
        }
        // Darauf folgt immer ein Neustart, also das Neuladen der Seite.
        if ((i.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0) return;
        for (int k = 0; k < pages.size(); k++) if (pages.get(k).getClass() == i.page() && Names.single(i.page())) {
            while (pages.size() > k + 1) top().finish();
            top().again(i);
            return;
        }
        Activity a = Names.page(i.page()), before = top();
        if (a == null) throw new ActivityNotFoundException();
        a.open(i, request);
        if (before != null) tell(false);
        pages.add(a);
        show(a, null);
        if (a.isFinishing()) return;
        begin(a);
        if (before != null) end(before);
        tell(looking);
    }

    public static void finish(Activity a) {
        boolean first = a == top();
        if (first && pages.size() == 1 && a.box().isAttachedToWindow() && Names.single(a.getClass())) return;
        if (first) tell(false);
        pages.remove(a);
        Activity b = top();
        if (first && b != null) begin(b);
        end(a);
        a.destroyed();
        Js.remove(a.box().el);
        if (b == null) return;
        if (a.request >= 0) b.answered(a.request, a.result, a.answer);
        if (first) tell(looking);
    }

    public static void recreate(Activity a) {
        int k = pages.indexOf(a);
        Bundle b = new Bundle();
        a.save(b);
        for (Dialog d : new ArrayList<>(dialogs)) d.dismiss();
        end(a);
        a.destroyed();
        Js.remove(a.box().el);
        Activity n = Names.page(a.getClass());
        n.open(a.getIntent(), a.request);
        pages.set(k, n);
        show(n, b);
        begin(n);
        tell(looking);
    }

    // ---------------------------------------------------------------- Dialoge

    public static void show(Dialog d) {
        if (dialogs.isEmpty()) tell(false);
        dialogs.add(d);
        Js.add(Js.body(), d.view().el, -1);
        Js.first(d.view().el);
    }

    public static void hide(Dialog d) {
        dialogs.remove(d);
        Js.remove(d.view().el);
        if (dialogs.isEmpty()) tell(looking);
    }

    /** Escape oder die Zurück-Taste. */
    private static void back() {
        if (!dialogs.isEmpty()) dialogs.get(dialogs.size() - 1).cancel();
        else if (top() != null) top().onBackPressed();
    }

    // ---------------------------------------------------------------- Andere Programme

    private static void outside(Intent i, int request) {
        String a = String.valueOf(i.getAction());
        switch (a) {
            case Intent.ACTION_CHOOSER:
                share((Intent) i.extra(Intent.EXTRA_INTENT), i.getStringExtra(Intent.EXTRA_TITLE));
                return;
            case Intent.ACTION_SEND:
                share(i, "");
                return;
            case Intent.ACTION_VIEW:
            case Intent.ACTION_DIAL:
            case Intent.ACTION_SENDTO:
                Js.open(mail(i));
                return;
            case Intent.ACTION_OPEN_DOCUMENT:
            case Intent.ACTION_GET_CONTENT:
                Js.pick(types(i), i.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false), a.equals(Intent.ACTION_OPEN_DOCUMENT), s -> answer(request, s));
                return;
            case Intent.ACTION_CREATE_DOCUMENT:
                Js.create(String.valueOf(i.getStringExtra(Intent.EXTRA_TITLE)), String.valueOf(i.getType()), s -> answer(request, s));
                return;
            case Intent.ACTION_OPEN_DOCUMENT_TREE:
                Js.folder(s -> answer(request, s));
                return;
            case MediaStore.ACTION_IMAGE_CAPTURE:
                Js.pick("camera", false, false, s -> photo((Uri) i.extra(MediaStore.EXTRA_OUTPUT), request, s));
                return;
            default:
                throw new ActivityNotFoundException(a);
        }
    }

    private static String types(Intent i) {
        String[] more = i.getStringArrayExtra(Intent.EXTRA_MIME_TYPES);
        return more != null ? String.join(",", more) : String.valueOf(i.getType());
    }

    private static String mail(Intent i) {
        String u = String.valueOf(i.getData());
        if (!u.startsWith("mailto:")) return u;
        String[] to = i.getStringArrayExtra(Intent.EXTRA_EMAIL);
        if (to != null && u.equals("mailto:")) u += String.join(",", to);
        String subject = i.getStringExtra(Intent.EXTRA_SUBJECT), text = i.getStringExtra(Intent.EXTRA_TEXT);
        if (subject != null) u += (u.contains("?") ? "&" : "?") + "subject=" + Uri.encode(subject);
        if (text != null) u += (u.contains("?") ? "&" : "?") + "body=" + Uri.encode(text);
        return u;
    }

    private static void share(Intent i, String title) {
        if (Intent.ACTION_SEND_MULTIPLE.equals(i.getAction())) {
            try {
                for (Object x : (java.util.List<?>) i.extra(Intent.EXTRA_STREAM)) {
                    byte[] b = ContentResolver.all((Uri) x);
                    if (b != null) Js.pack(((Uri) x).getLastPathSegment(), String.valueOf(i.getType()), b);
                }
            } catch (IOException e) {
                throw new ActivityNotFoundException();
            }
            Js.sharePack(title, i.getStringExtra(Intent.EXTRA_TEXT));
            return;
        }
        Uri u = (Uri) i.extra(Intent.EXTRA_STREAM);
        if (u == null) {
            Js.share(title, i.getStringExtra(Intent.EXTRA_TEXT));
            return;
        }
        try {
            byte[] b = ContentResolver.all(u);
            if (b != null) Js.shareFile(u.getLastPathSegment(), String.valueOf(i.getType()), b);
        } catch (IOException e) {
            throw new ActivityNotFoundException();
        }
    }

    private static void answer(int request, String uris) {
        Activity a = top();
        if (a == null) return;
        if (uris == null || uris.isEmpty()) {
            a.answered(request, Activity.RESULT_CANCELED, null);
            return;
        }
        String[] all = uris.split("\n");
        Intent data = new Intent();
        data.setData(Uri.parse(all[0]));
        if (all.length > 1) {
            ClipData c = ClipData.newRawUri("", Uri.parse(all[0]));
            for (int i = 1; i < all.length; i++) c.addItem(new ClipData.Item(Uri.parse(all[i])));
            data.setClipData(c);
        }
        a.answered(request, Activity.RESULT_OK, data);
    }

    private static void photo(Uri to, int request, String from) {
        if (from == null || from.isEmpty()) {
            answer(request, "");
            return;
        }
        try (OutputStream out = app.getContentResolver().openOutputStream(to, "wt")) {
            out.write(Js.picked(from));
        } catch (IOException e) {
            answer(request, "");
            return;
        }
        top().answered(request, Activity.RESULT_OK, null);
    }
}
