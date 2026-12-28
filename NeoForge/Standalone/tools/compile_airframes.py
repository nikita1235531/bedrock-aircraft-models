"""Compile the Bedrock poly_mesh sources into Flight Blocks' runtime cache. Python 3.10+."""
from pathlib import Path
import gzip, json, math, struct, sys

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'resources/assets/flightblocks'


def string(s):
    data = s.encode()
    return struct.pack('>H', len(data)) + data


def coords(point):
    x, y, z = point
    return -x/16, y/16, z/16


def compile_model(path):
    model = json.loads(path.read_text())['minecraft:geometry'][0]
    meta = json.loads(path.with_suffix('').with_suffix('.materials.json').read_text())
    bones = model['bones']
    names = {b['name'] for b in bones}
    assert len(names) == len(bones) <= 512
    data = bytearray(struct.pack('>i', len(bones)))
    for bone in bones:
        name, parent = bone['name'], bone.get('parent', '')
        assert not parent or parent in names, (name, parent)
        mat, colors = meta.get(name, [0, []])
        mesh = bone.get('poly_mesh', {})
        faces = mesh.get('polys', [])
        assert 4*len(faces) <= 500000 and (not faces or mesh['normalized_uvs'])
        data += string(name) + string(parent)
        data += struct.pack('>3fii', *coords(bone['pivot']), mat, 4*len(faces))
        for index, face in enumerate(faces):
            assert len(face) in (3, 4)
            for corner, (pi, ni, ui) in enumerate(face + face[-1:]*(4-len(face))):
                offset = 4*index + corner
                tint = colors[offset] if offset < len(colors) else 0xffffff
                assert min(pi, ni, ui) >= 0
                x, y, z = coords(mesh['positions'][pi])
                nx, ny, nz = mesh['normals'][ni]
                u, v = mesh['uvs'][ui]
                vertex = (x,y,z,u,1-v,-nx,ny,nz,tint)
                assert all(map(math.isfinite, vertex))
                data += struct.pack('>9f', *vertex)
    kind, stem = path.parent.name, path.name.removesuffix('.geo.json')
    target = ASSETS / kind / (stem + '.mesh')
    if '--check' in sys.argv:
        assert gzip.decompress(target.read_bytes()) == data, target
    else:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(gzip.compress(data, compresslevel=9, mtime=0))
    return len(bones)


if __name__ == '__main__':
    files = sorted((ROOT/'airframes').glob('*/*.geo.json'))
    assert files
    print(len(files), 'models,', sum(map(compile_model, files)), 'bones')
