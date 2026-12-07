package dev.mutemobs;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

final class BackupDownload {
    private BackupDownload() {}

    static byte[] fetch(String address) throws IOException {
        long deadline = System.nanoTime() + 20_000_000_000L;
        URI uri;
        try { uri = URI.create(address); } catch (IllegalArgumentException e) { throw new IOException("Invalid URL", e); }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
            || uri.getFragment() != null || uri.getPort() > 65535 || uri.getPort() == 0
            || !address.chars().allMatch(c -> c >= 33 && c <= 126)) throw new IOException("Use an ASCII HTTPS URL without credentials or a fragment");
        String host = uri.getHost();
        InetAddress selected = null;
        for (InetAddress candidate : InetAddress.getAllByName(host)) {
            if (publicAddress(candidate)) { selected = candidate; break; }
        }
        if (selected == null) throw new IOException("URL must resolve to a public IPv4 address");
        int port = uri.getPort() == -1 ? 443 : uri.getPort();
        try (Socket plain = new Socket()) {
            plain.connect(new InetSocketAddress(selected, port), remaining(deadline));
            try (SSLSocket socket = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(plain, host, port, true)) {
                SSLParameters params = socket.getSSLParameters();
                params.setEndpointIdentificationAlgorithm("HTTPS");
                socket.setSSLParameters(params);
                socket.setSoTimeout(remaining(deadline));
                socket.startHandshake();
                String path = uri.getRawPath();
                if (path == null || path.isEmpty()) path = "/";
                if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
                String request = "GET " + path + " HTTP/1.1\r\nHost: " + host + (port == 443 ? "" : ":" + port)
                    + "\r\nAccept: application/json\r\nAccept-Encoding: identity\r\nConnection: close\r\n\r\n";
                socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
                InputStream in = new InputStream() {
                    @Override public int read() throws IOException {
                        socket.setSoTimeout(remaining(deadline));
                        return socket.getInputStream().read();
                    }
                    @Override public int read(byte[] b, int off, int len) throws IOException {
                        socket.setSoTimeout(remaining(deadline));
                        return socket.getInputStream().read(b, off, len);
                    }
                };
                String status = line(in);
                if (!status.matches("HTTP/1\\.[01] 200(?: .*)?")) throw new IOException("Server did not return HTTP 200 (redirects are not followed)");
                long length = -1;
                boolean chunked = false;
                int headerBytes = status.length();
                for (;;) {
                    String header = line(in);
                    headerBytes += header.length() + 2;
                    if (headerBytes > 16384) throw new IOException("Response headers too large");
                    if (header.isEmpty()) break;
                    int colon = header.indexOf(':');
                    if (colon < 1) throw new IOException("Invalid response header");
                    String key = header.substring(0, colon).toLowerCase(Locale.ROOT);
                    String value = header.substring(colon + 1).trim();
                    if (key.equals("content-length")) {
                        if (length != -1) throw new IOException("Duplicate content length");
                        try { length = Long.parseLong(value); } catch (NumberFormatException e) { throw new IOException("Invalid content length"); }
                        if (length < 0 || length > RuleBackup.MAX_BYTES) throw new IOException("File exceeds the 1 MiB limit");
                    } else if (key.equals("transfer-encoding")) {
                        if (chunked || !value.equalsIgnoreCase("chunked")) throw new IOException("Unsupported transfer encoding");
                        chunked = true;
                    } else if (key.equals("content-encoding") && !value.equalsIgnoreCase("identity")) {
                        throw new IOException("Compressed responses are not supported");
                    }
                }
                if (chunked && length != -1) throw new IOException("Ambiguous response length");
                if (chunked) return chunks(in);
                if (length == -1) return RuleBackup.read(in);
                byte[] data = in.readNBytes((int) length);
                if (data.length != length) throw new IOException("Incomplete download");
                return data;
            }
        }
    }

    static boolean publicAddress(InetAddress address) {
        if (!(address instanceof Inet4Address)) return false;
        byte[] b = address.getAddress();
        int a = b[0] & 255, c = b[1] & 255, d = b[2] & 255;
        return !(a == 0 || a == 10 || a == 127 || a >= 224 || a == 169 && c == 254
            || a == 172 && c >= 16 && c <= 31 || a == 192 && c == 168
            || a == 100 && c >= 64 && c <= 127 || a == 198 && (c == 18 || c == 19)
            || a == 192 && c == 0 || a == 192 && c == 88 && d == 99
            || a == 198 && c == 51 && d == 100 || a == 203 && c == 0 && d == 113);
    }

    private static int remaining(long deadline) throws IOException {
        long millis = (deadline - System.nanoTime()) / 1_000_000;
        if (millis <= 0) throw new IOException("Download timed out");
        return (int) Math.min(millis, 5000);
    }

    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (out.size() <= 8192) {
            int c = in.read();
            if (c == -1) throw new IOException("Incomplete HTTP response");
            if (c == '\r') {
                if (in.read() != '\n') throw new IOException("Invalid HTTP response");
                return out.toString(StandardCharsets.US_ASCII);
            }
            if (c < 32 || c > 126) throw new IOException("Invalid HTTP response");
            out.write(c);
        }
        throw new IOException("HTTP line too long");
    }

    private static byte[] chunks(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (true) {
            String header = line(in);
            String sizeText = header.split(";", 2)[0];
            if (!sizeText.matches("[0-9a-fA-F]{1,8}")) throw new IOException("Invalid chunk size");
            long size = Long.parseLong(sizeText, 16);
            if (size > RuleBackup.MAX_BYTES - out.size()) throw new IOException("File exceeds the 1 MiB limit");
            if (size == 0) return out.toByteArray();
            byte[] chunk = in.readNBytes((int) size);
            if (chunk.length != size || in.read() != '\r' || in.read() != '\n') throw new IOException("Incomplete chunk");
            out.write(chunk);
        }
    }
}
