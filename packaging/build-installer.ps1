# Erstellt das Windows-Installationspaket von Aether mit jpackage (Einfuehrung I, TC08).
# Voraussetzungen auf dem Build-Rechner: JDK 25 (mit jpackage), Maven 3.9+, WiX Toolset (fuer -Typ exe/msi).
# Aufruf im Repository-Ordner:  powershell -ExecutionPolicy Bypass -File packaging\build-installer.ps1
param(
    [ValidateSet('exe', 'msi', 'app-image')]
    [string]$Typ = 'exe',
    [string]$Version = '1.0.0'
)
$ErrorActionPreference = 'Stop'

# 1. Tests und JAR
mvn -q clean package
if ($LASTEXITCODE -ne 0) { throw 'mvn package fehlgeschlagen' }

# 2. Laufzeit-Abhaengigkeiten (JavaFX fuer Windows) neben das JAR kopieren
mvn -q dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib
if ($LASTEXITCODE -ne 0) { throw 'copy-dependencies fehlgeschlagen' }
Copy-Item "target/aether-*.jar" "target/lib/aether.jar"

# 3. Installationspaket; die Java-Laufzeit wird mitgeliefert, Java muss nicht installiert sein (N-03, E3)
New-Item -ItemType Directory -Force -Path "target/installer" | Out-Null
$argumente = @(
    '--type', $Typ,
    '--name', 'Aether',
    '--app-version', $Version,
    '--vendor', 'redlab',
    '--description', 'Aether - Privacy first. Always.',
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

# 4. Firewall-Skript neben das Paket legen
Copy-Item "packaging/firewall-einrichten.ps1" "target/installer/"
Write-Host "Fertig: target/installer"
