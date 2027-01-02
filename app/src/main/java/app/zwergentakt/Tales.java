package app.zwergentakt;

/** Kurze Gutenachtgeschichten zum Vorlesen, für diese App selbst geschrieben. Zu jeder Seite spielen die Schatten die Szene. */
final class Tales {
    /** Ein Auftritt: Figur, Lage in Bildbreiten, Höhe (nur was fliegt oder schwimmt), Größe im Verhältnis zur üblichen, schaut nach links. */
    static final class Cast {
        final int kind;
        final float x, y, size;
        final boolean left;

        Cast(int kind, double x, double y, double size, boolean left) {
            this.kind = kind;
            this.x = (float) x;
            this.y = (float) y;
            this.size = (float) size;
            this.left = left;
        }
    }

    static final class Page {
        final String text;
        final Cast[] cast;

        Page(String text, Cast... cast) {
            this.text = text;
            this.cast = cast;
        }
    }

    static final class Tale {
        final String title, about;
        final int world, face;
        final Page[] pages;

        Tale(String title, String about, int world, int face, Page... pages) {
            this.title = title;
            this.about = about;
            this.world = world;
            this.face = face;
            this.pages = pages;
        }
    }

    private Tales() {}

    private static Cast at(int kind, double x) {
        return new Cast(kind, x, 0.3, 1, false);
    }

    private static Cast left(int kind, double x) {
        return new Cast(kind, x, 0.3, 1, true);
    }

    private static Cast up(int kind, double x, double y, double size) {
        return new Cast(kind, x, y, size, false);
    }

    private static Cast upLeft(int kind, double x, double y, double size) {
        return new Cast(kind, x, y, size, true);
    }

    static final Tale[] ALL = {
            new Tale("Der kleine Igel sucht sein Bett", "Im Wald, ab etwa 2 Jahren", World.WOOD, Shade.HEDGEHOG,
                    new Page("Es wird Abend im Wald. Der kleine Igel gähnt so breit, dass alle seine Stacheln wackeln. „Ich bin müde“, sagt er. „Aber wo ist mein Bett?“", at(Shade.HEDGEHOG, 0.5), up(Shade.MOON, 0.8, 0.2, 0.6)),
                    new Page("Der Igel fragt das Eichhörnchen. „Schlaf doch bei mir oben im Baum!“, sagt es. Der Igel schaut hinauf. Das ist viel zu hoch für kurze Igelbeine.", at(Shade.HEDGEHOG, 0.27), left(Shade.SQUIRREL, 0.7)),
                    new Page("Der Igel fragt den Bären. „Komm in meine Höhle!“, brummt der. Doch der Bär schnarcht so laut, dass die Blätter zittern. Nein, hier kann ein Igel nicht schlafen.", at(Shade.HEDGEHOG, 0.24), left(Shade.BEAR, 0.68)),
                    new Page("Da fliegt leise die Eule herbei. „Kleiner Igel“, flüstert sie, „was raschelt denn da unter dem großen Busch?“", at(Shade.HEDGEHOG, 0.3), upLeft(Shade.OWL, 0.65, 0.3, 1.2)),
                    new Page("Der Igel schnuppert. Es sind Blätter! Weiche, trockene Blätter, ein ganzer Haufen. Er kriecht hinein, erst die Nase, dann den Bauch, dann die Füße.", at(Shade.HEDGEHOG, 0.42), new Cast(Shade.BUSH, 0.62, 0, 1.3, false)),
                    new Page("„Das ist mein Bett“, murmelt der Igel. Die Eule macht ganz leise: Hu-hu. Das heißt in der Eulensprache: Gute Nacht.", new Cast(Shade.BUSH, 0.5, 0, 1.5, false), up(Shade.OWL, 0.22, 0.34, 1), up(Shade.MOON, 0.8, 0.18, 0.7))),
            new Tale("Die kleine Qualle und das Schlaflied", "Im Meer, ab etwa 2 Jahren", World.SEA, Shade.JELLY,
                    new Page("Tief unten im Meer schwebt eine kleine Qualle. Auf und ab, auf und ab. Alle anderen werden schon müde, nur sie noch nicht.", up(Shade.JELLY, 0.5, 0.38, 1.2)),
                    new Page("„Ich brauche ein Schlaflied“, sagt die Qualle. Der Fisch will gern eins singen. Er macht: Blubb. Und noch einmal: Blubb. Mehr Lieder kennt er nicht.", up(Shade.FISH, 0.28, 0.4, 1.1), up(Shade.JELLY, 0.7, 0.35, 1)),
                    new Page("Der Krake klatscht mit acht Armen den Takt. Das macht Spaß! Aber müde wird man davon kein bisschen.", up(Shade.OCTOPUS, 0.32, 0.42, 1.3), up(Shade.JELLY, 0.72, 0.34, 1)),
                    new Page("Die alte Schildkröte hat zugehört. „Schließ die Augen“, sagt sie. „Das Meer singt jeden Abend. Du musst nur ganz still sein.“", up(Shade.TURTLE, 0.3, 0.3, 1.3), up(Shade.JELLY, 0.7, 0.45, 1)),
                    new Page("Die Qualle ist still. Und wirklich: Schhh, macht eine Welle. Schhh, macht die nächste. Von weit her brummt der große Wal dazu.", up(Shade.JELLY, 0.28, 0.55, 0.9), upLeft(Shade.WHALE, 0.62, 0.28, 1.1)),
                    new Page("Auf und ab schwebt die kleine Qualle. Auf und ab. Immer langsamer. Schhh, singt das Meer. Schlaf gut.", up(Shade.JELLY, 0.5, 0.42, 1), up(Shade.SEAHORSE, 0.18, 0.6, 0.7), up(Shade.FISH, 0.82, 0.62, 0.7))),
            new Tale("Die Rakete, die nach Hause wollte", "Im Weltall, ab etwa 3 Jahren", World.SPACE, Shade.ROCKET,
                    new Page("Die kleine Rakete ist heute weit geflogen. Am Mond vorbei und immer weiter. Jetzt sind ihre Flügel schwer.", up(Shade.ROCKET, 0.5, 0.4, 1.2)),
                    new Page("„Willst du mit mir um die Wette sausen?“, ruft der Komet und zieht seinen langen Schweif hinter sich her. „Morgen wieder“, sagt die Rakete. „Heute will ich nach Hause.“", up(Shade.COMET, 0.68, 0.24, 1.3), up(Shade.ROCKET, 0.32, 0.5, 1)),
                    new Page("Der Planet mit dem Ring dreht sich gemütlich. „Dreh dich eine Runde mit mir“, sagt er. Das ist schön. Aber einen Schlafplatz hat er nicht.", up(Shade.PLANET, 0.66, 0.32, 1.5), up(Shade.ROCKET, 0.26, 0.5, 0.9)),
                    new Page("Da blinzelt ein kleiner Stern. „Siehst du das Licht dort unten? Da wartet jemand auf dich.“", up(Shade.STAR, 0.7, 0.22, 1.3), up(Shade.ROCKET, 0.34, 0.45, 1)),
                    new Page("Auf dem Mond steht jemand und winkt. „Da bist du ja! Ich habe dir einen Platz freigehalten.“", left(Shade.ASTRONAUT, 0.68), up(Shade.ROCKET, 0.3, 0.45, 1)),
                    new Page("Ganz sanft setzt die Rakete auf. Der Motor wird leise, dann still. Über ihr leuchten alle Sterne. Gute Nacht, kleine Rakete.", up(Shade.ROCKET, 0.42, 0.68, 1), left(Shade.ASTRONAUT, 0.75), up(Shade.STAR, 0.2, 0.2, 1), up(Shade.STAR, 0.62, 0.14, 0.7))),
            new Tale("Das Schaf, das nicht schlafen konnte", "Auf dem Bauernhof, ab etwa 3 Jahren", World.FARM, Shade.SHEEP,
                    new Page("Alle auf dem Bauernhof wissen: Wer nicht schlafen kann, zählt Schafe. Aber was macht ein Schaf, das nicht schlafen kann?", at(Shade.SHEEP, 0.5), up(Shade.MOON, 0.82, 0.18, 0.6)),
                    new Page("„Zähl doch Kühe“, sagt die Kuh. Das Schaf zählt: eins. Es gibt nur eine Kuh. Das ging schnell.", at(Shade.SHEEP, 0.26), left(Shade.COW, 0.68)),
                    new Page("„Zähl meine Federn“, gackert das Huhn. Das Schaf zählt: eins, zwei, drei, viele. Weiter kann es nicht zählen.", at(Shade.SHEEP, 0.32), left(Shade.HEN, 0.68)),
                    new Page("Das Schwein liegt schon im Stroh. „Ich zähle nie“, grunzt es. „Ich denke an etwas Schönes von heute.“", at(Shade.SHEEP, 0.28), left(Shade.PIG, 0.7)),
                    new Page("Das Schaf überlegt. Die Sonne war warm. Das Gras war grün. Und der Schmetterling saß genau auf seiner Nase.", at(Shade.SHEEP, 0.44), upLeft(Shade.BUTTERFLY, 0.66, 0.42, 1.2)),
                    new Page("Das war schön, denkt das Schaf. Und noch bevor ihm das Nächste einfällt, schläft es ein. Und was war heute bei dir schön?", at(Shade.SHEEP, 0.5), left(Shade.PIG, 0.84), up(Shade.MOON, 0.2, 0.18, 0.7))),
            new Tale("Der letzte Bus", "In der Stadt, ab etwa 2 Jahren", World.CITY, Shade.BUS,
                    new Page("Brumm, macht der kleine Bus. Es ist seine letzte Runde für heute. Alle sollen gut nach Hause kommen.", at(Shade.BUS, 0.5)),
                    new Page("An der ersten Haltestelle steht ein Kind. „Guten Abend, Bus!“, sagt es und steigt ein. Die Tür macht: Pfff.", at(Shade.BUS, 0.34), left(Shade.CHILD, 0.76)),
                    new Page("An der zweiten Haltestelle wartet der Hund. Er ist heute viel gerannt. Auch er darf mit. Pfff, macht die Tür.", at(Shade.BUS, 0.34), left(Shade.DOG, 0.77)),
                    new Page("Das Feuerwehrauto rollt langsam vorbei. Es hat kein Licht und kein Tatütata an. Es fährt auch nach Hause.", new Cast(Shade.FIRE, 0.7, 0, 0.95, true), new Cast(Shade.BUS, 0.26, 0, 0.95, false)),
                    new Page("Hoch oben brummt noch ein Flugzeug. In den Häusern geht ein Fenster nach dem anderen aus.", at(Shade.BUS, 0.4), upLeft(Shade.PLANE, 0.68, 0.22, 1)),
                    new Page("Das Kind liegt im Bett, der Hund im Korb. Und der kleine Bus steht in seiner Garage und träumt von morgen. Gute Nacht, Stadt.", new Cast(Shade.BED, 0.5, 0, 1.5, false), up(Shade.MOON, 0.8, 0.2, 0.7)))};
}
