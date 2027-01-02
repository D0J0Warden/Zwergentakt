package app.zwergentakt;

/**
 * Infosammlung zu Krankheit und Unfall. Sie ist für alle gleich, fragt nichts ab und wertet keine Einträge aus.
 * Ohne Android-Klassen, damit es sich auf dem PC prüfen lässt.
 * Die Texte sind selbst geschrieben und fassen die genannten Quellen zusammen. Widersprechen sich Quellen, gilt die vorsichtigere.
 */
final class Where {
    static final class Topic {
        final String emoji, name;
        /** 112 oder Notaufnahme, Kinderarztpraxis und außerhalb der Zeiten 116 117, selbst helfen. */
        final String now, doctor, home;
        final String source, url;

        Topic(String emoji, String name, String now, String doctor, String home, String source, String url) {
            this.emoji = emoji;
            this.name = name;
            this.now = now;
            this.doctor = doctor;
            this.home = home;
            this.source = source;
            this.url = url;
        }
    }

    private static final String CHILD = "kindergesundheit-info.de";
    static final String MUST = "https://www.kindergesundheit-info.de/themen/krankes-kind/krankheitszeichen/arztbesuch-zwingend/";
    /** Allgemeine Warnzeichen und Anlaufstellen. */
    static final String URL = "https://gesund.bund.de/wege-im-gesundheitswesen/kindheit/akute-erkrankung/anlaufstellen", SOURCE = "gesund.bund.de";
    static final String ALWAYS = "Atemnot, bewusstlos oder kaum ansprechbar, stark verwirrt, Krampfanfall, steifer Nacken, blasse oder bläuliche Haut, sehr starke Schmerzen, schwere Verletzung oder Vergiftung.";
    static final String SMALL = "Unter drei Monaten gilt: bei Fieber ab 38 Grad, bei Husten oder wenn das Baby nicht trinkt, immer gleich ärztlich untersuchen lassen.";

    static final String LONG = "Schläft mehr als sonst";
    /** Weitere Quellen dazu. */
    static final String TIRED = "https://www.nhs.uk/baby/health/when-to-get-urgent-medical-help-for-babies-and-children-under-5/", VACCINATED = "https://www.gesundheit.gv.at/leben/gesundheitsvorsorge/impfungen/impfreaktion.html";

    static final Topic[] TOPICS = {
            new Topic("🌡️", "Fieber",
                    "Kaum ansprechbar, steifer Nacken, atmet schwer oder sehr schnell, blasse oder bläuliche Haut.",
                    "Im ersten Lebensjahr ab 38 Grad, später über 39 Grad. Auch wenn es länger als drei Tage dauert, das Kind nichts trinkt oder Ausschlag, Erbrechen, Durchfall oder Bauchschmerzen dazukommen.",
                    "Viel trinken lassen, Ruhe, leicht anziehen. Fiebersaft nur, wenn es dem Kind schlecht geht, nach Packungsbeilage. Kein Aspirin (ASS).",
                    "gesund.bund.de", "https://gesund.bund.de/fieber-bei-kindern"),
            new Topic("😴", LONG,
                    "Lässt sich kaum oder gar nicht wecken, ist schlaff, atmet schwer oder sehr schnell, hat blaue, graue oder sehr blasse Haut. Auch bei ungewöhnlicher Müdigkeit nach einem Sturz auf den Kopf.",
                    "Wirkt auch wach teilnahmslos oder auffällig ruhig, trinkt nicht, hat kaum nasse Windeln oder Fieber dazu.",
                    "Lässt sich dein Kind gut wecken, ist danach wach und trinkt normal, ist ein Tag mit mehr Schlaf oft harmlos. Nach einer Impfung ist Müdigkeit für ein bis drei Tage bekannt. Auch ein Wachstumsschub, ein Infekt oder eine kurze Nacht davor können dahinterstecken. Miss Fieber und sieh öfter nach deinem Kind.",
                    CHILD, MUST),
            new Topic("🤧", "Husten und Schnupfen",
                    "Schwere Atemnot oder bläuliche Lippen.",
                    "Atmet schnell oder angestrengt, hustet bis zum Erbrechen, trinkt nicht, hat länger als drei Tage Fieber oder ist nach einer Woche nicht besser dran.",
                    "Viel trinken, Ruhe, feuchte Luft im Zimmer, Kochsalztropfen für die Nase. Keine Öle mit Menthol oder Eukalyptus.",
                    CHILD, "https://www.kindergesundheit-info.de/themen/krankes-kind/erkrankungen/grippaler-infekt/"),
            new Topic("🐕", "Bellender Husten",
                    "Schwere Atemnot, das Kind ringt nach Luft.",
                    "Jeden plötzlichen bellenden Husten untersuchen lassen, auch wenn der Anfall schon vorbei ist.",
                    "Bis Hilfe da ist: ruhig bleiben, aufrecht auf den Arm nehmen und kühle Luft am offenen Fenster atmen lassen.",
                    CHILD, "https://www.kindergesundheit-info.de/themen/krankes-kind/erkrankungen/pseudokrupp-kruppsyndrom/"),
            new Topic("🤢", "Erbrechen und Durchfall",
                    "Kaum ansprechbar oder sehr schlapp. Auch bei Erbrechen nach einem Sturz auf den Kopf.",
                    "Im ersten Lebensjahr immer. Später: trinkt nicht, erbricht immer wieder, Blut im Stuhl, Fieber, harter Bauch, trockene Lippen oder acht Stunden lang kein Urin.",
                    "Oft kleine Schlucke geben, Stillkinder häufiger anlegen, Säuglingsmilch nicht verdünnen. Elektrolytlösung aus der Apotheke nur mit Wasser anrühren.",
                    CHILD, MUST),
            new Topic("😣", "Bauchschmerzen",
                    "Sehr starke Schmerzen, das Kind ist blass und schreit ununterbrochen.",
                    "Nach einer Stunde nicht besser oder immer wieder da, harter Bauch, Fieber, Erbrechen, Durchfall oder Blut im Stuhl.",
                    "Leichte Schmerzen: hinlegen, trösten und eine Stunde beobachten.",
                    CHILD, MUST),
            new Topic("🤕", "Sturz auf den Kopf",
                    "War bewusstlos, auch nur kurz. Krampft, erbricht, ist verwirrt oder ungewöhnlich müde, sieht doppelt oder schreit ununterbrochen.",
                    "Kopfschmerzen oder Schwindel, oder ihr seid unsicher.",
                    "Spielt das Kind ganz normal weiter: 24 Stunden gut beobachten, denn Beschwerden können später kommen.",
                    "gesund.bund.de", "https://gesund.bund.de/erste-hilfe-bei-kindern"),
            new Topic("🔥", "Verbrennung und Verbrühung",
                    "Großflächig, tief oder im Gesicht, an Händen, Füßen oder im Windelbereich. Große Flächen nicht kühlen, nur locker und sauber abdecken.",
                    "Jede kleinere Verbrennung mit Blasen.",
                    "Kleine Stellen höchstens zehn Minuten mit handwarmem Wasser kühlen. Kein Eis, keine Salbe, kein Mehl, Blasen nicht öffnen.",
                    CHILD, "https://www.kindergesundheit-info.de/themen/sicher-aufwachsen/alltagstipps/sicher-im-alltag/thermische-verletzungen/"),
            new Topic("☠️", "Etwas Giftiges oder Gefährliches verschluckt",
                    "Bewusstlos, Atemnot, benimmt sich auffällig oder hat eine Knopfzelle oder einen Magneten verschluckt.",
                    "Wirkt das Kind noch gesund: sofort den Giftnotruf eures Bundeslands anrufen und erst danach etwas tun.",
                    "Nicht zum Erbrechen bringen und keine Milch geben. Packung oder Pflanze bereithalten.",
                    CHILD, "https://www.kindergesundheit-info.de/themen/sicher-aufwachsen/alltagstipps/sicher-im-alltag/im-vergiftungsfall/"),
            new Topic("⚡", "Krampfanfall",
                    "Ruft die 112, ganz besonders beim ersten Krampf, im ersten Vierteljahr oder wenn er nicht nach wenigen Minuten aufhört.",
                    "Nach jedem Krampf untersuchen lassen, auch wenn er schnell vorbei war.",
                    "Bis Hilfe da ist: nicht festhalten, nichts in den Mund geben, weich abpolstern, auf die Uhr schauen. Danach auf die Seite legen.",
                    "gesundheitsinformation.de", "https://www.gesundheitsinformation.de/was-ist-ein-fieberkrampf.html"),
            new Topic("🔴", "Hautausschlag",
                    "Atemnot, kaum ansprechbar oder steifer Nacken. Auch wenn Flecken bei Fieber unter einem aufgedrückten Glas sichtbar bleiben.",
                    "Jeder Ausschlag mit Fieber und jeder, den ihr nicht kennt. Ruft vorher an, er könnte ansteckend sein.",
                    "Ein leichter Ausschlag bei einem leichten Infekt vergeht meist von allein. Beobachten.",
                    CHILD, MUST),
            new Topic("👂", "Ohren und Hals",
                    "Atemnot, steifer Nacken oder kaum ansprechbar.",
                    "Unter zwei Jahren immer. Später: länger als zwei Tage, wirkt krank, hohes Fieber oder gelbe Punkte auf den Mandeln.",
                    "Ruhe, viel trinken und Wärme, wenn sie guttut. Honig erst ab dem ersten Geburtstag.",
                    CHILD, "https://www.kindergesundheit-info.de/themen/krankes-kind/erkrankungen/grippaler-infekt/")};

    private Where() {}
}
