"""Check rendered cockpit inserts against the effective (overridden) hull."""
from check_rafale import mesh, check, rotate
import numpy as np


def clearance(label, triangles, obstacles):
    assert np.isfinite(triangles).all(), label
    lo, hi = triangles.min((0, 1)), triangles.max((0, 1))
    for name, (_, b) in obstacles.items():
        if not len(b):
            continue
        low, high = b.min(1), b.max(1)
        mask = ((high >= lo) & (low <= hi)).all(1)
        b, low, high = b[mask], low[mask], high[mask]
        if not len(b):
            continue
        for i in range(0, len(triangles), 128):
            group = triangles[i:i+128]
            mask = ((high >= group.min((0, 1))) & (low <= group.max((0, 1)))).all(1)
            check(label, group, {name: b[mask]})


for model in 'mig_29 mig_29_ua su_24m su_24m_ua su_30 su_33 su_34 rafale_c f16c f22'.split():
    materials = {}
    hull = mesh(model.replace('_ua', ''), materials)
    cab = mesh('cab_'+model, materials)
    hull.update(cab)
    # A legacy screen may float in front of a replacement without ever
    # crossing its triangles (e.g. the Rafale's move_fb_dials).
    screens = [k for k in hull if materials[k]==2 and len(hull[k][1])]
    assert len(screens)==1 and screens[0] in cab, (model, screens)
    instruments = [hull.pop(k)[1] for k in ('fine_avionics', 'move_fb_dials', 'move_fb_displays') if k in cab]
    clearance(model, np.concatenate(instruments), hull)
    for key,(pivot,triangles) in cab.items():
        if key.startswith('move_fb_stick_'):
            angles = [(x,z) for x in (-.24,0,.24) for z in (-.24,0,.24)]
        elif key.startswith('move_fb_power_'):
            angles = [(x,0) for x in (0,-.26,-.572)]
        else:
            continue
        for x,z in angles:
            moved = rotate(rotate(triangles,pivot,2,z),pivot,0,x)
            clearance(f'{model} {key} {x} {z}', moved,
                      {'panel': (None,np.concatenate(instruments))})
    for name in sorted(cab):
        if name.startswith('fine_legacy_'):
            clearance(model+' '+name, hull.pop(name)[1], hull)
    print(model, 'clear')
