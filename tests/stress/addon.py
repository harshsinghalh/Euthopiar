"""Local Stremio integration fixture. All frames are generated and served on loopback only."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import re
import subprocess
from pathlib import Path
import tempfile

def generate(path, *options):
    subprocess.run(["ffmpeg", "-loglevel", "error", "-f", "lavfi", "-i",
                    "testsrc2=duration=20:size=640x360:rate=24", *options, str(path)], check=True)

class Handler(BaseHTTPRequestHandler):
    def video_headers(self, size):
        self.send_header("Content-Type", "video/mp4")
        self.send_header("Content-Length", str(size))
        self.send_header("Cache-Control", "public, max-age=300")
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("ETag", '"generated-video-v1"')

    def do_HEAD(self):
        if self.path != "/test.mp4" or self.headers.get("X-Test-Stream") != "expected":
            return self.send_error(404)
        self.send_response(200)
        self.video_headers((root / "test.mp4").stat().st_size)
        self.end_headers()

    def do_GET(self):
        if self.path == "/manifest.json":
            payload = {"id": "test.local", "name": "Local QA", "version": "1.0.0", "types": ["movie"],
                       "resources": ["catalog", "stream", "meta"], "catalogs": [
                        {"type": "movie", "id": "qa", "name": "Playback tests", "extra": [{"name": "search"}]}]}
        elif self.path.startswith("/catalog/movie/qa"):
            payload = {"metas": [media]}
        elif self.path == "/meta/movie/tt123.json":
            payload = {"meta": media}
        elif self.path == "/stream/movie/tt123.json":
            payload = {"streams": [{"name": "Test pattern", "url": base + "/test.mp4",
                        "behaviorHints": {"proxyHeaders": {"request": {"X-Test-Stream": "expected"}}}}]}
        elif self.path in ("/test.mp4", "/poster.png"):
            if self.path == "/test.mp4" and self.headers.get("X-Test-Stream") != "expected":
                return self.send_error(403)
            data = (root / self.path[1:]).read_bytes()
            if self.path.endswith("png"):
                self.send_response(200)
                self.send_header("Content-Type", "image/png")
                self.send_header("Content-Length", str(len(data)))
            elif self.headers.get("If-Match") == '"generated-video-v1"':
                bounds = re.fullmatch(r"bytes=(\d+)-(\d+)", self.headers.get("Range", ""))
                if not bounds:
                    return self.send_error(416)
                first, last = map(int, bounds.groups())
                if not 0 <= first <= last < len(data):
                    return self.send_error(416)
                self.send_response(206)
                self.send_header("Content-Range", f"bytes {first}-{last}/{len(data)}")
                data = data[first:last+1]
                self.video_headers(len(data))
            else:
                self.send_response(200)
                self.video_headers(len(data))
            self.end_headers()
            self.wfile.write(data)
            return
        else:
            return self.send_error(404)
        data = json.dumps(payload).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        if self.path.startswith(("/catalog/", "/meta/")):
            self.send_header("Cache-Control", "public, max-age=300")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as folder, ThreadingHTTPServer(("127.0.0.1", 0), Handler) as server:
        root = Path(folder)
        generate(root / "poster.png", "-frames:v", "1")
        subtitle = root / "sample.srt"
        subtitle.write_text("1\n00:00:00,100 --> 00:00:19,950\nA sky full of stars\n", encoding="utf-8")
        generate(root / "test.mp4", "-i", str(subtitle), "-map", "0:v", "-map", "1:s", "-c:s", "mov_text",
                 "-disposition:s:0", "default", "-c:v", "mpeg4", "-movflags", "+faststart")
        base = "http://127.0.0.1:" + str(server.server_port)
        media = {"id": "tt123", "name": "Decoder test", "year": "2026", "type": "movie",
                 "poster": base + "/poster.png", "background": base + "/poster.png",
                 "description": "Generated locally with FFmpeg", "imdbRating": "8.2", "genres": ["Test"]}
        print(base + "/manifest.json", flush=True)
        server.serve_forever()
