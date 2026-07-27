import json
import time
import urllib.parse

import requests

import config


class SpotifyAuth:
    def __init__(self):
        self.access_token = None
        self.refresh_token = None
        self.expires_at = 0
        self._load_tokens()

    def _load_tokens(self):
        try:
            with open(config.TOKEN_FILE, "r") as f:
                data = json.load(f)
                self.access_token = data.get("access_token")
                self.refresh_token = data.get("refresh_token")
                self.expires_at = data.get("expires_at", 0)
        except (FileNotFoundError, json.JSONDecodeError):
            pass

    def _save_tokens(self):
        with open(config.TOKEN_FILE, "w") as f:
            json.dump({
                "access_token": self.access_token,
                "refresh_token": self.refresh_token,
                "expires_at": self.expires_at,
            }, f)

    @property
    def is_authenticated(self):
        return self.refresh_token is not None

    def get_auth_url(self):
        params = {
            "client_id": config.SPOTIFY_CLIENT_ID,
            "response_type": "code",
            "redirect_uri": config.SPOTIFY_REDIRECT_URI,
            "scope": config.SPOTIFY_SCOPES,
            "show_dialog": "true",
        }
        return "https://accounts.spotify.com/authorize?" + urllib.parse.urlencode(params)

    def handle_callback(self, code):
        response = requests.post(
            "https://accounts.spotify.com/api/token",
            data={
                "grant_type": "authorization_code",
                "code": code,
                "redirect_uri": config.SPOTIFY_REDIRECT_URI,
                "client_id": config.SPOTIFY_CLIENT_ID,
                "client_secret": config.SPOTIFY_CLIENT_SECRET,
            },
        )
        response.raise_for_status()
        data = response.json()
        self.access_token = data["access_token"]
        self.refresh_token = data["refresh_token"]
        self.expires_at = time.time() + data["expires_in"]
        self._save_tokens()

    def get_token(self):
        if not self.is_authenticated:
            return None
        if time.time() >= self.expires_at - 60:
            self._refresh()
        return self.access_token

    def _refresh(self):
        response = requests.post(
            "https://accounts.spotify.com/api/token",
            data={
                "grant_type": "refresh_token",
                "refresh_token": self.refresh_token,
                "client_id": config.SPOTIFY_CLIENT_ID,
                "client_secret": config.SPOTIFY_CLIENT_SECRET,
            },
        )
        response.raise_for_status()
        data = response.json()
        self.access_token = data["access_token"]
        if "refresh_token" in data:
            self.refresh_token = data["refresh_token"]
        self.expires_at = time.time() + data["expires_in"]
        self._save_tokens()

    def logout(self):
        self.access_token = None
        self.refresh_token = None
        self.expires_at = 0
        try:
            import os
            os.remove(config.TOKEN_FILE)
        except FileNotFoundError:
            pass
