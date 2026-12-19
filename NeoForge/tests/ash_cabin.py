"""Check the closed Ash canopy from both seats. Pass the baked mesh and the pack ZIP."""
import json
from pathlib import Path
import sys
import zipfile

import numpy as np


def check_enclosure(shell, eye, size=720):
    # Rasterize onto six faces of a unit cube. Each ray must hit the hull,
    # trim or glazing. Exclude instruments and controls that could hide holes.
    samples = np.arange(-size, size, 2)/size
    for axis in range(3):
        for sign in (-1, 1):
            t = np.roll(shell-eye, -axis, axis=-1)*[1, 1, sign]
            xy, depth = t[:, :, :2], t[:, :, 2:]
            t = t[((depth+xy).max(1)>=0).all(1) & ((depth-xy).max(1)>=0).all(1)]
            covered = np.zeros((size, size), bool)
            planes = np.cross(t, np.roll(t, -1, axis=1))
            for tri, edges in zip(t, planes):
                orientation = np.sign(edges[0] @ tri[2])
                if not orientation or tri[:, 2].max()<=0:
                    continue
                left, bottom, right, top = 0, 0, size, size
                if tri[:, 2].min()>0:
                    bounds = tri[:, :2]/tri[:, 2:]
                    left, bottom = samples.searchsorted(bounds.min(0)-1e-8)
                    right, top = samples.searchsorted(bounds.max(0)+1e-8)
                region = covered[bottom:top, left:right]
                if region.all():
                    continue
                inside = True
                for a,b,c in edges*orientation:
                    inside = inside & (samples[None,left:right]*a + samples[bottom:top,None]*b + c >= -1e-9)
                region |= inside
            assert covered.all(), (eye, axis, sign, 'open rays', (~covered).sum())


def hull(path):
    faces = []
    for name, mesh, quads in json.loads(Path(path).read_text()):
        if name in ('root','move_fb_canopy','move_fb_glass'):
            q = np.array(quads['positions']).reshape(-1,4,3)
            faces.extend([np.array(mesh['positions']).reshape(-1,3,3), q[:,[0,1,2]], q[:,[0,2,3]]])
    p = np.concatenate(faces)*16
    return p[(np.abs(p[:,:,0]).min(1)<25) & (p[:,:,2].min(1)<-52)
             & (p[:,:,2].max(1)>-119) & (p[:,:,1].max(1)>30)]


with zipfile.ZipFile(sys.argv[2]) as pack:
    data = json.loads(pack.read('assets/flightblocks/models/bedrock/vehicle/su_34.geo.json'))
bones = {b['name']:b for b in data['minecraft:geometry'][0]['bones']}
eye = np.asarray(bones['move_fb_eye']['pivot'])
fit = eye[0]/-5.408
shell = hull(sys.argv[1])
for sign,side in ((1,'right'),(-1,'left')):
    check_enclosure(shell, eye*[sign,1,1])
    stick = bones['move_fb_stick_'+side]
    pivot = np.array(stick['pivot'])
    grip = pivot+[0,2.086*fit,.073*fit]
    # The hand anchor and moving shaft share the same transform at every angle.
    # Check that the anchor is inside the grip and the shaft enters the socket.
    mesh = stick['poly_mesh']
    pos = np.array(mesh['positions'])
    tris = pos[[[v[0] for v in face] for face in mesh['polys']]]
    check_enclosure(tris, grip, 32)
    # The pivot is invariant under pitch and roll. Both meshes must enclose
    # it, even at full deflection, so there is no gap above the console.
    check_enclosure(tris, pivot, 32)
    mount = bones['pilot_collar']['poly_mesh']
    fixed = np.array(mount['positions'])[[[v[0] for v in face] for face in mount['polys']]]
    check_enclosure(fixed, pivot, 32)
    assert np.allclose(np.linalg.norm(mesh['normals'],axis=1),1)
    print(side, 'closed cockpit and grip OK')
