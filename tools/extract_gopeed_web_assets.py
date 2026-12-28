import argparse
from pathlib import Path, PurePosixPath
import struct

parser = argparse.ArgumentParser()
parser.add_argument('binary', type=Path)
parser.add_argument('output', type=Path)
args = parser.parse_args()
image = args.binary.read_bytes()
assert image[:4] == bytes.fromhex('cffaedfe'), 'expected a thin 64-bit Mach-O' 
segments = []
offset = 32
for _ in range(struct.unpack_from('<I', image, 16)[0]):
    cmd, size = struct.unpack_from('<II', image, offset)
    if cmd == 0x19:
        start, _, file_start, count = struct.unpack_from('<QQQQ', image, offset + 24)
        if count:
            segments.append((start, file_start, count))
    offset += size

def address_offset(addr):
    for start, base, count in segments:
        if start <= addr < start + count:
            return addr - start + base
    raise ValueError('address outside the image')

def file_address(offset):
    for start, base, count in segments:
        if base <= offset < base + count:
            return offset - base + start
    raise ValueError('offset outside the image')

def occurrences(blob):
    pos = image.find(blob)
    while pos != -1:
        yield pos
        pos = image.find(blob, pos + 1)

def embed_file(offset):
    name, name_len, content, size, digest = struct.unpack_from('<QQQQ16s', image, offset)
    if name_len < 5 or name_len > 512:
        raise ValueError('invalid asset name length')
    name_start = address_offset(name)
    name = image[name_start:name_start + name_len].decode()
    if not name.startswith('dist/') or '..' in PurePosixPath(name).parts:
        raise ValueError('not a bundled web asset')
    if name.endswith('/'):
        if size != 0 or digest != bytes(16):
            raise ValueError('invalid asset directory')
        return name, b''
    if size:
        content_start = address_offset(content)
        data = image[content_start:content_start + size]
    else:
        data = b''
    if len(data) != size or digest == bytes(16):
        raise ValueError('invalid asset body')
    return name, data

for match in occurrences(b'dist/index.html'):
    needle = struct.pack('<QQ', file_address(match), len(b'dist/index.html'))
    for entry in occurrences(needle):
        try:
            _, index = embed_file(entry)
        except (ValueError, UnicodeDecodeError):
            continue
        if not index.startswith(b'<!DOCTYPE html>'):
            continue
        first = entry
        while True:
            try:
                embed_file(first - 48)
            except (ValueError, UnicodeDecodeError):
                break
            first -= 48
        pointer, count, capacity = struct.unpack_from('<QQQ', image, first - 24)
        assert address_offset(pointer) == first and count == capacity and 0 < count < 4096
        entries = {}
        for _ in range(count):
            name, data = embed_file(first)
            entries[name] = data
            first += 48
        assert 'dist/main.dart.js' in entries and 'dist/flutter_bootstrap.js' in entries
        for name, data in entries.items():
            target = args.output / name
            if name.endswith('/'):
                target.mkdir(parents=True, exist_ok=True)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(data)
        print(f'Verified and extracted {len(entries)} bundled web asset records.')
        raise SystemExit(0)
raise SystemExit('No verified Gopeed web asset table found')
