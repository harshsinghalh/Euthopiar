"""Download the target JBR SDK from the JetBrains release and verify against the pinned digest."""
import hashlib
import os
from pathlib import Path
import platform
import subprocess
import tempfile
import urllib.request

system = {"Linux": "linux", "Windows": "windows"}[platform.system()]
cpu = {"AMD64": "x64", "x86_64": "x64", "ARM64": "aarch64", "aarch64": "aarch64"}[platform.machine()]
archive = f"jbrsdk-25.0.5.1-{system}-{cpu}-b635.117.tar.gz"
hashes = Path(__file__).with_name("jbr25.sha512").read_text().splitlines()
expected, = [line.split()[0] for line in hashes if line.split()[1] == archive]
destination = Path(tempfile.mkdtemp(prefix="euthopiar-jbr-", dir=os.environ["RUNNER_TEMP"]))
with tempfile.TemporaryDirectory(dir=destination.parent) as temp:
    package = Path(temp) / archive
    urllib.request.urlretrieve(f"https://cache-redirector.jetbrains.com/intellij-jbr/{archive}", package)
    with package.open("rb") as file:
        if hashlib.file_digest(file, "sha512").hexdigest() != expected:
            raise ValueError("JBR SDK failed SHA-512 verification")
    subprocess.run(["tar", "-xzf", package, "--strip-components=1", "-C", destination], check=True)
subprocess.run([destination / ("bin/java.exe" if system == "windows" else "bin/java"), "-version"], check=True)
with open(os.environ["GITHUB_ENV"], "a", encoding="utf-8") as env:
    print(f"EUTHOPIAR_JBR={destination}", file=env)
