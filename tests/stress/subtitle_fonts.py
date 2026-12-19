"""Check the installed outline fallback and exercise libass with actual cue files."""
import hashlib
import os
from pathlib import Path
import subprocess
import sys
import tempfile


def verify(root):
    for name, digest in {
        "fonts/NotoEmoji.ttf": "de6c18832938afc99caf132b39d6a30a19bac7f2e812e28db2535b4608d27551",
        "OFL.txt": "79d348cb5161481f603dcda564fb129a9b2c11d7012dcad820af045fed75c020",
    }.items():
        if hashlib.sha256((root / name).read_bytes()).hexdigest() != digest:
            raise ValueError("Unexpected subtitle font resource " + name)
    with tempfile.TemporaryDirectory() as temp:
        env = dict(os.environ, FONTCONFIG_FILE=str(root/"fonts.conf"), XDG_CACHE_HOME=temp)
        env.pop("FONTCONFIG_PATH", None)
        listed = subprocess.check_output(
            ["fc-list", "-f", "%{file}\n", "Noto Emoji:charset=1f680"], env=env, text=True)
        if str(root/"fonts/NotoEmoji.ttf") not in listed.splitlines():
            raise RuntimeError("Fontconfig did not find the packaged Noto Emoji")
        args = ["ffmpeg", "-nostdin", "-hide_banner"]
        Path(temp, "cue.srt").write_text("1\n00:00:00,000 --> 00:00:05,000\n🚀\n", encoding="utf-8")
        for ext in ("srt", "ass", "vtt"):
            if ext != "srt":
                subprocess.run([*args, "-v", "error", "-i", "cue.srt", "cue." + ext],
                               check=True, env=env, cwd=temp)
            frames = subprocess.run([*args, "-f", "lavfi", "-i", "color=black:s=640x360:r=1:d=2",
                                     "-vf", "subtitles=cue." + ext, "-frames:v", "2", "-pix_fmt", "gray",
                                     "-threads", "1", "-f", "rawvideo", "pipe:1"],
                                    cwd=temp, env=env, capture_output=True)
            log = frames.stderr.decode(errors="replace")
            if (frames.returncode or "failed to find any fallback" in log or
                    len(frames.stdout) != 640 * 360 * 2 or max(frames.stdout) < 128):
                raise RuntimeError("Missing subtitle glyph for " + ext + "\n" + log[-1800:])
            print("PASS libass", ext, "outline fallback")


if __name__ == "__main__":
    verify(Path(sys.argv[1]).resolve(strict=True))
