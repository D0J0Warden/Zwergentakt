package app.zwergentakt;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.PersistableBundle;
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

    /** Die zuletzt geöffnete Sicherung ging mit dem Wiederherstellungscode auf. */
    private static boolean recovered;
    /** Diese Sicherung ist eingelesen, nun fehlt ein neues Passwort. */
    private static boolean renew;

    private VaultForm() {}

    static String state(MainActivity a) {
        if (Keys.password(a)) return T.t("Eingeschaltet. Neue Sicherungen sind mit deinem Passwort geschützt.");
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
        box.addView(Ui.text(a, T.t("Mindestens {0} Zeichen, zum Beispiel vier zufällige Wörter. Danach bekommst du einen Wiederherstellungscode, falls du das Passwort einmal vergisst.", SHORTEST), 15, Ui.DIM));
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
                    if (Keys.kept(a)) then.run();
                    else recovery(a, then);
                });
            }).start();
        });
    }

    // ---------------------------------------------------------------- Wiederherstellungscode

    static String recoveryState(MainActivity a) {
        return Keys.kept(a) ? T.t("Gesichert. Er öffnet deine Sicherungen, falls du das Passwort vergisst.") : T.t("Noch nicht gesichert. Tippe hier und speichere ihn ab.");
    }

    static void recovery(MainActivity a) {
        recovery(a, () -> {});
    }

    private static void recovery(MainActivity a, Runnable then) {
        if (Keys.recovery(a).isEmpty()) {
            Keys.newRecovery(a);
            AutoBackup.again(a, a.store);
        }
        String code = Keys.recovery(a);
        LinearLayout box = box(a);
        box.addView(Ui.text(a, T.t("Passwort vergessen? Dann öffnet dieser Code deine Sicherungen, ähnlich wie die PUK beim Handy. Er gilt für alle Sicherungen ab jetzt."), 15, Ui.DIM));
        TextView t = Ui.head(a, code, 19);
        t.setGravity(Gravity.CENTER);
        t.setTextIsSelectable(true);
        t.setPadding(0, Ui.dp(a, 16), 0, Ui.dp(a, 16));
        t.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
        box.addView(t, Ui.full(a, 14));
        box.addView(Ui.button(a, T.t("Als Datei speichern"), false, v -> a.saveRecovery()), Ui.full(a, 10));
        box.addView(Ui.button(a, T.t("Kopieren"), false, v -> copy(a, code)), Ui.full(a, 8));
        box.addView(Ui.button(a, T.t("Teilen"), false, v -> a.share(recoveryText(code), T.t("Wiederherstellungscode"))), Ui.full(a, 8));
        box.addView(Ui.text(a, T.t("Bewahre ihn außerhalb dieses Handys und nicht neben der Sicherung auf, zum Beispiel im Passwortmanager oder ausgedruckt. Wer Code und Sicherung hat, kann alles lesen."), 14, Ui.DIM), Ui.full(a, 12));
        new AlertDialog.Builder(a).setTitle(T.t("Dein Wiederherstellungscode")).setView(scroll(a, box)).setCancelable(false)
                .setPositiveButton(T.t("Ist gesichert"), (d, w) -> {
                    Keys.kept(a, true);
                    a.render();
                    then.run();
                }).setNegativeButton(T.t("Später"), (d, w) -> {
                    a.render();
                    then.run();
                }).show();
    }

    static String recoveryText(String code) {
        return T.t("Wiederherstellungscode für Zwergentakt: {0}\n\nEr öffnet deine Sicherungen, falls du das Passwort vergisst: Mehr, Daten und Sicherung, Sicherung einlesen, dann „Passwort vergessen“.", code);
    }

    private static void copy(MainActivity a, String code) {
        ClipData c = ClipData.newPlainText(T.t("Wiederherstellungscode"), code);
        // Android zeigt den Inhalt dann nicht in der Vorschau an.
        PersistableBundle hidden = new PersistableBundle();
        hidden.putBoolean("android.content.extra.IS_SENSITIVE", true);
        c.getDescription().setExtras(hidden);
        a.getSystemService(ClipboardManager.class).setPrimaryClip(c);
        a.toast(T.t("Code kopiert"));
    }

    /** Nach dem Einlesen: Wer das Passwort vergessen hat, legt gleich ein neues fest. */
    static void restored() {
        renew = recovered;
        recovered = false;
    }

    /** Fragt erst, wenn die Seite nach dem Einlesen neu aufgebaut ist. Sonst verschwände die Frage gleich wieder. */
    static void renew(MainActivity a) {
        if (!renew) return;
        renew = false;
        new AlertDialog.Builder(a).setTitle(T.t("Neues Passwort festlegen?"))
                .setMessage(T.t("Deine Daten sind wieder da. Das neue Passwort gilt für alle Sicherungen ab jetzt. Ältere öffnet weiter dein bisheriger Code."))
                .setPositiveButton(T.t("Passwort festlegen"), (d, w) -> password(a)).setNegativeButton(T.t("Später"), null).show();
    }

    /** Öffnet eine Sicherung und fragt nur, wenn dieses Handy den Schlüssel nicht kennt. */
    static void unlock(MainActivity a, String text, Consumer<String> done) {
        recovered = false;
        try {
            done.accept(Keys.open(a, text));
        } catch (Vault.Locked e) {
            ask(a, text, e, false, done);
        } catch (org.json.JSONException e) {
            bad(a, e);
        }
    }

    private static void bad(MainActivity a, org.json.JSONException e) {
        a.toast("Neuere Version".equals(e.getMessage()) ? T.t("Bitte aktualisiere Zwergentakt auf diesem Handy.") : T.t("Das ist keine gültige Sicherung. Es wurde nichts geändert."));
    }

    /** forgot = statt des Passworts den Wiederherstellungscode eingeben. */
    private static void ask(MainActivity a, String text, Vault.Locked need, boolean forgot, Consumer<String> done) {
        LinearLayout box = box(a);
        boolean password = need.password && !forgot;
        box.addView(Ui.text(a, forgot ? T.t("Gib den Wiederherstellungscode ein, den du beim Festlegen des Passworts gespeichert hast. Danach kannst du ein neues Passwort wählen.")
                : password ? T.t("Gib das Passwort ein, mit dem du diese Sicherung geschützt hast.")
                : T.t("Diese Sicherung öffnet der Einladungscode eures gemeinsamen Profils. Er steht auf dem anderen Handy unter Mehr, Gemeinsames Profil, Einladen."), 15, Ui.DIM));
        EditText field = a.field(password ? T.t("Passwort") : forgot ? T.t("Wiederherstellungscode") : T.t("Einladungscode"), "");
        box.addView(field, Ui.full(a, 10));
        if (password) reveal(a, box, field);
        else letters(field);
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(forgot ? T.t("Passwort vergessen") : T.t("Sicherung öffnen")).setView(scroll(a, box))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Öffnen"), null);
        if (password) b.setNeutralButton(T.t("Passwort vergessen"), (d, w) -> {
            if (need.code) ask(a, text, need, true, done);
            else noRecovery(a);
        });
        else if (!forgot) b.setNeutralButton(T.t("Code scannen"), (d, w) -> a.scan(c -> attempt(a, text, c, need, false, done, null)));
        AlertDialog d = b.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> attempt(a, text, field.getText().toString(), need, forgot, done, d));
    }

    private static void noRecovery(MainActivity a) {
        new AlertDialog.Builder(a).setTitle(T.t("Kein Wiederherstellungscode"))
                .setMessage(T.t("Diese Sicherung stammt aus der Zeit vor dem Wiederherstellungscode. Sie lässt sich nur mit dem Passwort öffnen. Auf dem Handy, das sie gespeichert hat, kannst du eine neue Sicherung anlegen."))
                .setPositiveButton(T.t("Verstanden"), null).show();
    }

    /** shown == null nach dem Scannen, dann öffnet sich die Frage bei einem falschen Code neu. */
    private static void attempt(MainActivity a, String text, String typed, Vault.Locked need, boolean forgot, Consumer<String> done, AlertDialog shown) {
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
                    a.toast(need.password && !forgot ? T.t("Das Passwort stimmt nicht.") : T.t("Der Code stimmt nicht."));
                    if (open != null) {
                        open.setEnabled(true);
                        open.setText(T.t("Öffnen"));
                    } else {
                        ask(a, text, need, forgot, done);
                    }
                    return;
                }
                if (shown != null) shown.dismiss();
                if (problem != null) bad(a, problem);
                else {
                    recovered = need.password && Vault.readCode(typed) != null;
                    done.accept(result);
                }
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
    static void encrypt(MainActivity a, int id) {
        new AlertDialog.Builder(a).setTitle(T.t("Gemeinsames Profil verschlüsseln?"))
                .setMessage(T.t("Danach steht in der Datei nichts mehr lesbar.\n\n1. Bringe zuerst die App auf allen Handys mindestens auf Version 3.2.\n2. Verschlüssle hier.\n3. Gib auf jedem anderen Handy einmal den neuen Einladungscode ein.\n\nBis dahin tragen die anderen einfach weiter ein. Danach wird alles zusammengeführt."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Verschlüsseln"), (d, w) -> {
                    Sync.code(a, id, Vault.newCode());
                    a.render();
                    a.more.familyCreated(id);
                    a.syncNow();
                }).show();
    }

    /** Fragt nach dem Code, wenn sich eine schon verbundene Datei nicht mehr öffnen lässt. */
    static void enterCode(MainActivity a, int id) {
        askCode(a, code -> {
            Sync.code(a, id, code);
            a.askCode = true;
            a.handler.postDelayed(a::syncNow, 300);
        });
    }

    /** Öffnet eine gemeinsame Datei und fragt nur, wenn dieses Handy den Code nicht kennt. done bekommt Inhalt und Code. */
    static void openFamily(MainActivity a, String text, java.util.function.BiConsumer<String, String> done) {
        if (!Vault.sealed(text)) {
            done.accept(text, "");
            return;
        }
        String known = Sync.known(a, text);
        if (known != null) open(a, text, known, done);
        else askCode(a, code -> open(a, text, code, done));
    }

    private static void open(MainActivity a, String text, String code, java.util.function.BiConsumer<String, String> done) {
        String plain;
        try {
            plain = Vault.open(text, java.util.Collections.singleton(code), null);
        } catch (Vault.Locked e) {
            a.toast(T.t("Der Code stimmt nicht."));
            askCode(a, again -> open(a, text, again, done));
            return;
        } catch (org.json.JSONException e) {
            a.toast("Neuere Version".equals(e.getMessage()) ? T.t("Bitte aktualisiere Zwergentakt auf diesem Handy.") : T.t("Die gewählte Datei ist kein gemeinsames Profil."));
            return;
        }
        done.accept(plain, code);
    }

    private static void askCode(MainActivity a, Consumer<String> done) {
        LinearLayout box = box(a);
        box.addView(Ui.text(a, T.t("Den Einladungscode zeigt das andere Handy unter Mehr, Kinder, Einladen."), 15, Ui.DIM));
        EditText field = a.field(T.t("Einladungscode"), "");
        letters(field);
        box.addView(field, Ui.full(a, 10));
        AlertDialog d = new AlertDialog.Builder(a).setTitle(T.t("Einladungscode")).setView(scroll(a, box))
                .setNegativeButton(T.t("Abbrechen"), (x, w) -> a.render()).setPositiveButton(T.t("Öffnen"), null)
                .setNeutralButton(T.t("Code scannen"), (x, w) -> a.scan(c -> {
                    if (!use(a, c, done)) askCode(a, done);
                })).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (use(a, field.getText().toString(), done)) d.dismiss();
        });
    }

    private static boolean use(MainActivity a, String typed, Consumer<String> done) {
        String code = Vault.readCode(typed);
        if (code == null) {
            a.toast(T.t("Der Code besteht aus fünf Gruppen mit je vier Zeichen."));
            return false;
        }
        done.accept(code);
        return true;
    }
}
