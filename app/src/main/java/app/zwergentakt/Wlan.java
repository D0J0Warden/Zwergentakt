package app.zwergentakt;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.SoftApConfiguration;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import javax.net.SocketFactory;

/** Verbindungen über das WLAN: das gemeinsame oder eines, das ein Handy nur für die Übergabe öffnet. Es führt nicht ins Internet und ist danach weg. */
final class Wlan {
    private static final int START = 10_000, JOIN = 60_000;

    private Wlan() {}

    /** Hat das WLAN kein Internet, nähme Android sonst das Mobilfunknetz. */
    static SocketFactory sockets(Context c) {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        for (Network n : m.getAllNetworks()) {
            NetworkCapabilities x = m.getNetworkCapabilities(n);
            if (x != null && !x.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && (x.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || x.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return n.getSocketFactory();
        }
        return SocketFactory.getDefault();
    }

    // ---------------------------------------------------------------- Öffnen

    /** Vor Android 13 verlangt das den Standort. Den fragt die App nicht ab, dort geht nur das gemeinsame WLAN. */
    private static boolean able(Context c) {
        return Build.VERSION.SDK_INT >= 33 && c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_WIFI);
    }

    /** Ob Android vorher noch fragen muss. */
    static boolean asks(Context c) {
        return able(c) && c.checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED;
    }

    static void ask(MainActivity a, int code) {
        a.requestPermissions(new String[] {Manifest.permission.NEARBY_WIFI_DEVICES}, code);
    }

    /** Das geöffnete WLAN. */
    static final class Spot implements AutoCloseable {
        final String ssid, pass;
        final boolean sae;
        private final WifiManager.LocalOnlyHotspotReservation held;

        private Spot(String ssid, String pass, boolean sae, WifiManager.LocalOnlyHotspotReservation held) {
            this.ssid = ssid;
            this.pass = pass;
            this.sae = sae;
            this.held = held;
        }

        @Override
        public void close() {
            held.close();
        }
    }

    /** Öffnet ein eigenes WLAN mit zufälligem Namen und Passwort. then bekommt null, wenn es nicht geht. */
    static void spot(Context c, Consumer<Spot> then) {
        if (!able(c) || asks(c)) {
            then.accept(null);
            return;
        }
        Handler main = new Handler(Looper.getMainLooper());
        boolean[] done = {false};
        Runnable none = () -> {
            if (done[0]) return;
            done[0] = true;
            then.accept(null);
        };
        try {
            c.getApplicationContext().getSystemService(WifiManager.class).startLocalOnlyHotspot(new WifiManager.LocalOnlyHotspotCallback() {
                @Override
                public void onStarted(WifiManager.LocalOnlyHotspotReservation held) {
                    SoftApConfiguration s = held.getSoftApConfiguration();
                    String ssid = s.getSsid(), pass = s.getPassphrase();
                    if (done[0] || ssid == null || pass == null) {
                        held.close();
                        none.run();
                        return;
                    }
                    done[0] = true;
                    then.accept(new Spot(ssid, pass, s.getSecurityType() == SoftApConfiguration.SECURITY_TYPE_WPA3_SAE, held));
                }

                @Override
                public void onFailed(int reason) {
                    none.run();
                }
            }, main);
            main.postDelayed(none, START);
        } catch (RuntimeException e) {
            // Zum Beispiel im Flugmodus oder wenn der eigene Hotspot schon läuft.
            none.run();
        }
    }

    // ---------------------------------------------------------------- Betreten

    static final class Door implements AutoCloseable {
        final SocketFactory net;
        private final Runnable leave;

        private Door(SocketFactory net, Runnable leave) {
            this.net = net;
            this.leave = leave;
        }

        @Override
        public void close() {
            leave.run();
        }
    }

    /** Der Weg zum anderen Gerät: das gemeinsame WLAN, sonst das eigens geöffnete. Dafür fragt Android einmal. Wartet, null = keiner. */
    static Door door(Context c, Near near) throws InterruptedException {
        SocketFactory same = sockets(c);
        if (Direct.reach(near.at, same)) return new Door(same, () -> {});
        if (near.ssid.isEmpty() || Build.VERSION.SDK_INT < 29) return null;
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        Network[] got = {null};
        CountDownLatch wait = new CountDownLatch(1);
        ConnectivityManager.NetworkCallback back = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network n) {
                got[0] = n;
                wait.countDown();
            }

            @Override
            public void onUnavailable() {
                wait.countDown();
            }
        };
        try {
            WifiNetworkSpecifier.Builder b = new WifiNetworkSpecifier.Builder().setSsid(near.ssid);
            if (near.sae) b.setWpa3Passphrase(near.pass);
            else b.setWpa2Passphrase(near.pass);
            m.requestNetwork(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).setNetworkSpecifier(b.build()).build(), back, JOIN);
        } catch (RuntimeException e) {
            return null;
        }
        Runnable leave = () -> {
            try {
                m.unregisterNetworkCallback(back);
            } catch (RuntimeException e) {
                // Schon abgemeldet.
            }
        };
        boolean ok = wait.await(JOIN + 5_000, TimeUnit.MILLISECONDS) && got[0] != null;
        if (!ok) {
            leave.run();
            return null;
        }
        return new Door(got[0].getSocketFactory(), leave);
    }
}
