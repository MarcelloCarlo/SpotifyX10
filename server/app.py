from flask import Flask, request, redirect, jsonify

import config
from auth import SpotifyAuth
from api import api, init_api
from streaming import StreamManager

app = Flask(__name__)

spotify_auth = SpotifyAuth()
stream_manager = StreamManager()
init_api(spotify_auth, stream_manager)
app.register_blueprint(api)


@app.route("/")
def index():
    if spotify_auth.is_authenticated:
        return "<h1>SpotifyX10 Server</h1><p>Authenticated. Your X10 Mini can connect.</p>"
    return f'<h1>SpotifyX10 Server</h1><p><a href="{spotify_auth.get_auth_url()}">Log in with Spotify</a></p>'


@app.route("/callback")
def callback():
    error = request.args.get("error")
    if error:
        return f"<h1>Error</h1><p>{error}</p>", 400
    code = request.args.get("code")
    if not code:
        return "<h1>Error</h1><p>No code received</p>", 400
    try:
        spotify_auth.handle_callback(code)
    except Exception as e:
        return f"<h1>Error</h1><p>{e}</p>", 500
    return "<h1>Success!</h1><p>You can close this window. Your X10 Mini is now connected to Spotify.</p>"


if __name__ == "__main__":
    if not config.SPOTIFY_CLIENT_ID or not config.SPOTIFY_CLIENT_SECRET:
        print("ERROR: Set SPOTIFY_CLIENT_ID and SPOTIFY_CLIENT_SECRET environment variables")
        print("  Get them from https://developer.spotify.com/dashboard")
        exit(1)

    import ssl, os, threading

    cert_path = os.path.join(os.path.dirname(__file__), "cert.pem")
    key_path = os.path.join(os.path.dirname(__file__), "key.pem")
    if not os.path.exists(cert_path):
        print("Generating self-signed certificate...")
        os.system(f'openssl req -x509 -newkey rsa:2048 -keyout {key_path} -out {cert_path} '
                  f'-days 365 -nodes -subj "/CN=localhost"')

    https_port = config.SERVER_PORT + 1

    def run_https():
        ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        ctx.load_cert_chain(cert_path, key_path)
        app.run(host="0.0.0.0", port=https_port, ssl_context=ctx, use_reloader=False)

    print(f"HTTP  (for X10 Mini) -> http://0.0.0.0:{config.SERVER_PORT}")
    print(f"HTTPS (for OAuth)    -> https://localhost:{https_port}")
    print(f"Spotify redirect URI should be: https://localhost:{https_port}/callback")

    threading.Thread(target=run_https, daemon=True).start()
    stream_manager.start()
    app.run(host="0.0.0.0", port=config.SERVER_PORT, debug=False)
