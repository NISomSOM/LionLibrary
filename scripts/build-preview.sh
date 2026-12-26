#!/usr/bin/env bash
# A debug-only Preview APK. Pass :app:assembleDebugAndroidTest when running device tests.
set -euo pipefail
cd "$(dirname "$0")/.."
exec bash ./gradlew --console=plain -PlionPreview=true :app:assembleDebug "$@"
