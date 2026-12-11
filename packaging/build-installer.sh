#!/usr/bin/env bash
# Builds the Debian package (.deb) of Aether with jpackage (Ubuntu/Debian).
# Requires on the build machine: JDK 25 (with jpackage), Maven 3.9+, dpkg-deb, fakeroot.
# Usage:  packaging/build-installer.sh [--skip-tests] [version]   (default 1.0.0)
#   --skip-tests skips the unit tests (e.g. in CI, where they already ran).
set -euo pipefail

mvn_args=(-q clean package)
if [[ "${1:-}" == "--skip-tests" ]]; then
    mvn_args+=(-DskipTests)
    shift
fi
version="${1:-1.0.0}"
# Same rule as on Windows, so a tag builds on both platforms
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "Ungueltige Version '$version', erwartet z.B. 1.0.0" >&2
    exit 1
fi
cd "$(dirname "$0")/.."

# 1. Tests and JAR
mvn "${mvn_args[@]}"

# 2. Copy runtime dependencies (JavaFX for Linux) next to the JAR
mvn -q dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib
cp target/aether-*.jar target/lib/aether.jar

# 3. Package; bundles the Java runtime, Java does not need to be installed (N-03).
#    JavaFX loads GTK 3 only at runtime, so jpackage does not detect the dependency itself.
mkdir -p target/installer
jpackage \
    --type deb \
    --name Aether \
    --app-version "$version" \
    --vendor redlab \
    --description 'Aether - Privacy first. Always.' \
    --icon src/main/resources/ch/redlab/aether/ui/images/logo.png \
    --input target/lib \
    --main-jar aether.jar \
    --main-class ch.redlab.aether.Launcher \
    --dest target/installer \
    --linux-package-name aether \
    --linux-shortcut \
    --linux-menu-group 'Network' \
    --linux-app-category net \
    --linux-package-deps 'libgtk-3-0t64 | libgtk-3-0'

# 4. Put the firewall script next to the package
cp packaging/firewall-einrichten.sh target/installer/
echo "Fertig: target/installer"
