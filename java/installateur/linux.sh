#!/bin/sh
# Fabrique l'installateur Linux (.deb) de PharmaSign dans target/installateur/.
# Java et JavaFX sont inclus : rien d'autre à installer chez l'utilisateur.
# Il faut : JDK 25, dpkg-deb et fakeroot (Ubuntu, Debian).
set -e
cd "$(dirname "$0")/.."
VERSION=0.1.0
T=target/installateur

./mvnw -q clean package -DskipTests
./mvnw -q dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory="$T/dependances"

# JavaFX part dans le Java inclus ; l'application et Jackson restent à côté.
mkdir -p "$T/javafx" "$T/app"
mv "$T"/dependances/javafx-*-linux*.jar "$T/javafx/"
rm -f "$T"/dependances/javafx-*.jar
mv "$T"/dependances/*.jar "$T/app/"
cp target/pharmasign-*.jar "$T/app/pharmasign.jar"

jpackage --type deb --dest "$T" \
  --name PharmaSign --app-version "$VERSION" --vendor "Équipe PharmaSign" \
  --description "Création et animation de motifs LED pour enseignes de pharmacie" \
  --input "$T/app" --main-jar pharmasign.jar --main-class com.ledmatrix.Launcher \
  --module-path "$T/javafx" --add-modules javafx.controls,java.logging,java.sql,java.desktop,jdk.jfr,jdk.unsupported \
  --jlink-options "--strip-debug --no-header-files --no-man-pages" \
  --java-options "--enable-native-access=javafx.graphics" \
  --icon src/main/resources/com/ledmatrix/presentation/icons/icone-512.png \
  --resource-dir installateur/linux --linux-package-name pharmasign --linux-shortcut \
  --linux-package-deps libgtk-3-0 --linux-menu-group Graphics --linux-app-category graphics
ls -lh "$T"/*.deb
