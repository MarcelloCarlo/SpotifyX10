package com.spotifyx10;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.spotifyx10.api.ApiClient;
import com.spotifyx10.models.Track;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

public class SearchActivity extends Activity {

    private EditText searchInput;
    private ListView resultsList;
    private TextView statusText;
    private ArrayList<Track> tracks = new ArrayList<Track>();
    private TrackAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = UI.verticalLayout(this);

        // Search bar with gradient background
        LinearLayout searchBar = UI.horizontalLayout(this);
        GradientDrawable topGrad = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.rgb(70, 70, 70), UI.BG_MID});
        searchBar.setBackgroundDrawable(topGrad);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        UI.pad(searchBar, 4);

        searchInput = UI.input(this, "Search tracks...");
        searchInput.setTextSize(15);
        LinearLayout.LayoutParams inputLp = UI.weighted(1);
        inputLp.rightMargin = 4;
        searchBar.addView(searchInput, inputLp);

        Button goBtn = UI.accentButton(this, "Go");
        searchBar.addView(goBtn, UI.wrapW());

        root.addView(searchBar, UI.fillW());

        root.addView(UI.divider(this), UI.fixedH(1, this));

        statusText = UI.labelNormal(this, "", UI.TEXT_DIM, 13);
        statusText.setGravity(Gravity.CENTER);
        UI.pad(statusText, 4);
        root.addView(statusText, UI.fillW());

        resultsList = UI.list(this);
        adapter = new TrackAdapter();
        resultsList.setAdapter(adapter);
        root.addView(resultsList, UI.weightedFill(1));

        setContentView(root);

        goBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doSearch();
            }
        });

        resultsList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                playTrack(tracks.get(position));
            }
        });
    }

    private void doSearch() {
        String query = searchInput.getText().toString().trim();
        if (query.length() == 0) return;

        statusText.setText("Searching...");
        statusText.setTextColor(UI.ACCENT);

        String encodedQuery;
        try {
            encodedQuery = java.net.URLEncoder.encode(query, "UTF-8");
        } catch (Exception e) {
            encodedQuery = query;
        }

        ApiClient.get("/api/search?q=" + encodedQuery + "&type=track&limit=20", new ApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject response) {
                tracks.clear();
                try {
                    JSONObject tracksObj = response.getJSONObject("tracks");
                    JSONArray items = tracksObj.getJSONArray("items");
                    for (int i = 0; i < items.length(); i++) {
                        tracks.add(Track.fromJson(items.getJSONObject(i)));
                    }
                } catch (Exception e) {}
                adapter.notifyDataSetChanged();
                if (tracks.size() > 0) {
                    statusText.setText(tracks.size() + " results");
                    statusText.setTextColor(UI.TEXT_DIM);
                } else {
                    statusText.setText("No results found");
                    statusText.setTextColor(UI.TEXT_DIM);
                }
            }

            @Override
            public void onError(String error) {
                statusText.setText("Error: " + error);
                statusText.setTextColor(0xFFFF6B6B);
            }
        });
    }

    private void playTrack(Track track) {
        try {
            JSONObject body = new JSONObject();
            JSONArray uris = new JSONArray();
            uris.put(track.uri);
            body.put("uris", uris);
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
            LinearLayout row;
            TextView titleTv, artistTv;

            if (convertView == null) {
                LinearLayout outer = new LinearLayout(SearchActivity.this);
                outer.setOrientation(LinearLayout.VERTICAL);

                row = new LinearLayout(SearchActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackgroundColor(position % 2 == 0 ? UI.BG_DARK : Color.rgb(28, 28, 28));
                UI.pad(row, 8);
                row.setTag("row");

                titleTv = UI.label(SearchActivity.this, "", UI.TEXT, 14);
                titleTv.setSingleLine(true);
                titleTv.setTag("title");
                row.addView(titleTv, UI.fillW());

                artistTv = UI.labelNormal(SearchActivity.this, "", UI.TEXT_DIM, 12);
                artistTv.setSingleLine(true);
                artistTv.setTag("artist");
                row.addView(artistTv, UI.fillW());

                outer.addView(row, UI.fillW());

                View div = new View(SearchActivity.this);
                div.setBackgroundColor(UI.DIVIDER);
                outer.addView(div, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.FILL_PARENT, 1));

                convertView = outer;
            }

            row = (LinearLayout) convertView.findViewWithTag("row");
            titleTv = (TextView) convertView.findViewWithTag("title");
            artistTv = (TextView) convertView.findViewWithTag("artist");

            row.setBackgroundColor(position % 2 == 0 ? UI.BG_DARK : Color.rgb(28, 28, 28));

            Track track = tracks.get(position);
            titleTv.setText(track.name);
            artistTv.setText(track.artist + "  ·  " + track.getDurationFormatted());
            return convertView;
        }
    }
}
