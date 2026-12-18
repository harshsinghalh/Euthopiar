"""Exercise profile transitions and the PIN gate on a dedicated 1440x960 Xvfb display."""
import ctypes as c
import os
from pathlib import Path
import subprocess as sp
import sys
import tempfile
import time
from x11 import click, close_window, find_window, wait_for, xdo


def filled_button(left=797, top=616):
    # A white explicit label style inherited by a white filled button previously
    # hid its text. Check that the central area has both lettering and fill.
    api = c.CDLL("libX11.so.6")
    api.XOpenDisplay.restype = api.XGetImage.restype = c.c_void_p
    api.XDefaultRootWindow.restype = api.XGetPixel.restype = c.c_ulong
    display = c.c_void_p(api.XOpenDisplay(None))
    assert display
    try:
        root = c.c_ulong(api.XDefaultRootWindow(display))
        data = c.c_void_p(api.XGetImage(display, root, left, top, 44, 18, c.c_ulong(-1), 2))
        assert data
        try:
            values = [api.XGetPixel(data, x, y) & 255 for x in range(44) for y in range(18)]
            return sum(v < 100 for v in values) > 15 and sum(v > 215 for v in values) > 275
        finally:
            api.XDestroyImage(data)
    finally:
        api.XCloseDisplay(display)


def run(binary, folder):
    assert xdo("getdisplaygeometry") == "1440 960" and find_window() is None
    env = dict(os.environ, XDG_DATA_HOME=str(folder/"data"), XDG_CACHE_HOME=str(folder/"cache"),
               XDG_CONFIG_HOME=str(folder/"config"), DBUS_SESSION_BUS_ADDRESS="")
    config = folder/"config/euthopiar"
    vault = config/"preferences.enc"
    data = folder/"data/euthopiar"
    users = data/"profiles"
    cinema = users/"cinema_user"
    for stage in ("setup", "restart"):
        log = folder/(stage + ".log")
        with log.open("w") as output:
            app = sp.Popen([binary], env=env, stdout=output, stderr=sp.STDOUT)
            try:
                win = wait_for(find_window, "profile application start")
                xdo("windowfocus", win)
                time.sleep(4)
                click(196, 344)
                xdo("type", "temporary-test-profile")
                time.sleep(.5)
                click(165, 422)
                time.sleep(2)
                if stage == "setup":
                    click(160, 400)  # Manage profiles
                    wait_for(filled_button, "contrast of Done label", 8)
                    click(582, 455)  # Primary
                    wait_for(lambda: filled_button(838, 628), "Master editor")
                    click(485, 566)
                    xdo("type", "0412")
                    # Validation changes the editor's height. Wait for the rendered
                    # button to disable and then enable before submitting.
                    wait_for(lambda: not filled_button(838, 628), "reject unconfirmed PIN")
                    click(739, 559)
                    xdo("type", "0412")
                    wait_for(lambda: filled_button(838, 628), "accept matching PIN")
                    before = vault.read_bytes() if vault.exists() else None
                    click(858, 635)
                    wait_for(lambda: vault.exists() and vault.read_bytes() != before, "write Primary PIN")
                    assert vault.stat().st_mode & 0o777 == 0o600
                    before = vault.read_bytes()
                    wait_for(filled_button, "return after setting Master PIN")
                    click(535, 626)  # Add profile
                    click(465, 312)
                    xdo("type", "Junior")
                    click(546, 446)  # Kids
                    click(771, 382)
                    wait_for(lambda: filled_button(838, 658), "enable Kids creation")
                    click(860, 668)
                    wait_for(lambda: vault.read_bytes() != before, "persist Kids profile")
                    assert b"Junior" not in vault.read_bytes()
                    wait_for(filled_button, "return after creating Kids profile")
                    click(690, 626)  # Lock and switch
                    click(842, 484)  # Junior
                    wait_for(lambda: users.is_dir() and any(users.iterdir()), "initialize child storage")
                    assert not cinema.exists()
                    print("PASS profile creation, avatar, PIN and isolated Kids store", flush=True)
                else:
                    before = vault.read_bytes()
                    xdo("key", "Escape")
                    xdo("key", "ctrl+k")
                    click(678, 483)  # Cinema is protected by Master PIN
                    click(620, 461)
                    xdo("type", "1111")
                    time.sleep(.5)
                    xdo("key", "Return")
                    wait_for(lambda: vault.read_bytes() != before, "failed attempt persisted")
                    time.sleep(.65)
                    assert not cinema.exists()
                    assert not (data/"euthopiar_database").exists()
                    xdo("type", "0412")
                    time.sleep(.5)
                    xdo("key", "Return")
                    wait_for(lambda: (cinema/"downloads").exists(), "PIN unlock after restart")
                    time.sleep(1)
                    assert not (data/"euthopiar_database").exists()
                    print("PASS restart gate, shortcut exclusion, wrong PIN and Master unlock", flush=True)
                close_window(win)
                assert app.wait(timeout=15) == 0
            finally:
                if app.poll() is None:
                    app.terminate()
                    app.wait(timeout=10)
                print(log.read_text(), flush=True)


if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] != "--isolated-xvfb":
        sys.exit("Requires --isolated-xvfb and a non-portable application launcher")
    with tempfile.TemporaryDirectory() as tmp:
        run(str(Path(sys.argv[2]).resolve(strict=True)), Path(tmp))
