"""Create synthetic native decoder and adaptive test inputs outside the application image."""
from pathlib import Path
import subprocess


def encode(*args):
    subprocess.run(["ffmpeg", "-nostdin", "-y", "-v", "error", *args], check=True)


def generate(root):
    out = root / "adaptive"
    out.mkdir(parents=True, exist_ok=True)
    video = root / "native-test.mp4"
    encode("-f", "lavfi", "-i", "testsrc2=duration=5:size=320x180:rate=24", "-c:v", "mpeg4",
           "-movflags", "+faststart", video)
    encode("-i", video, "-c:v", "mpeg2video", "-g", "12", "-f", "hls", "-hls_time", "1",
           "-hls_list_size", "0", out / "stream.m3u8")
    encode("-i", video, "-c:v", "copy", "-f", "dash", "-seg_duration", "1", out / "stream.mpd")
    for suffix in ("ts", "m4s"):
        if sum(1 for p in out.glob("*." + suffix) if p.stat().st_size) < 2:
            raise RuntimeError("Insufficient segments for the native playback test")
    return out


if __name__ == "__main__":
    print(generate(Path(__file__).resolve().parents[2] / "desktop/build/stress"))
