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
    def check_boundary(self, layer, cases, message):
        with tempfile.TemporaryDirectory() as repo:
            script = Path(repo, 'scripts/check_android_patterns.py')
            script.parent.mkdir()
            shutil.copyfile(Path(__file__).with_name(script.name), script)
            source = Path(repo, 'app/src/main/java/com/singam/lionlibrary', layer, 'Example.kt')
            source.parent.mkdir(parents=True)
            for line, valid in cases:
                with self.subTest(line=line):
                    source.write_text(line + '\n')
                    result = subprocess.run([sys.executable, script], capture_output=True, text=True)
                    self.assertEqual(result.returncode, 0 if valid else 1, result.stderr)
                    if not valid:
                        self.assertIn(message, result.stdout)

    def test_data_boundary_rejects_imports_and_fully_qualified_names(self):
        self.check_boundary('data', [
            ('import com.singam.lionlibrary.domain.model.MediaType', True),
            ('import com.singam.lionlibrary.presentation.library.LibraryAction', False),
            ('val action = com.singam.lionlibrary.presentation.library.LibraryAction.Reset', False),
        ], 'data must not depend on presentation')

    def test_domain_accepts_keep_metadata_but_rejects_android_runtime_dependencies(self):
        self.check_boundary('domain', [
            ('import androidx.annotation.Keep', True),
            ('import android.net.Uri', False),
            ('import androidx.core.net.toUri', False),
            ('import androidx.annotation.KeepOther', False),
        ], 'domain must remain independent')

    def test_release_requires_matching_elf_class_and_machine_even_if_aligned(self):
        data = bytearray(120)
        data[:6] = b'\x7fELF\x02\x01'
        struct.pack_into('<Q', data, 32, 64)
        struct.pack_into('<HH', data, 54, 56, 1)
        struct.pack_into('<I', data, 64, 1)
        struct.pack_into('<Q', data, 112, 16384)
        for abi, machine, other in [('arm64-v8a', 183, 62), ('x86_64', 62, 183)]:
            struct.pack_into('<H', data, 18, machine)
            self.assertEqual(load_alignments(data, abi), [16384])
            for index, value in [(4, 1), (5, 2), (18, other)]:
                invalid = data.copy()
                invalid[index] = value
                with self.subTest(abi=abi, index=index), self.assertRaises(AssertionError):
                    load_alignments(invalid, abi)
