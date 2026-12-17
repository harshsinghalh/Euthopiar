"""Acquire pinned media dependencies only in a temporary test directory, outside the app image."""
import hashlib
import os
from pathlib import Path
import platform
import shutil
import struct
import subprocess
import tempfile
import urllib.request

PINS = {
    "x86_64": ("8731bbbfa08b2359b45eb53579ac22e37c1637cbf1bcdafd10f423db8ff1f61c",
               "47e91ba3beb236414e1567e6c87d4f99b664ec1de9823f837fbdf90e197df0dc", 0x8664),
    "aarch64": ("8d4c5872a61096f6164fde061c9b34f0832b054bda74647d89991a53dadd5cf4",
                "201593cdfd0934d81e6e31269990fd3233c75c640f9a28319e6b690ee2a70b59", 0xAA64)
}

def generate(path):
    # Uncompressed synthetic 4:2:0 frames. No third-party video or encoder required.
    with path.open("wb") as video:
        video.write(b"YUV4MPEG2 W160 H90 F24:1 Ip A1:1 C420jpeg\n")
        for frame in range(120):
            video.write(b"FRAME\n")
            video.write(bytes([16 + frame]) * (160 * 90))
            video.write(bytes([128]) * (160 * 90 // 2))

def acquire(destination, cpu):
    release = "https://github.com/zhongfly/mpv-winbuild/releases/download/2026-12-17-af46702b05/"
    name = f"mpv-dev-lgpl-{cpu}-20261217-git-af46702b05.7z"
    archive_hash, dll_hash, machine = PINS[cpu]
    archive = destination/name
    with urllib.request.urlopen(release + name, timeout=90) as response, archive.open("wb") as file:
        shutil.copyfileobj(response, file)
    if hashlib.sha256(archive.read_bytes()).hexdigest() != archive_hash:
        raise ValueError("Unexpected libmpv archive digest")
    tool = shutil.which("7z") or str(Path(os.environ["ProgramFiles"])/"7-Zip/7z.exe")
    subprocess.run([tool, "e", str(archive), "-o" + str(destination), "libmpv-2.dll"], check=True)
    content = (destination/"libmpv-2.dll").read_bytes()
    if hashlib.sha256(content).hexdigest() != dll_hash:
        raise ValueError("Unexpected libmpv DLL digest")
    pe = struct.unpack_from("<I", content, 60)[0]
    if struct.unpack_from("<4sH", content, pe) != (b"PE\0\0", machine) or b"-Dgpl=false" not in content:
        raise ValueError("Wrong CPU or mpv build")
    print(f"Verified {cpu} test-only DLL {dll_hash}")

if __name__ == "__main__":
    cpu = {"amd64": "x86_64", "x86_64": "x86_64", "arm64": "aarch64", "aarch64": "aarch64"}[platform.machine().lower()]
    root = Path(tempfile.mkdtemp(prefix="mpv-test-", dir=os.environ["RUNNER_TEMP"]))
    acquire(root, cpu)
    video = root/"generated.y4m"
    generate(video)
    with open(os.environ["GITHUB_ENV"], "a", encoding="utf-8") as env:
        print(f"EUTHOPIAR_TEST_VIDEO={video}", file=env)
        print(f"EUTHOPIAR_MPV_TEST_DIR={root}", file=env)
