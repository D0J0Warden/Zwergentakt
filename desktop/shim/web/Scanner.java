package web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Liest einen ganzen Text, mehr macht die App mit Scanner nicht. */
public final class Scanner implements AutoCloseable {
    private final InputStream in;
    private String text;

    public Scanner(InputStream in, String charset) {
        this.in = in;
    }

    public Scanner useDelimiter(String d) {
        return this;
    }

    public boolean hasNext() {
        if (text != null) return !text.isEmpty();
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        try {
            for (int n; (n = in.read(b)) > 0; ) all.write(b, 0, n);
        } catch (IOException e) {
            all.reset();
        }
        text = new String(all.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        return !text.isEmpty();
    }

    @Override
    public void close() {}

    public String next() {
        if (!hasNext()) throw new java.util.NoSuchElementException();
        return text;
    }
}
