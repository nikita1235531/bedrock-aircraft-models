"""Check rendered cockpit inserts against the effective (overridden) hull."""
from check_rafale import mesh, check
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
    hull = mesh(model.replace('_ua', ''))
    cab = mesh('cab_'+model)
    hull.update(cab)
    instruments = [hull.pop(k)[1] for k in ('fine_avionics', 'move_fb_dials', 'move_fb_displays') if k in cab]
    clearance(model, np.concatenate(instruments), hull)
    for name in sorted(cab):
        if name.startswith('fine_legacy_'):
            clearance(model+' '+name, hull.pop(name)[1], hull)
    print(model, 'clear')
