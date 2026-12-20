"""Prepare a target-specific staging image. Never modify Gradle's cache or signed jars."""
from pathlib import Path
import argparse
import hashlib
import os
import platform
import re
import struct
import subprocess
import tempfile
import zipfile

def output(*argv, env=None):
    return subprocess.check_output(argv, text=True, stderr=subprocess.STDOUT, env=env)

def audit(path, linux, env):
    if linux:
        header = output("readelf", "-W", "-l", path)
        if any("RWE" in row for row in header.splitlines() if "GNU_STACK" in row):
            raise ValueError(f"Executable stack in {path}")
        for row in output("readelf", "-d", path).splitlines():
            if re.search(r"RPATH|RUNPATH", row) and re.search("/home/|/workspace/|/tmp/", row):
                raise ValueError(f"Development RPATH in {path}")
        missing = [line for line in output("ldd", path, env=env).splitlines() if "not found" in line]
        if missing:
            raise ValueError(f"{path} requires {missing}")
    else:
        with path.open("rb") as binary:
            binary.seek(60)
            binary.seek(struct.unpack("<I", binary.read(4))[0])
            signature, machine = struct.unpack("<4sH", binary.read(6))
            expected = 0xAA64 if platform.machine().lower() in ("arm64", "aarch64") else 0x8664
            if signature != b"PE\0\0" or machine != expected:
                raise ValueError(f"Wrong CPU for {path} ({machine:#x})")
        deps = output("dumpbin", "/dependents", path)
        if re.search(r"(?:VCRUNTIME\d+|MSVCP\d+|UCRTBASE)D\.DLL|[A-Z]:\\Users\\", deps, re.I):
            raise ValueError(f"Debug dependency in {path}")
    print(f"Audited {path.name}")

def prepare(root, external_mpv=None):
    system = platform.system()
    if system not in ("Linux", "Windows"):
        raise ValueError(system)
    linux = system == "Linux"
    arch = {"AMD64":"x64", "x86_64":"x64", "arm64":"arm64", "aarch64":"arm64", "ARM64":"arm64"}[platform.machine()]
    jna = ("linux" if linux else "win32") + ("-x86-64" if arch == "x64" else "-aarch64")
    sqlite = system.lower() + "_" + arch
    env = dict(os.environ)
    if linux:
        runtime = root / "lib/runtime/lib"
        env["LD_LIBRARY_PATH"] = os.pathsep.join([str(runtime), str(runtime / "server"), env.get("LD_LIBRARY_PATH", "")])
    unix = ("amd64" if arch == "x64" else "aarch64") + "-Linux-clang"
    found = set()
    supplemental = None
    if sqlite == "windows_arm64":
        candidates = []
        for archive in root.rglob("EuthopiarDesktop*.jar"):
            with zipfile.ZipFile(archive) as application:
                name = "natives/windows_arm64/sqliteJni.dll"
                if name in application.namelist():
                    candidates.append(application.read(name))
        if len(candidates) != 1:
            raise ValueError("Missing or duplicate application SQLite ARM64 library")
        supplemental = candidates[0]
    for jar in root.rglob("*.jar"):
        if not jar.name.startswith(("jna-5.", "sqlite-bundled-jvm-", "junixsocket-native-common-")):
            continue
        with zipfile.ZipFile(jar) as source:
            names = source.namelist()
            if any(n.upper().endswith((".SF",".RSA",".DSA",".EC")) for n in names):
                raise ValueError(f"Signed jar cannot be repacked: {jar}")
            native = [n for n in names if n.endswith((".so",".dll",".a",".dylib",".jnilib"))]
            target = jna if jar.name.startswith("jna-") else sqlite
            if jar.name.startswith("junixsocket-native-common-"):
                target = unix
                native = [n for n in names if n.startswith("lib/") and not n.endswith("/")]
                keep = [n for n in native if n.startswith(f"lib/{unix}/jni/") and
                        n.endswith(".so") and not n.endswith(".nodeps.so")]
            else:
                keep = [n for n in native if f"/{target}/" in n]
            if target == sqlite and supplemental is not None and not keep:
                filename, data = "sqliteJni.dll", supplemental
            elif len(keep) == 1 and not (target == sqlite and supplemental is not None):
                filename, data = Path(keep[0]).name, source.read(keep[0])
            else:
                raise ValueError(f"{jar.name} has no unique {target} binary")
            if linux and target == jna:
                # A cache directory may be on a noexec filesystem. Ship the matching
                # dispatcher as an installed library for the UI and worker JVMs.
                if filename != "libjnidispatch.so" or jar.parent != root / "lib/app":
                    raise ValueError("Unexpected Linux JNA dispatcher layout")
                with (jar.parent / filename).open("xb") as dispatcher:
                    dispatcher.write(data)
                keep = []
                config = jar.parent / "Euthopiar.cfg"
                contents = config.read_text()
                if contents.count("[JavaOptions]\n") != 1 or "-Djna.boot.library.path=" in contents:
                    raise ValueError("Unexpected JNA launcher configuration")
                config.write_text(contents.replace("[JavaOptions]\n",
                    "[JavaOptions]\njava-options=-Djna.boot.library.path=$APPDIR\n"
                    "java-options=-Djna.nosys=true\njava-options=-Djna.nounpack=true\n"))
            found.add(target)
            with tempfile.TemporaryDirectory(dir=root.parent) as tmp:
                binary = Path(tmp, filename)
                binary.write_bytes(data)
                audit(binary, linux, env)
            reduced = jar.with_suffix(".staged")
            with zipfile.ZipFile(reduced,"w") as dest:
                for entry in source.infolist():
                    if entry.filename not in native or entry.filename in keep:
                        dest.writestr(entry, source.read(entry))
        reduced.replace(jar)
    expected = {jna, sqlite, unix} if linux else {jna, sqlite}
    if found != expected:
        raise ValueError(f"Native library set mismatch: expected {expected}, found {found}")
    if not linux and list(root.rglob("euthopiar_smtc.dll")) != [root / "app/euthopiar_smtc.dll"]:
        raise ValueError("Missing or duplicate Windows System Media Transport Controls bridge")
    for binary in root.rglob("*"):
        if binary.is_file() and binary.suffix.lower() in ((".so",) if linux else (".exe", ".dll")):
            audit(binary, linux, env)
    if linux:
        audit(root / "bin/Euthopiar", True, env)
    elif external_mpv:
        if list(root.rglob("libmpv-2.dll")):
            raise ValueError("Unexpected bundled test-only runtime")
        audit(external_mpv.resolve(strict=True), False, env)
        print("Development build requires external libmpv-2.dll")
    elif not list(root.rglob("libmpv-2.dll")):
        raise ValueError("Missing Windows libmpv-2.dll")
    print(f"Staged {system} {arch}")

def sums(folder):
    with (folder / "SHA256SUMS.txt").open("w", encoding="utf-8", newline="\n") as sums_file:
        for file in sorted(folder.iterdir()):
            if file.is_file() and file.name != "SHA256SUMS.txt":
                with file.open("rb") as data:
                    sums_file.write(f"{hashlib.file_digest(data, 'sha256').hexdigest()}  {file.name}\n")

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("image",type=Path)
    parser.add_argument("--checksums",action="store_true")
    parser.add_argument("--external-mpv", type=Path)
    options = parser.parse_args()
    if options.checksums:
        sums(options.image.resolve(strict=True))
    else:
        prepare(options.image.resolve(strict=True), options.external_mpv)
