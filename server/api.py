from flask import Blueprint, request, jsonify, Response

import requests as http_requests

api = Blueprint("api", __name__)

_auth = None
_stream_manager = None


def init_api(auth, stream_manager=None):
    global _auth, _stream_manager
    _auth = auth
    _stream_manager = stream_manager


def _spotify(method, path, **kwargs):
    token = _auth.get_token()
    if not token:
        return jsonify({"error": "not_authenticated"}), 401
    headers = {"Authorization": f"Bearer {token}"}
    url = f"https://api.spotify.com/v1{path}"
    resp = getattr(http_requests, method)(url, headers=headers, **kwargs)
    body = resp.text.strip()
    if resp.status_code == 204 or not body:
        return jsonify({"ok": True}), resp.status_code if resp.status_code < 400 else 200
    if resp.status_code >= 400:
        print(f"Spotify API error: {method.upper()} {path} -> {resp.status_code}: {body[:500]}")
        return jsonify({"error": body}), resp.status_code
    try:
        return jsonify(resp.json())
    except Exception:
        return jsonify({"ok": True})


# --- Auth ---

@api.route("/api/auth/status")
def auth_status():
    return jsonify({"authenticated": _auth.is_authenticated})


@api.route("/api/auth/url")
def auth_url():
    return jsonify({"url": _auth.get_auth_url()})


# --- Search ---

@api.route("/api/search")
def search():
    q = request.args.get("q", "")
    return _spotify("get", "/search", params={"q": q, "type": "track"})


# --- Playlists ---

@api.route("/api/playlists")
def playlists():
    token = _auth.get_token()
    if not token:
        return jsonify({"error": "not_authenticated"}), 401
    headers = {"Authorization": f"Bearer {token}"}
    me = http_requests.get("https://api.spotify.com/v1/me", headers=headers).json()
    my_id = me.get("id", "")
    resp = http_requests.get("https://api.spotify.com/v1/me/playlists", headers=headers)
    data = resp.json()
    if "items" in data:
        data["items"] = [p for p in data["items"]
                         if p.get("owner", {}).get("id") == my_id
                         or p.get("collaborative", False)]
    if "items" in data and len(data["items"]) > 0:
        first = data["items"][0]
        print(f"DEBUG playlist[0] tracks field: {first.get('tracks')}")
    return jsonify(data)


@api.route("/api/playlists/<playlist_id>/tracks")
def playlist_tracks(playlist_id):
    token = _auth.get_token()
    if not token:
        return jsonify({"error": "not_authenticated"}), 401
    headers = {"Authorization": f"Bearer {token}"}
    resp = http_requests.get(
        f"https://api.spotify.com/v1/playlists/{playlist_id}/items",
        headers=headers)
    if resp.status_code >= 400:
        return jsonify({"error": resp.text}), resp.status_code
    data = resp.json()
    # Print first item's keys for debugging
    if "items" in data and len(data["items"]) > 0:
        print(f"DEBUG playlist item keys: {list(data['items'][0].keys())}")
    else:
        print(f"DEBUG playlist response keys: {list(data.keys())}")
    return jsonify(data)


# --- Player ---

@api.route("/api/player")
def player_state():
    return _spotify("get", "/me/player")


@api.route("/api/player/devices")
def player_devices():
    return _spotify("get", "/me/player/devices")


@api.route("/api/player/play", methods=["PUT"])
def player_play():
    body = request.get_json(silent=True) or {}
    data = {}
    if "uris" in body:
        data["uris"] = body["uris"]
    if "context_uri" in body:
        data["context_uri"] = body["context_uri"]
    if "offset" in body:
        data["offset"] = body["offset"]
    params = {}
    if "device_id" in body:
        params["device_id"] = body["device_id"]
    return _spotify("put", "/me/player/play", json=data if data else None, params=params)


@api.route("/api/player/pause", methods=["PUT"])
def player_pause():
    return _spotify("put", "/me/player/pause")


@api.route("/api/player/next", methods=["POST"])
def player_next():
    return _spotify("post", "/me/player/next")


@api.route("/api/player/previous", methods=["POST"])
def player_previous():
    return _spotify("post", "/me/player/previous")


@api.route("/api/player/volume", methods=["PUT"])
def player_volume():
    body = request.get_json(silent=True) or {}
    volume = body.get("volume_percent", 50)
    return _spotify("put", "/me/player/volume", params={"volume_percent": volume})


@api.route("/api/player/device", methods=["PUT"])
def player_transfer():
    body = request.get_json(silent=True) or {}
    device_id = body.get("device_id")
    if not device_id:
        return jsonify({"error": "device_id required"}), 400
    return _spotify("put", "/me/player", json={"device_ids": [device_id]})


# --- Library ---

@api.route("/api/library/tracks")
def library_tracks():
    limit = request.args.get("limit", "50")
    offset = request.args.get("offset", "0")
    return _spotify("get", "/me/tracks", params={"limit": limit, "offset": offset})


# --- Image Proxy ---

@api.route("/api/image")
def image_proxy():
    url = request.args.get("url", "")
    if not url or "scdn.co" not in url and "spotifycdn" not in url:
        return "Invalid URL", 400
    try:
        resp = http_requests.get(url, timeout=5)
        return Response(resp.content, mimetype=resp.headers.get("Content-Type", "image/jpeg"))
    except Exception:
        return "Failed to fetch image", 502


# --- Streaming ---

@api.route("/stream")
def stream():
    if not _stream_manager or not _stream_manager.is_running:
        return "Stream not available", 503
    return Response(
        _stream_manager.get_stream(),
        mimetype="audio/mpeg",
        headers={
            "Cache-Control": "no-cache, no-store",
            "Connection": "close",
            "icy-name": "SpotifyX10",
            "Pragma": "no-cache",
        },
        direct_passthrough=True)


@api.route("/api/stream/status")
def stream_status():
    running = _stream_manager.is_running if _stream_manager else False
    return jsonify({"running": running, "device_name": "SpotifyX10"})


@api.route("/api/stream/flush", methods=["POST"])
def stream_flush():
    if _stream_manager:
        _stream_manager.flush()
    return jsonify({"ok": True})
