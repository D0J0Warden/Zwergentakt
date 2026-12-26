package app.lichtblick.schlummerzeit;

/** Die 20 Milchzähne mit ihren zahnärztlichen Nummern. Rechts und links gelten aus Sicht des Kindes. */
final class Teeth {
    /** Von vorn betrachtet, von links nach rechts im Bild. */
    static final int[] UPPER = {55, 54, 53, 52, 51, 61, 62, 63, 64, 65}, LOWER = {85, 84, 83, 82, 81, 71, 72, 73, 74, 75};
    private static final String[] NAMES = {"mittlerer Schneidezahn", "seitlicher Schneidezahn", "Eckzahn", "erster Backenzahn", "zweiter Backenzahn"};
    /** Übliches Alter in Monaten laut kindergesundheit-info.de. */
    private static final int[][] MONTHS = {{6, 8}, {8, 12}, {16, 20}, {12, 16}, {20, 30}};
    static final String URL = "https://www.kindergesundheit-info.de/fileadmin/user_upload/kindergesundheit-info.de/Infografiken/Infografiken_als_PDF/Erste-Zaehne_BIOEG_kindergesundheit-info.pdf";

    private Teeth() {}

    static int[] months(int tooth) {
        return MONTHS[tooth % 10 - 1];
    }

    static boolean valid(int t) {
        return t / 10 >= 5 && t / 10 <= 8 && t % 10 >= 1 && t % 10 <= 5;
    }

    static String name(int t) {
        int q = t / 10;
        return T.t(q == 5 ? "oben rechts" : q == 6 ? "oben links" : q == 7 ? "unten links" : "unten rechts") + ", " + T.t(NAMES[t % 10 - 1]);
    }

    /** Aus dem Text eines Eintrags; Unbekanntes bleibt, wie es ist. */
    static String name(String text) {
        int t = number(text);
        return t == 0 ? text : name(t);
    }

    static int number(String text) {
        if (!text.matches("\\d{2}")) return 0;
        int t = Integer.parseInt(text);
        return valid(t) ? t : 0;
    }
}
