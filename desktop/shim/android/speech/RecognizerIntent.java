package android.speech;

/** Nur die Namen. Im Browser hört Speech über web.Js zu. */
public final class RecognizerIntent {
    public static final String ACTION_RECOGNIZE_SPEECH = "android.speech.action.RECOGNIZE_SPEECH", EXTRA_LANGUAGE_MODEL = "android.speech.extra.LANGUAGE_MODEL",
            LANGUAGE_MODEL_FREE_FORM = "free_form", EXTRA_LANGUAGE = "android.speech.extra.LANGUAGE", EXTRA_RESULTS = "android.speech.extra.RESULTS";

    private RecognizerIntent() {}
}
