package com.spotifyx10.models;

import org.json.JSONArray;
import org.json.JSONObject;

public class Track {
    public final String name;
    public final String artist;
    public final String album;
    public final String uri;
    public final long durationMs;

    public Track(String name, String artist, String album, String uri, long durationMs) {
        this.name = name;
        this.artist = artist;
        this.album = album;
        this.uri = uri;
        this.durationMs = durationMs;
    }

    public static Track fromJson(JSONObject json) {
        try {
            String name = json.optString("name", "Unknown");
            String uri = json.optString("uri", "");
            String album = "";
            long duration = json.optLong("duration_ms", 0);

            JSONObject albumObj = json.optJSONObject("album");
            if (albumObj != null) {
                album = albumObj.optString("name", "");
            }

            StringBuilder artistBuilder = new StringBuilder();
            JSONArray artists = json.optJSONArray("artists");
            if (artists != null) {
                for (int i = 0; i < artists.length(); i++) {
                    if (i > 0) artistBuilder.append(", ");
                    artistBuilder.append(artists.getJSONObject(i).optString("name", ""));
                }
            }

            return new Track(name, artistBuilder.toString(), album, uri, duration);
        } catch (Exception e) {
            return new Track("Unknown", "Unknown", "", "", 0);
        }
    }

    public String getDurationFormatted() {
        long seconds = durationMs / 1000;
        long mins = seconds / 60;
        long secs = seconds % 60;
        return mins + ":" + (secs < 10 ? "0" : "") + secs;
    }
}
