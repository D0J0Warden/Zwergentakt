package app.zwergentakt;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Ein kleiner HTTP-Teil für Cloud und Matrix, weil Android die Befehle von WebDAV nicht kennt. Nur https, ohne Umleitungen, ohne Cookies. */
final class Http {
    private static final int PATIENCE = 20_000;
    /** Nur für Tests: auch http auf dem eigenen Rechner. */
    static boolean local;

    private Http() {}

    /** Im Browser gibt es keine eigenen Verbindungen. */
    static boolean can() {
        return true;
    }

    /** Was schiefging, für die passende Erklärung. */
    static final class Failed extends IOException {
        final int status;

        Failed(int status) {
            super("Status " + status);
            this.status = status;
        }
    }

    static String path(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    static final class Reply {
        int status;
        byte[] body = new byte[0];
    }

    /** headers je „Name: Wert“. body null = ohne. */
    static Reply send(String method, String address, List<String> headers, byte[] body, int most) throws IOException {
        URI u = URI.create(address);
        boolean safe = "https".equals(u.getScheme());
        if (!safe && !local) throw new IOException("Nur https");
        int port = u.getPort() > 0 ? u.getPort() : safe ? 443 : 80;
        try (Socket plain = new Socket()) {
            plain.connect(new InetSocketAddress(u.getHost(), port), PATIENCE);
            plain.setSoTimeout(PATIENCE);
            Socket s = plain;
            if (safe) {
                SSLSocket ssl = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(plain, u.getHost(), port, true);
                // Ohne diese Zeile prüft Java zwar das Zertifikat, aber nicht, ob es zu dieser Adresse gehört.
                SSLParameters p = ssl.getSSLParameters();
                p.setEndpointIdentificationAlgorithm("HTTPS");
                ssl.setSSLParameters(p);
                ssl.startHandshake();
                s = ssl;
            }
            StringBuilder h = new StringBuilder(method).append(' ').append(u.getRawPath()).append(u.getRawQuery() == null ? "" : "?" + u.getRawQuery()).append(" HTTP/1.1\r\n");
            h.append("Host: ").append(u.getHost()).append(u.getPort() > 0 ? ":" + u.getPort() : "").append("\r\nConnection: close\r\nUser-Agent: Mozilla/5.0\r\n");
            for (String x : headers) h.append(x.replace('\r', ' ').replace('\n', ' ')).append("\r\n");
            if (body != null) h.append("Content-Length: ").append(body.length).append("\r\n");
            OutputStream out = s.getOutputStream();
            out.write(h.append("\r\n").toString().getBytes(StandardCharsets.ISO_8859_1));
            if (body != null) out.write(body);
            out.flush();
            return read(new BufferedInputStream(s.getInputStream()), most);
        }
    }

    private static Reply read(InputStream in, int most) throws IOException {
        Reply r = new Reply();
        String first = line(in);
        if (!first.matches("HTTP/1\\.[01] [0-9]{3}.*")) throw new IOException("Kein HTTP");
        r.status = Integer.parseInt(first.substring(9, 12));
        long length = -1;
        boolean pieces = false;
        for (String s; !(s = line(in)).isEmpty(); ) {
            String x = s.toLowerCase(Locale.ROOT);
            if (x.startsWith("content-length:")) length = Long.parseLong(x.substring(15).trim());
            if (x.startsWith("transfer-encoding:") && x.contains("chunked")) pieces = true;
        }
        if (r.status == 204 || r.status == 304) return r;
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        if (pieces) for (int n; (n = Integer.parseInt(line(in).split(";")[0].trim(), 16)) > 0; line(in)) copy(in, b, n, most);
        else copy(in, b, length, most);
        r.body = b.toByteArray();
        return r;
    }

    /** n kleiner 0 = bis zum Ende. */
    private static void copy(InputStream in, ByteArrayOutputStream b, long n, int most) throws IOException {
        byte[] part = new byte[16384];
        while (n != 0) {
            int k = in.read(part, 0, n < 0 ? part.length : (int) Math.min(part.length, n));
            if (k < 0) {
                if (n < 0) return;
                throw new EOFException();
            }
            b.write(part, 0, k);
            if (b.size() > most) throw new IOException("Zu groß");
            if (n > 0) n -= k;
        }
    }

    private static String line(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; (c = in.read()) != '\n'; ) {
            if (c < 0) throw new EOFException();
            if (c != '\r') b.append((char) c);
            if (b.length() > 16384) throw new IOException("Zu lang");
        }
        return b.toString();
    }
}
