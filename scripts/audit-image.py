"""Prepare a target-specific staging image. Never modify Gradle's cache or signed jars."""
from pathlib import Path
import argparse
import hashlib
import os
import platform
import re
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
        deps = output("dumpbin", "/dependents", path)
        if re.search(r"(?:VCRUNTIME\d+|MSVCP\d+|UCRTBASE)D\.DLL|[A-Z]:\\Users\\", deps, re.I):
            raise ValueError(f"Debug dependency in {path}")
    print(f"Audited {path.name}")

def prepare(root):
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
    found = set()
    for jar in root.rglob("*.jar"):
        if not jar.name.startswith(("jna-5.", "sqlite-bundled-jvm-")):
            continue
        with zipfile.ZipFile(jar) as source:
            names = source.namelist()
            if any(n.upper().endswith((".SF",".RSA",".DSA",".EC")) for n in names):
                raise ValueError(f"Signed jar cannot be repacked: {jar}")
            native = [n for n in names if n.endswith((".so",".dll",".a",".dylib",".jnilib"))]
            target = jna if jar.name.startswith("jna-") else sqlite
            keep = [n for n in native if f"/{target}/" in n]
            if len(keep) != 1:
                raise ValueError(f"{jar.name} has no unique {target} binary")
            found.add(target)
            with tempfile.TemporaryDirectory(dir=root.parent) as tmp:
                binary = Path(tmp, Path(keep[0]).name)
                binary.write_bytes(source.read(keep[0]))
                audit(binary, linux, env)
            reduced = jar.with_suffix(".staged")
            with zipfile.ZipFile(reduced,"w") as dest:
                for entry in source.infolist():
                    if entry.filename not in native or entry.filename in keep:
                        dest.writestr(entry, source.read(entry))
        reduced.replace(jar)
    if found != {jna,sqlite}:
        raise ValueError("Missing SQLite or JNA runtime")
    for binary in root.rglob("*"):
        if binary.is_file() and binary.suffix.lower() in ((".so",) if linux else (".exe", ".dll")):
            audit(binary, linux, env)
    if linux:
        audit(root / "bin/Euthopiar", True, env)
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
    options = parser.parse_args()
    (sums if options.checksums else prepare)(options.image.resolve(strict=True))
