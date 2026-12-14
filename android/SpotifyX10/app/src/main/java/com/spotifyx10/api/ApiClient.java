package com.spotifyx10.api;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.AsyncTask;

import com.spotifyx10.api.SpotifyDirect.Result;

import org.apache.http.HttpEntity;
import org.apache.http.HttpResponse;
import org.apache.http.client.HttpClient;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpPut;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.DefaultHttpClient;
import org.apache.http.util.EntityUtils;
import org.json.JSONObject;

public class ApiClient {

    private static String serverUrl = "";
    private static boolean directMode = false;

    public static void setServerUrl(String url) {
        if (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        serverUrl = url;
    }

    public static String getServerUrl() {
        return serverUrl;
    }

    /**
     * Enables/disables direct Spotify Web API mode (TLS via wolfSSL).
     * Credentials must already be configured in SpotifyDirect.
     */
    public static void setDirectMode(boolean on) {
        directMode = on;
    }

    public static boolean isDirectMode() {
        return directMode && SpotifyDirect.isConfigured();
    }

    public interface Callback {
        void onSuccess(JSONObject response);
        void onError(String error);
    }

    public interface ImageCallback {
        void onSuccess(Bitmap image);
        void onError(String error);
    }

    public static void get(String path, final Callback callback) {
        new RequestTask(callback).execute("GET", path, null);
    }

    public static void put(String path, JSONObject body, final Callback callback) {
        String bodyStr = body != null ? body.toString() : null;
        new RequestTask(callback).execute("PUT", path, bodyStr);
    }

    public static void post(String path, JSONObject body, final Callback callback) {
        String bodyStr = body != null ? body.toString() : null;
        new RequestTask(callback).execute("POST", path, bodyStr);
    }

    /**
     * Fetches album art. Direct mode: straight from the Spotify CDN over TLS.
     * Proxy mode: through the server's image proxy.
     */
    public static void fetchImage(final String url, final ImageCallback callback) {
        new AsyncTask<String, Void, Bitmap>() {
            @Override
            protected Bitmap doInBackground(String... params) {
                try {
                    byte[] bytes = null;
                    if (isDirectMode()) {
                        bytes = SpotifyDirect.fetchImage(params[0]);
                    } else if (serverUrl.length() > 0) {
                        String encoded = java.net.URLEncoder.encode(params[0], "UTF-8");
                        String proxyUrl = serverUrl + "/api/image?url=" + encoded;
                        HttpResponse resp = new DefaultHttpClient()
                                .execute(new HttpGet(proxyUrl));
                        HttpEntity entity = resp.getEntity();
                        if (entity != null) {
                            java.io.ByteArrayOutputStream bos =
                                    new java.io.ByteArrayOutputStream();
                            java.io.InputStream is = entity.getContent();
                            byte[] buf = new byte[4096];
                            int n;
                            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                            bytes = bos.toByteArray();
                        }
                    }
                    if (bytes == null || bytes.length == 0) return null;
                    return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            protected void onPostExecute(Bitmap bmp) {
                if (callback == null) return;
                if (bmp != null) callback.onSuccess(bmp);
                else callback.onError("Image fetch failed");
            }
        }.execute(url);
    }

    /**
     * Streaming endpoints only exist on the proxy server; everything else can
     * go direct when direct mode is on.
     */
    private static boolean isServerOnlyPath(String path) {
        return path.startsWith("/api/stream") || path.equals("/stream");
    }

    private static class RequestTask extends AsyncTask<String, Void, ApiResponse> {
        private final Callback callback;

        RequestTask(Callback callback) {
            this.callback = callback;
        }

        @Override
        protected ApiResponse doInBackground(String... params) {
            String method = params[0];
            String path = params[1];
            String body = params.length > 2 ? params[2] : null;

            // --- Direct mode: Spotify Web API over wolfSSL TLS ---
            if (isDirectMode() && !isServerOnlyPath(path)) {
                JSONObject bodyJson = null;
                if (body != null && body.length() > 0) {
                    try {
                        bodyJson = new JSONObject(body);
                    } catch (Exception e) {
                        return new ApiResponse(false, null, "Bad JSON body");
                    }
                }
                Result r = SpotifyDirect.request(method, path, bodyJson);
                if (r.statusCode >= 200 && r.statusCode < 300) {
                    return new ApiResponse(true, r.body, null);
                }
                String err = r.statusCode > 0
                        ? "HTTP " + r.statusCode + ": " + r.body
                        : r.body;
                return new ApiResponse(false, null, err);
            }

            // --- Proxy mode: Flask server over HTTP ---
            if (serverUrl.length() == 0) {
                return new ApiResponse(false, null, "No server configured");
            }
            String url = serverUrl + path;

            HttpClient client = new DefaultHttpClient();
            try {
                HttpUriRequest request;
                if ("PUT".equals(method)) {
                    HttpPut put = new HttpPut(url);
                    if (body != null && body.length() > 0) {
                        put.setEntity(new StringEntity(body, "UTF-8"));
                        put.setHeader("Content-Type", "application/json");
                    }
                    request = put;
                } else if ("POST".equals(method)) {
                    HttpPost post = new HttpPost(url);
                    if (body != null && body.length() > 0) {
                        post.setEntity(new StringEntity(body, "UTF-8"));
                        post.setHeader("Content-Type", "application/json");
                    }
                    request = post;
                } else {
                    request = new HttpGet(url);
                }

                HttpResponse response = client.execute(request);
                int status = response.getStatusLine().getStatusCode();
                HttpEntity entity = response.getEntity();
                String responseBody = entity != null ? EntityUtils.toString(entity, "UTF-8") : "";

                if (status >= 200 && status < 300) {
                    return new ApiResponse(true, responseBody, null);
                } else {
                    return new ApiResponse(false, null, "HTTP " + status + ": " + responseBody);
                }
            } catch (Exception e) {
                return new ApiResponse(false, null, e.getMessage());
            }
        }

        @Override
        protected void onPostExecute(ApiResponse result) {
            if (callback == null) return;
            if (result.success) {
                try {
                    String body = result.body;
                    if (body == null || body.trim().length() == 0) {
                        callback.onSuccess(new JSONObject());
                    } else {
                        callback.onSuccess(new JSONObject(body));
                    }
                } catch (Exception e) {
                    callback.onError("JSON parse error: " + e.getMessage());
                }
            } else {
                callback.onError(result.error);
            }
        }
    }
}
