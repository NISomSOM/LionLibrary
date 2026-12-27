"""Exercise CI checks against both passing and deliberately invalid inputs."""
from pathlib import Path
import shutil
import struct
import subprocess
import sys
import tempfile
import unittest

from verify_release_apk import load_alignments


class VerificationTest(unittest.TestCase):
    def test_data_boundary_rejects_imports_and_fully_qualified_names(self):
        with tempfile.TemporaryDirectory() as repo:
            script = Path(repo, 'scripts/check_android_patterns.py')
            script.parent.mkdir()
            shutil.copyfile(Path(__file__).with_name(script.name), script)
            source = Path(repo, 'app/src/main/java/com/singam/lionlibrary/data/Example.kt')
            source.parent.mkdir(parents=True)
            for line, valid in [
                ('import com.singam.lionlibrary.domain.model.MediaType', True),
                ('import com.singam.lionlibrary.presentation.library.LibraryAction', False),
                ('val action = com.singam.lionlibrary.presentation.library.LibraryAction.Reset', False),
            ]:
                with self.subTest(line=line):
                    source.write_text(line)
                    result = subprocess.run([sys.executable, script], capture_output=True, text=True)
                    self.assertEqual(result.returncode, 0 if valid else 1, result.stderr)
                    if not valid:
                        self.assertIn('data must not depend on presentation', result.stdout)

    def test_arm64_requires_class_and_machine_even_when_load_segment_is_aligned(self):
        data = bytearray(120)
        data[:6] = b'\x7fELF\x02\x01'
        struct.pack_into('<H', data, 18, 183)
        struct.pack_into('<Q', data, 32, 64)
        struct.pack_into('<HH', data, 54, 56, 1)
        struct.pack_into('<I', data, 64, 1)
        struct.pack_into('<Q', data, 112, 16384)
        self.assertEqual(load_alignments(data), [16384])
        for index, value in [(4, 1), (5, 2), (18, 62)]:
            invalid = data.copy()
            invalid[index] = value
            with self.subTest(index=index), self.assertRaises(AssertionError):
                load_alignments(invalid)
