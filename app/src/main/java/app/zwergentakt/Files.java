package app.zwergentakt;

import android.content.ClipData;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/** Gibt der Kamera-App und beim Teilen genau eine Datei aus dem Ordner "shared" frei, nur mit ausdrücklich erteiltem Recht. */
public class Files extends ContentProvider {
    static Uri uri(File f) {
        return new Uri.Builder().scheme("content").authority("app.zwergentakt.files").appendPath(f.getName()).build();
    }

    private static String type(String name) {
        return name.endsWith(".pdf") ? "application/pdf" : name.endsWith(".png") ? "image/png" : "image/jpeg";
    }

    /** Öffnet die Auswahl zum Teilen einer Datei aus dem Ordner "shared". */
    static void share(android.app.Activity a, File f, String title) {
        Uri u = uri(f);
        Intent i = new Intent(Intent.ACTION_SEND).setType(type(f.getName())).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("", u));
        a.startActivity(Intent.createChooser(i, title));
    }

    private File file(Uri u) throws FileNotFoundException {
        String name = u.getLastPathSegment();
        if (name == null || u.getPathSegments().size() != 1 || !name.matches("[A-Za-z0-9 _-]+\\.[a-z0-9]+")) throw new FileNotFoundException();
        return Media.shared(getContext(), name);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.parseMode(mode));
    }

    @Override
    public Cursor query(Uri u, String[] columns, String where, String[] args, String order) {
        String[] want = columns == null ? new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : columns;
        MatrixCursor c = new MatrixCursor(want);
        try {
            File f = file(u);
            Object[] row = new Object[want.length];
            for (int i = 0; i < want.length; i++) row[i] = want[i].equals(OpenableColumns.DISPLAY_NAME) ? f.getName() : want[i].equals(OpenableColumns.SIZE) ? f.length() : null;
            c.addRow(row);
        } catch (FileNotFoundException ignored) {
            // Leere Antwort.
        }
        return c;
    }

    @Override
    public String getType(Uri u) {
        return type(String.valueOf(u.getLastPathSegment()));
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Uri insert(Uri u, ContentValues v) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri u, ContentValues v, String where, String[] args) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri u, String where, String[] args) {
        throw new UnsupportedOperationException();
    }
}
