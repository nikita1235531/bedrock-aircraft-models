"""Bake local contact shadows and control-head details. Run from Standalone.
Pass a separate, unshaded Standalone directory (original release 9b2db05)
as input. Requires NumPy and SciPy. Never rebake from the finished files.
"""
import argparse
import gzip
import struct
from pathlib import Path

import numpy as np
from scipy.spatial import cKDTree

import airframe as mesh


def read(path):
    with gzip.open(path) as f:
        def name():
            return f.read(int.from_bytes(f.read(2), 'big')).decode()
        parts = {}
        for _ in range(int.from_bytes(f.read(4), 'big')):
            key, parent = name(), name()
            *pivot, material, count = struct.unpack('>3fii', f.read(20))
            data = np.frombuffer(f.read(count*36), '>f4').reshape(-1, 4, 9)
            assert key not in parts
            parts[key] = [parent, pivot, material, data.astype(float)]
        assert not f.read(1)
    return parts


def distinct(quads):
    # entityCutoutNoCull draws both windings. Keep the last painted face
    # only when all four positions match inside the very same rigid part.
    seen = set()
    keep = []
    for i in reversed(range(len(quads))):
        key = tuple(sorted(p.tobytes() for p in quads[i, :, :3]))
        if key not in seen:
            keep.append(i)
            seen.add(key)
    return quads[keep[::-1]]


def shade(quads, radius):
    # Approximate nearby faces as area-weighted discs. Restrict occlusion
    # to the same part: no baked gear, canopy or flap imprint on the hull.
    xyz = quads[:, :, :3]
    normal = np.cross(xyz[:, 2]-xyz[:, 0], xyz[:, 3]-xyz[:, 1])
    area = np.linalg.norm(normal, axis=1)
    normal /= np.maximum(area[:, None], 1e-12)
    disc = np.minimum(area/(2*np.pi), (radius*.4)**2)
    centers = xyz.mean(1)
    tree = cKDTree(centers)
    points, back = np.unique(quads[:, :, :3].reshape(-1, 3), axis=0, return_inverse=True)
    back = back.ravel()
    # Share brightness at common edges to avoid painted seams.
    norms = np.zeros_like(points)
    np.add.at(norms, back, np.repeat(normal, 4, axis=0))
    norms /= np.maximum(np.linalg.norm(norms, axis=1)[:, None], 1e-8)
    distance, index = tree.query(points, k=min(48, len(centers)))
    direction = centers[index]-points[:, None, :]
    direction /= np.maximum(distance[:, :, None], 1e-7)
    facing = np.maximum(0, np.einsum('ijk,ik->ij', direction, norms))
    projected = np.abs(np.einsum('ijk,ijk->ij', direction, normal[index]))
    weight = disc[index]/(distance**2+disc[index]+1e-10)
    shadow = (facing*projected*weight*np.clip(1-distance/radius, 0, 1)**2).sum(1)
    factor = 1-.22*(1-np.exp(-2.8*shadow[back]))
    colors = quads[:, :, 8].astype(int).ravel()
    shifts = np.array([16, 8, 0])
    channels = (colors[:, None] >> shifts) & 255
    rgb = np.rint(channels*factor[:, None]).astype(int)
    quads[:, :, 8] = (rgb << shifts).sum(1).reshape(-1, 4)


def stick_head(stick, verts):
    # Use the actual grip on each aircraft, including side-by-side and
    # tandem controls. The parent supplies both animated axes.
    top = verts[verts[:, 1] > verts[:, 1].max()-.025, :3]
    x, y, z = (top.max(0)+top.min(0))/2
    w = np.ptp(top[:, 0])
    mesh.part('fine_grip_'+stick, parent=stick, mat=3)
    mesh.box(x, y+.009, z, w+.006, .021, .049, 0x303940)
    mesh.box(x-w*.23, y+.024, z+.004, .017, .011, .017, 0xcd4937)
    mesh.box(x+w*.21, y+.025, z, .018, .013, .022, 0x899497)


def bake(src, path):
    parts = read(src)
    cab = path.stem.startswith('cab_')
    removed = 0
    controls = []
    for name, part in parts.items():
        parent, pivot, material, v = part
        if material not in (1, 2) and len(v) > 1:
            clean = distinct(v)
            removed += len(v)-len(clean)
            v = clean
            if len(v) > 1:
                shade(v, .17 if cab else .48)
        part[3] = v.reshape(-1, 9)
        if cab and name.startswith('move_fb_stick_') and len(v):
            controls.append(name)
    mesh.parts.update(parts)
    for name in controls:
        stick_head(name, parts[name][3])
    if path.stem in ('cab_su_24m', 'cab_su_24m_ua'):
        # Cover the slots between both footwells and the centre console.
        # Well rim ends at 2.690. Underside of the consoles starts at 2.718.
        mesh.part('cockpit_floor_liner', mat=3)
        mesh.box(0, 2.704, -5.79, 1.16, .012, .54, 0x303b40)
    mesh.save(path.stem, path.parent.name)
    print(path.stem, removed, len(controls))


if __name__ == '__main__':
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument('source', type=Path)
    src = args.parse_args().source/mesh.root
    if src.resolve()==mesh.root.resolve():
        args.error('Input and output must be separate')
    for folder in ('aircraft', 'visual'):
        for path in sorted((src/folder).glob('*.mesh')):
            bake(path, mesh.root/folder/path.name)
