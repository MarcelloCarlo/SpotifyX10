package com.spotifyx10;

import android.app.Activity;
import android.content.Intent;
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
import com.spotifyx10.models.Playlist;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

public class PlaylistsActivity extends Activity {

    private ListView playlistsList;
    private ArrayList<Playlist> playlists = new ArrayList<Playlist>();
    private PlaylistAdapter adapter;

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

        TextView title = UI.label(this, "Your Playlists", UI.ACCENT, 16);
        header.addView(title, UI.fillW());

        root.addView(header, UI.fillW());

        root.addView(UI.divider(this), UI.fixedH(1, this));

        playlistsList = UI.list(this);
        adapter = new PlaylistAdapter();
        playlistsList.setAdapter(adapter);
        root.addView(playlistsList, UI.weightedFill(1));

        setContentView(root);

        playlistsList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Playlist playlist = playlists.get(position);
                Intent intent = new Intent(PlaylistsActivity.this, TrackListActivity.class);
                intent.putExtra("playlist_id", playlist.id);
                intent.putExtra("playlist_name", playlist.name);
                startActivity(intent);
            }
        });

        loadPlaylists();
    }

    private void loadPlaylists() {
        ApiClient.get("/api/playlists?limit=50", new ApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject response) {
                playlists.clear();
                try {
                    JSONArray items = response.getJSONArray("items");
                    for (int i = 0; i < items.length(); i++) {
                        playlists.add(Playlist.fromJson(items.getJSONObject(i)));
                    }
                } catch (Exception e) {}
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onError(String error) {}
        });
    }

    private class PlaylistAdapter extends BaseAdapter {
        @Override
        public int getCount() { return playlists.size(); }

        @Override
        public Object getItem(int position) { return playlists.get(position); }

        @Override
        public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout outer;
            LinearLayout row;
            TextView nameTv, countTv;

            if (convertView == null) {
                outer = new LinearLayout(PlaylistsActivity.this);
                outer.setOrientation(LinearLayout.VERTICAL);

                row = new LinearLayout(PlaylistsActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                UI.pad(row, 10);
                row.setTag("row");

                nameTv = UI.label(PlaylistsActivity.this, "", UI.TEXT, 15);
                nameTv.setSingleLine(true);
                nameTv.setTag("name");
                row.addView(nameTv, UI.fillW());

                countTv = UI.labelNormal(PlaylistsActivity.this, "", UI.TEXT_DIM, 12);
                countTv.setTag("count");
                LinearLayout.LayoutParams countLp = UI.fillW();
                countLp.topMargin = 1;
                row.addView(countTv, countLp);

                outer.addView(row, UI.fillW());

                View div = new View(PlaylistsActivity.this);
                div.setBackgroundColor(UI.DIVIDER);
                outer.addView(div, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.FILL_PARENT, 1));

                convertView = outer;
            }

            row = (LinearLayout) convertView.findViewWithTag("row");
            nameTv = (TextView) convertView.findViewWithTag("name");
            countTv = (TextView) convertView.findViewWithTag("count");

            row.setBackgroundColor(position % 2 == 0 ? UI.BG_DARK : Color.rgb(28, 28, 28));

            Playlist playlist = playlists.get(position);
            nameTv.setText(playlist.name);
            countTv.setText(playlist.trackCount + " tracks");
            return convertView;
        }
    }
}
