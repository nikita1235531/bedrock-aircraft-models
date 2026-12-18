"""Fit the moving stabilators around the Su-33/34 engine nacelles."""
from pathlib import Path
import json


def fit(bones):
    for side, sign in [('l', 1), ('r', -1)]:
        tail = bones['move_fb_tail_' + side]
        nozzle = bones['move_fb_nozzle_' + side]
        points = tail['poly_mesh']['positions']
        root = min(abs(p[0]) for p in points)
        tip = max(abs(p[0]) for p in points)
        # The hinge runs along X. Place it through the supported inboard
        # section, not the leading edge of the AshVehicle stabilator.
        tail['pivot'][0] = sign * 31
        tail['pivot'][2] = 111
        # Swept root, fixed outer tip. Keep the existing UVs and closed caps.
        # Allow for the 9.2% increase in nozzle radius at full afterburner.
        engine = abs(nozzle['pivot'][0])
        def min_x(z):
            return engine + 12.4 + .195 * (z - 127)

        if all(abs(x) >= min_x(z) - 1e-5 for x, _, z in points):
            continue
        for p in points:
            span = (abs(p[0]) - root) / (tip - root)
            edge = max(root, min_x(p[2]))
            p[0] = sign * round(edge + span * (tip - edge), 6)


if __name__ == '__main__':
    folder = Path(__file__).resolve().parents[1] / 'resources/assets/flightblocks/models/bedrock/vehicle'
    for name in ('su_33', 'su_34'):
        path = folder / (name + '.geo.json')
        data = json.loads(path.read_text())
        fit({b['name']: b for b in data['minecraft:geometry'][0]['bones']})
        path.write_text(json.dumps(data, ensure_ascii=False, separators=(',', ':')))
