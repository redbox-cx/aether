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
   Options: `-Typ msi` or `-Typ app-image` (no WiX needed), `-Version 1.2.0`.
2. **Install**: run `Aether-1.0.0.exe` (per-user install, no admin rights needed; creates a start menu entry and a desktop shortcut).
3. **Firewall** (once per computer): open PowerShell **as administrator** and run
   ```
   powershell -ExecutionPolicy Bypass -File firewall-einrichten.ps1
   ```
   This allows UDP 47800 (device discovery) and TCP 47801 (transfer) inbound, for the profile "Private" only.
4. **Network profile**: the network must be set to **Private** (Settings → Network & Internet → Wi-Fi/Ethernet → network properties → "Private network").
   On a "Public" network the rules do not apply and devices will not find each other.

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
