import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from install_preview import APP, checksum, install


class PreviewInstallerTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        apk = Path(directory.name) / "my app.apk"
        apk.write_bytes(b"preview")
        self.apks = [(apk, APP), (apk, APP + ".test")]
        self.digest = checksum(apk)
        self.preamble = [APP, APP + ".test", "selected", "10"]
        self.path = "package:/data/app/my app/base.apk"
        self.read = self.enterContext(patch("install_preview.subprocess.check_output"))
        self.run = self.enterContext(patch("install_preview.subprocess.run"))

    def test_only_changed_package_is_sent(self):
        self.read.side_effect = [*self.preamble, self.path, self.digest, self.path, "other"]
        install(self.apks, "aapt2", False)
        self.assertEqual(self.read.call_args.args[0][-1], "'/data/app/my app/base.apk'")
        self.run.assert_called_once_with(
            ["adb", "-s", "selected", "install", "-r", "--user", "10", self.apks[1][0]],
            check=True,
        )

    def test_no_reinstall_for_identical_pair(self):
        self.read.side_effect = [*self.preamble, self.path, self.digest, self.path, self.digest]
        install(self.apks, "aapt2", False)
        self.run.assert_not_called()

    def test_missing_unreadable_and_split_packages_fall_back_to_update(self):
        for reply in ("", subprocess.CalledProcessError(1, "pm"), self.path + "\n" + self.path):
            with self.subTest(reply=reply):
                self.run.reset_mock()
                self.read.side_effect = [*self.preamble, reply, self.path, self.digest]
                install(self.apks, "aapt2", False)
                self.run.assert_called_once()

    def test_wrong_test_package_stops_before_installing_the_app(self):
        self.read.side_effect = [APP, "wrong.test"]
        with self.assertRaises(SystemExit):
            install(self.apks, "aapt2", False)
        self.run.assert_not_called()

    def test_force_skips_comparison_and_install_errors_stop_the_pair(self):
        self.read.side_effect = self.preamble
        self.run.side_effect = subprocess.CalledProcessError(1, "adb")
        with self.assertRaises(subprocess.CalledProcessError):
            install(self.apks, "aapt2", True)
        self.run.assert_called_once()
