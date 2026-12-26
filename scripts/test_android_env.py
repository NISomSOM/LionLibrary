"""Tests use an isolated HOME and never start the real SDK or an ADB server."""
from pathlib import Path
import subprocess
import tempfile
import unittest


class AndroidEnvTest(unittest.TestCase):
    script = Path(__file__).with_name("android-env.sh").resolve()

    def setUp(self):
        tmp = tempfile.TemporaryDirectory(prefix="android home ")
        self.addCleanup(tmp.cleanup)
        self.home = Path(tmp.name)
        self.env = {"HOME": tmp.name, "PATH": "/usr/bin:/bin"}

    def tool(self, relative):
        path = self.home / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text('#!/bin/sh\nprintf "%s\\n" "$@"\nexit 23\n')
        path.chmod(0o755)
        return path

    def report(self):
        output = subprocess.check_output([self.script], env=self.env, text=True)
        return dict(line.split("=", 1) for line in output.splitlines())

    def test_explicit_roots_win_and_command_gets_exact_arguments(self):
        self.tool(".cache/lionlibrary-android/sdk/platform-tools/adb")
        adb = self.tool("selected sdk/platform-tools/adb")
        java = self.tool("selected jdk/bin/java")
        self.env.update(ANDROID_HOME=str(adb.parents[1]), JAVA_HOME=str(java.parents[1]))
        self.assertEqual(self.report()["adb"], str(adb))
        self.assertEqual(self.report()["java"], str(java))
        result = subprocess.run(
            [self.script, "adb", "one argument", "*.apk"], env=self.env, capture_output=True, text=True
        )
        self.assertEqual(result.stdout.splitlines(), ["one argument", "*.apk"])
        self.assertEqual(result.returncode, 23)

    def test_cache_and_conventional_sdk(self):
        cached = self.tool(".cache/lionlibrary-android/sdk/platform-tools/adb")
        java = self.tool(".cache/lionlibrary-android/jdk21/bin/java")
        self.assertEqual(self.report()["adb"], str(cached))
        self.assertEqual(self.report()["java"], str(java))
        sdk = self.tool("Android/Sdk/platform-tools/adb")
        self.assertEqual(self.report()["adb"], str(sdk))
        self.env["ANDROID_SDK_ROOT"] = str(cached.parents[1])
        self.assertEqual(self.report()["adb"], str(cached))

    def test_missing_roots_leave_path_available(self):
        self.assertEqual(self.report()["ANDROID_HOME"], "unset")
        self.assertEqual(self.report()["JAVA_HOME"], "unset")
        adb = self.tool("bin/adb")
        self.env["PATH"] = str(adb.parent) + ":" + self.env["PATH"]
        self.assertEqual(self.report()["adb"], str(adb))
