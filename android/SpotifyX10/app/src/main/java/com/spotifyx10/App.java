package com.spotifyx10;

import android.app.Application;
import android.content.SharedPreferences;

import com.spotifyx10.api.ApiClient;
import com.spotifyx10.api.SpotifyDirect;
import com.spotifyx10.api.TlsHelper;

/**
 * Loads saved connection state at process start so that widgets and
 * PlayerService work without MainActivity having run first, and
 * initializes the wolfSSL TLS stack.
 */
public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        SharedPreferences prefs = getSharedPreferences("spotifyx10", MODE_PRIVATE);

        String serverUrl = prefs.getString("server_url", "");
        if (serverUrl.length() > 0) {
            ApiClient.setServerUrl(serverUrl);
        }

        String clientId = prefs.getString("client_id", "");
        String clientSecret = prefs.getString("client_secret", "");
        String refreshToken = prefs.getString("refresh_token", "");
        if (clientId.length() > 0 && refreshToken.length() > 0) {
            SpotifyDirect.configure(clientId, clientSecret, refreshToken);
            ApiClient.setDirectMode(prefs.getBoolean("direct_mode", false));
        }

        // wolfSSL init copies the CA bundle from assets (small file)
        TlsHelper.init(this);
    }
}
