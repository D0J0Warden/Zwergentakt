package android.text;

public class TextDirectionHeuristics {
    private static final class One implements TextDirectionHeuristic {}

    public static final TextDirectionHeuristic FIRSTSTRONG_LTR = new One(), RTL = new One(), LTR = FIRSTSTRONG_LTR;
}
