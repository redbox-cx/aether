# Builds the Windows installer of Aether with jpackage (Einfuehrung I, TC08).
# Requires on the build machine: JDK 25 (with jpackage), Maven 3.9+, WiX Toolset (for -Typ exe/msi).
# Run in the repository folder:  powershell -ExecutionPolicy Bypass -File packaging\build-installer.ps1
# -SkipTests skips the unit tests (e.g. in CI, where they already ran).
param(
    [ValidateSet('exe', 'msi', 'app-image')]
    [string]$Typ = 'exe',
    # jpackage on Windows only accepts numeric versions
    [ValidatePattern('^\d+\.\d+\.\d+$')]
    [string]$Version = '1.0.0',
    [switch]$SkipTests
)
$ErrorActionPreference = 'Stop'

# 1. Tests and JAR
$mvnArgs = @('-q', 'clean', 'package')
if ($SkipTests) { $mvnArgs += '-DskipTests' }
mvn @mvnArgs
if ($LASTEXITCODE -ne 0) { throw 'mvn package fehlgeschlagen' }

# 2. Copy runtime dependencies (JavaFX for Windows) next to the JAR
mvn -q dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib
if ($LASTEXITCODE -ne 0) { throw 'copy-dependencies fehlgeschlagen' }
Copy-Item "target/aether-*.jar" "target/lib/aether.jar"

# 3. Installer; bundles the Java runtime, Java does not need to be installed (N-03, E3)
New-Item -ItemType Directory -Force -Path "target/installer" | Out-Null
$argumente = @(
    '--type', $Typ,
    '--name', 'Aether',
    '--app-version', $Version,
    '--vendor', 'redlab',
    '--description', 'Aether - Privacy first. Always.',
    '--icon', 'packaging/aether.ico',
    '--input', 'target/lib',
    '--main-jar', 'aether.jar',
    '--main-class', 'ch.redlab.aether.Launcher',
    '--dest', 'target/installer'
)
if ($Typ -ne 'app-image') {
    $argumente += @('--win-menu', '--win-shortcut', '--win-dir-chooser', '--win-per-user-install')
}
jpackage @argumente
if ($LASTEXITCODE -ne 0) { throw 'jpackage fehlgeschlagen' }

# 4. Put the firewall script next to the installer
Copy-Item "packaging/firewall-einrichten.ps1" "target/installer/"
Write-Host "Fertig: target/installer"
