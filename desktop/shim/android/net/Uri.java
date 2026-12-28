package android.net;

import java.util.ArrayList;
import java.util.List;

public class Uri implements android.os.Parcelable {
    public static final Uri EMPTY = new Uri("");
    private final String s;

    private Uri(String s) {
        this.s = s;
    }

    public static Uri parse(String s) {
        return new Uri(s);
    }

    public static Uri fromFile(java.io.File f) {
        return new Uri("file://" + encode(f.getPath()).replace("%2F", "/"));
    }

    @org.teavm.jso.JSBody(params = "s", script = "return encodeURIComponent(s);")
    private static native String escape(String s);

    @org.teavm.jso.JSBody(params = "s", script = "try { return decodeURIComponent(s); } catch (e) { return s; }")
    private static native String clear(String s);

    public static String encode(String s) {
        return s == null ? null : escape(s);
    }

    public static String decode(String s) {
        return s == null ? null : clear(s);
    }

    public String getScheme() {
        int i = s.indexOf(':');
        return i < 0 ? null : s.substring(0, i);
    }

    private String rest() {
        int i = s.indexOf("://");
        String r = i < 0 ? s.substring(s.indexOf(':') + 1) : s.substring(i + 3);
        return r.replaceAll("[?#].*", "");
    }

    public String getHost() {
        return s.contains("://") ? rest().split("/", 2)[0] : null;
    }

    public String getAuthority() {
        return getHost();
    }

    public String getPath() {
        return "/" + String.join("/", getPathSegments());
    }

    public List<String> getPathSegments() {
        List<String> l = new ArrayList<>();
        String[] p = rest().split("/");
        for (int i = s.contains("://") ? 1 : 0; i < p.length; i++) if (!p[i].isEmpty()) l.add(decode(p[i]));
        return l;
    }

    public String getLastPathSegment() {
        List<String> l = getPathSegments();
        return l.isEmpty() ? null : l.get(l.size() - 1);
    }

    public String getQueryParameter(String name) {
        int q = s.indexOf('?');
        if (q < 0) return null;
        for (String x : s.substring(q + 1).replaceAll("#.*", "").split("&")) if (x.startsWith(name + "=")) return decode(x.substring(name.length() + 1));
        return null;
    }

    @Override
    public String toString() {
        return s;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Uri && ((Uri) o).s.equals(s);
    }

    @Override
    public int hashCode() {
        return s.hashCode();
    }

    public static final class Builder {
        private String scheme = "", authority = "", path = "", query = "";

        public Builder scheme(String x) {
            scheme = x;
            return this;
        }

        public Builder authority(String x) {
            authority = x;
            return this;
        }

        public Builder appendPath(String x) {
            path += "/" + encode(x);
            return this;
        }

        public Builder appendQueryParameter(String k, String v) {
            query += (query.isEmpty() ? "?" : "&") + encode(k) + "=" + encode(v);
            return this;
        }

        public Uri build() {
            return new Uri(scheme + "://" + authority + path + query);
        }
    }
}
