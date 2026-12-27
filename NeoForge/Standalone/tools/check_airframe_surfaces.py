"""Static checks of the indexed surfaces. Run after compile_airframes.py --check."""
import json

import numpy as np
from PIL import Image

from airframe_paint import ROOT, VEHICLES, SCHEMES

LIFT = ('pilot_wing_', 'move_fb_tip_', 'move_fb_sweep_', 'move_fb_slat_',
        'move_fb_canard_', 'move_fb_ail', 'move_fb_tail_', 'move_fb_flex_',
        'move_fb_midwing_', 'move_fb_flap_', 'move_fb_break_', 'shell_strake_',
        'pilot_fin_', 'move_fb_rudder_')


def check(path):
    model = json.loads(path.read_text())['minecraft:geometry'][0]
    count = 0
    for bone in model['bones']:
        m = bone.get('poly_mesh')
        if not m or not m['polys']:
            continue
        key = bone['name']
        where = (path.name,key)
        faces = np.array([face + face[-1:]*(4-len(face)) for face in m['polys']])
        pos = np.array(m['positions'])[faces[:,:,0]]
        norm = np.array(m['normals'])[faces[:,:,1]]
        uv = np.array(m['uvs'])[faces[:,:,2]]
        assert np.isfinite(pos).all() and np.isfinite(norm).all(), where
        assert np.all((uv >= 0) & (uv <= 1)), where
        a,b,c,d = pos.transpose(1,0,2)
        area = np.linalg.norm(np.cross(b-a,c-a),axis=1)+np.linalg.norm(np.cross(c-a,d-a),axis=1)
        assert np.all(area>1e-8), where
        assert len({tuple(sorted(map(tuple,face))) for face in pos}) == len(faces), where
        # These thin parts have two skins. A mirror operation can invert
        # the lighting on both while leaving positions and UVs intact.
        if key.startswith(LIFT) and not key.startswith('move_fb_tip_rail_'):
            offset = pos.mean(axis=1)-pos.mean(axis=(0,1))
            dot = (offset * norm.mean(axis=1)).sum(axis=1)
            assert np.median(dot)>0, where
        if key.startswith('move_fb_brake_lower_'):
            assert norm[:,:,1].mean()<0, where
        count += len(faces)
    return count


if __name__ == '__main__':
    files = sorted((ROOT/'airframes').glob('*/*.geo.json'))
    for name in SCHEMES:
        path = VEHICLES/(name+'.png')
        with Image.open(path) as image:
            assert image.size==(1024,1024), path
            assert image.convert('RGBA').getextrema()[3]==(255,255), path
            assert image.getpixel((1015,1005))[:3]==(255,255,255), path
    print(len(files),'meshes,',sum(map(check, files)),'faces,',len(SCHEMES),'liveries')
