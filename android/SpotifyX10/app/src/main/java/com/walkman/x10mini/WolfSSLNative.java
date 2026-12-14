package com.walkman.x10mini;

/**
 * JNI binding shim. libwolfssljni.so (prebuilt and reproducible via
 * build-wolfssl.sh) exports native symbols tied to this exact class
 * name (Java_com_walkman_x10mini_WolfSSLNative_*), so this class must
 * keep its package/name as long as that build is used.
 *
 * Not used directly — com.spotifyx10.api.WolfSSLNative delegates here.
 */
public class WolfSSLNative {

    private static boolean sLoaded = false;

    public static synchronized boolean load() {
        if (sLoaded) return true;
        try {
            System.loadLibrary("wolfssljni");
            sLoaded = true;
        } catch (UnsatisfiedLinkError e) {
            sLoaded = false;
        }
        return sLoaded;
    }

    public static int init(String caCertPath) {
        if (!load()) return -1;
        return nativeInit(caCertPath);
    }

    public static byte[] httpsRequest(String host, int port, String path,
                                       String method, byte[] body,
                                       String[] headers, String connectAddr) {
        return nativeHttpsRequest(host, port, path, method, body, headers,
                                  connectAddr);
    }

    private static native int nativeInit(String caCertPath);
    private static native void nativeCleanup();
    private static native byte[] nativeHttpsRequest(
            String host, int port, String path,
            String method, byte[] body, String[] headers,
            String connectAddr);
}
