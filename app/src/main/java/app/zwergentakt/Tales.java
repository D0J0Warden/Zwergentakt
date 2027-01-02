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
        /** season: was zur Geschichte vom Himmel fällt. */
        final int world, season, face;
        final Page[] pages;

        Tale(String title, String about, int world, int face, Page... pages) {
            this(title, about, world, World.NONE, face, pages);
        }

        Tale(String title, String about, int world, int season, int face, Page... pages) {
            this.season = season;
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
                    new Page("Das Kind liegt im Bett, der Hund im Korb. Und der kleine Bus steht in seiner Garage und träumt von morgen. Gute Nacht, Stadt.", new Cast(Shade.BED, 0.5, 0, 1.5, false), up(Shade.MOON, 0.8, 0.2, 0.7))),
            new Tale("Die Schnecke hat es nicht eilig", "Auf der Wiese, ab etwa 2 Jahren", World.MEADOW, Shade.SNAIL,
                    new Page("Die Schnecke ist auf dem Weg nach Hause. Ganz langsam. Noch langsamer. So gehen Schnecken eben.", at(Shade.SNAIL, 0.5)),
                    new Page("Der Hase hüpft vorbei. „Komm, Schnecke, lauf schneller!“ „Warum denn?“, fragt die Schnecke. Das weiß der Hase auch nicht.", at(Shade.SNAIL, 0.28), left(Shade.HARE, 0.68)),
                    new Page("Die Katze schleicht heran. „Hast du die Blume dort gesehen?“, fragt die Schnecke. „Nein“, sagt die Katze. „Ich war zu schnell.“", at(Shade.SNAIL, 0.28), left(Shade.CAT, 0.68)),
                    new Page("Also gehen sie zusammen. Einen kleinen Schritt. Und noch einen kleinen Schritt. Sie hören die Grillen. Sie riechen das Gras.", at(Shade.SNAIL, 0.68), at(Shade.CAT, 0.28)),
                    new Page("Dann wird es dunkel. Alle müssen noch nach Hause laufen. Nur die Schnecke nicht.", at(Shade.SNAIL, 0.5), up(Shade.MOON, 0.8, 0.18, 0.7)),
                    new Page("Denn ihr Haus ist schon da. Sie zieht erst einen Fühler ein, dann den anderen. Gute Nacht, kleine Schnecke.", new Cast(Shade.SNAIL, 0.5, 0, 1.4, false), up(Shade.MOON, 0.8, 0.18, 0.7))),
            new Tale("Der Elefant, der leise sein wollte", "Auf der Wiese, ab etwa 2 Jahren", World.MEADOW, Shade.ELEPHANT,
                    new Page("Auf der Wiese schlafen schon alle. Nur der Elefant ist noch unterwegs. Bumm, machen seine Füße. Bumm. Bumm.", at(Shade.ELEPHANT, 0.5), up(Shade.MOON, 0.82, 0.16, 0.6)),
                    new Page("„Psst!“, macht der Igel. „Du weckst ja alle auf.“ „Oh“, sagt der Elefant. „Wie geht denn leise?“", at(Shade.ELEPHANT, 0.3), left(Shade.HEDGEHOG, 0.76)),
                    new Page("„Mach es wie ich“, sagt die Katze und setzt eine Pfote vor die andere. Der Elefant versucht es. Bumm. Schon ein bisschen leiser.", at(Shade.ELEPHANT, 0.3), left(Shade.CAT, 0.76)),
                    new Page("„Mach es wie ich“, sagt der Schmetterling und schwebt davon. Der Elefant hebt die Ohren. Nein, fliegen kann er nicht.", at(Shade.ELEPHANT, 0.36), up(Shade.BUTTERFLY, 0.74, 0.34, 1.3)),
                    new Page("Da hat der Elefant eine Idee. Er bleibt einfach stehen. Ganz still. Kein Bumm mehr. Nur die Grillen zirpen.", at(Shade.ELEPHANT, 0.5)),
                    new Page("„Das war leise“, flüstert der Igel. Aber der Elefant hört es nicht mehr. Er ist im Stehen eingeschlafen.", at(Shade.ELEPHANT, 0.42), left(Shade.HEDGEHOG, 0.8), up(Shade.MOON, 0.16, 0.16, 0.6))),
            new Tale("Der Fuchs und die Dunkelheit", "Im Wald, ab etwa 3 Jahren", World.WOOD, Shade.FOX,
                    new Page("Der kleine Fuchs mag den Tag. Aber wenn es dunkel wird, zieht er den Schwanz ein. „Im Dunkeln ist alles so anders“, sagt er.", at(Shade.FOX, 0.5)),
                    new Page("Knack! „Was war das?“, flüstert der Fuchs. Aus dem Gebüsch kommt das Reh. „Das war ich“, sagt es. „Ich bin auf einen Zweig getreten.“", at(Shade.FOX, 0.28), left(Shade.DEER, 0.7)),
                    new Page("Huuu! „Und was war das?“ Über ihm kreist die Eule. „Das bin ich“, ruft sie. „Ich sage dir nur Guten Abend.“", at(Shade.FOX, 0.34), upLeft(Shade.OWL, 0.66, 0.28, 1.2)),
                    new Page("Da steht etwas Großes, Schwarzes! Der Fuchs geht einen Schritt näher. Und noch einen. Es ist nur der alte Busch. Den kennt er vom Tag.", at(Shade.FOX, 0.28), new Cast(Shade.BUSH, 0.7, 0, 1.3, false)),
                    new Page("„Im Dunkeln ist gar nichts anders“, sagt der Fuchs. „Es hat nur jemand das Licht ausgemacht.“", at(Shade.FOX, 0.5), up(Shade.MOON, 0.8, 0.18, 0.7)),
                    new Page("Er rollt sich zusammen und legt den Schwanz über die Nase. Der Mond passt auf. Gute Nacht, mutiger Fuchs.", at(Shade.FOX, 0.44), new Cast(Shade.BUSH, 0.72, 0, 1.1, false), up(Shade.MOON, 0.24, 0.18, 0.8))),
            new Tale("Der Schneemann bekommt Besuch", "Im Winterwald, ab etwa 3 Jahren", World.WOOD, World.WINTER, Shade.SNOWMAN,
                    new Page("Am Waldrand steht ein Schneemann. Tagsüber haben Kinder mit ihm gespielt. Jetzt ist es Abend, und er ist allein.", new Cast(Shade.SNOWMAN, 0.5, 0, 1.3, false)),
                    new Page("Da kommt das Eichhörnchen. „Ist dir nicht kalt?“, fragt es. Der Schneemann lacht. „Kalt ist mein Lieblingswetter!“", new Cast(Shade.SNOWMAN, 0.34, 0, 1.3, false), left(Shade.SQUIRREL, 0.72)),
                    new Page("Der Hase schaut lange auf die Möhre im Gesicht. Sie duftet so gut. „Die brauche ich noch zum Riechen“, sagt der Schneemann.", new Cast(Shade.SNOWMAN, 0.34, 0, 1.3, false), left(Shade.HARE, 0.72)),
                    new Page("„Aber unter dem Schnee liegen Eicheln“, sagt er. „Die hat der Herbst vergessen.“ Da graben der Hase und das Eichhörnchen und finden ganz viele.", new Cast(Shade.SNOWMAN, 0.5, 0, 1.3, false), at(Shade.HARE, 0.18), left(Shade.SQUIRREL, 0.82)),
                    new Page("Satt und müde lehnen sich die beiden an den Schneemann. Leise fallen die Flocken, eine nach der anderen.", new Cast(Shade.SNOWMAN, 0.5, 0, 1.4, false), at(Shade.HARE, 0.26), left(Shade.SQUIRREL, 0.74)),
                    new Page("„Jetzt bin ich nicht mehr allein“, flüstert der Schneemann. Und wenn es heute Nacht schneit, schläft der ganze Wald unter einer weichen Decke.", new Cast(Shade.SNOWMAN, 0.5, 0, 1.4, false), up(Shade.MOON, 0.8, 0.18, 0.7))),
            new Tale("Der kleine Fisch und der große Wal", "Im Meer, ab etwa 3 Jahren", World.SEA, Shade.WHALE,
                    new Page("Der kleine Fisch ist sehr klein. „Ich bin zu klein für alles“, sagt er und lässt die Flossen hängen.", up(Shade.FISH, 0.5, 0.4, 1)),
                    new Page("Da hört er ein tiefes Brummen. Es ist der große Wal. Er sieht gar nicht fröhlich aus.", up(Shade.FISH, 0.2, 0.55, 0.8), upLeft(Shade.WHALE, 0.62, 0.3, 1.2)),
                    new Page("„Mich juckt es am Rücken“, brummt der Wal. „Aber meine Flossen reichen nicht hin. Ich bin zu groß.“", upLeft(Shade.WHALE, 0.56, 0.42, 1.3), up(Shade.FISH, 0.16, 0.24, 0.8)),
                    new Page("Der kleine Fisch schwimmt hinauf und kitzelt den Wal genau an der richtigen Stelle. Hin und her. „Ahhh“, macht der Wal. Viele Blasen steigen auf.", upLeft(Shade.WHALE, 0.52, 0.45, 1.3), up(Shade.FISH, 0.54, 0.24, 0.8)),
                    new Page("„Ein großer Fisch hätte das nicht gekonnt“, sagt der Wal. Der kleine Fisch wird vor Freude fast ein bisschen größer.", upLeft(Shade.WHALE, 0.62, 0.36, 1.2), up(Shade.FISH, 0.24, 0.42, 1.1)),
                    new Page("Dann wird es still. Der kleine Fisch schläft neben dem großen Wal. Und der passt auf, die ganze Nacht.", up(Shade.WHALE, 0.5, 0.36, 1.2), up(Shade.FISH, 0.5, 0.58, 0.8))),
            new Tale("Der Stern, der Verstecken spielte", "Im Weltall, ab etwa 2 Jahren", World.SPACE, Shade.STAR,
                    new Page("Ein kleiner Stern will noch nicht schlafen. „Ich verstecke mich“, kichert er. „Wer findet mich?“", up(Shade.STAR, 0.5, 0.35, 1.8)),
                    new Page("Der Planet mit dem Ring schaut nach links. Er schaut nach rechts. „Hier ist kein Stern“, brummt er.", up(Shade.PLANET, 0.5, 0.35, 1.6)),
                    new Page("Der Komet saust einmal ringsherum. Husch! „Bei mir ist auch kein Stern“, ruft er.", up(Shade.COMET, 0.55, 0.3, 1.5), up(Shade.PLANET, 0.22, 0.52, 0.9)),
                    new Page("Das Mondauto leuchtet in jeden Krater. Eins, zwei, drei. Alle leer. Wo steckt er nur?", at(Shade.ROVER, 0.5), up(Shade.PLANET, 0.2, 0.25, 0.8)),
                    new Page("Da macht es leise „Haaach“. Wer hat denn da gegähnt? Hinter dem Mondauto blitzt eine kleine Zacke hervor.", at(Shade.ROVER, 0.46), up(Shade.STAR, 0.7, 0.62, 1)),
                    new Page("„Gefunden!“, rufen alle. Der Stern klettert an seinen Platz am Himmel. Da leuchtet er jetzt. Mach die Augen zu, er ist morgen noch da.", up(Shade.STAR, 0.6, 0.22, 1.8), at(Shade.ROVER, 0.36))),
            new Tale("Das Huhn und der müde Traktor", "Auf dem Bauernhof, ab etwa 2 Jahren", World.FARM, Shade.TRACTOR,
                    new Page("Tuck, tuck, tuck. Der Traktor hat den ganzen Tag gearbeitet. Jetzt rollt er langsam auf den Hof.", at(Shade.TRACTOR, 0.5)),
                    new Page("Auf seinem Platz sitzt das Huhn. „Hier ist es gemütlich“, gackert es. „Hier bleibe ich.“", at(Shade.TRACTOR, 0.28), left(Shade.HEN, 0.72)),
                    new Page("Die Kuh muht. Das Pferd wiehert. Aber das Huhn bleibt sitzen.", at(Shade.COW, 0.22), left(Shade.HEN, 0.52), left(Shade.HORSE, 0.8)),
                    new Page("„Darf ich mich neben dich stellen?“, fragt der Traktor ganz leise. Das Huhn rückt ein Stück. „Na gut. Wenn du nicht mehr tuckerst.“", at(Shade.TRACTOR, 0.34), left(Shade.HEN, 0.7)),
                    new Page("Tuck. Tuck. Und dann ist es still. Der Motor ist noch warm. So warm wie ein Ofen.", at(Shade.TRACTOR, 0.44), left(Shade.HEN, 0.76), up(Shade.MOON, 0.18, 0.17, 0.6)),
                    new Page("„Ach, ist das schön“, gluckst das Huhn und kuschelt sich an das große Rad. Gute Nacht, Traktor. Gute Nacht, Huhn.", at(Shade.TRACTOR, 0.42), left(Shade.HEN, 0.72), up(Shade.MOON, 0.18, 0.17, 0.7))),
            new Tale("Die Laterne kennt den Weg", "Laternenzeit in der Stadt, ab etwa 3 Jahren", World.CITY, World.AUTUMN, Shade.LANTERNS,
                    new Page("Heute durfte das Kind seine Laterne tragen. Sie hat einen Stern in der Mitte. Jetzt ist das Fest vorbei, und es geht nach Hause.", at(Shade.LANTERNS, 0.5)),
                    new Page("An der Ecke sitzt der Hund. „Ich finde meine Tür nicht“, jault er. „Im Dunkeln sehen alle Häuser gleich aus.“", at(Shade.LANTERNS, 0.3), left(Shade.DOG, 0.7)),
                    new Page("„Komm mit“, sagt das Kind und hält die Laterne hoch. Erst leuchtet sie auf eine blaue Tür. „Nein“, sagt der Hund.", at(Shade.LANTERNS, 0.62), at(Shade.DOG, 0.26)),
                    new Page("Dann leuchtet sie auf eine gelbe Tür. Dort klebt ein kleiner Pfotenabdruck. „Ja!“, bellt der Hund. „Das ist meine!“", at(Shade.LANTERNS, 0.38), at(Shade.DOG, 0.72)),
                    new Page("Der Hund wedelt zum Abschied und verschwindet in seinem Haus. Das Kind winkt. Es ist nicht mehr weit.", at(Shade.LANTERNS, 0.5), up(Shade.MOON, 0.8, 0.18, 0.7)),
                    new Page("Die Laterne hängt nun neben dem Bett. Ihr Stern leuchtet noch ein bisschen, dann geht auch er schlafen. Gute Nacht.", new Cast(Shade.BED, 0.5, 0, 1.5, false), up(Shade.STAR, 0.76, 0.3, 1.2)))};
}
