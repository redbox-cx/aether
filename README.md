# Aether

*Privacy first. Always.*

Secure file transfer between two devices on the local network (Java/JavaFX).
Module 306 / 183 – Team redlab.

## Requirements

- JDK 25
- Maven 3.9+

## Run

```
mvn javafx:run
```

Tests: `mvn test`

## Installation (Windows)

The installer ships its own Java runtime, Java does not need to be installed.

1. **Build the installer** (build machine with JDK 25, Maven 3.9+ and WiX Toolset), in the repository folder:
   ```
   powershell -ExecutionPolicy Bypass -File packaging\build-installer.ps1
   ```
   Result: `target\installer\Aether-1.0.0.exe` plus `firewall-einrichten.ps1`.
   Options: `-Typ msi` or `-Typ app-image` (no WiX needed), `-Version 1.2.0`, `-SkipTests`.
2. **Install**: run `Aether-1.0.0.exe` (per-user install, no admin rights needed; creates a start menu entry and a desktop shortcut).
3. **Firewall** (once per computer): open PowerShell **as administrator** and run
   ```
   powershell -ExecutionPolicy Bypass -File firewall-einrichten.ps1
   ```
   This allows UDP 47800 (device discovery) and TCP 47801 (transfer) inbound, for the profile "Private" only.
4. **Network profile**: the network must be set to **Private** (Settings → Network & Internet → Wi-Fi/Ethernet → network properties → "Private network").
   On a "Public" network the rules do not apply and devices will not find each other.

## Installation (Linux)

Debian package for Ubuntu/Debian (amd64). It ships its own Java runtime, Java does not need to be installed.

1. **Build the package** (build machine with JDK 25, Maven 3.9+, `dpkg-deb` and `fakeroot`, i.e. Ubuntu/Debian), in the repository folder:
   ```
   packaging/build-installer.sh                      # version 1.0.0
   packaging/build-installer.sh 1.2.0                # other version
   packaging/build-installer.sh --skip-tests 1.2.0   # without unit tests
   ```
   Result: `target/installer/aether_1.0.0_amd64.deb` plus `firewall-einrichten.sh`.
2. **Install**:
   ```
   sudo apt install ./aether_1.0.0_amd64.deb
   ```
   Installs to `/opt/aether`, adds a menu entry "Aether" (category Network) and pulls in GTK 3 if missing.
   Start from the menu or with `/opt/aether/bin/Aether`. Remove with `sudo apt remove aether`.
   On a system without a desktop (no `/usr/share/desktop-directories`) the menu entry cannot be created and the installation fails.
3. **Firewall** (once per computer, only if `ufw` is used):
   ```
   sudo ./firewall-einrichten.sh                  # all private networks
   sudo ./firewall-einrichten.sh 192.168.1.0/24   # only this network
   ```
   This allows UDP 47800 (device discovery) and TCP 47801 (transfer) inbound, only from the LAN.
   If ufw is inactive the rules are saved but only take effect after `sudo ufw enable`.

## Releases

Releases are built by GitHub Actions (`.github/workflows/release.yml`):

1. Tag a commit on `main` and push the tag:
   ```
   git tag v1.0.0
   git push origin v1.0.0
   ```
2. The workflow checks the version, runs `mvn test` and builds the packages: `Aether-1.0.0.exe` on `windows-latest` (WiX is installed if missing) and `aether_1.0.0_amd64.deb` on `ubuntu-latest`, both with JDK 25 (Temurin).
3. If both builds succeed, a GitHub release `v1.0.0` is created with the `.exe`, the `.deb`, `firewall-einrichten.ps1` and `firewall-einrichten.sh` attached.

**Versions:** the version comes from the tag without the `v` and must have the form `X.Y.Z` with numbers only (`v1.2.0`, not `v1.2.0-rc1` or `v1.2`).
jpackage on Windows does not accept other versions; the workflow stops at the start with an error, the build scripts check the same rule.

**Test run:** a tag push also starts the workflow when the tagged commit is only on a branch. To test the workflow before merging, push a test tag (e.g. `v0.9.0`), check the release and delete it afterwards (`gh release delete v0.9.0 --cleanup-tag`).
Once the workflow is on `main`, *Actions → Release → Run workflow* builds the packages without creating a release.

## Structure

| Package    | Purpose                                            |
|------------|----------------------------------------------------|
| `ui`       | JavaFX user interface (FXML + controllers)         |
| `core`     | Application logic, transfer flow                   |
| `protocol` | Aether Transfer Protocol (ATP v1)                  |
| `crypto`   | X25519, AES-256-GCM, security code                 |
| `network`  | UDP device discovery (47800), TCP transfer (47801) |
| `model`    | Device, Transfer, FileInfo, Chunk, SessionKey      |

## Workflow

- `main` is protected, changes go through pull requests.
- One branch per task from the project plan, e.g. `feature/f01-discovery`, `feature/f06-protocol`, `feature/f02-f03-send-ui`.
- Keep pull requests small and merge often.
- Shared files (`pom.xml`, `AetherApp`, `main-view.fxml`) only after agreeing in the team.
- The UI only talks to `core.AetherBackend`. The app uses `core.NetworkBackend`; to work on the UI without a network, start it with `-Daether.demo=true` (uses `core.DemoBackend`).
