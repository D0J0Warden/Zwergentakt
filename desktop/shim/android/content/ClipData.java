package android.content;

import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

public class ClipData {
    public static class Item {
        private final String text;
        private final Uri uri;

        public Item(CharSequence s) {
            text = s.toString();
            uri = null;
        }

        public Item(Uri u) {
            text = null;
            uri = u;
        }

        public Uri getUri() {
            return uri;
        }

        public CharSequence getText() {
            return text;
        }
    }

    private final List<Item> items = new ArrayList<>();

    public static ClipData newPlainText(CharSequence label, CharSequence s) {
        ClipData c = new ClipData();
        c.items.add(new Item(s));
        return c;
    }

    public static ClipData newRawUri(CharSequence label, Uri u) {
        ClipData c = new ClipData();
        c.items.add(new Item(u));
        return c;
    }

    public void addItem(Item i) {
        items.add(i);
    }

    public int getItemCount() {
        return items.size();
    }

    public Item getItemAt(int i) {
        return items.get(i);
    }

    public ClipDescription getDescription() {
        return new ClipDescription();
    }
}
