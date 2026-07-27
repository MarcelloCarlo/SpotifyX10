package com.spotifyx10;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.RemoteViews;

import com.spotifyx10.api.ApiClient;

import org.json.JSONObject;

public class NowPlayingWidget extends AppWidgetProvider {

    public static final String ACTION_TRACK_UPDATE = "com.spotifyx10.TRACK_UPDATE";
    private static final String ACTION_PLAY_PAUSE = "com.spotifyx10.WIDGET_PLAY_PAUSE";
    private static final String ACTION_NEXT = "com.spotifyx10.WIDGET_NEXT";
    private static final String ACTION_PREV = "com.spotifyx10.WIDGET_PREV";



    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int i = 0; i < appWidgetIds.length; i++) {
            RemoteViews views = buildViews(context,
                    PlayerService.getCurrentTrack(),
                    PlayerService.getCurrentArtist(),
                    PlayerService.isPlaying());
            appWidgetManager.updateAppWidget(appWidgetIds[i], views);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);

        String action = intent.getAction();
        if (ACTION_TRACK_UPDATE.equals(action)) {
            String track = intent.getStringExtra("trackName");
            String artist = intent.getStringExtra("artistName");
            boolean playing = intent.getBooleanExtra("isPlaying", false);
            final String artUrl = intent.getStringExtra("albumArtUrl");

            final AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            final ComponentName widgetComp = new ComponentName(context, NowPlayingWidget.class);
            int[] ids = mgr.getAppWidgetIds(widgetComp);
            if (ids != null && ids.length > 0) {
                RemoteViews views = buildViews(context, track, artist, playing);
                mgr.updateAppWidget(ids, views);

                Bitmap cached = HomeActivity.getCachedAlbumArt();
                String cachedUrl = HomeActivity.getCachedArtUrl();
                if (cached != null && artUrl != null && artUrl.equals(cachedUrl)) {
                    views.setImageViewBitmap(R.id.widget_album_art, cached);
                    views.setViewVisibility(R.id.widget_album_art, View.VISIBLE);
                    mgr.updateAppWidget(ids, views);
                }
            }
        } else if (ACTION_PLAY_PAUSE.equals(action)) {
            boolean playing = PlayerService.isPlaying() || intent.getBooleanExtra("isPlaying", false);
            if (playing) {
                ApiClient.put("/api/player/pause", null, noopCallback);
            } else {
                ApiClient.put("/api/player/play", null, noopCallback);
            }
        } else if (ACTION_NEXT.equals(action)) {
            if (PlayerService.isPlaying()) {
                ApiClient.post("/api/stream/flush", null, noopCallback);
            }
            ApiClient.post("/api/player/next", null, noopCallback);
        } else if (ACTION_PREV.equals(action)) {
            if (PlayerService.isPlaying()) {
                ApiClient.post("/api/stream/flush", null, noopCallback);
            }
            ApiClient.post("/api/player/previous", null, noopCallback);
        }
    }

    private RemoteViews buildViews(Context context, String track, String artist, boolean playing) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_now_playing);

        if (track != null && track.length() > 0) {
            views.setTextViewText(R.id.widget_track_name, track);
        } else {
            views.setTextViewText(R.id.widget_track_name, "SpotifyX10");
        }

        if (artist != null && artist.length() > 0) {
            views.setTextViewText(R.id.widget_artist_name, artist);
        } else {
            views.setTextViewText(R.id.widget_artist_name, "Not playing");
        }

        views.setTextViewText(R.id.widget_play_pause, playing ? "||" : "▶");

        Intent openApp = new Intent(context, HomeActivity.class);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(context, 0, openApp, 0);
        views.setOnClickPendingIntent(R.id.widget_track_area, openPi);
        views.setOnClickPendingIntent(R.id.widget_album_art, openPi);

        Intent prevIntent = new Intent(ACTION_PREV);
        PendingIntent prevPi = PendingIntent.getBroadcast(context, 1, prevIntent, 0);
        views.setOnClickPendingIntent(R.id.widget_prev, prevPi);

        Intent ppIntent = new Intent(ACTION_PLAY_PAUSE);
        ppIntent.putExtra("isPlaying", playing);
        PendingIntent ppPi = PendingIntent.getBroadcast(context, 2, ppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT);
        views.setOnClickPendingIntent(R.id.widget_play_pause, ppPi);

        Intent nextIntent = new Intent(ACTION_NEXT);
        PendingIntent nextPi = PendingIntent.getBroadcast(context, 3, nextIntent, 0);
        views.setOnClickPendingIntent(R.id.widget_next, nextPi);

        return views;
    }

    private static final ApiClient.Callback noopCallback = new ApiClient.Callback() {
        @Override
        public void onSuccess(JSONObject response) {}
        @Override
        public void onError(String error) {}
    };
}
