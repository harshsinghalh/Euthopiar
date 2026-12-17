"""Collect only verified package files from this run into a new release directory."""
import hashlib
from pathlib import Path
import re
import shutil
import sys

def collect(root, out):
    out.mkdir()
    checked = {}
    for manifest in sorted(root.rglob("SHA256SUMS.txt")):
        for line in manifest.read_text().splitlines():
            match = re.fullmatch(r"([0-9a-f]{64})  ([A-Za-z0-9][A-Za-z0-9._~+-]+)", line)
            if not match:
                raise ValueError("Unexpected checksum entry")
            expected, name = match.groups()
            source = manifest.parent / name
            if source.is_symlink() or not source.is_file():
                raise ValueError(f"Invalid package path {name}")
            with source.open("rb") as file:
                actual = hashlib.file_digest(file, "sha256").hexdigest()
            if expected != actual:
                raise ValueError(f"Artifact checksum mismatch for {name}")
            if name == "DEVELOPMENT.txt" and checked.get(name) == actual:
                continue
            if name in checked:
                raise ValueError(f"Duplicate package {name}")
            if name != "DEVELOPMENT.txt" and not name.endswith((".deb", ".rpm", ".tar.gz", ".tar.zst",
                    ".AppImage", ".flatpak", ".msi", ".exe", ".zip")):
                raise ValueError(f"Unexpected artifact {name}")
            # GitHub normalizes ~ in asset names. Publish checksums for the final names.
            dest = name.replace("~", "-")
            if dest in checked:
                raise ValueError(f"Conflicting package {dest}")
            checked[dest] = actual
            shutil.copyfile(source, out / dest)
    if not checked.keys() - {"DEVELOPMENT.txt"}:
        raise ValueError("No passing development packages to stage.")
    (out / "SHA256SUMS.txt").write_text("".join(f"{checked[k]}  {k}\n" for k in sorted(checked)))

if __name__ == "__main__":
    collect(Path(sys.argv[1]), Path(sys.argv[2]))
