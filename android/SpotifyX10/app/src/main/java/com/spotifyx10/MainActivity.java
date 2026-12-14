package com.spotifyx10;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import android.os.AsyncTask;
import com.spotifyx10.api.ApiClient;
import com.spotifyx10.api.SpotifyDirect;
import com.spotifyx10.api.TlsHelper;

import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.DefaultHttpClient;
import org.apache.http.params.HttpConnectionParams;
import org.apache.http.params.HttpParams;
import org.apache.http.util.EntityUtils;
import org.json.JSONObject;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {

    private Button scanBtn;
    private TextView scanStatus;
    private LinearLayout scanResults;
    private Button protocolBtn;
    private EditText ipInput;
    private EditText portInput;
    private Button connectBtn;
    private TextView statusText;
    private EditText clientIdInput;
    private EditText clientSecretInput;
    private EditText refreshTokenInput;
    private Button directConnectBtn;
    private TextView directStatus;
    private Handler handler = new Handler();
    private volatile boolean scanning = false;
    private boolean useHttps = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(UI.BG_DARK);
        scroll.setFillViewport(true);

        LinearLayout root = UI.verticalLayout(this);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        UI.pad(root, 12);

        // Logo
        ImageView logo = new ImageView(this);
        int logoSize = (int)(64 * getResources().getDisplayMetrics().density);
        Bitmap logoBmp = SpotifyLogo.create(logoSize);
        logo.setImageBitmap(logoBmp);
        LinearLayout.LayoutParams logoLp = UI.wrapW();
        logoLp.gravity = Gravity.CENTER_HORIZONTAL;
        logoLp.bottomMargin = 4;
        root.addView(logo, logoLp);

        TextView title = UI.label(this, "SpotifyX10", UI.ACCENT, 18);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = UI.fillW();
        titleLp.bottomMargin = 2;
        root.addView(title, titleLp);

        TextView subtitle = UI.labelNormal(this, "for Xperia X10 Mini", UI.TEXT_DIM, 13);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = UI.fillW();
        subLp.bottomMargin = 12;
        root.addView(subtitle, subLp);

        root.addView(UI.divider(this), UI.fixedH(1, this));

        // --- Auto Scan section ---
        TextView scanLabel = UI.label(this, "Find Server", UI.TEXT_DIM, 13);
        LinearLayout.LayoutParams scanLabelLp = UI.fillW();
        scanLabelLp.topMargin = 10;
        scanLabelLp.bottomMargin = 4;
        root.addView(scanLabel, scanLabelLp);

        scanBtn = UI.accentButton(this, "Scan Network");
        root.addView(scanBtn, UI.fillW());

        scanStatus = UI.labelNormal(this, "", UI.TEXT_DIM, 12);
        scanStatus.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams scanStatusLp = UI.fillW();
        scanStatusLp.topMargin = 4;
        root.addView(scanStatus, scanStatusLp);

        scanResults = new LinearLayout(this);
        scanResults.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams resultsLp = UI.fillW();
        resultsLp.topMargin = 4;
        root.addView(scanResults, resultsLp);

        root.addView(UI.divider(this), UI.fixedH(1, this));

        // --- Manual section ---
        TextView manualLabel = UI.label(this, "Manual", UI.TEXT_DIM, 13);
        LinearLayout.LayoutParams manualLabelLp = UI.fillW();
        manualLabelLp.topMargin = 10;
        manualLabelLp.bottomMargin = 4;
        root.addView(manualLabel, manualLabelLp);

        LinearLayout manualRow = UI.horizontalLayout(this);
        manualRow.setGravity(Gravity.CENTER_VERTICAL);

        protocolBtn = UI.styledButton(this, "HTTP");
        protocolBtn.setTextSize(11);
        protocolBtn.setPadding(6, 6, 6, 6);
        LinearLayout.LayoutParams protoLp = UI.wrapW();
        protoLp.rightMargin = 3;
        manualRow.addView(protocolBtn, protoLp);

        ipInput = UI.input(this, "192.168.1.x");
        ipInput.setTextSize(13);
        LinearLayout.LayoutParams ipLp = UI.weighted(1);
        ipLp.rightMargin = 3;
        manualRow.addView(ipInput, ipLp);

        TextView colonLabel = UI.label(this, ":", UI.TEXT_DIM, 13);
        LinearLayout.LayoutParams colonLp = UI.wrapW();
        colonLp.rightMargin = 3;
        manualRow.addView(colonLabel, colonLp);

        portInput = UI.input(this, "5000");
        portInput.setTextSize(13);
        portInput.setText("5000");
        int portW = (int)(50 * getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams portLp = new LinearLayout.LayoutParams(
                portW, LinearLayout.LayoutParams.WRAP_CONTENT);
        manualRow.addView(portInput, portLp);

        root.addView(manualRow, UI.fillW());

        connectBtn = UI.accentButton(this, "Connect");
        LinearLayout.LayoutParams connectLp = UI.fillW();
        connectLp.topMargin = 8;
        root.addView(connectBtn, connectLp);

        statusText = UI.labelNormal(this, "", UI.TEXT_DIM, 13);
        statusText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusLp = UI.fillW();
        statusLp.topMargin = 8;
        root.addView(statusText, statusLp);

        root.addView(UI.divider(this), UI.fixedH(1, this));

        // --- Direct mode section (no server needed) ---
        TextView directLabel = UI.label(this, "Direct Spotify (no server)", UI.TEXT_DIM, 13);
        LinearLayout.LayoutParams directLabelLp = UI.fillW();
        directLabelLp.topMargin = 10;
        directLabelLp.bottomMargin = 4;
        root.addView(directLabel, directLabelLp);

        clientIdInput = UI.input(this, "Client ID");
        LinearLayout.LayoutParams cidLp = UI.fillW();
        cidLp.bottomMargin = 4;
        root.addView(clientIdInput, cidLp);

        clientSecretInput = UI.input(this, "Client Secret");
        LinearLayout.LayoutParams csLp = UI.fillW();
        csLp.bottomMargin = 4;
        root.addView(clientSecretInput, csLp);

        refreshTokenInput = UI.input(this, "Refresh Token");
        LinearLayout.LayoutParams rtLp = UI.fillW();
        rtLp.bottomMargin = 4;
        root.addView(refreshTokenInput, rtLp);

        directConnectBtn = UI.accentButton(this, "Connect Direct");
        LinearLayout.LayoutParams directConnectLp = UI.fillW();
        root.addView(directConnectBtn, directConnectLp);

        directStatus = UI.labelNormal(this, "", UI.TEXT_DIM, 12);
        directStatus.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams directStatusLp = UI.fillW();
        directStatusLp.topMargin = 6;
        root.addView(directStatus, directStatusLp);

        Button exitBtn = UI.styledButton(this, "Exit");
        exitBtn.setTextColor(0xFFFF6B6B);
        LinearLayout.LayoutParams exitLp = UI.fillW();
        exitLp.topMargin = 16;
        root.addView(exitBtn, exitLp);

        scroll.addView(root, UI.fill());
        setContentView(scroll);

        // Load saved connection info
        SharedPreferences prefs = getSharedPreferences("spotifyx10", MODE_PRIVATE);
        String savedUrl = prefs.getString("server_url", "");
        if (savedUrl.length() > 0) {
            parseUrlIntoFields(savedUrl);
        }

        // Prefill saved direct-mode credentials
        String savedClientId = prefs.getString("client_id", "");
        if (savedClientId.length() > 0) {
            clientIdInput.setText(savedClientId);
            clientSecretInput.setText(prefs.getString("client_secret", ""));
            refreshTokenInput.setText(prefs.getString("refresh_token", ""));
        }
        // Auto-connect when direct mode was previously set up
        if (prefs.getBoolean("direct_mode", false)) {
            autoConnectDirect();
        }

        // Listeners
        protocolBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                useHttps = !useHttps;
                protocolBtn.setText(useHttps ? "HTTPS" : "HTTP");
            }
        });

        scanBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startScan();
            }
        });

        connectBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                connectManual();
            }
        });

        directConnectBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                connectDirect();
            }
        });

        exitBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    private void parseUrlIntoFields(String url) {
        try {
            if (url.startsWith("https://")) {
                useHttps = true;
                protocolBtn.setText("HTTPS");
                url = url.substring(8);
            } else if (url.startsWith("http://")) {
                useHttps = false;
                protocolBtn.setText("HTTP");
                url = url.substring(7);
            }
            // url is now "host:port" or just "host"
            if (url.contains(":")) {
                int colon = url.lastIndexOf(':');
                ipInput.setText(url.substring(0, colon));
                portInput.setText(url.substring(colon + 1));
            } else {
                ipInput.setText(url);
            }
        } catch (Exception e) {
            ipInput.setText(url);
        }
    }

    private String buildUrl() {
        String protocol = useHttps ? "https" : "http";
        String ip = ipInput.getText().toString().trim();
        String port = portInput.getText().toString().trim();
        if (ip.length() == 0) return "";
        if (port.length() == 0) port = "5000";
        return protocol + "://" + ip + ":" + port;
    }

    private void connectManual() {
        String url = buildUrl();
        if (url.length() == 0) {
            statusText.setText("Enter an IP address");
            statusText.setTextColor(0xFFFF6B6B);
            return;
        }
        connectToServer(url);
    }

    private void connectToServer(final String url) {        ApiClient.setServerUrl(url);
        statusText.setText("Connecting...");
        statusText.setTextColor(UI.ACCENT);
        connectBtn.setEnabled(false);

        ApiClient.get("/api/auth/status", new ApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject response) {
                boolean authenticated = response.optBoolean("authenticated", false);
                if (authenticated) {
                    getSharedPreferences("spotifyx10", MODE_PRIVATE)
                            .edit().putString("server_url", url).commit();
                    statusText.setText("Connected!");
                    startActivity(new Intent(MainActivity.this, HomeActivity.class));
                } else {
                    statusText.setTextColor(UI.TEXT_DIM);
                    statusText.setText("Server OK but not logged in.\nOpen " + url
                            + " in a browser and\nlog in with Spotify first.");
                }
                connectBtn.setEnabled(true);
            }

            @Override
            public void onError(String error) {
                statusText.setTextColor(0xFFFF6B6B);
                statusText.setText("Error: " + error);
                connectBtn.setEnabled(true);
            }
        });
    }

    private void connectDirect() {
        final String id = clientIdInput.getText().toString().trim();
        final String secret = clientSecretInput.getText().toString().trim();
        final String refresh = refreshTokenInput.getText().toString().trim();

        if (id.length() == 0 || refresh.length() == 0) {
            directStatus.setTextColor(0xFFFF6B6B);
            directStatus.setText("Client ID and Refresh Token required");
            return;
        }

        directConnectBtn.setEnabled(false);
        directStatus.setTextColor(UI.ACCENT);
        directStatus.setText("Connecting over TLS...");

        new AsyncTask<Void, Void, String>() {
            @Override
            protected String doInBackground(Void... v) {
                if (!TlsHelper.isAvailable()) {
                    return "TLS init failed";
                }
                SpotifyDirect.configure(id, secret, refresh);
                return SpotifyDirect.testConnection();
            }

            @Override
            protected void onPostExecute(String error) {
                directConnectBtn.setEnabled(true);
                if (error == null) {
                    getSharedPreferences("spotifyx10", MODE_PRIVATE).edit()
                            .putString("client_id", id)
                            .putString("client_secret", secret)
                            .putString("refresh_token", refresh)
                            .putBoolean("direct_mode", true)
                            .commit();
                    ApiClient.setDirectMode(true);
                    directStatus.setTextColor(UI.ACCENT);
                    directStatus.setText("Connected (direct)");
                    startActivity(new Intent(MainActivity.this, HomeActivity.class));
                } else {
                    ApiClient.setDirectMode(false);
                    directStatus.setTextColor(0xFFFF6B6B);
                    directStatus.setText("Error: " + error);
                }
            }
        }.execute();
    }

    /** Silent reconnect using saved credentials. */
    private void autoConnectDirect() {
        final SharedPreferences prefs = getSharedPreferences("spotifyx10", MODE_PRIVATE);
        final String id = prefs.getString("client_id", "");
        final String secret = prefs.getString("client_secret", "");
        final String refresh = prefs.getString("refresh_token", "");

        directStatus.setTextColor(UI.TEXT_DIM);
        directStatus.setText("Direct mode saved, connecting...");

        new AsyncTask<Void, Void, String>() {
            @Override
            protected String doInBackground(Void... v) {
                if (!TlsHelper.isAvailable()) {
                    return "TLS init failed";
                }
                SpotifyDirect.configure(id, secret, refresh);
                return SpotifyDirect.testConnection();
            }

            @Override
            protected void onPostExecute(String error) {
                if (error == null) {
                    ApiClient.setDirectMode(true);
                    directStatus.setTextColor(UI.ACCENT);
                    directStatus.setText("Direct mode active");
                    startActivity(new Intent(MainActivity.this, HomeActivity.class));
                } else {
                    directStatus.setTextColor(0xFFFF6B6B);
                    directStatus.setText("Direct token error.\nRe-enter credentials below.");
                }
            }
        }.execute();
    }

    private void startScan() {
        if (scanning) return;

        WifiManager wifi = (WifiManager) getSystemService(WIFI_SERVICE);
        WifiInfo info = wifi.getConnectionInfo();
        int ip = info.getIpAddress();
        if (ip == 0) {
            scanStatus.setText("Not connected to WiFi");
            scanStatus.setTextColor(0xFFFF6B6B);
            return;
        }

        final String subnet = (ip & 0xff) + "." + ((ip >> 8) & 0xff) + "." + ((ip >> 16) & 0xff);
        final int myLastOctet = (ip >> 24) & 0xff;

        scanning = true;
        scanBtn.setEnabled(false);
        scanBtn.setText("Scanning...");
        scanResults.removeAllViews();
        scanStatus.setTextColor(UI.TEXT_DIM);
        scanStatus.setText("Scanning " + subnet + ".* ...");

        final AtomicInteger checked = new AtomicInteger(0);
        final ExecutorService executor = Executors.newFixedThreadPool(8);

        for (int i = 1; i <= 254; i++) {
            if (i == myLastOctet) {
                checked.incrementAndGet();
                continue;
            }
            final String targetIp = subnet + "." + i;
            executor.submit(new Runnable() {
                @Override
                public void run() {
                    try {
                        // Quick socket check first
                        Socket socket = new Socket();
                        socket.connect(new InetSocketAddress(targetIp, 5000), 600);
                        socket.close();

                        // Port is open — verify it's our server
                        DefaultHttpClient client = new DefaultHttpClient();
                        HttpParams params = client.getParams();
                        HttpConnectionParams.setConnectionTimeout(params, 2000);
                        HttpConnectionParams.setSoTimeout(params, 2000);
                        HttpGet get = new HttpGet("http://" + targetIp + ":5000/api/auth/status");
                        HttpResponse resp = client.execute(get);
                        String body = EntityUtils.toString(resp.getEntity(), "UTF-8");
                        final JSONObject json = new JSONObject(body);
                        if (json.has("authenticated")) {
                            final boolean authed = json.optBoolean("authenticated", false);
                            handler.post(new Runnable() {
                                @Override
                                public void run() {
                                    addFoundServer(targetIp, authed);
                                }
                            });
                        }
                    } catch (Exception e) {
                        // Not our server
                    }

                    final int done = checked.incrementAndGet();
                    if (done % 10 == 0 || done >= 253) {
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                scanStatus.setText("Scanned " + done + " / 254");
                                if (done >= 253) {
                                    scanning = false;
                                    scanBtn.setEnabled(true);
                                    scanBtn.setText("Scan Network");
                                    if (scanResults.getChildCount() == 0) {
                                        scanStatus.setText("No servers found on " + subnet + ".*");
                                    } else {
                                        scanStatus.setText("Scan complete");
                                    }
                                }
                            }
                        });
                    }
                }
            });
        }
        executor.shutdown();
    }

    private void addFoundServer(final String ip, boolean authenticated) {
        String label = ip + ":5000";
        if (authenticated) {
            label += "  (Ready)";
        } else {
            label += "  (Not logged in)";
        }

        Button serverBtn = UI.accentButton(this, label);
        serverBtn.setTextSize(12);
        LinearLayout.LayoutParams lp = UI.fillW();
        lp.topMargin = 4;
        scanResults.addView(serverBtn, lp);

        serverBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = "http://" + ip + ":5000";
                ipInput.setText(ip);
                portInput.setText("5000");
                useHttps = false;
                protocolBtn.setText("HTTP");
                connectToServer(url);
            }
        });
    }
}
