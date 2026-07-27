import subprocess
import threading
import shutil
import time
import os
import signal
import collections


class StreamManager:
    def __init__(self):
        self.proc = None
        self.buffer = collections.deque(maxlen=8)
        self.lock = threading.Lock()
        self.running = False
        self._reader_thread = None
        self._stderr_thread = None
        self.librespot_path = shutil.which("librespot") or "librespot"

    def _kill_old_processes(self):
        try:
            result = subprocess.run(
                ["pgrep", "-f", "librespot --name SpotifyX10"],
                capture_output=True, text=True)
            if result.stdout.strip():
                pids = result.stdout.strip().split('\n')
                for pid in pids:
                    try:
                        os.kill(int(pid), signal.SIGKILL)
                    except Exception:
                        pass
                print(f"StreamManager: killed {len(pids)} old librespot process(es)")
                time.sleep(1)
        except Exception:
            pass

    def start(self):
        if self.running:
            return

        self._kill_old_processes()

        pipeline = (
            f'{self.librespot_path} --name SpotifyX10 --bitrate 320'
            f' --backend pipe --initial-volume 100'
            f' 2>/dev/null'
            f' | ffmpeg -hide_banner -loglevel warning'
            f' -re -f s16le -ar 44100 -ac 2 -i pipe:0'
            f' -codec:a libmp3lame -b:a 128k'
            f' -flush_packets 1 -f mp3 pipe:1'
        )

        try:
            self.proc = subprocess.Popen(
                pipeline,
                shell=True,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
            )
            self.running = True
            self._reader_thread = threading.Thread(target=self._read_output, daemon=True)
            self._reader_thread.start()
            self._stderr_thread = threading.Thread(target=self._log_stderr, daemon=True)
            self._stderr_thread.start()

            print(f"StreamManager: pipeline started (PID {self.proc.pid})")
            print("StreamManager: Device 'SpotifyX10' should appear in Spotify Connect")
        except Exception as e:
            print(f"StreamManager: Failed to start - {e}")
            self.stop()

    def _read_output(self):
        while self.running and self.proc and self.proc.stdout:
            chunk = self.proc.stdout.read(4096)
            if not chunk:
                break
            with self.lock:
                self.buffer.append(chunk)
        print("StreamManager: reader thread ended")

    def _log_stderr(self):
        if self.proc and self.proc.stderr:
            for line in self.proc.stderr:
                text = line.decode("utf-8", errors="replace").strip()
                if text:
                    print(f"[stream] {text}")

    def get_stream(self):
        while self.running:
            chunk = None
            with self.lock:
                if len(self.buffer) > 0:
                    chunk = self.buffer.popleft()
            if chunk:
                yield chunk
            else:
                time.sleep(0.1)

    def flush(self):
        with self.lock:
            self.buffer.clear()

    def stop(self):
        self.running = False
        if self.proc:
            try:
                os.killpg(os.getpgid(self.proc.pid), signal.SIGKILL)
            except Exception:
                try:
                    self.proc.kill()
                except Exception:
                    pass
            self.proc = None
        with self.lock:
            self.buffer.clear()
        print("StreamManager: stopped")

    @property
    def is_running(self):
        return self.running and self.proc is not None and self.proc.poll() is None
