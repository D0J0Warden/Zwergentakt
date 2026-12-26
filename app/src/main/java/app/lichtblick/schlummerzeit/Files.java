package app.lichtblick.schlummerzeit;

import android.content.ContentProvider;
import android.content.ContentValues;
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
        return new Uri.Builder().scheme("content").authority("app.lichtblick.schlummerzeit.files").appendPath(f.getName()).build();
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
        return "image/jpeg";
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
