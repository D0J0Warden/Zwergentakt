package app.zwergentakt;

import android.content.Intent;

/** Startet die App im Browser. */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        web.Disk.mount();
        web.Stage.run(new App(), new Intent(null, MainActivity.class));
        web.Words.cancel = T.t("Abbrechen");
        web.Js.words(T.t("Zwergentakt braucht wieder Zugriff auf deine Dateien, für Sicherung und Familie."), T.t("Zugriff erlauben"), T.t("In die Zwischenablage kopiert"));
        web.Js.limits(() -> {
            if (web.Stage.top() instanceof MainActivity) BrowserForm.show((MainActivity) web.Stage.top());
        });
        web.Js.pages(n -> web.Stage.start(new Intent(web.Stage.app, MainActivity.class).putExtra(MainActivity.OPEN, n), -1));
        // Neues aus der Familie meldet sich nur, wenn die App gerade nicht zu sehen ist.
        web.Js.hidden(n -> {
            MainActivity.visible = n == 0;
            if (n == 0) Notes.seen(web.Stage.app);
        });
    }
}
