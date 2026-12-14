package com.spotifyx10.api;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;

/**
 * Talks to the Spotify Web API directly over TLS 1.3 (wolfSSL), no proxy
 * server needed. Maps the proxy-style API paths used by the rest of the app
 * onto the real Web API endpoints, so activities don't need to know which
 * transport is active.
 *
 * Auth: a long-lived refresh token (obtained once via the OAuth flow on a
 * modern browser) is exchanged for short-lived access tokens.
 */
public class SpotifyDirect {

    private static final String ACCOUNTS_HOST = "https://accounts.spotify.com";
    private static final String API_HOST = "https://api.spotify.com";

    private static String sClientId;
    private static String sClientSecret;
    private static String sRefreshToken;

    private static String sAccessToken;
    private static long sExpiresAt;   // epoch millis
    private static String sUserId;    // cached, for playlist filtering

    public static synchronized void configure(String clientId, String clientSecret,
                                               String refreshToken) {
        sClientId = clientId;
        sClientSecret = clientSecret;
        sRefreshToken = refreshToken;
        // New credentials invalidate any cached token
        sAccessToken = null;
        sExpiresAt = 0;
        sUserId = null;
    }

    public static synchronized boolean isConfigured() {
        return sClientId != null && sClientId.length() > 0
                && sRefreshToken != null && sRefreshToken.length() > 0;
    }

    /** True when credentials exist but the last token refresh failed. */
    public static boolean hasTokenError() {
        return isConfigured() && sAccessToken == null && sLastTokenError != null;
    }

    private static String sLastTokenError;

    /**
     * Returns a valid access token, refreshing it if needed.
     * Must be called from a background thread.
     * @throws Exception with a human-readable message on failure.
     */
    private static synchronized String getToken() throws Exception {
        if (!isConfigured()) {
            throw new Exception("Direct mode not configured");
        }
        if (sAccessToken != null && System.currentTimeMillis() < sExpiresAt - 60000) {
            return sAccessToken;
        }
        refreshAccessToken();
        return sAccessToken;
    }

    private static void refreshAccessToken() throws Exception {
        if (sClientSecret == null) sClientSecret = "";

        StringBuilder form = new StringBuilder();
        form.append("grant_type=refresh_token");
        form.append("&refresh_token=").append(TlsHelper.urlEncode(sRefreshToken));
        form.append("&client_id=").append(TlsHelper.urlEncode(sClientId));
        if (sClientSecret.length() > 0) {
            form.append("&client_secret=").append(TlsHelper.urlEncode(sClientSecret));
        }

        TlsHelper.Response resp = TlsHelper.httpsPost(
                ACCOUNTS_HOST + "/api/token",
                "application/x-www-form-urlencoded",
                form.toString().getBytes("UTF-8"));
        if (resp == null) {
            throw new Exception("No network (TLS)");
        }
        if (resp.statusCode == 200) {
            JSONObject data = new JSONObject(resp.body);
            sAccessToken = data.getString("access_token");
            sExpiresAt = System.currentTimeMillis()
                    + data.optInt("expires_in", 3600) * 1000L;
            // Spotify may rotate the refresh token
            String rotated = data.optString("refresh_token", "");
            if (rotated.length() > 0) sRefreshToken = rotated;
            sLastTokenError = null;
        } else {
            String msg = resp.body;
            try {
                JSONObject err = new JSONObject(resp.body);
                msg = err.optString("error", resp.body);
            } catch (Exception e) { }
            sLastTokenError = "Token refresh failed: " + msg;
            throw new Exception(sLastTokenError);
        }
    }

    /**
     * Verifies the configured credentials by refreshing the token.
     * @return null on success, error message on failure. Background thread.
     */
    public static String testConnection() {
        try {
            getToken();
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }

    public static class Result {
        public int statusCode;
        public String body;
    }

    /**
     * Executes a proxy-style API request directly against the Spotify Web API.
     * @param method GET/PUT/POST
     * @param path   proxy path, e.g. "/api/player?..." or "/api/search?q=..."
     * @param body   JSON body for PUT/POST, may be null
     */
    public static Result request(String method, String path, JSONObject body) {
        try {
            String token = getToken();

            String query = "";
            int qIdx = path.indexOf('?');
            if (qIdx >= 0) {
                query = path.substring(qIdx + 1);
                path = path.substring(0, qIdx);
            }

            String verb = method;
            String url;
            JSONObject outBody = null;

            if (path.equals("/api/auth/status")) {
                // Handled by callers via testConnection(); be defensive
                Result r = new Result();
                r.statusCode = 200;
                r.body = "{\"authenticated\":true}";
                return r;
            } else if (path.equals("/api/search")) {
                url = API_HOST + "/v1/search?" + query;
            } else if (path.equals("/api/playlists")) {
                return getPlaylists(query, token);
            } else if (path.startsWith("/api/playlists/") && path.endsWith("/tracks")) {
                String id = path.substring("/api/playlists/".length(),
                        path.length() - "/tracks".length());
                url = API_HOST + "/v1/playlists/" + id + "/items"
                        + (query.length() > 0 ? "?" + query : "");
            } else if (path.equals("/api/player")) {
                url = API_HOST + "/v1/me/player";
            } else if (path.equals("/api/player/devices")) {
                url = API_HOST + "/v1/me/player/devices";
            } else if (path.equals("/api/player/play")) {
                url = API_HOST + "/v1/me/player/play";
                if (body != null) {
                    String deviceId = body.optString("device_id", "");
                    if (deviceId.length() > 0) {
                        url += "?device_id=" + deviceId;
                    }
                    outBody = new JSONObject();
                    if (body.has("uris")) outBody.put("uris", body.getJSONArray("uris"));
                    if (body.has("context_uri")) outBody.put("context_uri", body.getString("context_uri"));
                    if (body.has("offset")) outBody.put("offset", body.getJSONObject("offset"));
                }
                verb = "PUT";
            } else if (path.equals("/api/player/pause")) {
                url = API_HOST + "/v1/me/player/pause";
                verb = "PUT";
            } else if (path.equals("/api/player/next")) {
                url = API_HOST + "/v1/me/player/next";
            } else if (path.equals("/api/player/previous")) {
                url = API_HOST + "/v1/me/player/previous";
            } else if (path.equals("/api/player/volume")) {
                int vol = body != null ? body.optInt("volume_percent", 50) : 50;
                url = API_HOST + "/v1/me/player/volume?volume_percent=" + vol;
                verb = "PUT";
            } else if (path.equals("/api/player/device")) {
                url = API_HOST + "/v1/me/player";
                outBody = new JSONObject();
                outBody.put("device_ids", new JSONArray().put(body.getString("device_id")));
                verb = "PUT";
            } else if (path.equals("/api/library/tracks")) {
                url = API_HOST + "/v1/me/tracks"
                        + (query.length() > 0 ? "?" + query : "");
            } else {
                Result r = new Result();
                r.statusCode = 404;
                r.body = "{\"error\":\"unsupported direct endpoint: " + path + "\"}";
                return r;
            }

            String[] auth = {"Authorization: Bearer " + token};
            TlsHelper.Response resp;
            if ("PUT".equals(verb)) {
                byte[] payload = outBody != null ? outBody.toString().getBytes("UTF-8") : null;
                resp = TlsHelper.httpsPut(url,
                        outBody != null ? "application/json" : null,
                        payload, auth);
            } else if ("POST".equals(verb)) {
                byte[] payload = outBody != null ? outBody.toString().getBytes("UTF-8") : null;
                resp = TlsHelper.httpsPost(url,
                        outBody != null ? "application/json" : null,
                        payload, auth);
            } else {
                resp = TlsHelper.httpsGet(url, auth);
            }

            if (resp == null) {
                Result r = new Result();
                r.statusCode = 0;
                r.body = "{\"error\":\"TLS request failed\"}";
                return r;
            }

            Result r = new Result();
            r.statusCode = resp.statusCode;
            r.body = resp.body != null ? resp.body : "";
            return r;
        } catch (UnsupportedEncodingException e) {
            Result r = new Result();
            r.statusCode = 0;
            r.body = "{\"error\":\"encoding error\"}";
            return r;
        } catch (Exception e) {
            Result r = new Result();
            r.statusCode = 0;
            r.body = "{\"error\":\"" + escape(e.getMessage()) + "\"}";
            return r;
        }
    }

    /**
     * /api/playlists: fetches /v1/me/playlists and filters to the user's own
     * playlists plus collaborative ones (same behavior as the proxy server).
     */
    private static Result getPlaylists(String query, String token) throws Exception {
        TlsHelper.Response resp = TlsHelper.httpsGet(
                API_HOST + "/v1/me/playlists"
                        + (query.length() > 0 ? "?" + query : ""),
                new String[]{"Authorization: Bearer " + token});
        if (resp == null) {
            Result r = new Result();
            r.statusCode = 0;
            r.body = "{\"error\":\"TLS request failed\"}";
            return r;
        }
        Result r = new Result();
        r.statusCode = resp.statusCode;
        if (resp.statusCode == 200) {
            JSONObject data = new JSONObject(resp.body);
            String me = getUserId(token);
            JSONArray items = data.optJSONArray("items");
            if (items != null && me != null) {
                JSONArray filtered = new JSONArray();
                for (int i = 0; i < items.length(); i++) {
                    JSONObject p = items.optJSONObject(i);
                    if (p == null) continue;
                    JSONObject owner = p.optJSONObject("owner");
                    String ownerId = owner != null ? owner.optString("id", "") : "";
                    if (me.equals(ownerId) || p.optBoolean("collaborative", false)) {
                        filtered.put(p);
                    }
                }
                data.put("items", filtered);
            }
            r.body = data.toString();
        } else {
            r.body = resp.body != null ? resp.body : "";
        }
        return r;
    }

    /** Fetches and caches the current user's Spotify ID. */
    private static synchronized String getUserId(String token) {
        if (sUserId != null) return sUserId;
        try {
            TlsHelper.Response resp = TlsHelper.httpsGet(
                    API_HOST + "/v1/me",
                    new String[]{"Authorization: Bearer " + token});
            if (resp != null && resp.statusCode == 200) {
                JSONObject me = new JSONObject(resp.body);
                sUserId = me.optString("id", null);
            }
        } catch (Exception e) {
        }
        return sUserId;
    }

    /** Fetches a remote image (album art) over TLS. Background thread. */
    public static byte[] fetchImage(String url) {
        TlsHelper.Response resp = TlsHelper.httpsGet(url);
        if (resp != null && resp.statusCode == 200 && resp.bodyBytes != null
                && resp.bodyBytes.length > 0) {
            return resp.bodyBytes;
        }
        return null;
    }

    private static String escape(String s) {
        if (s == null) return "unknown error";
        return s.replace("\\", "\\\\").replace("\"", "'");
    }
}
