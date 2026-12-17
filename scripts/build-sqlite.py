"""Build the missing ARM64 JNI library, or build a Linux reference for ABI and Room tests."""
import base64
import hashlib
import io
import platform
import re
from pathlib import Path
import subprocess
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / "desktop/build/native-sqlite"
SOURCE = BUILD / "sources"
ANDROIDX = "1cd61b170ef4911c9d2db8d9f9304f0477048cd3"
SQLITE = "b77dc5e0f596d2140d9ac682b2893ff65d3a4140aa86067a3efebe29dc914c95"

def fetch(name, url, digest, encoded=False):
    path = BUILD / name
    if path.exists():
        data = path.read_bytes()
    else:
        with urllib.request.urlopen(url, timeout=60) as response:
            body = response.read()
        data = base64.b64decode(body) if encoded else body
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError(f"SHA-256 mismatch for {name}")
    if not path.exists():
        path.write_bytes(data)
    return data

def build():
    system = platform.system().lower()
    if system not in ("windows", "linux"):
        raise RuntimeError("Unsupported SQLite build host")
    cpu = {"AMD64":"x64", "x86_64":"x64", "arm64":"arm64", "aarch64":"arm64", "ARM64":"arm64"}[platform.machine()]
    SOURCE.mkdir(exist_ok=True, parents=True)
    native = BUILD / "resources/natives" / f"{system}_{cpu}"
    files = fetch("sqlite-amalgamation-3500100.zip", "https://www.sqlite.org/2025/sqlite-amalgamation-3500100.zip",
                  "41716b44ac8777188c4c3f1f370f01c9cb9e3b6428eb5c981d086c35de2d9d3f")
    with zipfile.ZipFile(io.BytesIO(files)) as archive:
        for name in ("sqlite3.c", "sqlite3.h"):
            data = archive.read("sqlite-amalgamation-3500100/" + name)
            if SQLITE.encode() not in data:
                raise ValueError(f"Wrong SQLite source ID in {name}")
            path = SOURCE/name
            if not path.exists() or path.read_bytes() != data:
                path.write_bytes(data)
    bindings = fetch("sqlite_bindings.cpp",
          f"https://android.googlesource.com/platform/frameworks/support/+/{ANDROIDX}/"
          "sqlite/sqlite-bundled/src/jvmAndAndroidMain/jni/sqlite_bindings.cpp?format=TEXT",
          "f9f4747111a6635dffd5991126247ca0f2f6c851de1eaf4add3866a0518ac2e0", encoded=True)
    # JNINativeMethod still declares char* on JDK 21 and 25. Give its name and
    # signature fields writable static storage instead of converting string literals.
    declarations = []
    def registration(match):
        name, signature = match.groups()
        suffix = str(len(declarations))
        declarations.extend([f'static char method{suffix}[] = "{name}";',
                             f'static char signature{suffix}[] = "{signature}";'])
        return "{" + f"method{suffix}, signature{suffix},"
    modified, count = re.subn(r'\{"(native\w+)",\s+"([^"]+)",', registration, bindings.decode("utf-8"))
    if count != 22:
        raise RuntimeError("Unexpected JNI method table")
    anchor = "static const JNINativeMethod sDriverMethods"
    if modified.count(anchor) != 1:
        raise RuntimeError("Unexpected JNI layout")
    modified = modified.replace(anchor, "\n".join(declarations) + "\n" + anchor)
    (SOURCE/"sqlite_bindings.cpp").write_text(modified, encoding="utf-8")
    args = ["cmake", "-S", ROOT/"native/sqlite", "-B", BUILD/"cmake", "-DCMAKE_BUILD_TYPE=Release",
            f"-DSOURCE_DIR={SOURCE.as_posix()}", f"-DOUTPUT_DIR={native.as_posix()}"]
    if system == "windows":
        args.extend(["-A", "ARM64" if cpu == "arm64" else "x64"])
    subprocess.run(args, check=True)
    subprocess.run(["cmake", "--build", BUILD/"cmake", "--config", "Release", "--parallel", "2"], check=True)
    binary = native / ("sqliteJni.dll" if system == "windows" else "libsqliteJni.so")
    print(f"{binary} sha256={hashlib.sha256(binary.read_bytes()).hexdigest()}")

if __name__ == "__main__":
    build()
