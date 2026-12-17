"""Generate an editable Blockbench project with a packed texture and wing keyframes."""
from pathlib import Path
import base64
import json
import uuid

root = Path(__file__).resolve().parents[2]
assets = root/'NeoForge/resources/assets/flightblocks'
data = json.loads((assets/'models/bedrock/projectile/storm_shadow.geo.json').read_text())
geometry = data['minecraft:geometry'][0]
bones = geometry['bones']
width = geometry['description']['texture_width']
height = geometry['description']['texture_height']
texture = (root/'storm_shadow.png').read_bytes()
assert texture == (assets/'textures/bedrock/projectile/storm_shadow.png').read_bytes()


def uid(name):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, 'flightblocks/storm_shadow/'+name))


def vector(v):
    return [round(a/1.32, 6) for a in v]


def pivot(v):
    x, y, z = vector(v)
    return [-x, y, z]


elements, outliner, groups, animators = [], [], {}, {}
for bone in bones:
    name = bone['name']
    group = dict(name=name, uuid=uid(name), origin=pivot(bone['pivot']), children=[])
    groups[name] = group
    if 'parent' in bone:
        groups[bone['parent']]['children'].append(group)
    else:
        outliner.append(group)
    for i, cube in enumerate(bone.get('cubes', [])):
        label = f'{name}_{i+1:03d}'
        x, y, z = vector(cube['origin'])
        w, h, d = vector(cube['size'])
        rx, ry, rz = cube.get('rotation', [0, 0, 0])
        obj = dict(type='cube', name=label, uuid=uid(label), autouv=0, box_uv=False,
                   origin=pivot(cube.get('pivot', bone['pivot'])), rotation=[-rx, -ry, rz],
                   faces={}, to=[-x, y+h, z+d])
        obj['from'] = [-x-w, y, z]
        for face, entry in cube['uv'].items():
            u, v = entry['uv']
            du, dv = entry['uv_size']
            uv = [u, v, u+du, v+dv]
            if face in ('up','down'):
                uv = uv[2:]+uv[:2]
            obj['faces'][face] = dict(uv=uv, texture=0)
        elements.append(obj)
        group['children'].append(obj['uuid'])
    if 'poly_mesh' in bone:
        mesh = bone['poly_mesh']
        vertices = {f'v{i:03x}': pivot(v) for i,v in enumerate(mesh['positions'])}
        faces = {}
        for i, poly in enumerate(mesh['polys']):
            keys = [f'v{k:03x}' for k,_,_ in poly]
            uv = {}
            for key, (_,_,j) in zip(keys, poly):
                u,v = mesh['uvs'][j]
                uv[key] = [u*width, (1-v)*height]
            faces[f'f{i:03x}'] = dict(vertices=keys, uv=uv, texture=0)
        elements.append(dict(name=name+'_skin', type='mesh', origin=[0,0,0], rotation=[0,0,0],
                             vertices=vertices, faces=faces, uuid=uid(name+'_skin'), visibility=True, export=True))
        group['children'].append(elements[-1]['uuid'])
    if name.startswith('move_panel_'):
        side = int(name.split('_')[-1])
        keys = []
        for tick in [0]+list(range(40,71)):
            t = max(0, (tick-40)/30)
            angle = side*56*t**3*(10+t*(6*t-15))
            keys.append(dict(channel='rotation', time=tick/20, interpolation='linear',
                             uuid=uid(f'{name}/{tick}'), data_points=[dict(x='0', y=str(round(angle,6)), z='0')]))
        animators[group['uuid']] = dict(name=name, type='bone', keyframes=keys)
project = dict(meta=dict(format_version='4.10', model_format='free', box_uv=False),
               name='Storm Shadow', model_identifier='storm_shadow', visible_box=[6,3,0],
               resolution=dict(width=width, height=height), elements=elements, outliner=outliner,
               textures=[dict(name='storm_shadow.png', id='0', uuid=uid('texture'),
                              width=width, height=height, uv_width=width, uv_height=height,
                              visible=True, internal=True, mode='bitmap',
                              source='data:image/png;base64,'+base64.b64encode(texture).decode())],
               animations=[dict(name='animation.storm_shadow.deploy', uuid=uid('deploy'),
                                loop='hold', length=3.5, snapping=20, animators=animators)])
(root/'storm_shadow.bbmodel').write_text(json.dumps(project, separators=(',', ':')))
