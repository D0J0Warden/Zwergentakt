package app.zwergentakt;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Liegt über der App, bis PIN oder Fingerabdruck stimmen, siehe AppLock. Der Notruf bleibt frei. */
public class LockActivity extends Activity {
    /** Bildschirmsperre statt Fingerabdruck, Bildschirmsperre statt vergessener PIN. */
    private static final int INSTEAD = 1, FORGOTTEN = 2;
    private LinearLayout page;
    private boolean finger, asked;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        Ui.enlarge(this, base);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        page = Ui.column(this);
        page.setGravity(Gravity.CENTER);
        int pad = Ui.dp(this, 28);
        page.setPadding(pad, pad, pad, pad);
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.setBackgroundColor(Ui.BG);
        s.addView(page);
        Ui.edges(this);
        s.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });
        setContentView(s);
        if (AppLock.mode(this) == AppLock.PIN) pin();
        else finger();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (AppLock.mode(this) == AppLock.OFF) open();
        // Nach „Abbrechen“ fragt der Finger erst wieder auf einen Tipp, sonst käme niemand mehr hinaus.
        else if (finger && !asked) ask();
    }

    @Override
    protected void onStop() {
        super.onStop();
        asked = false;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (!isChangingConfigurations()) AppLock.gone();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        // Zurück verlässt die App, dahinter liegt nur Gesperrtes.
        moveTaskToBack(true);
    }

    private void head(String text) {
        page.removeAllViews();
        TextView sign = Ui.text(this, "🔒", 44, Ui.TEXT), title = Ui.head(this, T.t("Zwergentakt ist gesperrt"), 24), more = Ui.text(this, text, 15, Ui.DIM);
        for (TextView t : new TextView[] {sign, title, more}) {
            t.setGravity(Gravity.CENTER);
            page.addView(t, Ui.full(this, 8));
        }
    }

    private void foot() {
        page.addView(Ui.button(this, "🚑  " + T.t("Notruf 112"), false, v -> {
            try {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")));
            } catch (ActivityNotFoundException e) {
                // Ein Tablet ohne Telefon.
            }
        }), Ui.full(this, 36));
    }

    // ---------------------------------------------------------------- Fingerabdruck

    private void finger() {
        finger = true;
        head(T.t("Entsperre mit deinem Fingerabdruck."));
        page.addView(Ui.button(this, T.t("Fingerabdruck verwenden"), true, v -> ask()), Ui.full(this, 24));
        page.addView(Ui.button(this, T.t(other()), false, v -> instead()), Ui.full(this, 8));
        foot();
    }

    private boolean spare() {
        return AppLock.mode(this) == AppLock.FINGER && AppLock.pin(this);
    }

    private String other() {
        return spare() ? "PIN eingeben" : "Bildschirmsperre verwenden";
    }

    private void ask() {
        asked = true;
        if (ParentLock.finger(this)) ParentLock.Finger.ask(this, T.t("Zwergentakt entsperren"), T.t(other()), this::first, this::instead);
        else instead();
    }

    /** Der Finger stimmt. */
    private void first() {
        if (AppLock.mode(this) == AppLock.BOTH) pin();
        else open();
    }

    /** Der Finger geht gerade nicht. */
    private void instead() {
        if (spare()) pin();
        else screen(INSTEAD);
    }

    private void screen(int why) {
        Intent i = AppLock.screen(this);
        if (i != null) startActivityForResult(i, why);
        else if (why == INSTEAD && !AppLock.pin(this)) {
            // Fingerabdruck und Bildschirmsperre sind beide weg. Das kann nur, wer das Handy entsperrt, und niemand soll vor den eigenen Daten stehen.
            forget();
        } else if (why == INSTEAD) pin();
        else say(T.t("Das geht nur mit einer Bildschirmsperre. Richte sie in den Einstellungen des Handys ein."));
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        // onStop hat inzwischen vergessen, dass schon gefragt wurde.
        asked = true;
        if (result != RESULT_OK) return;
        if (request == INSTEAD) first();
        else if (request == FORGOTTEN) forget();
    }

    private void forget() {
        AppLock.clear(this);
        say(T.t("Die App-Sperre ist jetzt aus. In den Einstellungen kannst du sie neu einrichten."));
        open();
    }

    // ---------------------------------------------------------------- PIN

    private void pin() {
        finger = false;
        head(T.t("Gib deine PIN ein."));
        EditText e = new EditText(this);
        e.setHint(T.t("PIN"));
        e.setTextSize(24);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.DIM);
        e.setGravity(Gravity.CENTER);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(ParentLock.LONGEST)});
        page.addView(e, Ui.full(this, 20));
        TextView open = Ui.button(this, T.t("Öffnen"), true, null);
        View.OnClickListener go = v -> {
            open.setEnabled(false);
            ParentLock.check(this, AppLock.prefs(this), e.getText().toString(), new Handler(Looper.getMainLooper()), why -> {
                if (isDestroyed()) return;
                open.setEnabled(true);
                if (why.isEmpty()) {
                    open();
                    return;
                }
                e.setText("");
                say(why);
            });
        };
        open.setOnClickListener(go);
        e.setOnEditorActionListener((v, action, event) -> {
            if (open.isEnabled()) go.onClick(v);
            return true;
        });
        page.addView(open, Ui.full(this, 14));
        page.addView(Ui.button(this, T.t("PIN vergessen"), false, v -> screen(FORGOTTEN)), Ui.full(this, 8));
        foot();
        e.requestFocus();
        e.postDelayed(() -> getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(e, 0), 200);
    }

    private void say(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private void open() {
        AppLock.open();
        finish();
        overridePendingTransition(0, 0);
    }
}
