"""Run after Check -Dexport=true with the baked models directory as argument."""
from pathlib import Path
import json
import sys
import numpy as np


def geometry(path):
    triangles = []
    panes = []
    for name, mesh, faces in json.loads(path.read_text()):
        quads = np.array(faces['positions']).reshape(-1, 4, 3)
        if name == 'move_fb_glass':
            panes.append(np.array(mesh['positions']).reshape(-1,3,3))
        elif name == 'move_fb_displays':
            screens = quads
        elif not any(skip in name for skip in ('scar', 'jet_', 'breakcap')):
            triangles.extend([np.array(mesh['positions']).reshape(-1, 3, 3),
                              quads[:, [0, 1, 2]], quads[:, [0, 2, 3]]])
    return screens, np.concatenate(triangles), np.concatenate(panes)


def obstructed(eye, sample, triangles):
    # Segment/triangle intersections between the camera and illuminated face.
    a, b, c = triangles.transpose(1, 0, 2)
    d, e, f = sample-eye, b-a, c-a
    h = np.cross(d, f)
    det = (e*h).sum(1)
    s = eye-a
    q = np.cross(s, e)
    with np.errstate(divide='ignore', invalid='ignore'):
        u = (s*h).sum(1)/det
        v = (d*q).sum(1)/det
        t = (f*q).sum(1)/det
        return np.any((np.abs(det)>1e-10) & (u>=0) & (v>=0) & (u+v<=1)
                      & (t>.0001) & (t<.99999))


root = Path(__file__).resolve().parents[1]/'resources/data/flightblocks/sbw/vehicles'
for vehicle in sorted(root.glob('*.json')):
    model = vehicle.stem.removesuffix('_ua')
    screens, triangles, panes = geometry(Path(sys.argv[1])/(model+'.geo.json.baked'))
    seats = json.loads(vehicle.read_text())['Seats']
    for index, seat in enumerate(seats if isinstance(seats, list) else [seats]):
        eye = np.array(seat['CameraPos']['Position'])*[1, 1, -1]
        if model=='su_34' and len(sys.argv)>2:
            # Optional Ash override JSON, matching the supplied baked mesh.
            geo=json.loads(Path(sys.argv[2]).read_text())['minecraft:geometry'][0]
            marker=next(b for b in geo['bones'] if b['name']=='move_fb_eye')
            eye=np.array(marker['pivot'])*[1 if index else -1,1,1]/16
            forward=eye+[0,0,-6]
            assert obstructed(eye,forward,panes), 'camera outside windshield'
            assert not obstructed(eye,forward,triangles), 'opaque geometry ahead of seat'
        visible = screens[6:] if model == 'su_30' and index else screens[:6]
        assert len(visible) in (4, 6)
        for i, face in enumerate(visible):
            center = face.mean(0)
            for point in (center, *(.15*center+.85*face)):
                assert not obstructed(eye, point, triangles), (vehicle.stem, index, i, point)
        print(vehicle.stem, index, len(visible), 'clear displays')
