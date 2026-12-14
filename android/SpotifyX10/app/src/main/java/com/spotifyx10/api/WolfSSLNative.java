package com.spotifyx10.api;

/**
 * Loads the wolfSSL native library and exposes the HTTPS entry point.
 *
 * libwolfssljni.so binds its JNI symbols to the class FQN
 * com.walkman.x10mini.WolfSSLNative (the project the library was
 * originally built for), so this app keeps a shim class with exactly
 * that name and delegates through it. jni/wolfssl_jni.c uses the same
 * symbol names, so a rebuild via build-wolfssl.sh stays compatible.
 */
public class WolfSSLNative {

    private static boolean sInitialized = false;

    public static synchronized boolean init(String caCertPath) {
        if (sInitialized) return true;
        sInitialized = (com.walkman.x10mini.WolfSSLNative.init(caCertPath) == 0);
        return sInitialized;
    }

    public static boolean isAvailable() {
        return sInitialized;
    }

    public static byte[] httpsRequest(String host, int port, String path,
                                       String method, byte[] body,
                                       String[] headers, String connectAddr) {
        if (!sInitialized) return null;
        return com.walkman.x10mini.WolfSSLNative.httpsRequest(
                host, port, path, method, body, headers, connectAddr);
    }
}
