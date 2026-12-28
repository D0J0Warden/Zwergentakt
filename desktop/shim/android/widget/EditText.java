package android.widget;

import android.content.Context;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.text.method.KeyListener;

import java.util.ArrayList;
import java.util.List;

import web.Js;

/** Eingabefeld. Es ist immer ein textarea, damit mehrzeilige Notizen gehen; einzeilige lassen keine Umbrüche zu. */
public class EditText extends TextView {
    private final List<TextWatcher> watchers = new ArrayList<>();
    private boolean single;
    private int type;

    public EditText(Context c) {
        super(c, "textarea");
        Js.mark(el, "edit", true);
        Js.attr(el, "rows", "1");
        setTextSize(18);
        setTypeface(android.graphics.Typeface.DEFAULT);
        Js.on(el, "input", e -> changed());
        Js.on(el, "keydown", e -> {
            if (single && Js.get(e, "key").equals("Enter")) Js.stop(e);
        });
    }

    @Override
    protected boolean input() {
        return true;
    }

    private void changed() {
        if (single && raw().indexOf('\n') >= 0) Js.set(el, "value", raw().replace('\n', ' '));
        grow();
        Editable e = getText();
        for (TextWatcher w : new ArrayList<>(watchers)) {
            w.beforeTextChanged(e, 0, 0, 0);
            w.onTextChanged(e, 0, 0, 0);
            w.afterTextChanged(e);
        }
    }

    private void grow() {
        Js.css(el, "height", "auto");
        double h = Js.num(el, "scrollHeight");
        if (h > 0) Js.css(el, "height", h + 2 + "px");
    }

    private String raw() {
        return Js.get(el, "value");
    }

    @Override
    public Editable getText() {
        return new SpannableStringBuilder(raw());
    }

    @Override
    public void setText(CharSequence s) {
        Js.set(el, "value", s == null ? "" : s.toString());
        Js.later(this::grow, 0);
        changed();
    }

    public void setHint(CharSequence s) {
        Js.attr(el, "placeholder", s.toString());
    }

    public void setHint(int id) {
        setHint(getContext().getString(id));
    }

    public void setHintTextColor(int c) {}

    public void addTextChangedListener(TextWatcher w) {
        watchers.add(w);
    }

    public void setInputType(int t) {
        type = t;
        int kind = t & InputType.TYPE_MASK_CLASS;
        Js.attr(el, "inputmode", kind == InputType.TYPE_CLASS_NUMBER ? (t & InputType.TYPE_NUMBER_FLAG_DECIMAL) != 0 ? "decimal" : "numeric" : kind == InputType.TYPE_CLASS_PHONE ? "tel" : "text");
        if ((t & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0) single = true;
        else single = false;
        boolean secret = kind == InputType.TYPE_CLASS_TEXT && (t & InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || kind == InputType.TYPE_CLASS_NUMBER && (t & InputType.TYPE_MASK_VARIATION) == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        Js.mark(el, "secret", secret);
        Js.attr(el, "autocomplete", "off");
    }

    public int getInputType() {
        return type;
    }

    public void setKeyListener(KeyListener k) {
        if (k instanceof DigitsKeyListener) Js.attr(el, "inputmode", "decimal");
    }

    public void setImeOptions(int o) {}

    public void setFilters(InputFilter[] all) {
        for (InputFilter f : all) if (f instanceof InputFilter.LengthFilter) Js.attr(el, "maxlength", ((InputFilter.LengthFilter) f).getMax() + "");
    }

    @Override
    public void setSingleLine() {
        single = true;
    }

    @Override
    public void setSingleLine(boolean on) {
        single = on;
    }

    @Override
    public void setMinLines(int n) {
        Js.css(el, "min-height", n * 1.4 + 0.8 + "em");
    }

    @Override
    public void setMaxLines(int n) {
        if (n == 1) single = true;
    }

    public void setSelectAllOnFocus(boolean on) {
        if (on) Js.on(el, "focus", e -> Js.call(el, "select"));
    }

    public void setSelection(int at) {
        Js.set(el, "selectionStart", at);
        Js.set(el, "selectionEnd", at);
    }

    public int getSelectionEnd() {
        return (int) Js.num(el, "selectionEnd");
    }

    public int getSelectionStart() {
        return (int) Js.num(el, "selectionStart");
    }

    public boolean hasFocus() {
        return focused(el);
    }

    public boolean isFocused() {
        return hasFocus();
    }

    @org.teavm.jso.JSBody(params = "e", script = "return document.activeElement === e;")
    private static native boolean focused(org.teavm.jso.JSObject e);

    public void setError(CharSequence s) {}

    public void setOnEditorActionListener(TextView.OnEditorActionListener l) {}
}
