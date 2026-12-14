package com.spotifyx10.api;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.InetAddress;
import java.net.URLEncoder;

/**
 * HTTPS client on top of the bundled wolfSSL native library.
 * Provides TLS 1.3 on Android 2.1, which the platform SSL stack cannot do.
 *
 * DNS resolution is done in Java (native gethostbyname does not pick up
 * Android's DNS settings) and the resolved IP is passed to native code.
 */
public class TlsHelper {

    private static boolean sReady = false;

    public static synchronized void init(Context context) {
        if (sReady) return;

        String caPath = copyBundledCerts(context);
        if (caPath == null) {
            // Fall back to the (outdated) system store rather than failing entirely
            File caDir = new File("/system/etc/security/cacerts");
            caPath = caDir.isDirectory() ? caDir.getAbsolutePath() : null;
        }

        sReady = WolfSSLNative.init(caPath);
    }

    /**
     * Copies the CA bundle shipped in assets/ to the filesystem so wolfSSL can
     * load it by path (it cannot read directly from the APK).
     */
    private static String copyBundledCerts(Context context) {
        InputStream in = null;
        OutputStream out = null;
        try {
            File outFile = new File(context.getFilesDir(), "cacerts.pem");
            in = context.getAssets().open("cacerts.pem");
            out = new FileOutputStream(outFile);
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
            return outFile.getAbsolutePath();
        } catch (IOException e) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (IOException e) { }
            if (out != null) try { out.close(); } catch (IOException e) { }
        }
    }

    public static boolean isAvailable() {
        return sReady;
    }

    public static class Response {
        public int statusCode;
        public String headers;
        public String body;
        public byte[] bodyBytes;
    }

    public static Response httpsGet(String url) {
        return httpsGet(url, null);
    }

    public static Response httpsGet(String url, String[] extraHeaders) {
        return doRequest(url, "GET", null, extraHeaders);
    }

    public static Response httpsPost(String url, String contentType, byte[] body) {
        return httpsPost(url, contentType, body, null);
    }

    public static Response httpsPost(String url, String contentType, byte[] body,
                                      String[] extraHeaders) {
        return doRequest(url, "POST", body, mergeHeaders(contentType, extraHeaders));
    }

    public static Response httpsPut(String url, String contentType, byte[] body,
                                     String[] extraHeaders) {
        return doRequest(url, "PUT", body, mergeHeaders(contentType, extraHeaders));
    }

    private static String[] mergeHeaders(String contentType, String[] extraHeaders) {
        int count = (contentType != null ? 1 : 0)
                + (extraHeaders != null ? extraHeaders.length : 0);
        if (count == 0) return null;
        String[] headers = new String[count];
        int i = 0;
        if (contentType != null) {
            headers[i++] = "Content-Type: " + contentType;
        }
        if (extraHeaders != null) {
            for (String h : extraHeaders) headers[i++] = h;
        }
        return headers;
    }

    private static Response doRequest(String url, String method, byte[] body,
                                       String[] headers) {
        if (!sReady) return null;

        String[] parts = parseUrl(url);
        if (parts == null) return null;

        String host = parts[0];
        int port = Integer.parseInt(parts[1]);
        String path = parts[2];

        String connectAddr = null;
        try {
            connectAddr = InetAddress.getByName(host).getHostAddress();
        } catch (Exception e) {
        }

        byte[] raw = WolfSSLNative.httpsRequest(host, port, path, method,
                                                 body, headers, connectAddr);
        if (raw == null) return null;

        return parseHttpResponse(raw);
    }

    private static String[] parseUrl(String url) {
        if (url == null) return null;
        if (!url.startsWith("https://")) return null;
        String rest = url.substring(8);

        int pathStart = rest.indexOf('/');
        String hostPort;
        String path;
        if (pathStart < 0) {
            hostPort = rest;
            path = "/";
        } else {
            hostPort = rest.substring(0, pathStart);
            path = rest.substring(pathStart);
        }

        String host;
        int port = 443;
        int colonIdx = hostPort.indexOf(':');
        if (colonIdx >= 0) {
            host = hostPort.substring(0, colonIdx);
            try {
                port = Integer.parseInt(hostPort.substring(colonIdx + 1));
            } catch (NumberFormatException e) {
                return null;
            }
        } else {
            host = hostPort;
        }

        return new String[]{host, String.valueOf(port), path};
    }

    /**
     * Splits the raw response into status line, headers, and body.
     * The body is kept as bytes (album art is binary) as well as a UTF-8 string.
     */
    private static Response parseHttpResponse(byte[] raw) {
        // Find header/body boundary (\r\n\r\n, falling back to \n\n)
        int headerEnd = -1;
        int boundary = 0;
        for (int i = 0; i < raw.length - 3; i++) {
            if (raw[i] == '\r' && raw[i + 1] == '\n'
                    && raw[i + 2] == '\r' && raw[i + 3] == '\n') {
                headerEnd = i;
                boundary = i + 4;
                break;
            }
        }
        if (headerEnd < 0) {
            for (int i = 0; i < raw.length - 1; i++) {
                if (raw[i] == '\n' && raw[i + 1] == '\n') {
                    headerEnd = i;
                    boundary = i + 2;
                    break;
                }
            }
        }
        if (headerEnd < 0) return null;

        Response resp = new Response();
        try {
            resp.headers = new String(raw, 0, headerEnd, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            resp.headers = new String(raw, 0, headerEnd);
        }

        byte[] bodyBytes = new byte[raw.length - boundary];
        System.arraycopy(raw, boundary, bodyBytes, 0, bodyBytes.length);

        // Status code
        String statusLine = resp.headers;
        int lineEnd = statusLine.indexOf('\r');
        if (lineEnd < 0) lineEnd = statusLine.indexOf('\n');
        if (lineEnd >= 0) statusLine = statusLine.substring(0, lineEnd);

        int spaceIdx = statusLine.indexOf(' ');
        if (spaceIdx >= 0) {
            int nextSpace = statusLine.indexOf(' ', spaceIdx + 1);
            String codeStr;
            if (nextSpace >= 0) {
                codeStr = statusLine.substring(spaceIdx + 1, nextSpace);
            } else {
                codeStr = statusLine.substring(spaceIdx + 1);
            }
            try {
                resp.statusCode = Integer.parseInt(codeStr);
            } catch (NumberFormatException e) {
                resp.statusCode = -1;
            }
        }

        if (resp.headers.toLowerCase().contains("transfer-encoding: chunked")) {
            bodyBytes = decodeChunked(bodyBytes);
        }

        resp.bodyBytes = bodyBytes;
        try {
            resp.body = new String(bodyBytes, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            resp.body = new String(bodyBytes);
        }

        return resp;
    }

    /** Chunked transfer decoding on raw bytes (binary-safe). */
    private static byte[] decodeChunked(byte[] body) {
        // Upper bound: decoded body is never larger than the chunked body
        byte[] out = new byte[body.length];
        int outLen = 0;
        int pos = 0;

        while (pos < body.length) {
            int lineEnd = indexOf(body, pos, (byte) '\n');
            if (lineEnd < 0) break;
            String sizeLine;
            try {
                sizeLine = new String(body, pos, lineEnd - pos, "US-ASCII").trim();
            } catch (UnsupportedEncodingException e) {
                break;
            }
            int chunkSize;
            try {
                chunkSize = Integer.parseInt(sizeLine, 16);
            } catch (NumberFormatException e) {
                break;
            }
            if (chunkSize == 0) break;
            pos = lineEnd + 1;
            int end = Math.min(pos + chunkSize, body.length);
            if (end > pos) {
                System.arraycopy(body, pos, out, outLen, end - pos);
                outLen += end - pos;
            }
            pos = end;
            if (pos < body.length && body[pos] == '\r') pos++;
            if (pos < body.length && body[pos] == '\n') pos++;
        }

        byte[] result = new byte[outLen];
        System.arraycopy(out, 0, result, 0, outLen);
        return result;
    }

    private static int indexOf(byte[] haystack, int from, byte needle) {
        for (int i = from; i < haystack.length; i++) {
            if (haystack[i] == needle) return i;
        }
        return -1;
    }

    public static String urlEncode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return s;
        }
    }
}
