package com.spotifyx10.api;

import android.os.AsyncTask;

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

    public static void setServerUrl(String url) {
        if (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        serverUrl = url;
    }

    public static String getServerUrl() {
        return serverUrl;
    }

    public interface Callback {
        void onSuccess(JSONObject response);
        void onError(String error);
    }

    public interface RawCallback {
        void onSuccess(String response);
        void onError(String error);
    }

    public static void get(String path, final Callback callback) {
        new RequestTask(callback).execute("GET", serverUrl + path);
    }

    public static void put(String path, JSONObject body, final Callback callback) {
        String bodyStr = body != null ? body.toString() : "";
        new RequestTask(callback).execute("PUT", serverUrl + path, bodyStr);
    }

    public static void post(String path, JSONObject body, final Callback callback) {
        String bodyStr = body != null ? body.toString() : "";
        new RequestTask(callback).execute("POST", serverUrl + path, bodyStr);
    }

    private static class RequestTask extends AsyncTask<String, Void, ApiResponse> {
        private final Callback callback;

        RequestTask(Callback callback) {
            this.callback = callback;
        }

        @Override
        protected ApiResponse doInBackground(String... params) {
            String method = params[0];
            String url = params[1];
            String body = params.length > 2 ? params[2] : null;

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
