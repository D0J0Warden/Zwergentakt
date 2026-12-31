package web;

import org.teavm.runtime.fs.VirtualFile;
import org.teavm.runtime.fs.VirtualFileAccessor;
import org.teavm.runtime.fs.VirtualFileSystem;
import org.teavm.runtime.fs.VirtualFileSystemProvider;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/** Die Dateien der App. host.js hält sie im Speicher und sichert jede Änderung in IndexedDB. */
public final class Disk implements VirtualFileSystem {
    /** Zeit der letzten Änderung je Datei, Ordner stehen mit null darin. */
    private final Map<String, Long> all = new TreeMap<>();

    private Disk() {
        for (String s : new String[] {"/", "/files", "/cache"}) all.put(s, null);
        for (String line : Js.paths().split("\n")) {
            int at = line.indexOf('\t');
            if (at < 0) continue;
            String path = line.substring(at + 1);
            for (int i = path.indexOf('/', 1); i > 0; i = path.indexOf('/', i + 1)) all.put(path.substring(0, i), null);
            all.put(path, Long.parseLong(line.substring(0, at)));
        }
    }

    public static void mount() {
        VirtualFileSystemProvider.setInstance(new Disk());
    }

    @Override
    public String getUserDir() {
        return "/";
    }

    @Override
    public boolean isWindows() {
        return false;
    }

    @Override
    public String canonicalize(String path) {
        return path;
    }

    @Override
    public String[] getRoots() {
        return new String[] {"/"};
    }

    @Override
    public VirtualFile getFile(String path) {
        String p = path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        return new Entry(p.isEmpty() ? "/" : p.startsWith("/") ? p : "/" + p);
    }

    private final class Entry implements VirtualFile {
        private final String path;

        Entry(String path) {
            this.path = path;
        }

        private String under(String name) {
            return path.equals("/") ? "/" + name : path + "/" + name;
        }

        @Override
        public String getName() {
            return path.substring(path.lastIndexOf('/') + 1);
        }

        @Override
        public boolean isDirectory() {
            return all.containsKey(path) && all.get(path) == null;
        }

        @Override
        public boolean isFile() {
            return all.get(path) != null;
        }

        @Override
        public String[] listFiles() {
            if (!isDirectory()) return null;
            String start = under("");
            return all.keySet().stream().filter(s -> s.length() > start.length() && s.startsWith(start) && s.indexOf('/', start.length()) < 0)
                    .map(s -> s.substring(start.length())).toArray(String[]::new);
        }

        private void put(String p, byte[] data) {
            all.put(p, System.currentTimeMillis());
            Js.save(p, data);
        }

        @Override
        public boolean createFile(String name) {
            if (all.containsKey(under(name))) return false;
            put(under(name), new byte[0]);
            return true;
        }

        @Override
        public boolean createDirectory(String name) {
            if (all.containsKey(under(name))) return false;
            all.put(under(name), null);
            return true;
        }

        @Override
        public boolean delete() {
            if (!all.containsKey(path) || isDirectory() && listFiles().length > 0) return false;
            boolean file = isFile();
            all.remove(path);
            if (file) Js.save(path, null);
            return true;
        }

        /** Umbenennen, die App tut das nur mit Dateien. */
        @Override
        public boolean adopt(VirtualFile file, String name) {
            Entry e = (Entry) file;
            if (!e.isFile() || !isDirectory()) return false;
            byte[] b = Js.load(e.path);
            long time = e.lastModified();
            e.delete();
            put(under(name), b);
            all.put(under(name), time);
            return true;
        }

        @Override
        public boolean canRead() {
            return true;
        }

        @Override
        public boolean canWrite() {
            return true;
        }

        @Override
        public long lastModified() {
            Long t = all.get(path);
            return t == null ? 0 : t;
        }

        @Override
        public boolean setLastModified(long t) {
            if (isFile()) all.put(path, t);
            return true;
        }

        @Override
        public boolean setReadOnly(boolean on) {
            return false;
        }

        @Override
        public int length() {
            return isFile() ? Js.load(path).length : 0;
        }

        @Override
        public VirtualFileAccessor createAccessor(boolean read, boolean write, boolean append) {
            if (!isFile()) return null;
            // Nur schreiben heißt neu schreiben, sonst bliebe hinter einem kürzeren Inhalt der Rest des alten stehen.
            boolean fresh = write && !read && !append;
            byte[] old = fresh ? new byte[0] : Js.load(path);
            return new VirtualFileAccessor() {
                private byte[] b = old;
                private int size = old.length, at = append ? size : 0;
                private boolean dirty = fresh;

                private void room(int n) {
                    if (n > b.length) b = Arrays.copyOf(b, Math.max(n, b.length * 2 + 4096));
                }

                @Override
                public int read(byte[] to, int off, int n) {
                    n = Math.min(n, size - at);
                    if (n <= 0) return n < 0 ? 0 : n;
                    System.arraycopy(b, at, to, off, n);
                    at += n;
                    return n;
                }

                @Override
                public void write(byte[] from, int off, int n) {
                    room(at + n);
                    System.arraycopy(from, off, b, at, n);
                    at += n;
                    size = Math.max(size, at);
                    dirty = true;
                }

                @Override
                public int tell() {
                    return at;
                }

                @Override
                public void seek(int to) {
                    at = to;
                }

                @Override
                public void skip(int n) {
                    at += n;
                }

                @Override
                public int size() {
                    return size;
                }

                @Override
                public void resize(int n) {
                    room(n);
                    size = n;
                    dirty = true;
                }

                @Override
                public void close() {
                    flush();
                }

                @Override
                public void flush() {
                    if (!dirty) return;
                    dirty = false;
                    put(path, Arrays.copyOf(b, size));
                }
            };
        }
    }
}
