"""Check the ABI-specific release APKs without installing it or handling signing secrets."""
from pathlib import Path
import hashlib
import json
import struct
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]


ELF_MACHINES = {'arm64-v8a': 183, 'x86_64': 62}


def load_alignments(data, abi):
    assert data[:6] == b'\x7fELF\x02\x01', 'Expected little-endian ELF64'
    assert struct.unpack_from('<H', data, 18)[0] == ELF_MACHINES[abi], f'Expected {abi} ELF'
    offset = struct.unpack_from('<Q', data, 32)[0]
    size, count = struct.unpack_from('<HH', data, 54)
    return [struct.unpack_from('<Q', data, start + 48)[0]
            for start in range(offset, offset + size * count, size)
            if struct.unpack_from('<I', data, start)[0] == 1]


def verify_apk(apk, expected_abi):
    assert apk.is_file(), f'Build assembleRelease first: {apk}'

    native = []
    with zipfile.ZipFile(apk) as archive, apk.open('rb') as raw:
        for item in archive.infolist():
            if not item.filename.startswith('lib/') or not item.filename.endswith('.so'):
                continue
            abi = item.filename.split('/')[1]
            assert abi in ELF_MACHINES, f'Unsupported release ABI: {abi}'
            if expected_abi is None:
                expected_abi = abi
            assert abi == expected_abi, f'Expected {expected_abi}, got {item.filename}'
            alignments = load_alignments(archive.read(item), abi)
            assert alignments and min(alignments) >= 16384, item.filename
            raw.seek(item.header_offset + 26)
            name_size, extra_size = struct.unpack('<HH', raw.read(4))
            data_offset = item.header_offset + 30 + name_size + extra_size
            assert item.compress_type == zipfile.ZIP_STORED, f'Unexpected compressed native library: {item.filename}'
            assert data_offset % 16384 == 0, f'Native ZIP offset is not 16 KB aligned: {item.filename}'
            native.append(dict(name=item.filename, elf_alignment=min(alignments), zip_offset=data_offset))
        assets = set(archive.namelist())
        for library in ('libffmpegJNI.so', 'libvlc.so', 'libvlcjni.so'):
            assert f'lib/{expected_abi}/{library}' in assets, f'Missing decoder: {library}'
        for name in [
            'THIRD_PARTY_NOTICES.md', 'licenses/Apache-2.0.txt', 'licenses/LGPL-2.1.txt',
            'licenses/Inter-OFL.txt', 'licenses/Arimo-OFL.txt', 'licenses/Roboto-OFL.txt',
        ]:
            assert 'assets/' + name in assets, f'Missing notice: {name}'

    with apk.open('rb') as source:
        digest = hashlib.file_digest(source, 'sha256').hexdigest()
    print(f'PASS {expected_abi} release APK: {len(native)} native libraries, ELF + ZIP 16 KB alignment, notices included')
    print(f'SHA-256 {digest}')
    return dict(abi=expected_abi, apk=str(apk), sha256=digest, bytes=apk.stat().st_size,
                native_libraries=native, verification='ELF/ZIP alignment and packaged notices; does not verify production signing')


if __name__ == '__main__':
    if len(sys.argv) > 1:
        reports = [verify_apk(Path(path), None) for path in sys.argv[1:]]
    else:
        directory = ROOT / 'app/build/outputs/apk/release'
        reports = [verify_apk(directory / f'app-{abi}-release-unsigned.apk', abi) for abi in ELF_MACHINES]
    output = ROOT / 'build/release-apk-verification.json'
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(reports, indent=2) + '\n', encoding='utf-8')
