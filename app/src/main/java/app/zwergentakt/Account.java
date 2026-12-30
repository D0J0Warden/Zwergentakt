package app.zwergentakt;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.io.IOException;
import java.util.List;

/**
 * Verbindet das eigene YouTube-Konto. Google verlangt dafür eine registrierte App, deren Kennung
 * nicht in einer frei kopierbaren APK liegen sollte. Deshalb trägt man die eigene ein.
 */
final class Account {
    private interface Work<T> {
        T run() throws IOException;
    }

    private interface Done<T> {
        void with(T value);
    }

    private static final String AUDIENCE = "https://console.cloud.google.com/auth/audience";

    private final MainActivity a;
    private final SharedPreferences prefs;
    private YouTubeApi api;

    Account(MainActivity a) {
        this.a = a;
        // Getrennt von den Schlafdaten, damit die Anmeldung nie in einer Sicherung landet.
        prefs = a.getSharedPreferences("youtube", Context.MODE_PRIVATE);
    }

    boolean connected() {
        return !prefs.getString("refresh", "").isEmpty();
    }

    private YouTubeApi api() {
        if (api == null) api = new YouTubeApi(prefs.getString("id", ""), prefs.getString("secret", ""), prefs.getString("refresh", ""));
        return api;
    }

    private <T> void background(Work<T> work, Done<T> done) {
        new Thread(() -> {
            try {
                T value = work.run();
                a.handler.post(() -> {
                    if (!a.isDestroyed()) done.with(value);
                });
            } catch (IOException | RuntimeException e) {
                a.handler.post(() -> {
                    if (!a.isDestroyed()) failed(e);
                });
            }
        }).start();
    }

    private void failed(Exception e) {
        String code = e instanceof YouTubeApi.Failure ? ((YouTubeApi.Failure) e).code : "";
        String text;
        switch (code) {
            case "invalid_grant":
                forget();
                text = T.t("Die Verbindung ist abgelaufen. Bitte verbinde dein Konto noch einmal. Google beendet sie bei Projekten im Teststatus nach sieben Tagen.");
                break;
            case "invalid_client":
            case "unauthorized_client":
                text = T.t("Google kennt diese Client-ID nicht. Prüfe ID und Schlüssel, der Typ muss „Fernseher und Geräte mit begrenzter Eingabe“ sein.");
                break;
            case "access_denied":
                text = T.t("Der Zugriff wurde abgelehnt.");
                break;
            case "expired_token":
                text = T.t("Der Code ist abgelaufen. Bitte starte noch einmal.");
                break;
            case "accessNotConfigured":
                text = T.t("In deinem Google-Projekt ist die „YouTube Data API v3“ noch nicht aktiviert.");
                break;
            default:
                text = e instanceof YouTubeApi.Failure ? T.t("YouTube meldet: {0}", e.getMessage()) : T.t("Keine Verbindung zu Google.");
        }
        new Popup(a).setTitle(T.t("YouTube-Konto")).setMessage(text).setPositiveButton("OK", null).show();
    }

    private void forget() {
        prefs.edit().remove("refresh").apply();
        api = null;
        a.render();
    }

    void setUp() {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(Ui.text(a, T.t("Einfacher geht es ohne Konto: In YouTube auf Teilen tippen und Zwergentakt wählen. Das klappt auch mit Playlists, die öffentlich oder nicht gelistet sind.\n\nFür private Playlists verlangt Google einmalig eine eigene, kostenlose Kennung:\n\n1. Öffne die Google Cloud Console und lege ein Projekt an. Wähle als Zielgruppe „Personal“, falls angeboten.\n2. Aktiviere dort die „YouTube Data API v3“.\n3. Erstelle eine OAuth-Client-ID vom Typ „Fernseher und Geräte mit begrenzter Eingabe“.\n4. Trage unter „Zielgruppe“ deine eigene Google-Adresse als Testnutzer ein. Sonst blockiert Google die Anmeldung. Bei „Personal“ entfällt das.\n5. Trage Client-ID und Clientschlüssel hier ein.\n\nBeides bleibt auf diesem Handy. Die App darf nur lesen, nichts ändern."), 14, Ui.DIM));
        box.addView(Ui.button(a, T.t("Google Cloud Console öffnen"), false, v -> browse("https://console.cloud.google.com/auth/clients")), Ui.full(a, 10));
        box.addView(Ui.button(a, T.t("Testnutzer eintragen"), false, v -> browse(AUDIENCE)), Ui.full(a, 8));
        box.addView(Ui.button(a, T.t("Nutzungsbedingungen von YouTube"), false, v -> browse(YouTube.TERMS)), Ui.full(a, 8));
        box.addView(Ui.button(a, T.t("Datenschutzerklärung von Google"), false, v -> browse(YouTube.PRIVACY)), Ui.full(a, 8));
        EditText id = field(T.t("Client-ID"), prefs.getString("id", "")), secret = field(T.t("Clientschlüssel"), prefs.getString("secret", ""));
        box.addView(id, Ui.full(a, 8));
        box.addView(secret);
        ScrollView s = new ScrollView(a);
        s.addView(box);
        AlertDialog d = new Popup(a).setTitle(T.t("YouTube-Konto verbinden")).setView(s)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Weiter"), null).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String i = id.getText().toString().trim(), k = secret.getText().toString().trim();
            if (!i.endsWith(".apps.googleusercontent.com") || k.isEmpty()) {
                a.toast(T.t("Die Client-ID endet auf .apps.googleusercontent.com, der Schlüssel darf nicht leer sein."));
                return;
            }
            prefs.edit().putString("id", i).putString("secret", k).apply();
            api = null;
            d.dismiss();
            background(() -> api().requestCode(), this::confirm);
        });
    }

    private EditText field(String hint, String value) {
        EditText e = new EditText(a);
        e.setHint(T.t(hint));
        e.setText(value);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        return e;
    }

    private void confirm(YouTubeApi.Code c) {
        AlertDialog d = new Popup(a).setTitle(T.t("Code: {0}", c.user))
                .setMessage(T.t("Gib diesen Code auf der Google-Seite ein und erlaube den Zugriff. Komm danach hierher zurück.\n\nMeldet Google „Zugriff blockiert“ oder „nicht überprüft“? Dann tippe auf „Zugriff freigeben“ und füge dort bei Testnutzer deine eigene Google-Adresse hinzu. Danach noch einmal versuchen."))
                .setNeutralButton(T.t("Zugriff freigeben"), null)
                .setNegativeButton(T.t("Abbrechen"), null).setPositiveButton(T.t("Kopieren und öffnen"), null).setCancelable(false).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            a.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(T.t("Code"), c.user));
            browse(c.url);
        });
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> browse(AUDIENCE));
        poll(c, d);
    }

    private void poll(YouTubeApi.Code c, AlertDialog d) {
        a.handler.postDelayed(() -> {
            if (!d.isShowing() || a.isDestroyed()) return;
            if (System.currentTimeMillis() > c.expires) {
                d.dismiss();
                a.toast(T.t("Der Code ist abgelaufen."));
                return;
            }
            new Thread(() -> {
                try {
                    String token = api().poll(c);
                    a.handler.post(() -> {
                        if (!d.isShowing()) return;
                        if (token == null) {
                            poll(c, d);
                            return;
                        }
                        d.dismiss();
                        prefs.edit().putString("refresh", token).apply();
                        a.render();
                        choose();
                    });
                } catch (YouTubeApi.Failure e) {
                    a.handler.post(() -> {
                        if (!d.isShowing()) return;
                        d.dismiss();
                        failed(e);
                    });
                } catch (IOException e) {
                    // Kurz ohne Netz, zum Beispiel beim Wechsel in den Browser: weiter versuchen.
                    a.handler.post(() -> poll(c, d));
                }
            }).start();
        }, c.interval * 1000L);
    }

    void choose() {
        a.toast(T.t("Playlists werden geladen"));
        background(() -> api().playlists(), list -> {
            String[] names = new String[list.size()];
            for (int i = 0; i < names.length; i++) {
                YouTubeApi.Playlist p = list.get(i);
                names[i] = T.t(p.title) + (p.count < 0 ? "" : " (" + p.count + ")");
            }
            new Popup(a).setTitle(T.t("Playlist übernehmen")).setItems(T.all(names), (d, i) -> load(list.get(i)))
                    .setNegativeButton(T.t("Schließen"), null).show();
        });
    }

    private void load(YouTubeApi.Playlist p) {
        background(() -> api().videos(p.id), (List<String> ids) -> {
            if (ids.isEmpty()) {
                a.toast(T.t("Diese Playlist ist leer."));
                return;
            }
            a.store.videos.removeIf(v -> v.list.equals(p.id));
            Store.Video v = new Store.Video();
            v.title = p.title;
            v.video = "";
            v.list = p.id;
            v.ids = String.join(",", ids);
            a.store.videos.add(0, v);
            a.store.save();
            a.render();
            a.toast(T.t("{0} Videos übernommen", ids.size()));
        });
    }

    void disconnect() {
        new Popup(a).setTitle(T.t("YouTube-Konto trennen?"))
                .setMessage(T.t("Übernommene Playlists bleiben in deiner Liste."))
                .setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Trennen"), (d, w) -> {
                    YouTubeApi old = api();
                    new Thread(() -> {
                        try {
                            old.revoke();
                        } catch (IOException ignored) {
                            // Auf dem Handy ist die Anmeldung trotzdem gelöscht.
                        }
                    }).start();
                    forget();
                }).show();
    }

    private void browse(String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            a.toast(T.t("Kein Browser gefunden"));
        }
    }
}
