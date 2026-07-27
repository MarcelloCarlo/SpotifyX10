package com.spotifyx10.models;

import org.json.JSONObject;

public class Playlist {
    public final String id;
    public final String name;
    public final int trackCount;

    public Playlist(String id, String name, int trackCount) {
        this.id = id;
        this.name = name;
        this.trackCount = trackCount;
    }

    public static Playlist fromJson(JSONObject json) {
        try {
            String id = json.optString("id", "");
            String name = json.optString("name", "Unknown");
            int count = 0;
            JSONObject items = json.optJSONObject("items");
            if (items != null) {
                count = items.optInt("total", 0);
            }
            if (count == 0) {
                JSONObject tracks = json.optJSONObject("tracks");
                if (tracks != null) {
                    count = tracks.optInt("total", 0);
                }
            }
            return new Playlist(id, name, count);
        } catch (Exception e) {
            return new Playlist("", "Unknown", 0);
        }
    }
}
