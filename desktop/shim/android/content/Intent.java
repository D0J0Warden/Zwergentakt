package android.content;

import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;

import java.util.HashMap;
import java.util.Map;

public class Intent implements Parcelable {
    public static final String ACTION_VIEW = "android.intent.action.VIEW", ACTION_SEND = "android.intent.action.SEND", ACTION_SEND_MULTIPLE = "android.intent.action.SEND_MULTIPLE", ACTION_SENDTO = "android.intent.action.SENDTO", ACTION_DIAL = "android.intent.action.DIAL",
            ACTION_CHOOSER = "android.intent.action.CHOOSER", ACTION_OPEN_DOCUMENT = "android.intent.action.OPEN_DOCUMENT", ACTION_CREATE_DOCUMENT = "android.intent.action.CREATE_DOCUMENT",
            ACTION_OPEN_DOCUMENT_TREE = "android.intent.action.OPEN_DOCUMENT_TREE", ACTION_GET_CONTENT = "android.intent.action.GET_CONTENT", ACTION_MAIN = "android.intent.action.MAIN",
            ACTION_BOOT_COMPLETED = "android.intent.action.BOOT_COMPLETED", ACTION_MY_PACKAGE_REPLACED = "android.intent.action.MY_PACKAGE_REPLACED",
            ACTION_TIME_CHANGED = "android.intent.action.TIME_SET", ACTION_TIMEZONE_CHANGED = "android.intent.action.TIMEZONE_CHANGED";
    public static final String EXTRA_TEXT = "android.intent.extra.TEXT", EXTRA_STREAM = "android.intent.extra.STREAM", EXTRA_TITLE = "android.intent.extra.TITLE", EXTRA_SUBJECT = "android.intent.extra.SUBJECT",
            EXTRA_EMAIL = "android.intent.extra.EMAIL", EXTRA_ALLOW_MULTIPLE = "android.intent.extra.ALLOW_MULTIPLE", EXTRA_MIME_TYPES = "android.intent.extra.MIME_TYPES", EXTRA_INTENT = "android.intent.extra.INTENT",
            CATEGORY_OPENABLE = "android.intent.category.OPENABLE";
    public static final int FLAG_GRANT_READ_URI_PERMISSION = 1, FLAG_GRANT_WRITE_URI_PERMISSION = 2, FLAG_GRANT_PERSISTABLE_URI_PERMISSION = 64, FLAG_ACTIVITY_CLEAR_TOP = 0x04000000,
            FLAG_ACTIVITY_CLEAR_TASK = 0x8000, FLAG_ACTIVITY_NEW_TASK = 0x10000000, FLAG_ACTIVITY_NO_USER_ACTION = 0x40000, FLAG_ACTIVITY_SINGLE_TOP = 0x20000000;

    private String action, type, target;
    private Uri data;
    private Class<?> page;
    private int flags;
    private ClipData clip;
    private final Map<String, Object> extras = new HashMap<>();

    public Intent() {}

    /** Texte aus der Spracheingabe gibt es nur auf dem Handy. */
    public java.util.ArrayList<String> getStringArrayListExtra(String name) {
        return null;
    }

    public Intent(String action) {
        this.action = action;
    }

    public Intent(String action, Uri data) {
        this.action = action;
        this.data = data;
    }

    public Intent(Context c, Class<?> page) {
        this.page = page;
    }

    public Intent(String action, Uri data, Context c, Class<?> page) {
        this(action, data);
        this.page = page;
    }

    public Intent(Intent i) {
        action = i.action;
        type = i.type;
        data = i.data;
        page = i.page;
        flags = i.flags;
        clip = i.clip;
        extras.putAll(i.extras);
    }

    public static Intent createChooser(Intent i, CharSequence title) {
        return new Intent(ACTION_CHOOSER).putExtra(EXTRA_INTENT, i).putExtra(EXTRA_TITLE, title == null ? "" : title.toString());
    }

    public Class<?> page() {
        return page;
    }

    public Intent putParcelableArrayListExtra(String name, java.util.ArrayList<? extends Parcelable> list) {
        extras.put(name, list);
        return this;
    }

    public Object extra(String name) {
        return extras.get(name);
    }

    /** Zwei gleiche Absichten sind bei Android derselbe Wecker. Beigaben zählen dafür nicht. */
    public String key() {
        return (page == null ? "" : page.getName()) + "|" + action + "|" + data;
    }

    public String getAction() {
        return action;
    }

    public Intent setAction(String a) {
        action = a;
        return this;
    }

    public Uri getData() {
        return data;
    }

    public Intent setData(Uri u) {
        data = u;
        return this;
    }

    public String getType() {
        return type;
    }

    public Intent setType(String t) {
        type = t;
        return this;
    }

    public Intent setPackage(String p) {
        target = p;
        return this;
    }

    public Intent addCategory(String c) {
        return this;
    }

    public Intent addFlags(int f) {
        flags |= f;
        return this;
    }

    public Intent setFlags(int f) {
        flags = f;
        return this;
    }

    public int getFlags() {
        return flags;
    }

    public void setClipData(ClipData c) {
        clip = c;
    }

    public ClipData getClipData() {
        return clip;
    }

    public Bundle getExtras() {
        return null;
    }

    public boolean hasExtra(String k) {
        return extras.containsKey(k);
    }

    public void removeExtra(String k) {
        extras.remove(k);
    }

    public Intent putExtra(String k, String v) {
        extras.put(k, v);
        return this;
    }

    public Intent putExtra(String k, CharSequence v) {
        extras.put(k, v == null ? null : v.toString());
        return this;
    }

    public Intent putExtra(String k, int v) {
        extras.put(k, v);
        return this;
    }

    public Intent putExtra(String k, long v) {
        extras.put(k, v);
        return this;
    }

    public Intent putExtra(String k, boolean v) {
        extras.put(k, v);
        return this;
    }

    public Intent putExtra(String k, String[] v) {
        extras.put(k, v);
        return this;
    }

    public Intent putExtra(String k, Parcelable v) {
        extras.put(k, v);
        return this;
    }

    public String getStringExtra(String k) {
        Object v = extras.get(k);
        return v instanceof String ? (String) v : null;
    }

    public String[] getStringArrayExtra(String k) {
        Object v = extras.get(k);
        return v instanceof String[] ? (String[]) v : null;
    }

    public int getIntExtra(String k, int other) {
        Object v = extras.get(k);
        return v instanceof Integer ? (Integer) v : other;
    }

    public long getLongExtra(String k, long other) {
        Object v = extras.get(k);
        return v instanceof Long ? (Long) v : other;
    }

    public boolean getBooleanExtra(String k, boolean other) {
        Object v = extras.get(k);
        return v instanceof Boolean ? (Boolean) v : other;
    }
}
