#!/usr/bin/env bash
# Erstellt das Debian-Paket (.deb) von Aether mit jpackage (Ubuntu/Debian).
# Voraussetzungen auf dem Build-Rechner: JDK 25 (mit jpackage), Maven 3.9+, dpkg-deb, fakeroot.
# Aufruf:  packaging/build-installer.sh [Version]   (Standard 1.0.0)
set -euo pipefail

version="${1:-1.0.0}"
cd "$(dirname "$0")/.."

# 1. Tests und JAR
mvn -q clean package

# 2. Laufzeit-Abhaengigkeiten (JavaFX fuer Linux) neben das JAR kopieren
mvn -q dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib
cp target/aether-*.jar target/lib/aether.jar

# 3. Paket; die Java-Laufzeit wird mitgeliefert, Java muss nicht installiert sein (N-03).
#    JavaFX laedt GTK 3 erst zur Laufzeit, jpackage erkennt die Abhaengigkeit nicht selbst.
mkdir -p target/installer
jpackage \
    --type deb \
    --name Aether \
    --app-version "$version" \
    --vendor redlab \
    --description 'Aether - Privacy first. Always.' \
    --input target/lib \
    --main-jar aether.jar \
    --main-class ch.redlab.aether.Launcher \
    --dest target/installer \
    --linux-package-name aether \
    --linux-shortcut \
    --linux-menu-group 'Network' \
    --linux-app-category net \
    --linux-package-deps 'libgtk-3-0t64 | libgtk-3-0'

# 4. Firewall-Skript neben das Paket legen
cp packaging/firewall-einrichten.sh target/installer/
echo "Fertig: target/installer"
