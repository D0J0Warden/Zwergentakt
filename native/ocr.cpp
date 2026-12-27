// Schmale Brücke von Ocr.java zu Tesseract. Das Bild kommt als Graustufen, deshalb braucht es keine Bildformate.
#include <jni.h>
#include <tesseract/baseapi.h>
#include <tesseract/resultiterator.h>
#include <memory>
#include <string>

/** Je Wort eine Zeile: Sicherheit, links, oben, rechts, unten, neue Zeile (1/0), Text. Mit Tabs getrennt, UTF-8. null = Fehler. */
extern "C" JNIEXPORT jbyteArray JNICALL
Java_app_zwergentakt_Ocr_read(JNIEnv *env, jclass, jbyteArray model, jbyteArray gray, jint w, jint h, jint mode) {
    if (w <= 0 || h <= 0 || env->GetArrayLength(gray) < (jlong) w * h) return nullptr;
    jbyte *data = env->GetByteArrayElements(model, nullptr);
    if (!data) return nullptr;
    tesseract::TessBaseAPI api;
    int bad = api.Init(reinterpret_cast<const char *>(data), env->GetArrayLength(model), "deu", tesseract::OEM_LSTM_ONLY, nullptr, 0, nullptr, nullptr, false, nullptr);
    env->ReleaseByteArrayElements(model, data, JNI_ABORT);
    if (bad) return nullptr;
    jbyte *px = env->GetByteArrayElements(gray, nullptr);
    if (!px) return nullptr;
    api.SetVariable("debug_file", "/dev/null");
    // Schatten und Knicke: Schwarz und Weiß je Bildteil trennen, nicht für das ganze Foto.
    api.SetVariable("thresholding_method", "2");
    api.SetPageSegMode(static_cast<tesseract::PageSegMode>(mode));
    api.SetImage(reinterpret_cast<const unsigned char *>(px), w, h, 1, w);
    api.SetSourceResolution(300);
    bad = api.Recognize(nullptr);
    std::string out;
    if (!bad) {
        std::unique_ptr<tesseract::ResultIterator> i(api.GetIterator());
        if (i) do {
            if (i->Empty(tesseract::RIL_WORD)) continue;
            std::unique_ptr<char[]> word(i->GetUTF8Text(tesseract::RIL_WORD));
            int l, t, r, b;
            if (!word || !i->BoundingBox(tesseract::RIL_WORD, &l, &t, &r, &b)) continue;
            for (int v : {static_cast<int>(i->Confidence(tesseract::RIL_WORD)), l, t, r, b, i->IsAtBeginningOf(tesseract::RIL_TEXTLINE) ? 1 : 0}) out += std::to_string(v) + '\t';
            out += word.get();
            out += '\n';
        } while (i->Next(tesseract::RIL_WORD));
    }
    env->ReleaseByteArrayElements(gray, px, JNI_ABORT);
    if (bad) return nullptr;
    jbyteArray result = env->NewByteArray(static_cast<jsize>(out.size()));
    if (result) env->SetByteArrayRegion(result, 0, static_cast<jsize>(out.size()), reinterpret_cast<const jbyte *>(out.data()));
    return result;
}
