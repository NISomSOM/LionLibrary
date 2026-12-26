"""Host checks for workflow selection and the local test launcher."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from unittest.mock import patch

from ci_scope import needs_android


class ScopeTest(unittest.TestCase):
    @patch("ci_scope.subprocess.check_output")
    def test_only_known_host_paths_are_fast(self, git):
        for diff, expected in (
            (b"README.md\0scripts/check-local.sh\0", False),
            (b"docs/a b.md\0Screenshots/a\nb.png\0", False),
            (b"scripts/android-env.sh\0scripts/test_android_env.py\0", False),
            (b"app/src/main/a.kt\0README.md\0", True),
            (b"scripts/verify_schema_upgrades.py\0", True),
            (b".github/workflows/android.yml\0", True),
            (b"scripts/ci_scope.py\0", True),
            (b"unknown\0", True),
            (b"", True),
        ):
            with self.subTest(diff=diff):
                git.side_effect = [b"base head\n", diff]
                self.assertEqual(needs_android("base", "head"), expected)

    @patch("ci_scope.subprocess.check_output")
    def test_uncertain_history_runs_everything(self, git):
        self.assertTrue(needs_android("", "head"))
        git.return_value = b"different head"
        self.assertTrue(needs_android("base", "head"))
        git.side_effect = subprocess.CalledProcessError(1, "git")
        self.assertTrue(needs_android("base", "head"))


class LocalTestLauncherTest(unittest.TestCase):
    def test_passes_filters_and_exit_status_through_to_gradle(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "scripts").mkdir()
            script = root / "scripts/check-local.sh"
            shutil.copy(Path(__file__).with_name(script.name), script)
            (root / "gradlew").write_text('printf "%s\\n" "$JAVA_TOOL_OPTIONS" "$@"\nexit 17\n')
            result = subprocess.run(
                ["bash", script, "--tests", "*a test*"], cwd=root / "scripts",
                env={**os.environ, "JAVA_TOOL_OPTIONS": "-Dkeep=true"},
                text=True, capture_output=True,
            )
            self.assertEqual(result.returncode, 17)
            args = result.stdout.splitlines()
            self.assertIn("-Dkeep=true", args[0])
            self.assertIn("--max-workers=2", args)
            self.assertEqual(args[-3:], [":app:testDebugUnitTest", "--tests", "*a test*"])
