#!/usr/bin/env bash
# Builds the signed release APK into dist/. Signing values come from ~/.xremote-android/signing.env (kept outside the repo).
set -euo pipefail
cd "$(dirname "$0")/.."
env_file="${XREMOTE_SIGNING_ENV:-$HOME/.xremote-android/signing.env}"
[ -f "$env_file" ] || { echo "missing signing env: $env_file" >&2; exit 1; }
set -a; . "$env_file"; set +a
export ANDROID_HOME="${ANDROID_HOME:-/Volumes/XcodeExternal/Android/sdk}"
./gradlew :core:test :app:assembleRelease
version=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
apk=app/build/outputs/apk/release/app-release.apk
apksigner=$(ls -d "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -1)
"$apksigner" verify --print-certs "$apk" | head -3
mkdir -p dist
cp "$apk" "dist/Xremote-$version-android.apk"
(cd dist && shasum -a 256 "Xremote-$version-android.apk" > "Xremote-$version-android.apk.sha256")
echo "dist/Xremote-$version-android.apk"
