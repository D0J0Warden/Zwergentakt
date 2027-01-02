package app.zwergentakt;

import android.annotation.TargetApi;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

/**
 * Freiwillige Elternsperre mit PIN oder Fingerabdruck für ausgewählte Bereiche dieses Handys.
 * Sie hält Kinder fern und verschlüsselt nichts. Notfallkarte und Rufnummern sind nie gesperrt.
 */
final class ParentLock {
    static final String SETTINGS = "settings", DATA = "data", FAMILY = "family", DIARY = "diary", REWARDS = "rewards", WISHES = "wishes",
            TEAM = "team", SCHOOL = "school", HEALTH = "health", STOCK = "stock", FREE = "free", BUDGET = "budget", GIFTS = "gifts";
    private static final String[] AREAS = {SETTINGS, DATA, FAMILY, DIARY, REWARDS, WISHES, TEAM, SCHOOL, HEALTH, STOCK, FREE, BUDGET, GIFTS};
    private static final String[] NAMES = {"Einstellungen und Angaben zum Kind", "Daten und Sicherung", "Familie, Betreuung und Kinder", "Tagebuch", "Sterne, Taschengeld und Medienzeit", "Wunschliste",
            "Pinnwand, Abstimmungen, Aufgaben und Einkauf", "Kita, Schule und Elternabende", "Termine, Vorsorge und Entwicklung", "Vorrat, Übergabe und Nachtdienst", "Album, Hobbys, Wörter und To-do-Liste", "Budgetplaner", GiftPage.NAME};
    /** So lange bleibt nach dem Entsperren alles offen. */
    private static final long GRACE = 60_000;
    private static final int ROUNDS = 10_000, SHORTEST = 4, TRIES = 5;
    static final int LONGEST = 8;
    private static final long WAIT = 30_000;

    /** Zuletzt entsperrt oder gesperrte Seite zuletzt gesehen, seit dem Einschalten des Handys. */
    private static long opened = -GRACE;

    private ParentLock() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("parentlock", Context.MODE_PRIVATE);
    }

    static boolean on(Context c) {
        return !prefs(c).getString("hash", "").isEmpty();
    }

    static String state(Context c) {
        if (!on(c)) return T.t("Freiwillig. PIN oder Fingerabdruck für ausgewählte Bereiche");
        int n = areas(c).size();
        return n == 1 ? T.t("Eingeschaltet für 1 Bereich") : T.t("Eingeschaltet für {0} Bereiche", n);
    }

    private static Set<String> areas(Context c) {
        return prefs(c).getStringSet("areas", new HashSet<>(Arrays.asList(SETTINGS, DATA, FAMILY, BUDGET, GIFTS)));
    }

    /** Der Bereich einer Seite, null = nie gesperrt. */
    static String area(int tab) {
        switch (tab) {
            case MainActivity.SETTINGS:
            case MainActivity.MENUS:
            case MainActivity.NEED:
                return SETTINGS;
            case MainActivity.DIARY:
            case MainActivity.CATCH_UP:
                return DIARY;
            case MainActivity.CHORES:
            case MainActivity.MONEY:
            case MainActivity.MEDIA:
                return REWARDS;
            case MainActivity.FAMILIES:
            case MainActivity.ROLES:
            case MainActivity.CARE:
            case MainActivity.ORG:
                return FAMILY;
            case MainActivity.BUDGET:
                return BUDGET;
            case MainActivity.GIFTS:
                return GIFTS;
            case MainActivity.WISHES:
                return WISHES;
            case MainActivity.BOARD:
            case MainActivity.JOBS:
            case MainActivity.POLLS:
            case MainActivity.SHOP:
            case MainActivity.DINNER:
            case MainActivity.BINS:
            case MainActivity.TRIP:
            case MainActivity.DATES:
                return TEAM;
            case MainActivity.DAYCARE:
            case MainActivity.LINKS:
            case MainActivity.SCHOOL:
            case MainActivity.TASKS:
            case MainActivity.MEALS:
            case MainActivity.HOLIDAYS:
            case MainActivity.EXAMS:
            case MainActivity.EVENINGS:
                return SCHOOL;
            case MainActivity.CHECKUPS:
            case MainActivity.VACCINES:
            case MainActivity.PASS:
            case MainActivity.GROWTH:
            case MainActivity.TEETH:
            case MainActivity.WEEKS:
            case MainActivity.MIDWIFE:
                return HEALTH;
            case MainActivity.STOCK:
            case MainActivity.PUMP:
            case MainActivity.HANDOVER:
            case MainActivity.DUTY:
                return STOCK;
            case MainActivity.ALBUM:
            case MainActivity.HOBBIES:
            case MainActivity.WORDS:
            case MainActivity.HABITS:
            case MainActivity.ABOUT:
                return FREE;
            default:
                return null;
        }
    }

    /** Was eine Karte auf „Heute“ über eine Seite verrät. Ist die Seite gesperrt, steht dort nur, dass es etwas gibt. */
    static String veil(Context c, int tab, String text) {
        return text != null && closed(c, area(tab)) ? T.t("Nur für Eltern") : text;
    }

    /** Ob dieser Bereich gerade eine PIN braucht. */
    /** Ob dieser Bereich überhaupt gesperrt ist, auch wenn gerade offen. */
    static boolean guards(Context c, String area) {
        return on(c) && areas(c).contains(area);
    }

    static boolean closed(Context c, String area) {
        return area != null && on(c) && areas(c).contains(area) && SystemClock.elapsedRealtime() - opened > GRACE;
    }

    /** Eine offene gesperrte Seite bleibt offen, wenn man sie nur kurz verlässt. */
    static void left(Context c, int tab) {
        String area = area(tab);
        if (area != null && on(c) && areas(c).contains(area)) opened = SystemClock.elapsedRealtime();
    }

    static void guard(MainActivity a, String area, Runnable then) {
        if (closed(a, area)) ask(a, then);
        else then.run();
    }

    // ---------------------------------------------------------------- Entsperren

    private static void ask(MainActivity a, Runnable then) {
        Runnable ok = () -> {
            opened = SystemClock.elapsedRealtime();
            prefs(a).edit().remove("tries").remove("until").apply();
            then.run();
        };
        if (prefs(a).getBoolean("finger", false) && finger(a)) Finger.ask(a, T.t("Nur für Eltern"), T.t("PIN eingeben"), ok, () -> pin(a, ok));
        else pin(a, ok);
    }

    static boolean finger(Context c) {
        return Build.VERSION.SDK_INT >= 28 && Finger.ready(c);
    }

    /** Eigene Klasse, weil Android 8 die Abfrage nicht kennt. */
    @TargetApi(28)
    static final class Finger {
        static boolean ready(Context c) {
            if (Build.VERSION.SDK_INT >= 29) {
                BiometricManager m = c.getSystemService(BiometricManager.class);
                return m != null && m.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS;
            }
            KeyguardManager k = c.getSystemService(KeyguardManager.class);
            return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) && k != null && k.isDeviceSecure();
        }

        static void ask(android.app.Activity a, String title, String other, Runnable ok, Runnable pin) {
            new BiometricPrompt.Builder(a).setTitle(title).setNegativeButton(other, a.getMainExecutor(), (d, w) -> pin.run()).build()
                    .authenticate(new CancellationSignal(), a.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                            if (!a.isDestroyed()) ok.run();
                        }

                        @Override
                        public void onAuthenticationError(int code, CharSequence text) {
                            // Selbst abgebrochen oder App verlassen: nichts weiter. Sonst, etwa nach zu vielen Versuchen, hilft die PIN.
                            if (code != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED && code != BiometricPrompt.BIOMETRIC_ERROR_CANCELED && !a.isDestroyed()) pin.run();
                        }
                    });
        }
    }

    private static EditText digits(MainActivity a, String hint) {
        EditText e = a.field(hint, "");
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setTypeface(Ui.BODY);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(LONGEST)});
        return e;
    }

    private static LinearLayout box(MainActivity a) {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        return box;
    }

    private static void pin(MainActivity a, Runnable ok) {
        LinearLayout box = box(a);
        EditText e = digits(a, T.t("PIN"));
        box.addView(e);
        AlertDialog d = new Popup(a).setTitle(T.t("Nur für Eltern")).setView(box).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Öffnen"), null).setNeutralButton(T.t("PIN vergessen"), (x, w) -> forgotten(a)).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        Popup.fit(d);
        e.requestFocus();
        TextView open = d.getButton(AlertDialog.BUTTON_POSITIVE);
        open.setOnClickListener(v -> {
            open.setEnabled(false);
            check(a, prefs(a), e.getText().toString(), a.handler, why -> {
                if (a.isDestroyed()) return;
                open.setEnabled(true);
                if (why.isEmpty()) {
                    d.dismiss();
                    ok.run();
                    return;
                }
                e.setText("");
                a.toast(why);
            });
        });
    }

    /** Prüft eine PIN, auch die der App-Sperre. done bekommt leer, wenn sie stimmt, sonst den Grund. */
    static void check(Context c, SharedPreferences p, String typed, android.os.Handler handler, java.util.function.Consumer<String> done) {
        long wait = p.getLong("until", 0) - System.currentTimeMillis();
        // Eine verstellte Uhr darf nicht für immer aussperren.
        if (wait > 0 && wait <= WAIT) {
            done.accept(T.t("Zu viele Versuche. Bitte warte {0} Sekunden.", wait / 1000 + 1));
            return;
        }
        new Thread(() -> {
            Base64.Decoder b = Base64.getDecoder();
            boolean right = java.security.MessageDigest.isEqual(b.decode(p.getString("hash", "")), Vault.stretch(typed, b.decode(p.getString("salt", "")), p.getInt("rounds", ROUNDS)));
            handler.post(() -> {
                int n = right ? 0 : p.getInt("tries", 0) + 1;
                p.edit().putInt("tries", n % TRIES).putLong("until", n < TRIES ? 0 : System.currentTimeMillis() + WAIT).apply();
                done.accept(right ? "" : T.t("Die PIN stimmt nicht."));
            });
        }).start();
    }

    /** Wer das Handy entsperren kann, darf eine neue PIN festlegen. */
    @SuppressWarnings("deprecation")
    private static void forgotten(MainActivity a) {
        KeyguardManager k = a.getSystemService(KeyguardManager.class);
        Intent i = k == null ? null : k.createConfirmDeviceCredentialIntent(T.t("Neue PIN festlegen"), T.t("Bestätige mit der Bildschirmsperre des Handys, dass du es bist."));
        if (i == null) a.toast(T.t("Das geht nur mit einer Bildschirmsperre. Richte sie in den Einstellungen des Handys ein."));
        else a.startActivityForResult(i, MainActivity.FORGOT);
    }

    static void confirmed(MainActivity a) {
        opened = SystemClock.elapsedRealtime();
        choose(a, () -> settings(a));
    }

    // ---------------------------------------------------------------- Einrichten

    static void show(MainActivity a) {
        if (on(a)) {
            // Die Sperre selbst fragt immer, auch wenn gerade alles offen ist.
            ask(a, () -> settings(a));
            return;
        }
        new Popup(a).setTitle(T.t("Elternsperre"))
                .setMessage(T.t("Mit einer PIN bleiben ausgewählte Bereiche den Eltern vorbehalten, zum Beispiel wenn dein Kind mit der App spielt. Welche das sind, wählst du im nächsten Schritt. Notfallkarte und Rufnummern bleiben immer frei.\n\nDie Sperre gilt nur auf diesem Handy und ersetzt nicht seine Bildschirmsperre."))
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("PIN festlegen"), (d, w) -> choose(a, () -> {
                    opened = SystemClock.elapsedRealtime();
                    settings(a);
                })).show();
    }

    private static void choose(MainActivity a, Runnable then) {
        choose(a, prefs(a), then);
    }

    /** Eine neue PIN für diese Sperre. */
    static void choose(MainActivity a, SharedPreferences to, Runnable then) {
        LinearLayout box = box(a);
        EditText one = digits(a, T.t("PIN mit 4 bis 8 Ziffern")), two = digits(a, T.t("PIN wiederholen"));
        box.addView(one);
        box.addView(two, Ui.full(a, 8));
        AlertDialog d = new Popup(a).setTitle(T.t("PIN festlegen")).setView(box).setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Speichern"), null).show();
        TextView save = d.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setOnClickListener(v -> {
            String p = one.getText().toString();
            if (p.length() < SHORTEST) {
                a.toast(T.t("Die PIN braucht mindestens 4 Ziffern."));
                return;
            }
            if (!p.equals(two.getText().toString())) {
                a.toast(T.t("Die beiden PINs sind verschieden."));
                return;
            }
            save.setEnabled(false);
            new Thread(() -> {
                byte[] salt = Vault.random(16);
                String hash = Vault.text(Vault.stretch(p, salt, ROUNDS));
                a.handler.post(() -> {
                    to.edit().putString("hash", hash).putString("salt", Vault.text(salt)).putInt("rounds", ROUNDS).remove("tries").remove("until").apply();
                    if (a.isDestroyed()) return;
                    d.dismiss();
                    a.render();
                    then.run();
                });
            }).start();
        });
    }

    private static CheckBox check(MainActivity a, LinearLayout box, String text, boolean on) {
        CheckBox c = new CheckBox(a);
        c.setText(text);
        c.setTextSize(16);
        c.setTextColor(Ui.TEXT);
        c.setTypeface(Ui.BODY);
        c.setMinHeight(Ui.dp(a, 48));
        c.setChecked(on);
        box.addView(c, Ui.full(a, 0));
        return c;
    }

    private static void settings(MainActivity a) {
        LinearLayout box = box(a);
        box.addView(Ui.text(a, T.t("Was soll gesperrt sein?"), 15, Ui.DIM));
        Set<String> now = areas(a);
        CheckBox[] all = new CheckBox[AREAS.length];
        for (int i = 0; i < AREAS.length; i++) all[i] = check(a, box, T.t(NAMES[i]), now.contains(AREAS[i]));
        CheckBox finger = null;
        if (finger(a)) {
            box.addView(Ui.text(a, T.t("Wie möchtest du entsperren?"), 15, Ui.DIM), Ui.full(a, 12));
            finger = check(a, box, T.t("Auch mit Fingerabdruck"), prefs(a).getBoolean("finger", false));
            box.addView(Ui.text(a, T.t("Es gilt jeder Fingerabdruck, der auf diesem Handy gespeichert ist."), 14, Ui.DIM));
        }
        CheckBox touch = finger;
        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog[] shown = new AlertDialog[1];
        box.addView(Ui.button(a, T.t("PIN ändern"), false, v -> {
            shown[0].dismiss();
            choose(a, () -> settings(a));
        }), Ui.full(a, 12));
        box.addView(Ui.text(a, T.t("Nach dem Entsperren bleibt alles eine Minute offen."), 14, Ui.DIM), Ui.full(a, 10));
        shown[0] = new Popup(a).setTitle(T.t("Elternsperre")).setView(s).setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Speichern"), (d, w) -> {
                    Set<String> on = new HashSet<>();
                    for (int i = 0; i < AREAS.length; i++) if (all[i].isChecked()) on.add(AREAS[i]);
                    prefs(a).edit().putStringSet("areas", on).putBoolean("finger", touch != null && touch.isChecked()).apply();
                    a.render();
                }).setNeutralButton(T.t("Ausschalten"), (d, w) -> {
                    prefs(a).edit().clear().apply();
                    a.render();
                    a.toast(T.t("Die Elternsperre ist aus."));
                }).show();
    }
}
