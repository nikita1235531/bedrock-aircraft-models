"""Export the Su-34 as a self-contained editable Blockbench project."""
from pathlib import Path
import base64
import json
import uuid

root = Path(__file__).resolve().parents[2]
assets = root/'NeoForge/resources/assets/flightblocks'
data = json.loads((assets/'models/bedrock/vehicle/su_34.geo.json').read_text())
geometry = data['minecraft:geometry'][0]
bones = geometry['bones']
width = geometry['description']['texture_width']
height = geometry['description']['texture_height']
texture = (assets/'textures/bedrock/vehicle/su_34.png').read_bytes()


def uid(name):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, 'flightblocks/su_34/'+name))


def vector(v):
    return [round(a, 6) for a in v]


def pivot(v):
    x, y, z = vector(v)
    return [-x, y, z]


elements, outliner = [], []
groups = {b['name']: dict(name=b['name'], uuid=uid(b['name']), origin=pivot(b['pivot']), children=[])
          for b in bones}
for bone in bones:
    name = bone['name']
    group = groups[name]
    visible = not any(key in name for key in ('scar', 'breakcap', 'jet', 'door', 'move_fb_displays'))
    group['visibility'] = visible
    if 'parent' in bone:
        groups[bone['parent']]['children'].append(group)
    else:
        outliner.append(group)
    for i, cube in enumerate(bone.get('cubes', [])):
        label = f'{name}_{i+1:03d}'
        x, y, z = vector(cube['origin'])
        w, h, d = vector(cube['size'])
        rx, ry, rz = cube.get('rotation', [0, 0, 0])
        obj = dict(visibility=visible, type='cube', name=label, uuid=uid(label), autouv=0, box_uv=False,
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
                             vertices=vertices, faces=faces, uuid=uid(name+'_skin'), visibility=visible, export=True))
        group['children'].append(elements[-1]['uuid'])
project = dict(meta=dict(format_version='4.10', model_format='free', box_uv=False),
               name='Su-34', model_identifier='su_34', visible_box=[26,9,3],
               resolution=dict(width=width, height=height), elements=elements, outliner=outliner,
               textures=[dict(name='su_34.png', id='0', uuid=uid('texture'),
                              width=width, height=height, uv_width=width, uv_height=height,
                              visible=True, internal=True, mode='bitmap',
                              source='data:image/png;base64,'+base64.b64encode(texture).decode())],
               animations=[])
(root/'NeoForge/Su-34.bbmodel').write_text(json.dumps(project, separators=(',', ':')))
