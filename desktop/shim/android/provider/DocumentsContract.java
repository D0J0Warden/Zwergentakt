package android.provider;

import android.content.ContentResolver;
import android.net.Uri;

import java.io.FileNotFoundException;

public final class DocumentsContract {
    public static final String EXTRA_INITIAL_URI = "android.provider.extra.INITIAL_URI";

    public static final class Document {
        public static final String COLUMN_LAST_MODIFIED = "last_modified";
    }

    private DocumentsContract() {}

    public static Uri buildDocumentUri(String authority, String id) {
        return Uri.parse("content://" + authority + "/" + id);
    }

    public static String getTreeDocumentId(Uri tree) {
        return "";
    }

    public static Uri buildDocumentUriUsingTree(Uri tree, String id) {
        return tree;
    }

    public static Uri createDocument(ContentResolver r, Uri dir, String type, String name) throws FileNotFoundException {
        String u = web.Js.child(dir.toString(), name, type);
        if (u == null || u.isEmpty()) throw new FileNotFoundException();
        return Uri.parse(u);
    }

    public static boolean deleteDocument(ContentResolver r, Uri u) throws FileNotFoundException {
        web.Js.erase(u.toString());
        return true;
    }
}
