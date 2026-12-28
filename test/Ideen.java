package app.zwergentakt;

/** Ab wann und wie oft sich eine Idee schicken lässt. */
public class Ideen {
    static int f;

    static void ok(boolean b, String what) {
        if (!b) {
            f++;
            System.out.println("FEHLER " + what);
        }
    }

    public static void main(String[] a) {
        ok(!IdeaTime.known(100, 113, 9) && IdeaTime.known(100, 114, 9), "erst nach 14 Tagen");
        ok(!IdeaTime.known(100, 200, 2) && IdeaTime.known(100, 200, 3), "erst mit drei Einstellungen");
        ok(IdeaTime.next(0, 200) == 200, "noch keine geschickt");
        ok(IdeaTime.next(200, 200) == 214 && IdeaTime.next(200, 213) == 214, "14 Tage Pause");
        ok(IdeaTime.next(200, 214) <= 214, "danach wieder");
        ok(IdeaTime.next(900, 200) == 214, "Uhr zurückgestellt");
        System.out.println("Fehler: " + f);
    }
}
