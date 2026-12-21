#!/usr/bin/env bash
# Runs the debug-only verification: core unit tests plus a debug APK build. Extra arguments go to the build tool.
set -euo pipefail
cd "$(dirname "$0")/.."
export ANDROID_HOME="${ANDROID_HOME:-/Volumes/XcodeExternal/Android/sdk}"
if [ "$#" -gt 0 ]; then ./gradlew "$@"; else ./gradlew :core:test :app:assembleDebug; fi
