"""Fix the Su-34 skin in place. Keep the serial decals."""
from pathlib import Path
import gzip
import struct
import io
import numpy as np

mesh = Path('resources/assets/flightblocks/aircraft/su_34.mesh')
data = bytearray(gzip.decompress(mesh.read_bytes()))
stream = io.BytesIO(data)


def string():
    size, = struct.unpack('>H', stream.read(2))
    return stream.read(size).decode()


def remap(faces, regions, height, start, end, expected):
    # Match entire UV islands including the small triangles at the panel joints.
    uv = faces[:, :, 3:5] * 1024
    count = 0
    for x, y, width in regions:
        local = uv - [x, y]
        mask = ((local >= 0) & (local <= [width, height])).all(axis=(1, 2))
        if not mask.any() or local[mask, :, 1].min() > 1:
            raise ValueError(f'Unexpected or already patched island at {x}, {y}')
        faces[mask, :, 4] = (y + start + local[mask, :, 1] * (end-start)/height) / 1024
        count += mask.sum()
    if count != expected:
        raise ValueError(f'Unexpected face count {count}')


for _ in range(struct.unpack('>I', stream.read(4))[0]):
    name, parent = string(), string()
    vertices = struct.unpack('>3fii', stream.read(20))[-1]
    if name == 'airframe':
        quads = np.frombuffer(data, '>f4', vertices*9, stream.tell()).reshape(-1, 4, 9)
        # Keep the light radome band across the full nose on both sides.
        remap(quads, [(233,549,9), (270,217,11), (90,570,6), (240,618,6),
                      (425,618,6), (6,555,9), (15,559,9), (467,620,6),
                      (479,620,6), (540,79,11), (564,620,6), (97,562,9)],
              24, 18.1, 23.86, 19)
        # Stay inside the blue panel lines behind the canopy.
        remap(quads, [(390,53,14), (444,452,11), (426,368,5),
                      (32,442,5), (455,229,11), (398,398,14)],
              39, .15, 22.575, 6)
        # Seven cheek faces use a white texel and a legacy purple vertex tint.
        # Project them onto the painted blue panel just aft of the glass.
        cheek = (quads[:, :, 8] == 0x474654).all(axis=1)
        if cheek.sum() != 7:
            raise ValueError('Unexpected cockpit side panels')
        side = quads[cheek]
        side[:, :, 3] = (398.3 + np.clip((side[:, :, 1]-2.45)*15, 0, 13)) / 1024
        side[:, :, 4] = (398.3 + np.clip((side[:, :, 2]+6.8)*6.35, 0, 22)) / 1024
        side[:, :, 8] = 0xffffff
        quads[cheek] = side
        # Tuck the two radome corners under the blue cheeks beside the serial.
        x, y, z = np.moveaxis(quads[:, :, :3], 2, 0)
        seam = (abs(abs(x)-.7806)<.0002) & (abs(z+6.6653)<.0002) & (abs(y-2.7579)<.0002)
        assert seam.any()
        x[seam] -= np.sign(x[seam])*.014
        mesh.write_bytes(gzip.compress(data, mtime=0))
        break
    stream.seek(vertices*36, 1)
else:
    raise ValueError('Missing Su-34 airframe')
