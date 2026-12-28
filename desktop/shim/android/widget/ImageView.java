package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.view.View;

import web.Css;
import web.Js;

/** Symbole der App sind Vektoren und stehen als SVG in der Seite, Fotos als img. */
public class ImageView extends View {
    public enum ScaleType {
        CENTER, CENTER_CROP, CENTER_INSIDE, FIT_CENTER, FIT_XY, FIT_START
    }

    public ImageView(Context c) {
        super(c, "div", false);
        Js.mark(el, "image", true);
    }

    public void setImageResource(int id) {
        setImageDrawable(getContext().getDrawable(id));
    }

    public void setImageDrawable(Drawable d) {
        if (d == null) Js.set(el, "innerHTML", "");
        else d.show(el);
    }

    public void setImageBitmap(Bitmap b) {
        Js.set(el, "innerHTML", "");
        if (b != null) Js.add(el, b.element(), -1);
    }

    public void setImageTintList(ColorStateList l) {
        Js.css(el, "--tint", Css.color(l.getDefaultColor()));
        Js.mark(el, "tinted", true);
    }

    public void setColorFilter(int color) {
        setImageTintList(ColorStateList.valueOf(color));
    }

    public void setScaleType(ScaleType t) {
        Js.attr(el, "data-fit", t == ScaleType.CENTER ? "center" : t == ScaleType.CENTER_CROP ? "crop" : "fit");
    }

    public void setAdjustViewBounds(boolean on) {
        Js.mark(el, "adjust", on);
    }

    public void setMaxHeight(int h) {
        Js.css(el, "max-height", h + "px");
    }
}
