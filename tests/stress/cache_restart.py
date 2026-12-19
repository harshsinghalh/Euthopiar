"""Three independent launches on one disposable profile and a loopback-only provider."""
import os
from pathlib import Path
import shutil
import subprocess as sp
import sys
import tempfile
import time

from x11 import click, close_window, find_window, wait_for, xdo


def entries(cache, category):
    return sorted(p for p in (cache/category).iterdir() if p.is_file() and p.suffix != ".tmp")


def exercise(binary, folder, url, network):
    env = dict(os.environ, XDG_DATA_HOME=str(folder/"data"), XDG_CACHE_HOME=str(folder/"cache"),
               XDG_CONFIG_HOME=str(folder/"config"), DBUS_SESSION_BUS_ADDRESS="")
    cache = folder/"cache/euthopiar"

    def count(prefix):
        return network.read_text().count(prefix)

    for stage in range(3):
        if stage == 2:
            # Damage the authenticated tag of each file only after the app has exited.
            for path in entries(cache, "playback") + entries(cache, "http"):
                content = bytearray(path.read_bytes())
                content[-1] ^= 1
                path.write_bytes(content)
        log = folder/f"app-{stage}.log"
        with log.open("w") as output:
            app = sp.Popen([binary], env=env, stdout=output, stderr=sp.STDOUT)
            try:
                win = wait_for(find_window, "application launch")
                xdo("windowfocus", win)
                time.sleep(4)
                click(196, 344)
                xdo("type", "temporary-test-profile")
                time.sleep(.5)
                click(165, 422)
                time.sleep(2)
                if stage == 0:
                    click(208, 328)
                    xdo("type", url)
                    click(825, 323)
                wait_for(lambda: count("GET /manifest.json") >= stage + 1, "manifest refresh")
                wait_for(lambda: list((cache/"http").glob("*")), "catalog disk cache")
                time.sleep(2)
                before = count("GET /stream/movie/")
                click(166, 461)
                wait_for(lambda: count("GET /stream/movie/") > before, "fresh stream list", 15)
                time.sleep(1)
                click(323, 619)
                wait_for(lambda: "event=decoder_selected" in log.read_text(), "native playback", 20)
                time.sleep(2)
                assert "event=buffer_fallback" not in log.read_text()
                assert len(entries(cache, "http")) == 2 and entries(cache, "playback")
                assert count("HEAD /test.mp4") == stage + 1
                for path in ("GET /catalog/movie/", "GET /meta/movie/"):
                    assert count(path) == (2 if stage == 2 else 1), (path, count(path))
                # Different FFmpeg builds may produce different numbers of blocks.
                blocks = len(entries(cache, "playback"))
                assert count("GET /test.mp4") == blocks * (2 if stage == 2 else 1)
                if stage == 2:
                    for category, amount in (("http", 2), ("playback", blocks)):
                        assert log.read_text().count("event=cache_integrity_failed category=" + category) == amount
                marker = cache/"p2p"/"active"
                marker.write_bytes(b"active")
                xdo("key", "Escape")
                wait_for(lambda: not marker.exists(), "player cleanup", 15)
                close_window(win)
                assert app.wait(timeout=15) == 0
                print("PASS launch", stage + 1, "HEAD", count("HEAD /test.mp4"),
                      "GET", count("GET /test.mp4"), "damaged entries",
                      log.read_text().count("event=cache_integrity_failed"), flush=True)
            finally:
                if app.poll() is None:
                    app.terminate()
                    app.wait(timeout=15)
                print(log.read_text(), flush=True)


def test(binary, folder):
    assert xdo("getdisplaygeometry") == "1440 960" and find_window() is None
    assert shutil.disk_usage(folder).free > 550 << 20
    network = folder/"addon.log"
    with network.open("w") as output:
        fixture = sp.Popen([sys.executable, str(Path(__file__).with_name("addon.py"))],
                           stdout=sp.PIPE, stderr=output, text=True)
        try:
            url = fixture.stdout.readline().strip()
            assert url.startswith("http://127.0.0.1:")
            exercise(binary, folder, url, network)
        finally:
            fixture.terminate()
            fixture.wait(timeout=15)
            print(network.read_text())


if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] != "--isolated-xvfb":
        sys.exit("Requires an isolated 1440x960 Xvfb and a non-portable packaged launcher")
    with tempfile.TemporaryDirectory() as tmp:
        test(str(Path(sys.argv[2]).resolve(strict=True)), Path(tmp))
