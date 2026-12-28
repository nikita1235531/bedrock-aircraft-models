"""Export a baked airframe for Blockbench: python tools/aircraft/to_bbmodel.py su_24m models/su_24m.bbmodel

Free format, 16 units per block. Bones become groups with the pivots that the game uses.
The live cabin inserts keep their own texture sheet.
"""
import base64, json, sys, uuid
from pathlib import Path
import numpy as np
from meshkit import read_mesh, ASSETS

model, out = sys.argv[1:3]
SHEETS = {0: f'bedrock/vehicle/{model}', 1: 'canopy', 2: 'avionics', 3: 'metal', 7: f'cockpit/{model}', 8: 'pylon'}
uid = lambda k: str(uuid.uuid5(uuid.NAMESPACE_URL, f'flightblocks/{model}/{k}'))
parts = read_mesh((ASSETS/f'aircraft/{model}.mesh').read_bytes())
cab = ASSETS/f'aircraft/cab_{model}.mesh'                       # ground vehicles have no cockpit insert
for k, v in (read_mesh(cab.read_bytes()) if cab.exists() else {}).items(): v[2] = v[2] or 7; parts[k] = v
if not cab.exists(): SHEETS = {0: SHEETS[0]}
order, textures = sorted(SHEETS), []
for m in order:
    data = (ASSETS/f'textures/{SHEETS[m]}.png').read_bytes(); w, h = (int.from_bytes(data[i:i+4], 'big') for i in (16, 20))
    textures.append(dict(uuid=uid('t%d' % m), id=str(len(textures)), name=SHEETS[m].split('/')[-1]+'.png', width=w, height=h, uv_width=w, uv_height=h, visible=True, internal=True, saved=False, source='data:image/png;base64,'+base64.b64encode(data).decode()))
elements, groups, kids = [], [], {n: [] for n in ['', *parts]}
r = lambda a: [round(float(x), 4) for x in a]
for n, (parent, pivot, mat, v) in parts.items():
    if n.startswith(('move_fb_pylon_', 'move_fb_tip_rail_')) and mat == 3: mat = 8
    t = order.index(mat if mat in SHEETS else order[-1] if len(order) == 1 else 3); W, H = textures[t]['width'], textures[t]['height']; o = pivot*16
    groups.append(dict(uuid=uid('g'+n), name=n, origin=r(o), rotation=[0, 0, 0], export=True, visibility=not any(k in n for k in ('scar', 'breakcap', 'drag_chute', 'boarding')), children=[], isOpen=False, color=0))
    if len(v):
        keys, vs, fs = {}, {}, {}
        for i, q in enumerate(v.reshape(-1, 4, 9)):
            ids = []
            for p in q[:3 if np.allclose(q[2, :3], q[3, :3]) else 4]:
                k = tuple(np.round(p[:3], 4))
                if k not in keys: keys[k] = f'v{len(keys)}'; vs[keys[k]] = r(p[:3]*16-o)
                if keys[k] not in ids: ids.append(keys[k]); fs.setdefault(f'f{i}', dict(uv={}, vertices=ids, texture=t))['uv'][keys[k]] = r((p[3]*W, p[4]*H))
            if len(ids) < 3: fs.pop(f'f{i}', None)
        e = dict(uuid=uid('e'+n), name=n, type='mesh', origin=r(o), rotation=[0, 0, 0], vertices=vs, faces=fs, export=True, visibility=groups[-1]['visibility'], locked=False, shading='flat', color=0); elements.append(e)
        kids[n].append(e['uuid'])
    kids[parent if parent in parts else ''].append(n)
tree = lambda n: dict(uuid=uid('g'+n), isOpen=False, children=[tree(k) if k in parts else k for k in kids[n]])
Path(out).write_text(json.dumps(dict(meta=dict(format_version='5.0', model_format='free', box_uv=False), name=model, resolution=dict(width=1024, height=1024), elements=elements, groups=groups, outliner=[tree(n) for n in kids['']], textures=textures), separators=(',', ':')))
print(out, len(elements), 'meshes')
