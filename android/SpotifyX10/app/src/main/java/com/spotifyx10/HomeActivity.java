package com.spotifyx10;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.RemoteViews;
import android.widget.TextView;

import com.spotifyx10.api.ApiClient;

import org.json.JSONArray;
import org.json.JSONObject;

public class HomeActivity extends Activity {

    private ImageView albumArt;
    private TextView trackName;
    private TextView artistName;
    private TextView deviceName;
    private Button playPauseButton;
    private Button x10Btn;
    private SeekBar volumeBar;
    private Handler pollHandler = new Handler();
    private boolean isPlaying = false;
    private boolean volumeChanging = false;
    private boolean streamingLocally = false;
    private boolean suppressAutoConnect = false;
    private String currentArtUrl = "";

    private static Bitmap cachedAlbumArt;
    private static String cachedArtUrl = "";

    public static Bitmap getCachedAlbumArt() { return cachedAlbumArt; }
    public static String getCachedArtUrl() { return cachedArtUrl; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        float d = getResources().getDisplayMetrics().density;

        LinearLayout root = UI.verticalLayout(this);

        // Nav bar
        LinearLayout navArea = new LinearLayout(this);
        navArea.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable topGrad = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.rgb(70, 70, 70), UI.BG_MID});
        navArea.setBackgroundDrawable(topGrad);
        UI.pad(navArea, 3);

        LinearLayout navRow1 = UI.horizontalLayout(this);
        Button searchBtn = UI.styledButton(this, "Search");
        LinearLayout.LayoutParams navBtnLp = UI.weighted(1);
        navBtnLp.rightMargin = 3;
        navRow1.addView(searchBtn, navBtnLp);

        Button playlistsBtn = UI.styledButton(this, "Playlists");
        LinearLayout.LayoutParams navBtnLp2 = UI.weighted(1);
        navBtnLp2.rightMargin = 3;
        navRow1.addView(playlistsBtn, navBtnLp2);

        Button devicesBtn = UI.styledButton(this, "Devices");
        navRow1.addView(devicesBtn, UI.weighted(1));

        navArea.addView(navRow1, UI.fillW());

        LinearLayout navRow2 = UI.horizontalLayout(this);
        LinearLayout.LayoutParams row2Lp = UI.fillW();
        row2Lp.topMargin = 3;

        x10Btn = UI.accentButton(this, "X10");
        LinearLayout.LayoutParams navBtnLp4 = UI.weighted(1);
        navBtnLp4.rightMargin = 3;
        navRow2.addView(x10Btn, navBtnLp4);

        Button exitBtn = UI.styledButton(this, "Exit");
        exitBtn.setTextColor(0xFFFF6B6B);
        navRow2.addView(exitBtn, UI.weighted(1));

        navArea.addView(navRow2, row2Lp);
        root.addView(navArea, UI.fillW());

        root.addView(UI.divider(this), UI.fixedH(1, this));

        // Now playing area
        LinearLayout nowPlaying = new LinearLayout(this);
        GradientDrawable npGrad = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{UI.BG_MID, UI.BG_DARK});
        nowPlaying.setBackgroundDrawable(npGrad);
        UI.pad(nowPlaying, 10);

        albumArt = new ImageView(this);
        albumArt.setScaleType(ImageView.ScaleType.FIT_CENTER);
        albumArt.setVisibility(View.GONE);

        if (landscape) {
            nowPlaying.setOrientation(LinearLayout.HORIZONTAL);
            nowPlaying.setGravity(Gravity.CENTER_VERTICAL);

            int artSize = (int)(76 * d);
            LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(artSize, artSize);
            artLp.rightMargin = (int)(8 * d);
            nowPlaying.addView(albumArt, artLp);

            LinearLayout textInfo = new LinearLayout(this);
            textInfo.setOrientation(LinearLayout.VERTICAL);
            textInfo.setGravity(Gravity.CENTER_VERTICAL);

            trackName = UI.label(this, "No track playing", UI.TEXT, 16);
            trackName.setSingleLine(true);
            textInfo.addView(trackName, UI.fillW());

            artistName = UI.labelNormal(this, "", UI.TEXT_DIM, 14);
            artistName.setSingleLine(true);
            LinearLayout.LayoutParams aLp = UI.fillW();
            aLp.topMargin = 2;
            textInfo.addView(artistName, aLp);

            deviceName = UI.labelNormal(this, "", UI.ACCENT, 12);
            LinearLayout.LayoutParams dLp = UI.fillW();
            dLp.topMargin = 4;
            textInfo.addView(deviceName, dLp);

            nowPlaying.addView(textInfo, UI.weighted(1));
        } else {
            nowPlaying.setOrientation(LinearLayout.VERTICAL);
            nowPlaying.setGravity(Gravity.CENTER);

            int artSize = (int)(100 * d);
            LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(artSize, artSize);
            artLp.gravity = Gravity.CENTER_HORIZONTAL;
            artLp.bottomMargin = (int)(6 * d);
            nowPlaying.addView(albumArt, artLp);

            trackName = UI.label(this, "No track playing", UI.TEXT, 18);
            trackName.setGravity(Gravity.CENTER);
            trackName.setSingleLine(true);
            nowPlaying.addView(trackName, UI.fillW());

            artistName = UI.labelNormal(this, "", UI.TEXT_DIM, 15);
            artistName.setGravity(Gravity.CENTER);
            artistName.setSingleLine(true);
            LinearLayout.LayoutParams aLp = UI.fillW();
            aLp.topMargin = 4;
            nowPlaying.addView(artistName, aLp);

            deviceName = UI.labelNormal(this, "", UI.ACCENT, 12);
            deviceName.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams dLp = UI.fillW();
            dLp.topMargin = 8;
            nowPlaying.addView(deviceName, dLp);
        }

        root.addView(nowPlaying, UI.weightedFill(1));

        root.addView(UI.divider(this), UI.fixedH(1, this));

        // Controls
        LinearLayout controlsArea = new LinearLayout(this);
        controlsArea.setOrientation(LinearLayout.VERTICAL);
        controlsArea.setBackgroundColor(Color.rgb(30, 30, 30));

        LinearLayout controls = UI.horizontalLayout(this);
        controls.setGravity(Gravity.CENTER);
        UI.pad(controls, 8);

        Button prevBtn = UI.controlButton(this, "Prev");
        prevBtn.setTextSize(14);
        LinearLayout.LayoutParams ctrlLp = UI.weighted(1);
        ctrlLp.height = (int)(42 * d);
        ctrlLp.rightMargin = 6;
        controls.addView(prevBtn, ctrlLp);

        playPauseButton = UI.accentButton(this, "Play");
        playPauseButton.setTextSize(16);
        LinearLayout.LayoutParams ppLp = UI.weighted(1);
        ppLp.height = (int)(42 * d);
        ppLp.rightMargin = 6;
        controls.addView(playPauseButton, ppLp);

        Button nextBtn = UI.controlButton(this, "Next");
        nextBtn.setTextSize(14);
        LinearLayout.LayoutParams nextLp = UI.weighted(1);
        nextLp.height = (int)(42 * d);
        controls.addView(nextBtn, nextLp);

        controlsArea.addView(controls, UI.fillW());

        LinearLayout volRow = UI.horizontalLayout(this);
        volRow.setGravity(Gravity.CENTER_VERTICAL);
        UI.padH(volRow, 8);

        TextView volLabel = UI.labelNormal(this, "VOL", UI.TEXT_DIM, 12);
        volRow.addView(volLabel, UI.wrapW());

        volumeBar = new SeekBar(this);
        volumeBar.setMax(100);
        volumeBar.setProgress(50);
        LinearLayout.LayoutParams volLp = UI.weighted(1);
        volLp.leftMargin = 6;
        volLp.rightMargin = 6;
        volRow.addView(volumeBar, volLp);

        controlsArea.addView(volRow, UI.fillW());
        root.addView(controlsArea, UI.fillW());

        setContentView(root);

        // Restore streaming state if PlayerService is still active (e.g. after rotation)
        if (PlayerService.isPlaying() || PlayerService.isPreparing()) {
            streamingLocally = true;
            styleX10Disconnect();
            deviceName.setText("Playing on X10 Mini");
        }

        // Listeners
        searchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, SearchActivity.class));
            }
        });

        playlistsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, PlaylistsActivity.class));
            }
        });

        devicesBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDevices();
            }
        });

        exitBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopLocalStream();
                finish();
            }
        });

        x10Btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleLocalStream();
            }
        });

        playPauseButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePlayPause();
            }
        });

        prevBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                skipStream();
                ApiClient.post("/api/player/previous", null, noopCallback);
                pollAfterDelay(500);
            }
        });

        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                skipStream();
                ApiClient.post("/api/player/next", null, noopCallback);
                pollAfterDelay(500);
            }
        });

        volumeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {}

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                volumeChanging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                volumeChanging = false;
                try {
                    JSONObject body = new JSONObject();
                    body.put("volume_percent", seekBar.getProgress());
                    ApiClient.put("/api/player/volume", body, noopCallback);
                } catch (Exception e) {}
            }
        });
    }

    private void styleX10Disconnect() {
        x10Btn.setText("Disconnect");
        x10Btn.setTextColor(0xFFFF6B6B);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(UI.BG_LIGHT);
        bg.setCornerRadius(4);
        bg.setStroke(1, 0xFFFF6B6B);
        x10Btn.setBackgroundDrawable(bg);
    }

    private void styleX10Normal() {
        x10Btn.setText("X10");
        x10Btn.setTextColor(Color.WHITE);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(UI.ACCENT);
        bg.setCornerRadius(4);
        x10Btn.setBackgroundDrawable(bg);
    }

    @Override
    protected void onResume() {
        super.onResume();
        pollPlayerState();
        startPolling();
    }

    @Override
    protected void onPause() {
        super.onPause();
        pollHandler.removeCallbacksAndMessages(null);
    }

    private void startPolling() {
        // Direct mode does a full TLS handshake per poll on a 600 MHz CPU —
        // poll a little slower to keep it responsive
        int interval = ApiClient.isDirectMode() ? 5000 : 3000;
        pollHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                pollPlayerState();
                pollHandler.postDelayed(this, ApiClient.isDirectMode() ? 5000 : 3000);
            }
        }, interval);
    }

    private void pollAfterDelay(int ms) {
        pollHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                pollPlayerState();
            }
        }, ms);
    }

    private void pollPlayerState() {
        ApiClient.get("/api/player", new ApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject response) {
                updatePlayerUI(response);
            }

            @Override
            public void onError(String error) {
                trackName.setText("No active player");
                artistName.setText("");
            }
        });
    }

    private void updatePlayerUI(JSONObject state) {
        if (state == null || !state.has("item")) {
            trackName.setText("No track playing");
            artistName.setText("");
            return;
        }

        try {
            JSONObject item = state.getJSONObject("item");
            trackName.setText(item.optString("name", "Unknown"));

            JSONArray artists = item.optJSONArray("artists");
            if (artists != null && artists.length() > 0) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < artists.length(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(artists.getJSONObject(i).optString("name", ""));
                }
                artistName.setText(sb.toString());
            }

            JSONObject album = item.optJSONObject("album");
            if (album != null) {
                JSONArray images = album.optJSONArray("images");
                if (images != null && images.length() > 0) {
                    String imgUrl = images.getJSONObject(images.length() - 1).optString("url", "");
                    if (imgUrl.length() > 0 && !imgUrl.equals(currentArtUrl)) {
                        currentArtUrl = imgUrl;
                        loadAlbumArt(imgUrl);
                    }
                }
            }

            JSONObject device = state.optJSONObject("device");
            if (device != null) {
                String devName = device.optString("name", "Unknown");

                if (!streamingLocally) {
                    deviceName.setText("On: " + devName);
                }
                if (!volumeChanging) {
                    volumeBar.setProgress(device.optInt("volume_percent", 50));
                }

                // Auto-connect when Spotify is playing on SpotifyX10
                if ("SpotifyX10".equals(devName)) {
                    if (!streamingLocally && !suppressAutoConnect) {
                        startLocalStream();
                    }
                } else {
                    suppressAutoConnect = false;
                }
            }

            isPlaying = state.optBoolean("is_playing", false);
            playPauseButton.setText(isPlaying ? "Pause" : "Play");

            String track = trackName.getText().toString();
            String artist = artistName.getText().toString();

            Intent widgetUpdate = new Intent(NowPlayingWidget.ACTION_TRACK_UPDATE);
            widgetUpdate.putExtra("trackName", track);
            widgetUpdate.putExtra("artistName", artist);
            widgetUpdate.putExtra("isPlaying", isPlaying);
            widgetUpdate.putExtra("albumArtUrl", currentArtUrl);
            sendBroadcast(widgetUpdate);

            if (streamingLocally) {
                Intent svcUpdate = new Intent(this, PlayerService.class);
                svcUpdate.putExtra("action", "updateTrackInfo");
                svcUpdate.putExtra("trackName", track);
                svcUpdate.putExtra("artistName", artist);
                startService(svcUpdate);
            }
        } catch (Exception e) {
            trackName.setText("Error reading state");
        }
    }

    private void loadAlbumArt(final String url) {
        ApiClient.fetchImage(url, new ApiClient.ImageCallback() {
            @Override
            public void onSuccess(Bitmap bmp) {
                albumArt.setImageBitmap(bmp);
                albumArt.setVisibility(View.VISIBLE);
                cachedAlbumArt = bmp;
                cachedArtUrl = url;
                updateWidgetAlbumArt(bmp);
            }

            @Override
            public void onError(String error) {
                // Keep the previous art, if any
            }
        });
    }

    private void updateWidgetAlbumArt(Bitmap bmp) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        ComponentName widget = new ComponentName(this, NowPlayingWidget.class);
        int[] ids = mgr.getAppWidgetIds(widget);
        if (ids != null && ids.length > 0) {
            RemoteViews rv = new RemoteViews(getPackageName(), R.layout.widget_now_playing);
            rv.setImageViewBitmap(R.id.widget_album_art, bmp);
            rv.setViewVisibility(R.id.widget_album_art, View.VISIBLE);
            mgr.updateAppWidget(ids, rv);
        }
    }

    private void skipStream() {
        if (!streamingLocally) return;
        ApiClient.post("/api/stream/flush", null, noopCallback);
        final String streamUrl = ApiClient.getServerUrl() + "/stream";
        Intent stop = new Intent(this, PlayerService.class);
        stop.putExtra("action", "stop");
        startService(stop);
        pollHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                Intent play = new Intent(HomeActivity.this, PlayerService.class);
                play.putExtra("action", "play");
                play.putExtra("url", streamUrl);
                startService(play);
            }
        }, 1500);
    }

    private void togglePlayPause() {
        if (isPlaying) {
            ApiClient.put("/api/player/pause", null, noopCallback);
        } else {
            ApiClient.put("/api/player/play", null, noopCallback);
        }
        isPlaying = !isPlaying;
        playPauseButton.setText(isPlaying ? "Pause" : "Play");
        pollAfterDelay(500);
    }

    private void showDevices() {
        ApiClient.get("/api/player/devices", new ApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject response) {
                try {
                    JSONArray devices = response.getJSONArray("devices");
                    if (devices.length() == 0) {
                        new AlertDialog.Builder(HomeActivity.this)
                            .setTitle("No Devices")
                            .setMessage("No Spotify devices found.\nOpen Spotify on another device first.")
                            .setPositiveButton("OK", null)
                            .show();
                        return;
                    }

                    final String[] names = new String[devices.length()];
                    final String[] ids = new String[devices.length()];
                    for (int i = 0; i < devices.length(); i++) {
                        JSONObject d = devices.getJSONObject(i);
                        names[i] = d.optString("name", "Unknown") + " (" + d.optString("type", "") + ")";
                        ids[i] = d.optString("id", "");
                    }

                    new AlertDialog.Builder(HomeActivity.this)
                        .setTitle("Select Device")
                        .setItems(names, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                try {
                                    JSONObject body = new JSONObject();
                                    body.put("device_id", ids[which]);
                                    ApiClient.put("/api/player/device", body, noopCallback);
                                    pollAfterDelay(1000);
                                } catch (Exception e) {}
                            }
                        })
                        .show();
                } catch (Exception e) {}
            }

            @Override
            public void onError(String error) {}
        });
    }

    private void toggleLocalStream() {
        if (streamingLocally) {
            stopLocalStream();
            return;
        }

        // Audio streaming always needs the proxy server (librespot + FFmpeg)
        if (ApiClient.getServerUrl().length() == 0) {
            new AlertDialog.Builder(HomeActivity.this)
                .setTitle("Server Required")
                .setMessage("Playing audio on the X10 speaker needs the streaming server.\n\n"
                    + "Configure it on the main screen. Remote control works without it.")
                .setPositiveButton("OK", null)
                .show();
            return;
        }

        x10Btn.setText("...");
        x10Btn.setEnabled(false);

        ApiClient.get("/api/player/devices", new ApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject response) {
                try {
                    JSONArray devices = response.getJSONArray("devices");
                    String x10Id = null;
                    for (int i = 0; i < devices.length(); i++) {
                        JSONObject d = devices.getJSONObject(i);
                        if ("SpotifyX10".equals(d.optString("name", ""))) {
                            x10Id = d.optString("id", "");
                            break;
                        }
                    }

                    if (x10Id == null) {
                        styleX10Normal();
                        x10Btn.setEnabled(true);
                        new AlertDialog.Builder(HomeActivity.this)
                            .setTitle("SpotifyX10 Not Found")
                            .setMessage("Open Spotify on your computer or phone and select 'SpotifyX10' as the playback device once.\n\nAfter that, the X10 button will work.")
                            .setPositiveButton("OK", null)
                            .show();
                        return;
                    }

                    JSONObject body = new JSONObject();
                    body.put("device_id", x10Id);
                    ApiClient.put("/api/player/device", body, new ApiClient.Callback() {
                        @Override
                        public void onSuccess(JSONObject response) {
                            startLocalStream();
                        }

                        @Override
                        public void onError(String error) {
                            styleX10Normal();
                            x10Btn.setEnabled(true);
                        }
                    });
                } catch (Exception e) {
                    styleX10Normal();
                    x10Btn.setEnabled(true);
                }
            }

            @Override
            public void onError(String error) {
                styleX10Normal();
                x10Btn.setEnabled(true);
            }
        });
    }

    private void startLocalStream() {
        // Streaming needs the server even in direct mode; without one, skip
        // the auto-connect instead of handing PlayerService a broken URL
        if (ApiClient.getServerUrl().length() == 0) {
            suppressAutoConnect = true;
            return;
        }

        String streamUrl = ApiClient.getServerUrl() + "/stream";
        Intent intent = new Intent(this, PlayerService.class);
        intent.putExtra("action", "play");
        intent.putExtra("url", streamUrl);
        startService(intent);

        streamingLocally = true;
        suppressAutoConnect = false;
        x10Btn.setEnabled(true);
        styleX10Disconnect();
        deviceName.setText("Connecting to X10...");

        pollHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (streamingLocally) {
                    deviceName.setText("Playing on X10 Mini");
                }
            }
        }, 3000);
    }

    private void stopLocalStream() {
        Intent intent = new Intent(this, PlayerService.class);
        intent.putExtra("action", "stop");
        startService(intent);

        ApiClient.put("/api/player/pause", null, noopCallback);

        streamingLocally = false;
        suppressAutoConnect = true;
        styleX10Normal();

        isPlaying = false;
        playPauseButton.setText("Play");
        pollAfterDelay(500);
    }

    private ApiClient.Callback noopCallback = new ApiClient.Callback() {
        @Override
        public void onSuccess(JSONObject response) {}

        @Override
        public void onError(String error) {}
    };
}
