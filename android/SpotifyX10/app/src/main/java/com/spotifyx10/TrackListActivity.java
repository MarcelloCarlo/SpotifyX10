package com.spotifyx10;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.spotifyx10.api.ApiClient;
import com.spotifyx10.models.Track;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

public class TrackListActivity extends Activity {

    private ListView tracksList;
    private TextView playlistTitle;
    private ArrayList<Track> tracks = new ArrayList<Track>();
    private TrackAdapter adapter;
    private String playlistId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = UI.verticalLayout(this);

        // Header with gradient
        LinearLayout header = UI.horizontalLayout(this);
        GradientDrawable topGrad = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.rgb(70, 70, 70), UI.BG_MID});
        header.setBackgroundDrawable(topGrad);
        UI.pad(header, 8);

        playlistTitle = UI.label(this, "", UI.ACCENT, 16);
        playlistTitle.setSingleLine(true);
        header.addView(playlistTitle, UI.fillW());

        root.addView(header, UI.fillW());

        root.addView(UI.divider(this), UI.fixedH(1, this));

        tracksList = UI.list(this);
        adapter = new TrackAdapter();
        tracksList.setAdapter(adapter);
        root.addView(tracksList, UI.weightedFill(1));

        setContentView(root);

        playlistId = getIntent().getStringExtra("playlist_id");
        String name = getIntent().getStringExtra("playlist_name");
        if (name != null) {
            playlistTitle.setText(name);
        }

        tracksList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                playFromPosition(position);
            }
        });

        loadTracks();
    }

    private void loadTracks() {
        if (playlistId == null) return;

        ApiClient.get("/api/playlists/" + playlistId + "/tracks?limit=100", new ApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject response) {
                tracks.clear();
                try {
                    JSONArray items = response.getJSONArray("items");
                    for (int i = 0; i < items.length(); i++) {
                        JSONObject item = items.getJSONObject(i);
                        JSONObject trackObj = item.optJSONObject("item");
                        if (trackObj == null) {
                            trackObj = item.optJSONObject("track");
                        }
                        if (trackObj != null) {
                            tracks.add(Track.fromJson(trackObj));
                        }
                    }
                } catch (Exception e) {}
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onError(String error) {}
        });
    }

    private void playFromPosition(int position) {
        try {
            JSONObject body = new JSONObject();
            body.put("context_uri", "spotify:playlist:" + playlistId);
            JSONObject offset = new JSONObject();
            offset.put("position", position);
            body.put("offset", offset);
            ApiClient.put("/api/player/play", body, new ApiClient.Callback() {
                @Override
                public void onSuccess(JSONObject response) {
                    finish();
                }

                @Override
                public void onError(String error) {}
            });
        } catch (Exception e) {}
    }

    private class TrackAdapter extends BaseAdapter {
        @Override
        public int getCount() { return tracks.size(); }

        @Override
        public Object getItem(int position) { return tracks.get(position); }

        @Override
        public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout outer;
            LinearLayout row;
            TextView numTv, titleTv, artistTv;

            if (convertView == null) {
                outer = new LinearLayout(TrackListActivity.this);
                outer.setOrientation(LinearLayout.VERTICAL);

                row = new LinearLayout(TrackListActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                UI.pad(row, 8);
                row.setTag("row");

                // Track number
                numTv = UI.labelNormal(TrackListActivity.this, "", UI.TEXT_DIM, 12);
                numTv.setTag("num");
                LinearLayout.LayoutParams numLp = UI.wrapW();
                numLp.rightMargin = 8;
                numLp.gravity = android.view.Gravity.CENTER_VERTICAL;
                row.addView(numTv, numLp);

                // Title + artist column
                LinearLayout col = new LinearLayout(TrackListActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);

                titleTv = UI.label(TrackListActivity.this, "", UI.TEXT, 14);
                titleTv.setSingleLine(true);
                titleTv.setTag("title");
                col.addView(titleTv, UI.fillW());

                artistTv = UI.labelNormal(TrackListActivity.this, "", UI.TEXT_DIM, 12);
                artistTv.setSingleLine(true);
                artistTv.setTag("artist");
                col.addView(artistTv, UI.fillW());

                row.addView(col, UI.weighted(1));

                outer.addView(row, UI.fillW());

                View div = new View(TrackListActivity.this);
                div.setBackgroundColor(UI.DIVIDER);
                outer.addView(div, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.FILL_PARENT, 1));

                convertView = outer;
            }

            row = (LinearLayout) convertView.findViewWithTag("row");
            numTv = (TextView) convertView.findViewWithTag("num");
            titleTv = (TextView) convertView.findViewWithTag("title");
            artistTv = (TextView) convertView.findViewWithTag("artist");

            row.setBackgroundColor(position % 2 == 0 ? UI.BG_DARK : Color.rgb(28, 28, 28));

            Track track = tracks.get(position);
            numTv.setText(String.valueOf(position + 1));
            titleTv.setText(track.name);
            artistTv.setText(track.artist + "  ·  " + track.getDurationFormatted());
            return convertView;
        }
    }
}
