"""Audit the shipped native assets from Standalone. Run with Python, Pillow, NumPy and SciPy."""
import base64
import io
import json
from pathlib import Path
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/'tools'))
from model_finish import read, distinct
from airframe import root
from check_gear import IDS


def geometry():
    paths = sorted(root.glob('*/*.mesh'))
    for path in paths:
        for name, (_, pivot, material, v) in read(path).items():
            assert np.isfinite(pivot).all() and np.isfinite(v).all(), (path, name)
            assert ((v[:, :, 3:5] >= 0) & (v[:, :, 3:5] <= 1)).all(), (path, name)
            assert np.all(np.linalg.norm(v[:, :, 5:8], axis=2) > .1), (path, name)
            if len(v) and material not in (1, 2):
                assert len(distinct(v)) == len(v), (path, name, 'overlapping quads')
            # Padded triangles repeat the last corner and are valid.
            xyz = v[:, :, :3]
            area = np.cross(xyz[:, 2]-xyz[:, 0], xyz[:, 3]-xyz[:, 1])
            assert (np.linalg.norm(area, axis=1) > 1e-12).all(), (path, name, 'zero area')
    print(len(paths), 'mesh files verified')


def cabins():
    sticks = 0
    for skin in IDS:
        airframe = skin.removesuffix('_ua')
        parts = read(root/'aircraft'/(airframe+'.mesh'))
        if airframe == 'rafale_c':
            parts.update(read(root/'visual/rafale_c.mesh'))
        parts.update(read(root/'aircraft'/('cab_'+skin+'.mesh')))
        tex = Image.open(root/'textures/bedrock/vehicle'/(skin+'.png'))
        assert tex.size == (1024, 1024)
        Image.open(root/'textures/cockpit'/(skin+'.png')).verify()
        if airframe == 'su_24m':
            # Under the inboard edge of each seat, between the nose wheel
            # well and the two side consoles. Test the cover at both ends.
            floor = parts['cockpit_floor_liner'][3][:, :, :3]
            top = floor[np.argmin(np.ptp(floor[:, :, 1], axis=1))]
            assert np.min(floor[:, :, 1]) > parts['gear_well_0'][3][:, :, 1].max()
            assert np.max(floor[:, :, 1]) < parts['pilot_side_consoles'][3][:, :, 1].min()
            for a in (-.188, .188):
                for b in (-5.92, -5.82):
                    assert top[:, 0].min() < a < top[:, 0].max()
                    assert top[:, 2].min() < b < top[:, 2].max()
        for name, (_, _, mat, v) in parts.items():
            key, chain = name, []
            while key:
                assert key in parts and key not in chain and len(chain) <= 16, (skin, name, key)
                chain.append(key)
                key = parts[key][0]
            if mat == 1 and len(v) and 'glass' in name:
                # Su-34 crew board through the belly hatch. Its glazing stays fixed.
                expected = '' if name=='fixed_glass' or skin=='su_34' else (
                    'move_fb_canopy_right' if name=='door_glass_right' else 'move_fb_canopy')
                assert parts[name][0] == expected, (skin, name)
            if name.startswith('move_fb_stick_') and len(v):
                grip = parts['fine_grip_'+name]
                assert grip[0] == name and grip[2] == 3
                assert (v[:, :, :3].max((0, 1)) >= grip[3][:, :, :3].min((0, 1))).all()
                assert (v[:, :, :3].min((0, 1)) <= grip[3][:, :, :3].max((0, 1))).all()
                sticks += 1
    assert sticks == 14
    print(len(IDS), 'aircraft,', sticks, 'animated grips verified')


def blocks():
    count = 0
    for path in sorted((root/'models').glob('*/*.json')):
        model = json.loads(path.read_bytes())
        if not model.get('elements'):
            continue
        count += 1
        shapes = set()
        for cube in model['elements']:
            key = json.dumps([cube['from'], cube['to'], cube.get('rotation')], sort_keys=True)
            assert key not in shapes, (path, key)
            shapes.add(key)
            assert np.all(np.array(cube['to']) > cube['from']), (path, key)
            for face in cube['faces'].values():
                tex = model['textures'][face['texture'].removeprefix('#')]
                assert (root/'textures'/(tex.removeprefix('flightblocks:')+'.png')).is_file(), (path, tex)
                assert all(0 <= value <= 16 for value in face['uv']), (path, face)
    print(count, 'JSON models with geometry verified')
    sources = list(Path('models/blockbench').glob('*.bbmodel'))
    for path in sources:
        tex = json.loads(path.read_bytes())['textures'][0]
        embedded = Image.open(io.BytesIO(base64.b64decode(tex['source'].split(',')[1])))
        atlas = Image.open(root/'textures/item'/tex['name'])
        assert embedded.size == atlas.size and embedded.convert('RGBA').tobytes() == atlas.convert('RGBA').tobytes(), path
    print(len(sources), 'Blockbench primary atlases match')


if __name__ == '__main__':
    geometry()
    cabins()
    blocks()
