package app.zwergentakt;

import android.content.Intent;

/** Startet die App im Browser. */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        web.Disk.mount();
        web.Stage.run(new App(), new Intent(null, MainActivity.class));
        web.Words.cancel = T.t("Abbrechen");
        web.Js.words(T.t("Zwergentakt braucht wieder Zugriff auf deine Dateien, für Sicherung und gemeinsames Profil."), T.t("Zugriff erlauben"),
                T.t("Dieser Browser kann keine Ordner merken. Nimm am Computer Chrome oder Edge."), T.t("In die Zwischenablage kopiert"));
        web.Js.pages(n -> web.Stage.start(new Intent(web.Stage.app, MainActivity.class).putExtra(MainActivity.OPEN, n), -1));
    }
}
