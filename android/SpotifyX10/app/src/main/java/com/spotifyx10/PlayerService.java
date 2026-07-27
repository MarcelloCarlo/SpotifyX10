package com.spotifyx10;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;
import android.widget.Toast;

public class PlayerService extends Service {

    private static final String TAG = "PlayerService";
    private static final int NOTIFICATION_ID = 1;
    private static MediaPlayer player;
    private static boolean preparing = false;
    private static String lastError = null;
    private static String currentTrack = "";
    private static String currentArtist = "";
    private Handler retryHandler = new Handler();
    private String pendingUrl;
    private int retryCount = 0;

    public static boolean isPlaying() {
        return player != null && player.isPlaying();
    }

    public static boolean isPreparing() {
        return preparing;
    }

    public static String getLastError() {
        return lastError;
    }

    public static String getCurrentTrack() {
        return currentTrack;
    }

    public static String getCurrentArtist() {
        return currentArtist;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onStart(Intent intent, int startId) {
        if (intent == null) return;

        String action = intent.getStringExtra("action");
        if ("play".equals(action)) {
            String url = intent.getStringExtra("url");
            if (url != null) {
                pendingUrl = url;
                lastError = null;
                retryCount = 0;
                showToast("Connecting to stream...");
                startForeground(NOTIFICATION_ID, buildNotification("Connecting...", "SpotifyX10"));
                retryHandler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        startPlayback(pendingUrl);
                    }
                }, 2000);
            }
        } else if ("stop".equals(action)) {
            pendingUrl = null;
            retryHandler.removeCallbacksAndMessages(null);
            stopPlayback();
            currentTrack = "";
            currentArtist = "";
            stopForeground(true);
            stopSelf();
        } else if ("updateTrackInfo".equals(action)) {
            currentTrack = intent.getStringExtra("trackName");
            currentArtist = intent.getStringExtra("artistName");
            if (currentTrack == null) currentTrack = "";
            if (currentArtist == null) currentArtist = "";
            if (player != null) {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                nm.notify(NOTIFICATION_ID, buildNotification(
                        currentTrack.length() > 0 ? currentTrack : "SpotifyX10",
                        currentArtist.length() > 0 ? currentArtist : "Playing"));
            }
        }
    }

    private void startPlayback(final String url) {
        stopPlayback();
        Log.i(TAG, "Starting playback: " + url);

        try {
            player = new MediaPlayer();
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            player.setDataSource(url);
            preparing = true;

            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    Log.i(TAG, "Prepared, starting audio");
                    preparing = false;
                    retryCount = 0;
                    lastError = null;
                    showToast("Playing!");
                    mp.start();
                }
            });

            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    lastError = "Error " + what + "/" + extra;
                    Log.e(TAG, "Error: what=" + what + " extra=" + extra);
                    showToast("Stream error " + what + "/" + extra + " (retry " + (retryCount + 1) + ")");
                    preparing = false;
                    stopPlayback();
                    if (retryCount < 5 && pendingUrl != null) {
                        retryCount++;
                        retryHandler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                startPlayback(url);
                            }
                        }, 3000);
                    } else {
                        showToast("Stream failed after " + retryCount + " attempts");
                    }
                    return true;
                }
            });

            player.setOnBufferingUpdateListener(new MediaPlayer.OnBufferingUpdateListener() {
                @Override
                public void onBufferingUpdate(MediaPlayer mp, int percent) {
                    Log.i(TAG, "Buffering: " + percent + "%");
                }
            });

            player.prepareAsync();
        } catch (Exception e) {
            lastError = e.getMessage();
            Log.e(TAG, "Exception: " + e.getMessage());
            showToast("Stream exception: " + e.getMessage());
            preparing = false;
            stopPlayback();
        }
    }

    private Notification buildNotification(String title, String text) {
        Intent openApp = new Intent(this, HomeActivity.class);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, openApp, 0);

        Notification n = new Notification(
                android.R.drawable.ic_media_play, title, System.currentTimeMillis());
        try {
            java.lang.reflect.Method m = Notification.class.getMethod(
                    "setLatestEventInfo",
                    android.content.Context.class, CharSequence.class,
                    CharSequence.class, PendingIntent.class);
            m.invoke(n, this, title, text, pi);
        } catch (Exception e) {
            n.contentIntent = pi;
        }
        n.flags |= Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR;
        return n;
    }

    private void showToast(final String msg) {
        try {
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {}
    }

    private void stopPlayback() {
        preparing = false;
        if (player != null) {
            try {
                if (player.isPlaying()) {
                    player.stop();
                }
                player.release();
            } catch (Exception e) {}
            player = null;
        }
    }

    @Override
    public void onDestroy() {
        retryHandler.removeCallbacksAndMessages(null);
        stopPlayback();
        stopForeground(true);
        super.onDestroy();
    }
}
