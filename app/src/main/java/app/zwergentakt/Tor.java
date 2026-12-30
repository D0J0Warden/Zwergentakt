package app.zwergentakt;

import android.content.Context;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Tor läuft in der App selbst, nur solange es gebraucht wird, siehe Onion. native/tor.c ist die andere Seite. */
final class Tor {
    private static final int PATIENCE = 60_000;

    /** Beantwortet das Paket einer Familie, null = keine Antwort. */
    interface Desk {
        byte[] answer(byte[] raw) throws Exception;
    }

    private static Tor running;

    private final File dir;
    private final boolean host;
    private final Thread main;
    private ParcelFileDescriptor control;
    private LocalSocket bound;
    private LocalServerSocket door;
    private volatile int progress;
    private volatile boolean known, over;

    private static native int prepare(String[] args);

    private static native int run();

    /** Fehlt im Browser und auf Geräten mit unbekanntem Prozessor. */
    static boolean can() {
        return Loader.OK;
    }

    private static final class Loader {
        static final boolean OK = load();

        private static boolean load() {
            try {
                System.loadLibrary("zwergtor");
                return true;
            } catch (UnsatisfiedLinkError e) {
                return false;
            }
        }
    }

    private Tor(Context c, boolean host, Desk desk) throws IOException {
        this.host = host;
        dir = new File(c.getNoBackupFilesDir(), "tor");
        for (File f : new File[] {dir, new File(dir, "data"), new File(dir, Onion.HOME)}) {
            if (!f.isDirectory() && !f.mkdirs()) throw new IOException("Ordner");
            // Tor besteht darauf, dass sonst niemand hineinsehen darf.
            try {
                android.system.Os.chmod(f.getPath(), 0700);
            } catch (android.system.ErrnoException e) {
                throw new IOException(e);
            }
        }
        for (String s : new String[] {Onion.SOCKS, Onion.DOOR}) Files.deleteIfExists(new File(dir, s).toPath());
        if (host) open(desk);
        List<String> l = Onion.settings(dir, host);
        int fd = prepare(l.toArray(new String[0]));
        if (fd < 0) {
            shut();
            throw new IOException("Tor");
        }
        control = ParcelFileDescriptor.adoptFd(fd);
        main = new Thread(() -> {
            run();
            over = true;
            shut();
        }, "tor");
        main.start();
        listen();
    }

    /** Liest mit, wie weit Tor ist. */
    private void listen() throws IOException {
        OutputStream out = new java.io.FileOutputStream(control.getFileDescriptor());
        out.write("SETEVENTS STATUS_CLIENT HS_DESC\r\nGETINFO status/bootstrap-phase\r\n".getBytes(StandardCharsets.US_ASCII));
        out.flush();
        BufferedReader in = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(control.getFileDescriptor()), StandardCharsets.US_ASCII));
        new Thread(() -> {
            try {
                for (String s; (s = in.readLine()) != null; ) {
                    progress = Math.max(progress, Onion.progress(s));
                    known |= Onion.known(s);
                }
            } catch (IOException e) {
                // Beendet.
            }
        }, "tor-stand").start();
    }

    /** Nimmt Familien an, die Tor bis hierher gebracht hat. */
    private void open(Desk desk) throws IOException {
        bound = new LocalSocket();
        bound.bind(new LocalSocketAddress(new File(dir, Onion.DOOR).getPath(), LocalSocketAddress.Namespace.FILESYSTEM));
        door = new LocalServerSocket(bound.getFileDescriptor());
        LocalServerSocket d = door;
        ExecutorService staff = Executors.newFixedThreadPool(4);
        new Thread(() -> {
            try {
                while (true) {
                    LocalSocket s = d.accept();
                    staff.execute(() -> {
                        try (LocalSocket x = s) {
                            x.setSoTimeout(PATIENCE);
                            byte[] b = desk.answer(Onion.read(x.getInputStream()));
                            if (b != null) Onion.write(x.getOutputStream(), b);
                        } catch (Exception e) {
                            // Abgebrochen oder nicht für uns.
                        }
                    });
                }
            } catch (IOException e) {
                staff.shutdown();
            }
        }, "tor-tür").start();
    }

    private void shut() {
        try {
            if (door != null) door.close();
            if (bound != null) bound.close();
        } catch (IOException e) {
            // Schon zu.
        }
    }

    /** Beendet Tor. Kehrt zurück, wenn es wirklich zu Ende ist, denn ein zweites darf nicht daneben laufen. */
    private void stop() {
        try {
            OutputStream out = new java.io.FileOutputStream(control.getFileDescriptor());
            out.write("SIGNAL HALT\r\n".getBytes(StandardCharsets.US_ASCII));
            out.flush();
        } catch (IOException e) {
            // Schon beendet.
        }
        shut();
        try {
            main.join(20_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (over) try {
            control.close();
        } catch (IOException e) {
            // Schon zu.
        }
    }

    // ---------------------------------------------------------------- Für die Seiten, alles im Hintergrund

    /** Macht dieses Gerät erreichbar, bis close. Rückgabe: seine Adresse. Sie bleibt beim nächsten Mal gleich. */
    static String serve(Context c, Desk desk) throws IOException {
        synchronized (Tor.class) {
            halt();
            running = new Tor(c, true, desk);
        }
        File name = new File(new File(running.dir, Onion.HOME), "hostname");
        for (int i = 0; i < 100 && !name.exists(); i++) SystemClock.sleep(100);
        String s = name.exists() ? new String(Files.readAllBytes(name.toPath()), StandardCharsets.US_ASCII).trim() : "";
        if (!Onion.valid(s)) throw new IOException("Adresse");
        return s;
    }

    /** Prozent, 100 = erreichbar, -1 = läuft nicht. */
    static synchronized int state() {
        if (running == null || !running.host || running.over) return -1;
        return running.progress == 100 && !running.known ? 99 : running.progress;
    }

    static synchronized void halt() {
        if (running == null) return;
        running.stop();
        if (!running.over) throw new IllegalStateException("Tor");
        running = null;
    }

    /** Neue Adresse beim nächsten Mal. Wer die alte kennt, erreicht das Gerät nicht mehr. */
    static synchronized void forget(Context c) {
        halt();
        File[] l = new File(new File(c.getNoBackupFilesDir(), "tor"), Onion.HOME).listFiles();
        if (l != null) for (File f : l) f.delete();
    }

    /** Schickt ein Paket und wartet auf die Antwort. say bekommt den Fortschritt in Prozent. */
    static byte[] ask(Context c, String address, byte[] raw, Consumer<Integer> say) throws IOException {
        Tor t;
        boolean own;
        synchronized (Tor.class) {
            if (running != null && running.over) running = null;
            own = running == null;
            if (own) running = new Tor(c, false, null);
            t = running;
        }
        try {
            long end = SystemClock.elapsedRealtime() + 120_000;
            IOException last = new IOException("Zu langsam");
            while (SystemClock.elapsedRealtime() < end && !t.over) {
                if (t.progress < 100) {
                    say.accept(t.progress);
                    SystemClock.sleep(300);
                    continue;
                }
                say.accept(100);
                try (LocalSocket s = new LocalSocket()) {
                    s.connect(new LocalSocketAddress(new File(t.dir, Onion.SOCKS).getPath(), LocalSocketAddress.Namespace.FILESYSTEM));
                    s.setSoTimeout(PATIENCE);
                    Onion.dial(s.getInputStream(), s.getOutputStream(), address);
                    Onion.write(s.getOutputStream(), raw);
                    return Onion.read(s.getInputStream());
                } catch (IOException e) {
                    last = e;
                    SystemClock.sleep(2_000);
                }
            }
            throw last;
        } finally {
            if (own) synchronized (Tor.class) {
                if (running == t) halt();
            }
        }
    }
}
