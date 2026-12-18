# Linux Secret Service regression check

Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.

Run this against the staged Linux application to check the actual credential adapter. The probe creates two random test entries inside a new home in a disposable container. It exercises secret-tool, dbus-daemon and GNOME Keyring. No host D-Bus socket, keyring or profile is mounted. The test covers opening, saving, reopening, the marker permissions and store isolation. It does not exercise a login prompt, an expired session or KWallet.

Use a Linux account with UID 1000, Docker, a Linux JDK 21 and the extracted AppImage for this CPU. Set `APP` to the absolute path ending in `squashfs-root/opt/Euthopiar/lib/app` and `JAVA_HOME` to the JDK path. Save the following as `Probe.java` in an empty temporary directory. Only this temporary directory and the two runtime directories are needed.

```java
import com.euthopiar.desktop.*;
import java.nio.file.*;
import java.util.*;
public class Probe {
    public static void main(String[] args) throws Exception {
        Path config = Files.createTempDirectory("vault");
        Vault v = Objects.requireNonNull(VaultKt.systemVault(Platform.Linux, config));
        String data = "{\"session\":\""+UUID.randomUUID()+"\"}";
        v.save(data);
        Vault reopened = Objects.requireNonNull(VaultKt.systemVault(Platform.Linux,config));
        if (!reopened.get().equals(data)) throw new AssertionError("Did not recover a saved session");
        if (Files.exists(config.resolve("preferences.enc"))) throw new AssertionError("Unexpected fallback");
        Path marker = config.resolve("keyring.id");
        if (Files.size(marker)!=24 || !java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(marker)).equals("rw-------")) throw new AssertionError("marker");
        Path other = Files.createTempDirectory("vault2");
        Vault second = Objects.requireNonNull(VaultKt.systemVault(Platform.Linux,other));
        if (!second.get().equals("{}") || !reopened.get().equals(data)) throw new AssertionError("Isolation");
        System.out.println("PASS private GNOME Keyring round trip, reopen, isolated stores and marker permissions");
    }
}
```

Save the following as `launch` in the same directory. The generated password stays in the pipeline.

```bash
set -euo pipefail
export XDG_RUNTIME_DIR=$(mktemp -d)
export XDG_DATA_HOME=$(mktemp -d)
export XDG_CONFIG_HOME=$(mktemp -d)
head -c 24 /dev/urandom | base64 | gnome-keyring-daemon --unlock --components=secrets
/jdk/bin/java -cp '/app/*:/probe' Probe
```

Run these commands from the temporary directory. The development environment also used a read-only CA bundle, proxy variables and the HTTPS Debian mirror in this container.

```bash
test "$(id -u)" = 1000
"$JAVA_HOME/bin/javac" -proc:none -cp "$APP/*" Probe.java
docker run --rm -v "$JAVA_HOME:/jdk:ro" -v "$APP:/app:ro" -v "$PWD:/probe:ro" \
  debian:12-slim bash -euc '
    apt-get -o APT::Update::Error-Mode=any update
    DEBIAN_FRONTEND=noninteractive apt-get install --no-install-recommends -y dbus-daemon gnome-keyring libsecret-tools
    useradd -m -u 1000 qa
    runuser -u qa -- dbus-run-session -- bash /probe/launch'
```

The December 18 run used dbus-daemon 1.14.10, libsecret-tools 0.20.5 and GNOME Keyring 42.1 on Debian 12 x64. It printed `PASS private GNOME Keyring round trip, reopen, isolated stores and marker permissions`.
