"""Static single-atlas Bedrock exports for inspection. Requires Pillow."""
import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
SOURCES = ROOT / 'airframes'
TEXTURES = ROOT / 'resources/assets/flightblocks/textures'
OUTPUT = ROOT / 'build/Full_GEO'
SIZE = 2048


def atlas_for(skin):
    images = {
        0: (0, 0, skin),
        7: (1024, 0, TEXTURES/'cockpit'/skin.name),
        1: (0, 1032, TEXTURES/'canopy.png'),
        3: (528, 1040, TEXTURES/'metal.png'),
        5: (560, 1040, TEXTURES/'avionics.png'),
        6: (600, 1040, TEXTURES/'cockpit/trim.png'),
        8: (1000, 1040, TEXTURES/'pylon.png'),
    }
    atlas = Image.new('RGBA', (SIZE, SIZE))
    offsets = {}
    for key, (x, y, file) in images.items():
        with Image.open(file) as im:
            assert x + im.width <= SIZE and y + im.height <= SIZE
            atlas.paste(im.convert('RGBA'), (x, y))
            offsets[key] = x, y, im.width, im.height
    offsets[2] = offsets[5]  # Static instrument material in place of live displays.
    return atlas, offsets


def material(name, number, cabin):
    # Keep these overrides in sync with JetRenderer.load.
    if name.startswith(('move_fb_pylon_', 'move_fb_tip_rail_')):
        return 8
    if name.startswith('fine_trim_'):
        return 6
    if name in ('fine_avionics', 'move_fb_stick_operator') or name.endswith('_raptor_controls'):
        return 5
    return 7 if cabin and number == 0 else number


def validate(bones):
    faces = 0
    for bone in bones.values():
        chain = set()
        parent = bone.get('parent')
        while parent:
            assert parent not in chain and parent in bones, parent
            chain.add(parent)
            parent = bones[parent].get('parent')
        mesh = bone.get('poly_mesh')
        if not mesh:
            continue
        assert all(0 <= u <= 1 and 0 <= v <= 1 for u, v in mesh['uvs'])
        for face in mesh['polys']:
            for p, n, t in face:
                assert 0 <= p < len(mesh['positions'])
                assert 0 <= n < len(mesh['normals'])
                assert 0 <= t < len(mesh['uvs'])
        faces += len(mesh['polys'])
    assert any(k.startswith('move_fb_stick') for k in bones)
    return faces


def export(skin):
    aircraft = skin.stem
    base = aircraft.removesuffix('_ua')
    atlas, offsets = atlas_for(skin)
    sources = [SOURCES/'aircraft'/base]
    if base == 'rafale_c':
        sources.append(SOURCES/'visual'/base)
    sources.append(SOURCES/'aircraft'/('cab_' + aircraft))
    bones = {}
    for i, src in enumerate(sources):
        geometry = json.loads(src.with_suffix('.geo.json').read_text())['minecraft:geometry'][0]
        if i == 0:
            desc = geometry['description']
        mats = json.loads(src.with_suffix('.materials.json').read_text())
        for bone in geometry['bones']:
            name = bone['name']
            mat = material(name, mats.get(name, [0])[0], src.name.startswith('cab_'))
            mesh = bone.get('poly_mesh')
            if mesh:
                x, y, w, h = offsets[mat]
                assert mesh['normalized_uvs']
                # V is measured from the bottom in a Bedrock poly_mesh.
                mesh['uvs'] = [[(x+w*u)/SIZE, 1-(y+h*(1-v))/SIZE] for u, v in mesh['uvs']]
            bones[name] = bone
    faces = validate(bones)
    desc.update(identifier='geometry.flightblocks.full.'+aircraft, texture_width=SIZE, texture_height=SIZE)
    full = {'format_version': '1.12.0', 'minecraft:geometry': [{'description': desc, 'bones': list(bones.values())}]}
    (OUTPUT/(aircraft+'.geo.json')).write_text(json.dumps(full, separators=(',', ':')))
    atlas.save(OUTPUT/skin.name)
    print(aircraft, len(bones), 'bones,', faces, 'faces')


if __name__ == '__main__':
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for path in sorted((TEXTURES/'bedrock/vehicle').glob('*.png')):
        export(path)
