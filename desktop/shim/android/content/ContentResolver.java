package android.content;

import android.database.Cursor;
import android.net.Uri;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import web.Js;
import web.Stage;

/** Dateien außerhalb der App: selbst gewählte über host.js, eigene geteilte aus dem Ordner shared. */
public class ContentResolver {
    static final ContentResolver ALL = new ContentResolver();

    private static File own(Uri u) {
        String s = u.toString();
        return s.startsWith("content://app.zwergentakt.files/") ? new File("/cache/shared", u.getLastPathSegment()) : null;
    }

    /** null = nicht erreichbar. */
    public static byte[] all(Uri u) throws IOException {
        File f = own(u);
        if (f == null) {
            byte[] b = Js.picked(u.toString());
            return b != null ? b : Stage.inside() ? Js.read(u.toString()) : null;
        }
        if (!f.exists()) return null;
        byte[] b = new byte[(int) f.length()];
        try (FileInputStream in = new FileInputStream(f)) {
            for (int at = 0, n; at < b.length && (n = in.read(b, at, b.length - at)) > 0; ) at += n;
        }
        return b;
    }

    public InputStream openInputStream(Uri u) throws FileNotFoundException {
        byte[] b;
        try {
            b = all(u);
        } catch (IOException e) {
            b = null;
        }
        if (b == null) throw new FileNotFoundException(u.toString());
        return new ByteArrayInputStream(b);
    }

    public OutputStream openOutputStream(Uri u, String mode) throws FileNotFoundException {
        File f = own(u);
        if (f != null) return new FileOutputStream(f);
        return new ByteArrayOutputStream() {
            private boolean closed;

            @Override
            public void close() throws IOException {
                if (closed) return;
                closed = true;
                if (!Stage.inside()) Js.write(u.toString(), toByteArray());
                else if (!Js.store(u.toString(), toByteArray())) throw new IOException("nicht gespeichert");
            }
        };
    }

    public OutputStream openOutputStream(Uri u) throws FileNotFoundException {
        return openOutputStream(u, "wt");
    }

    public android.os.ParcelFileDescriptor openFileDescriptor(Uri u, String mode) throws FileNotFoundException {
        throw new FileNotFoundException();
    }

    /** Gefragt wird immer nur nach dem Namen. */
    public Cursor query(Uri u, String[] columns, String where, String[] args, String order) {
        String name = own(u) != null ? u.getLastPathSegment() : Js.fileName(u.toString());
        return name == null || name.isEmpty() ? null : new Cursor() {
            @Override
            public boolean moveToFirst() {
                return true;
            }

            @Override
            public String getString(int i) {
                return name;
            }

            @Override
            public void close() {}
        };
    }

    /** Beim Auswählen gelesener Inhalt gilt nicht mehr, der nächste Zugriff liest die Datei neu. */
    public boolean refresh(Uri u, android.os.Bundle args, Object cancel) {
        if (own(u) == null) Js.fresh(u.toString());
        return true;
    }

    public Uri insert(Uri u, ContentValues v) {
        return null;
    }

    public int update(Uri u, ContentValues v, String where, String[] args) {
        return 0;
    }

    public int delete(Uri u, String where, String[] args) {
        return 0;
    }

    public void takePersistableUriPermission(Uri u, int flags) {}

    public void releasePersistableUriPermission(Uri u, int flags) {
        Js.forget(u.toString());
    }
}
