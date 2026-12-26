package app.zwergentakt;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.zxing.common.BitMatrix;

import java.util.function.Consumer;

/** Alle Fragen rund um Passwort und Einladungscode. */
final class VaultForm {
    private static final int SHORTEST = 8;

    private VaultForm() {}

    static String state(MainActivity a) {
        if (Keys.password(a)) return T.t("Eingeschaltet. Neue Sicherungen öffnet nur dein Passwort.");
        if (Keys.invited(a)) return T.t("Nicht nötig. Sicherungen öffnet der Einladungscode eures gemeinsamen Profils.");
        return T.t("Freiwillig. Ohne Passwort kann jeder mit dieser App deine Sicherung öffnen.");
    }

    /** Vor der ersten Sicherung einmal fragen. */
    static void before(MainActivity a, Runnable then) {
        if (Keys.asked(a)) {
            then.run();
            return;
        }
        new AlertDialog.Builder(a).setTitle(T.t("Sicherung mit Passwort schützen?"))
                .setMessage(T.t("Die Sicherung wird immer verschlüsselt. Mit einem Passwort kannst nur du sie öffnen. Ohne Passwort kann sie jeder öffnen, der die Datei und diese App hat."))
                .setPositiveButton(T.t("Passwort festlegen"), (d, w) -> password(a, then))
                .setNegativeButton(T.t("Ohne Passwort"), (d, w) -> {
                    Keys.noPassword(a);
                    then.run();
                }).show();
    }

    private static LinearLayout box(MainActivity a) {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        return box;
    }

    private static ScrollView scroll(MainActivity a, LinearLayout box) {
        ScrollView s = new ScrollView(a);
        s.addView(box);
        return s;
    }

    private static void hide(EditText e, boolean hidden) {
        int at = e.getSelectionEnd();
        e.setInputType(InputType.TYPE_CLASS_TEXT | (hidden ? InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD));
        e.setTypeface(Ui.BODY);
        e.setSelection(Math.max(0, at));
    }

    private static void reveal(MainActivity a, LinearLayout box, EditText... fields) {
        CheckBox c = new CheckBox(a);
        c.setText(T.t("Passwort anzeigen"));
        c.setTextColor(Ui.TEXT);
        c.setTypeface(Ui.BODY);
        c.setMinHeight(Ui.dp(a, 48));
        c.setOnCheckedChangeListener((v, on) -> {
            for (EditText f : fields) hide(f, !on);
        });
        for (EditText f : fields) hide(f, true);
        box.addView(c, Ui.full(a, 4));
    }

    static void password(MainActivity a) {
        password(a, () -> {});
    }

    private static void password(MainActivity a, Runnable then) {
        LinearLayout box = box(a);
        box.addView(Ui.text(a, T.t("Mindestens {0} Zeichen, zum Beispiel vier zufällige Wörter. Niemand kann das Passwort wiederherstellen. Bewahre es deshalb gut auf, am besten in deinem Passwortmanager.", SHORTEST), 15, Ui.DIM));
        EditText one = a.field(T.t("Passwort"), ""), two = a.field(T.t("Passwort wiederholen"), "");
        box.addView(one, Ui.full(a, 10));
        box.addView(two, Ui.full(a, 8));
        reveal(a, box, one, two);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(T.t("Passwort für Sicherungen")).setView(scroll(a, box))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null);
        if (Keys.password(a)) b.setNeutralButton(T.t("Entfernen"), (d, w) -> {
            Keys.password(a, null);
            AutoBackup.again(a, a.store);
            a.toast(T.t("Entfernt. Ältere Sicherungen brauchen weiter das bisherige Passwort."));
            a.render();
            then.run();
        });
        AlertDialog d = b.show();
        // Erst schließen, wenn die Eingabe passt.
        TextView save = d.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setOnClickListener(v -> {
            String p = one.getText().toString();
            if (p.length() < SHORTEST) {
                a.toast(T.t("Das Passwort braucht mindestens {0} Zeichen.", SHORTEST));
                return;
            }
            if (!p.equals(two.getText().toString())) {
                a.toast(T.t("Die beiden Passwörter sind verschieden."));
                return;
            }
            save.setEnabled(false);
            // Auf älteren Handys dauert die Berechnung einige Sekunden.
            save.setText(T.t("Moment"));
            new Thread(() -> {
                Vault.Lock l = Vault.password(p);
                a.handler.post(() -> {
                    Keys.password(a, l);
                    AutoBackup.again(a, a.store);
                    if (a.isDestroyed()) return;
                    d.dismiss();
                    a.toast(T.t("Passwort gespeichert"));
                    a.render();
                    then.run();
                });
            }).start();
        });
    }

    /** Öffnet eine Sicherung und fragt nur, wenn dieses Handy den Schlüssel nicht kennt. */
    static void unlock(MainActivity a, String text, Consumer<String> done) {
        try {
            done.accept(Keys.open(a, text));
        } catch (Vault.Locked e) {
            ask(a, text, e, done);
        } catch (org.json.JSONException e) {
            bad(a, e);
        }
    }

    private static void bad(MainActivity a, org.json.JSONException e) {
        a.toast("Neuere Version".equals(e.getMessage()) ? T.t("Bitte aktualisiere Zwergentakt auf diesem Handy.") : T.t("Das ist keine gültige Sicherung. Es wurde nichts geändert."));
    }

    private static void ask(MainActivity a, String text, Vault.Locked need, Consumer<String> done) {
        LinearLayout box = box(a);
        box.addView(Ui.text(a, need.password ? T.t("Gib das Passwort ein, mit dem du diese Sicherung geschützt hast.")
                : T.t("Diese Sicherung öffnet der Einladungscode eures gemeinsamen Profils. Er steht auf dem anderen Handy unter Mehr, Gemeinsames Profil, Einladen."), 15, Ui.DIM));
        EditText field = a.field(need.password ? T.t("Passwort") : T.t("Einladungscode"), "");
        box.addView(field, Ui.full(a, 10));
        if (need.password) reveal(a, box, field);
        else letters(field);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(T.t("Sicherung öffnen")).setView(scroll(a, box))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Öffnen"), null);
        if (need.code) b.setNeutralButton(T.t("Code scannen"), (d, w) -> a.scan(c -> attempt(a, text, c, need, done, null)));
        AlertDialog d = b.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> attempt(a, text, field.getText().toString(), need, done, d));
    }

    /** shown == null nach dem Scannen, dann öffnet sich die Frage bei einem falschen Code neu. */
    private static void attempt(MainActivity a, String text, String typed, Vault.Locked need, Consumer<String> done, AlertDialog shown) {
        TextView open = shown == null ? null : shown.getButton(AlertDialog.BUTTON_POSITIVE);
        if (open != null) {
            open.setEnabled(false);
            open.setText(T.t("Moment"));
        }
        new Thread(() -> {
            String plain = null;
            org.json.JSONException broken = null;
            try {
                plain = Vault.open(text, typed);
            } catch (Vault.Locked e) {
                // Die Meldung folgt unten.
            } catch (org.json.JSONException e) {
                broken = e;
            }
            String result = plain;
            org.json.JSONException problem = broken;
            a.handler.post(() -> {
                if (a.isDestroyed()) return;
                if (result == null && problem == null) {
                    a.toast(need.password ? T.t("Das Passwort stimmt nicht.") : T.t("Der Code stimmt nicht."));
                    if (open != null) {
                        open.setEnabled(true);
                        open.setText(T.t("Öffnen"));
                    } else {
                        ask(a, text, need, done);
                    }
                    return;
                }
                if (shown != null) shown.dismiss();
                if (problem != null) bad(a, problem);
                else done.accept(result);
            });
        }).start();
    }

    private static void letters(EditText e) {
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setTypeface(Ui.BODY);
    }

    // ---------------------------------------------------------------- Gemeinsames Profil

    /** Der Code als Bild und Text zum Einladen. */
    static void invitation(MainActivity a, LinearLayout box, String code) {
        BitMatrix q = Codes.qr(code);
        int n = q.getWidth(), edge = 3, size = n + 2 * edge;
        int[] p = new int[size * size];
        java.util.Arrays.fill(p, Color.WHITE);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (q.get(x, y)) p[(y + edge) * size + x + edge] = Color.BLACK;
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(a.getResources(), Bitmap.createBitmap(p, size, size, Bitmap.Config.ARGB_8888));
        d.setFilterBitmap(false);
        ImageView i = new ImageView(a);
        i.setImageDrawable(d);
        i.setContentDescription(T.t("Einladungscode als QR-Code"));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Ui.dp(a, 200), Ui.dp(a, 200));
        l.gravity = Gravity.CENTER_HORIZONTAL;
        l.topMargin = Ui.dp(a, 14);
        box.addView(i, l);
        TextView t = Ui.head(a, code, 18);
        t.setGravity(Gravity.CENTER);
        t.setTextIsSelectable(true);
        box.addView(t, Ui.full(a, 10));
        box.addView(Ui.button(a, T.t("Code senden"), false, v -> a.share(T.t("Einladungscode für Zwergentakt: {0}", code), T.t("Code senden"))), Ui.full(a, 10));
        box.addView(Ui.text(a, T.t("Gib den Code nur dem anderen Elternteil. Hast du kein eigenes Passwort festgelegt, öffnet er auch deine Sicherungen. Bewahre ihn deshalb außerhalb des Handys auf."), 14, Ui.DIM), Ui.full(a, 10));
    }

    /** Verschlüsselt eine gemeinsame Datei aus der Zeit vor Version 3.2. */
    static void encrypt(MainActivity a) {
        new AlertDialog.Builder(a).setTitle(T.t("Gemeinsames Profil verschlüsseln?"))
                .setMessage(T.t("Danach steht in der Datei nichts mehr lesbar.\n\n1. Bringe zuerst die App auf allen Handys mindestens auf Version 3.2.\n2. Verschlüssle hier.\n3. Gib auf jedem anderen Handy einmal den neuen Einladungscode ein.\n\nBis dahin tragen die anderen einfach weiter ein. Danach wird alles zusammengeführt."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Verschlüsseln"), (d, w) -> {
                    Sync.code(a, a.store.id, Vault.newCode());
                    a.render();
                    a.more.familyCreated();
                    a.syncNow();
                }).show();
    }

    static void enterCode(MainActivity a) {
        LinearLayout box = box(a);
        box.addView(Ui.text(a, T.t("Das gemeinsame Profil ist verschlüsselt. Den Code zeigt das andere Handy unter Mehr, Gemeinsames Profil, Einladen."), 15, Ui.DIM));
        EditText field = a.field(T.t("Einladungscode"), "");
        letters(field);
        box.addView(field, Ui.full(a, 10));
        AlertDialog d = new AlertDialog.Builder(a).setTitle(T.t("Einladungscode")).setView(scroll(a, box))
                .setNegativeButton(T.t("Später"), null).setPositiveButton(T.t("Öffnen"), null)
                .setNeutralButton(T.t("Code scannen"), (x, w) -> a.scan(c -> {
                    if (!use(a, c)) enterCode(a);
                })).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (use(a, field.getText().toString())) d.dismiss();
        });
    }

    private static boolean use(MainActivity a, String typed) {
        String code = Vault.readCode(typed);
        if (code == null) {
            a.toast(T.t("Der Code besteht aus fünf Gruppen mit je vier Zeichen."));
            return false;
        }
        Sync.code(a, a.store.id, code);
        a.askCode = true;
        a.handler.postDelayed(a::syncNow, 300);
        return true;
    }
}
