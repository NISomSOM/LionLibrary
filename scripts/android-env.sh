#!/usr/bin/env bash
# Print Android tool locations or run a command with the local build environment.
set -eu
cache="$HOME/.cache/lionlibrary-android"
if [[ -z ${ANDROID_HOME:-} ]]; then
    for sdk in "${ANDROID_SDK_ROOT:-}" "$HOME/Android/Sdk" "$HOME/Library/Android/sdk" "$cache/sdk"; do
        if [[ -n $sdk && -x "$sdk/platform-tools/adb" ]]; then
            export ANDROID_HOME="$sdk"
            break
        fi
    done
fi
if [[ -z ${JAVA_HOME:-} && -x "$cache/jdk21/bin/java" ]]; then
    export JAVA_HOME="$cache/jdk21"
fi
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}${ANDROID_HOME:+$ANDROID_HOME/platform-tools:}$PATH"
if ! command -v gh >/dev/null && [[ -x "$HOME/.cache/lionlibrary-github-cli/usr/bin/gh" ]]; then
    export PATH="$PATH:$HOME/.cache/lionlibrary-github-cli/usr/bin"
fi
if (( $# )); then
    exec "$@"
fi
printf 'ANDROID_HOME=%s\nJAVA_HOME=%s\n' "${ANDROID_HOME:-unset}" "${JAVA_HOME:-unset}"
for tool in java adb gh; do
    printf '%s=%s\n' "$tool" "$(command -v "$tool" || echo missing)"
done
