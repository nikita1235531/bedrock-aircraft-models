"""Extend FleetPaint's 80 texels/block plan projection to unpainted exterior faces."""
import gzip
import io
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / 'resources/assets/flightblocks/aircraft'
VERTEX = struct.Struct('>9f')


def paint(name, face):
    # Keep the cockpit, trim, the inside of the brakes and their hinge edges.
    tint = int(face[0][8])
    if name.startswith(('gear_lip_', 'move_fb_door_')):
        return 0xe2e4e6
    if name == 'pilot_shell_body' and tint == 0xcecfd0:
        return 0xe2e4e6  # Same underside shading as the adjacent intake.
    if name.startswith('move_fb_canard_') and tint in (0xa7a8aa, 0x73767a):
        return 0xffffff if tint == 0xa7a8aa else 0xc3c6c9
    if name.startswith('move_fb_brake_lower_') and sum(v[6] for v in face) < -3.4:
        return 0xe2e4e6
    return None


def project(model):
    path = ROOT / (model + '.mesh')
    data = bytearray(gzip.decompress(path.read_bytes()))
    stream = io.BytesIO(data)
    updated = 0
    for _ in range(int.from_bytes(stream.read(4), 'big')):
        name = stream.read(int.from_bytes(stream.read(2), 'big')).decode()
        stream.read(int.from_bytes(stream.read(2), 'big'))
        material, count = struct.unpack('>12xii', stream.read(20))
        start = stream.tell()
        stream.seek(count * VERTEX.size, 1)
        if model == 'su_24m' and name.startswith('gear_rim_'):
            # Both wheel well walls share a neutral metal finish.
            for pos in range(start, stream.tell(), VERTEX.size):
                if struct.unpack_from('>f', data, pos + 32)[0] != 0x82919c:
                    struct.pack_into('>f', data, pos + 32, 0x82919c)
                    updated += 1
            continue
        if material:
            continue
        for offset in range(start, stream.tell(), 4 * VERTEX.size):
            face = [VERTEX.unpack_from(data, offset + i * VERTEX.size) for i in range(4)]
            if not all(v[3] > .94 and v[4] > .93 for v in face):
                continue  # Only the solid white swatch in the decal margin.
            tint = paint(name, face)
            if tint is None:
                continue
            for i, vertex in enumerate(face):
                x, _, z = vertex[:3]
                u, v = 1000 + z * 80, 720 + x * 80
                assert 0 < u < 1856 and 0 < v < 2048
                pos = offset + i * VERTEX.size
                struct.pack_into('>ff', data, pos + 12, u / 2048, v / 2048)
                struct.pack_into('>f', data, pos + 32, tint)
            updated += 1
    assert stream.tell() == len(data)
    if updated:
        path.write_bytes(gzip.compress(data, mtime=0))
    print(model, updated, 'updates')


if __name__ == '__main__':
    for model in ('su_24m', 'rafale_c'):
        project(model)
