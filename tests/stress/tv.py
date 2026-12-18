"""Drive the installed TV remote against a separate loopback-only receiver."""
import os
from pathlib import Path
import select
import subprocess as sp
import sys
import tempfile
import time

from profiles import filled_button
from x11 import click, close_window, find_window, wait_for, xdo


def receive(peer, label):
    if not select.select([peer.stdout], [], [], 25)[0]:
        raise TimeoutError(label)
    data = peer.stdout.readline()
    if not data:
        raise RuntimeError("Receiver closed while waiting for " + label)
    return data.strip()


def run(binary, folder):
    assert xdo("getdisplaygeometry") == "1440 960" and find_window() is None
    env = dict(os.environ, XDG_DATA_HOME=str(folder/"data"), XDG_CACHE_HOME=str(folder/"cache"),
               XDG_CONFIG_HOME=str(folder/"config"), DBUS_SESSION_BUS_ADDRESS="")
    package = Path(binary).resolve(strict=True).parents[1]/"lib"
    tests = Path("desktop/build/classes/kotlin/test").resolve(strict=True)
    # Restrict the peer to exactly the modules present in the packaged runtime.
    manifest = (package/"runtime/release").read_text().splitlines()
    modules = next(line.split('"')[1] for line in manifest if line.startswith("MODULES="))
    cmd = ["java", "--limit-modules=" + ",".join(modules.split()), "--enable-native-access=ALL-UNNAMED",
           "-cp", str(tests) + os.pathsep + str(package/"app/*"),
           "com.euthopiar.desktop.TvReceiverProbeKt", str(folder/"peer")]
    with (folder/"test.log").open("w") as output:
        peer = sp.Popen(cmd, stdout=sp.PIPE, stderr=output, env=env, text=True)
        app = sp.Popen([binary], env=env, stdout=output, stderr=sp.STDOUT)
        try:
            port, pin = receive(peer, "PIN").split()
            assert port.isdigit() and len(pin) == 6 and pin.isdigit()
            win = wait_for(find_window, "client application start")
            xdo("windowfocus", win)
            time.sleep(5)
            click(196, 344)
            xdo("type", "temporary-test-profile")
            time.sleep(.5)
            click(165, 422)
            time.sleep(2.5)
            click(256, 86)
            time.sleep(1)
            click(532, 540)
            xdo("type", "127.0.0.1:" + port)
            time.sleep(.4)
            click(545, 617)
            xdo("type", pin)
            wait_for(lambda: filled_button(447, 675), "enabled pairing button", 8)
            click(471, 684)
            assert receive(peer, "pairing") == "connected"
            assert (folder/"config/euthopiar/preferences.enc").is_file()
            wait_for(lambda: filled_button(642, 489), "remote D-pad")
            click(540, 680)
            xdo("type", "euthopiarQA")
            time.sleep(.5)
            click(880, 673)
            assert receive(peer, "search command") == "search"
            click(484, 742)
            assert peer.wait(timeout=20) == 0
            click(884, 380)
            close_window(win)
            assert app.wait(timeout=20) == 0
            print("PASS packaged client pairing, live search, disconnect and shutdown")
        except Exception:
            output.flush()
            for line in (folder/"test.log").read_text(errors="replace").splitlines():
                if "Exception" in line or "Error" in line or "event=" in line:
                    print(line.split(":")[0][:140], file=sys.stderr)
            raise
        finally:
            for child in (app, peer):
                if child.poll() is None:
                    child.terminate()
                    child.wait(timeout=10)


if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] != "--isolated-xvfb":
        raise SystemExit("Use --isolated-xvfb /path/to/Euthopiar")
    with tempfile.TemporaryDirectory(prefix="Euthopiar TV ") as directory:
        run(sys.argv[2], Path(directory))
