#!/usr/bin/env python3
"""Update the existing Preview APKs, skipping byte-identical packages on the selected device."""
import argparse
import hashlib
import os
from pathlib import Path
import shlex
import shutil
import subprocess

APK_DIR = Path(__file__).resolve().parents[1] / "app/build/outputs/apk"
APP = "com.singam.lionlibrary.preview"


def checksum(apk):
    digest = hashlib.sha256()
    with apk.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def installed_digest(adb, user, package):
    # adb shell joins its arguments into a remote shell command. Quote the device path.
    try:
        paths = subprocess.check_output(
            [*adb, "shell", "pm", "path", "--user", user, package],
            text=True, timeout=10, stderr=subprocess.DEVNULL,
        ).splitlines()
        if len(paths) != 1 or not paths[0].startswith("package:/"):
            return None
        path = paths[0].removeprefix("package:")
        result = subprocess.check_output(
            [*adb, "shell", "sha256sum", shlex.quote(path)],
            text=True, timeout=15, stderr=subprocess.DEVNULL,
        )
        return result.partition(" ")[0].strip()
    except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
        # Some Android versions restrict reading installed APKs. Allow a normal update.
        return None


def install(apks, aapt, force):
    # Validate the entire pair before any device changes. Normal debug builds share these paths.
    for apk, expected in apks:
        actual = subprocess.check_output([aapt, "dump", "packagename", apk], text=True).strip()
        if actual != expected:
            raise SystemExit(f"Expected {expected} in {apk}, got {actual}. Build Preview first.")

    serial = subprocess.check_output(["adb", "get-serialno"], text=True).strip()
    if not serial or serial == "unknown":
        raise SystemExit("Select a single authorized device with ANDROID_SERIAL.")
    adb = ["adb", "-s", serial]
    user = subprocess.check_output([*adb, "shell", "am", "get-current-user"], text=True).strip()
    if not user.isdecimal():
        raise SystemExit("Cannot determine the current Android user.")

    for apk, package in apks:
        if not force:
            remote = installed_digest(adb, user, package)
            if remote and remote == checksum(apk):
                print(f"Unchanged: {package}")
                continue
        subprocess.run([*adb, "install", "-r", "--user", user, apk], check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tests", action="store_true", help="Also update the test APK")
    parser.add_argument("--force", action="store_true", help="Reinstall even identical APKs")
    args = parser.parse_args()
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    aapt = shutil.which("aapt2")
    if not aapt and sdk:
        aapt = str(Path(sdk) / "build-tools/37.0.0/aapt2")
    if not aapt or not Path(aapt).is_file() or not shutil.which("adb"):
        parser.error("Set ANDROID_HOME or put aapt2 on PATH, and put adb on PATH.")
    targets = [(APK_DIR / "debug/app-debug.apk", APP)]
    if args.tests:
        targets.append((APK_DIR / "androidTest/debug/app-debug-androidTest.apk", APP + ".test"))
    install(targets, aapt, args.force)
