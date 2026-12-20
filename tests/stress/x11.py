"""Packaged launch -> install -> save -> render -> pause -> back -> quit, on an isolated 1440x960 Xvfb."""
import ctypes as c
import os
from pathlib import Path
import shutil
import sqlite3
import subprocess as sp
import sys
import tempfile
import time

def wait_for(check, label, seconds=30):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        value = check()
        if value:
            return value
        time.sleep(.2)
    raise TimeoutError(label)

def xdo(*args):
    return sp.check_output(["xdotool", *map(str, args)], text=True).strip()

def find_window():
    result = sp.run(["xdotool", "search", "--onlyvisible", "--name", "^Euthopiar$"], capture_output=True, text=True)
    if result.returncode == 0:
        return int(result.stdout.splitlines()[0])
    return None

def close_window(window):
    # Xvfb has no window manager. Send the same WM_DELETE_WINDOW message as a title bar close.
    x = c.CDLL("libX11.so.6")
    x.XOpenDisplay.restype = c.c_void_p
    d = c.c_void_p(x.XOpenDisplay(None))
    class Message(c.Structure):
        _fields_ = [("type", c.c_int), ("serial", c.c_ulong), ("send_event", c.c_int), ("display", c.c_void_p),
                    ("window", c.c_ulong), ("message_type", c.c_ulong), ("format", c.c_int), ("data", c.c_long * 5),
                    ("padding", c.c_byte * 128)]
    event = Message(type=33, display=d, window=window, message_type=x.XInternAtom(d, b"WM_PROTOCOLS", 0), format=32)
    event.data[0] = x.XInternAtom(d, b"WM_DELETE_WINDOW", 0)
    assert x.XSendEvent(d, window, 0, 0, c.byref(event))
    x.XSync(d, 0)
    x.XCloseDisplay(d)

def click(x, y):
    xdo("mousemove", x, y, "click", 1)
    time.sleep(.5)

def test(binary, folder, offline, low=False):
    assert xdo("getdisplaygeometry") == "1440 960" and find_window() is None
    private_bus = os.getenv("EUTHOPIAR_DBUS_TEST") == "1"
    cached = folder/"cache/euthopiar"
    downloads = folder/"data/euthopiar/downloads"
    saved, pending = downloads/"saved.media", downloads/"pending.part"
    if low:
        free = shutil.disk_usage(folder).free
        assert 0 < free < 512 << 20, "Requires an isolated volume below the cache reserve"
        print("Free bytes before seeding", free, flush=True)
        downloads.mkdir(parents=True)
        saved.write_bytes(b"saved")
        pending.write_bytes(b"pending")
        (cached/"images").mkdir(parents=True)
        (cached/"p2p").mkdir()
        (cached/"p2p"/"old").write_bytes(b"abandoned")
        for i in range(4):
            image = cached/"images"/("image" + str(i))
            with image.open("wb") as stream:
                stream.truncate(40 << 20)
            stamp = time.time() - 100 + i
            os.utime(image, (stamp, stamp))
    env = dict(os.environ, XDG_DATA_HOME=str(folder/"data"), XDG_CACHE_HOME=str(folder/"cache"),
               XDG_CONFIG_HOME=str(folder/"config"), DBUS_SESSION_BUS_ADDRESS=os.environ["DBUS_SESSION_BUS_ADDRESS"] if private_bus else "")
    with (folder/"addon.log").open("w") as network, (folder/"app.log").open("w") as log:
        fixture = sp.Popen([sys.executable, str(Path(__file__).with_name("addon.py"))],
                           stdout=sp.PIPE, stderr=network, text=True)
        app = None
        try:
            url = fixture.stdout.readline().strip()
            assert url.startswith("http://127.0.0.1:")
            app = sp.Popen([binary], env=env, stdout=log, stderr=sp.STDOUT)
            win = wait_for(find_window, "desktop launch")
            xdo("windowfocus", win)
            time.sleep(4)
            click(196, 344)
            xdo("type", "temporary-test-profile")
            time.sleep(.5)
            click(165, 422)
            time.sleep(2)
            click(208, 328)
            xdo("type", url)
            time.sleep(.5)
            click(825, 323)
            def request(path):
                wait_for(lambda: path in (folder/"addon.log").read_text(), path, 12)
                time.sleep(1)
            request("/catalog/movie/")
            def entries(category):
                return [p for p in (cached/category).glob("*") if p.is_file() and p.suffix != ".tmp"]
            if low:
                assert "event=low_storage reclaimed=41943040" in (folder/"app.log").read_text()
                assert not entries("http") and not entries("p2p")
                assert sorted(p.name for p in entries("images")) == ["image1", "image2", "image3"]
                print("PASS low-space budget and oldest-first eviction", flush=True)
            else:
                wait_for(lambda: entries("http"), "catalog disk cache")
            for entry in entries("http"):
                data = entry.read_bytes()
                assert data and b"Decoder test" not in data and b"127.0.0.1" not in data
            click(325, 463)
            time.sleep(1)
            click(436, 462)
            time.sleep(.8)
            click(435, 522)
            time.sleep(.8)
            click(613, 445)
            xdo("type", "Local previews")
            time.sleep(.8)
            click(766, 523)
            playlists = folder/"data/euthopiar/user_playlists.enc"
            wait_for(playlists.exists, "save playlist after vault unlock", 15)
            assert playlists.stat().st_mode & 0o777 == 0o600
            assert b"Local previews" not in playlists.read_bytes()
            print("PASS encrypted playlist creation", flush=True)
            time.sleep(1)
            click(166, 461)
            request("/stream/movie/")
            time.sleep(1)
            if offline:
                click(1170, 620)
                request("/test.mp4 HTTP/1.1\" 200")
                wait_for(lambda: list(downloads.glob("*.media")), "atomic download completion")
                assert not list(downloads.glob("*.part"))
                fixture.terminate()
                fixture.wait(timeout=10)
                time.sleep(2)
                click(1110, 250)
            else:
                click(323, 619)
                if low:
                    request('GET /test.mp4 HTTP/1.1" 200')
                    assert "HEAD /test.mp4" not in (folder/"addon.log").read_text()
                else:
                    request('GET /test.mp4 HTTP/1.1" 206')
                    wait_for(lambda: entries("playback"), "progressive disk cache")
                assert all(b"ftyp" not in p.read_bytes()[:32] for p in entries("playback"))
            wait_for(lambda: "event=decoder_selected" in (folder/"app.log").read_text(), "first frame")
            time.sleep(2)
            assert "event=buffer_fallback" not in (folder/"app.log").read_text()
            if offline or low:
                assert not entries("playback")
            if low:
                assert not entries("http")
                print("PASS direct playback on low-storage noexec volume", flush=True)
            else:
                print("PASS encrypted catalog and", "offline isolation" if offline else "validated ranges", flush=True)
            if private_bus:
                def remote(method, *args):
                    return sp.check_output(["gdbus", "call", "--session", "--dest", "org.mpris.MediaPlayer2.euthopiar",
                        "--object-path", "/org/mpris/MediaPlayer2", "--method", method, *args], timeout=6, text=True)
                player = "org.mpris.MediaPlayer2.Player"
                xdo("key", "space")
                wait_for(lambda: "Paused" in remote("org.freedesktop.DBus.Properties.Get", player, "PlaybackStatus"),
                         "keyboard pause in embedded video", 5)
                remote(player + ".Play")
                wait_for(lambda: "Playing" in remote("org.freedesktop.DBus.Properties.Get", player, "PlaybackStatus"),
                         "MPRIS resume", 5)
                remote(player + ".Pause")
                wait_for(lambda: "Paused" in remote("org.freedesktop.DBus.Properties.Get", player, "PlaybackStatus"),
                         "MPRIS pause", 5)
                metadata = remote("org.freedesktop.DBus.Properties.Get", player, "Metadata")
                assert "Decoder test" in metadata and "127.0.0.1" not in metadata
                assert "X-Test-Stream" not in metadata
                print("PASS keyboard pause, MPRIS resume, pause and metadata")
            else:
                xdo("key", "space")
            time.sleep(.5)
            if not low:
                def logged(message):
                    return (folder/"app.log").read_text().count("event=" + message)
                xdo("key", "ctrl+s")
                time.sleep(.9)
                click(1092, 262)  # Yellow outlined preset
                wait_for(lambda: logged("caption_style_applied mode=custom"), "native caption override", 8)
                time.sleep(.5)
                click(1215, 760)
                wait_for(lambda: logged("caption_preferences_saved"), "persist caption style", 8)
                xdo("key", "ctrl+s")
                time.sleep(.7)
                click(1224, 80)  # Original
                wait_for(lambda: logged("caption_style_applied mode=original"), "restore authored styling", 8)
                xdo("key", "Escape")
                wait_for(lambda: logged("caption_style_applied mode=custom") >= 2, "cancel restores saved style", 8)
                assert not logged("caption_property_") and not logged("caption_restore_failed")
                print("PASS native caption preview, save, original, cancel and restore", flush=True)
            marker = cached/"p2p"/"active"
            marker.write_bytes(b"session")
            xdo("key", "Escape")
            wait_for(lambda: not marker.exists(), "Escape releases video and clears P2P", 12)
            assert app.poll() is None
            time.sleep(1)
            print("PASS embedded player Escape and cleanup", flush=True)
            if low:
                assert saved.read_bytes() == b"saved" and pending.read_bytes() == b"pending"
                print("PASS downloads preserved under low storage", flush=True)
            elif not offline:
                # Check the actual Settings controls. Temporary markers exercise isolation
                # without requiring a torrent engine or real user downloads.
                saved.write_bytes(b"saved")
                pending.write_bytes(b"pending")
                marker.write_bytes(b"orphan")
                click(1150, 85)
                time.sleep(1)
                xdo("mousemove", 498, 710, "click", "--repeat", 28, "--delay", 70, 5)
                time.sleep(1)
                click(135, 442)  # 250 MB
                click(130, 490)  # 3 days
                click(163, 556)  # Clean up now
                time.sleep(1)
                for category, y in (("playback", 684), ("p2p", 748), ("http", 812), ("images", 620)):
                    assert entries(category), category
                    click(685, y)
                    wait_for(lambda: not entries(category), "clear " + category, 5)
                    assert saved.read_bytes() == b"saved" and pending.read_bytes() == b"pending"
                print("PASS Settings category isolation and preserved downloads", flush=True)
            lock = sp.run([binary], env=env, capture_output=True, timeout=15, check=True, text=True)
            assert "event=instance_lock_busy" in lock.stderr
            close_window(win)
            assert app.wait(timeout=15) == 0
            db = folder/"data/euthopiar/euthopiar_database"
            assert db.exists() and not Path(str(db)+"-wal").exists()
            with sqlite3.connect(db) as sql:
                assert sql.execute("SELECT title,isDirty FROM watchlist").fetchall() == [("Decoder test", 1)]
                position, duration, completed = sql.execute("SELECT currentPositionMs,durationMs,isCompleted FROM playback_history").fetchone()
                assert 1000 < position < duration == 20000 and not completed
                assert sql.execute("PRAGMA integrity_check").fetchone() == ("ok",)
            print("PASS", "offline" if offline else "online", "playback, lock, progress, WAL and clean exit", position, flush=True)
        finally:
            for process in [app, fixture]:
                if process and process.poll() is None:
                    process.terminate()
                    process.wait(timeout=10)
            print((folder/"app.log").read_text())
            print((folder/"addon.log").read_text())

if __name__ == "__main__":
    if len(sys.argv) < 3 or sys.argv[1] != "--isolated-xvfb" or sys.argv[3:] not in ([], ["--offline"], ["--low-storage"]):
        sys.exit("Requires an isolated 1440x960 Xvfb and a non-portable packaged launcher")
    pressure = "--low-storage" in sys.argv
    with tempfile.TemporaryDirectory(dir="/dev/shm" if pressure else None) as tmp:
        test(str(Path(sys.argv[2]).resolve(strict=True)), Path(tmp), "--offline" in sys.argv, pressure)
