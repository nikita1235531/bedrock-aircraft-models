"""Run after airframe.py. Fit the hinge lines to the actual mesh cuts."""
import json
from pathlib import Path

vehicles = Path(__file__).resolve().parents[1] / 'resources/assets/flightblocks/models/bedrock/vehicle'


def sweep_groups(bones, by_name, side, sign):
    wing = by_name['move_fb_sweep_' + side]
    root = wing['parent']
    if root.startswith('move_fb_span_'):
        return
    # Straighten the shared edge before deforming the outer skin around it.
    for section in (wing, by_name['pilot_wing_' + side]):
        for vertex in section['poly_mesh']['positions']:
            if abs(vertex[0] - sign * 40.96) < .25:
                vertex[0] = sign * 40.96
    span = dict(name='move_fb_span_' + side, parent=root, pivot=wing['pivot'])
    bones.insert(bones.index(wing), span)
    wing['parent'] = span['name']

    # Rigid groups follow their own attachment points without stretching cubes.
    decor = by_name['pilot_decor_' + ('left' if sign == 1 else 'right')]
    assert len(decor['cubes']) == 12
    groups = {}
    for i, label in enumerate(('inner', 'outer', 'mid')):
        cubes = decor['cubes'][4*i:4*i+4]
        anchor = [round(x + d/2, 5) for x, d in zip(cubes[0]['origin'], cubes[0]['size'])]
        name = 'move_fb_' + label + '_' + side
        groups[label] = name
        bones.insert(bones.index(decor), dict(name=name, parent=root, pivot=anchor, cubes=cubes))
    bones.remove(decor)
    for bone in bones:
        if bone.get('parent') == wing['name']:
            for prefix, label in [('move_fb_store_', 'inner'), ('dummy_', 'outer'), ('move_fb_round_', 'mid')]:
                if bone['name'].startswith(prefix):
                    bone['parent'] = groups[label]


for path in vehicles.glob('*.geo.json'):
    data = json.loads(path.read_text())
    bones = data['minecraft:geometry'][0]['bones']
    by = {b['name']: b for b in bones}
    for side, sign in [('l', 1), ('r', -1)]:
        if 'move_fb_sweep_' + side in by:
            sweep_groups(bones, by, side, sign)
        if 'move_fb_fold_' + side in by:
            fold = by['move_fb_fold_' + side]
            fold['pivot'][1] = max(p[1] for p in fold['poly_mesh']['positions'])
        flap = by['move_fb_flap_' + side]
        flap['pivot'][1] = min(p[1] for p in flap['poly_mesh']['positions'])
    if path.name=='su_24m.geo.json':
        # Leave transform names intact for older animation data, with no visible mid-wing blocks.
        for b in bones:
            if b['name'].startswith(('move_fb_mid_', 'move_fb_round_')):
                b.pop('cubes', None)
    brake = by['move_fb_brake']
    brake['pivot'][1] = max(p[1] for p in brake['poly_mesh']['positions'])
    path.write_text(json.dumps(data, ensure_ascii=False, separators=(',', ':')))
