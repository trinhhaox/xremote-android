#!/usr/bin/env bash
# Copies the build wrapper from the xdesk Android project (same tool version, known to build on this machine).
set -euo pipefail
SRC=/Users/trinhhao/Antigravity/xdesk/android
DST="$(cd "$(dirname "$0")/.." && pwd)"
mkdir -p "$DST/gradle/wrapper"
cp "$SRC/gradlew" "$SRC/gradlew.bat" "$DST/"
cp "$SRC/gradle/wrapper/gradle-wrapper.jar" "$SRC/gradle/wrapper/gradle-wrapper.properties" "$DST/gradle/wrapper/"
chmod +x "$DST/gradlew"
