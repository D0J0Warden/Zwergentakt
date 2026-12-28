package android.content.res;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;

public final class AssetManager {
    public static final AssetManager ALL = new AssetManager();

    public InputStream open(String path) throws IOException {
        byte[] b = web.Js.asset(path);
        if (b == null) throw new FileNotFoundException(path);
        return new ByteArrayInputStream(b);
    }
}
