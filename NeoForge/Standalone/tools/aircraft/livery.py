"""Shared pixel paint. An airframe supplies its colours, camouflage and joints, the materials are common."""
import math, zlib
import numpy as np
from su24_paint import C, FLAT, panels, noise, camo as pixel_camo, paint as su24

WHITE = C(222, 227, 228)


def scheme(top, belly=WHITE, edge=WHITE, lead={}, low=None, radome=None, nose=WHITE, fin_top=None, hot=None, ticks=(), width=6):
    """Clean two-tone coat after the Su-24M: flat top colour, pale underside and pale leading edges.

    lead: material -> function of the painted point giving the leading edge along Z, in pixels. low: function of Z, the
    height below which the sides take the belly colour. radome: end of the nose cone. hot: start of the heated tail.
    """
    def tones(c, Q, n, live):
        x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; X = np.abs(x); mt = c['mat']; r = np.empty(x.shape+(3,)); r[:] = top
        if mt == 'skin':
            under = np.full(x.shape, n[1] < -.5)
            if low is not None: under |= (y < low(z)) & (n[1] < .5)
            if hot is not None: r[z > hot] = top*.88
            r[under] = belly
            if radome is not None: r[z < radome] = nose
            for a, b in ticks:
                if abs(n[0]) > .35 and n[1] > -.5: r[(z > a) & (z < a+5) & (np.floor(y) == b)] = C(206, 170, 58)
        elif n[1] < -.4: r[:] = belly
        key = 'wing' if mt == 'le' else mt
        if key in lead: r[z < lead[key](X, y)+width] = edge
        if mt == 'fin' and fin_top is not None: r[y > fin_top] = edge
        if mt == 'pod': r[:] = belly
        return r
    return tones


class Livery:
    """tones(c, P, n, livery) returns the bare colours. marks(c, img, em) adds joints on top of the panels."""
    def __init__(s, tones, marks, duct, fan, nacelle, petal, burner, flat={}, pale=1.):
        s.tones, s.marks, s.duct, s.fan, s.nacelle, s.petal, s.burner, s.pale = tones, marks, duct, fan, nacelle, petal, burner, pale; s.flat = {**FLAT, **flat}

    def __call__(s, c):
        P, n, E, mt = c['P'], c['n'], c['E'], c['mat']; x, y, z = P[..., 0], P[..., 1], P[..., 2]
        img = np.empty(x.shape+(4,)); img[..., 3] = 255; em = E.min(0) if len(E) else np.full(x.shape, 9.); iu, iv, k = np.floor(c['u']), np.floor(c['v']), np.floor(z)
        key = (round(float(c['q'][:, 0].min())), round(float(np.abs(c['q'][:, 1]).max())), c['w'], c['h'], mt); seed = zlib.crc32(repr(key).encode()); live = c['livery']
        if mt in ('skin', 'wing', 'fin', 'tail', 'canard', 'pylon', 'pod', 'le', 'spoil'):
            img[..., :3] = s.tones(c, P, n, live)
            if mt == 'spoil': img[em < 1, :3] *= .74; img[(iu % 5 == 2) & (iv % 3 == 0) & (em > 2), :3] *= .86
            elif mt == 'skin' and len(c['q']) == 3:      # frames run on across the small facets of the nose
                img[k % 22 == 0, :3] *= .80; img[k % 22 == 1, :3] *= 1.09; img[(k % 22 == 20) & (iv % 5 == 2), :3] *= .83
            else: panels(img, c, c['side'] == 0 and abs(n[1]) > .8 and mt != 'le', seed)
            if mt == 'pylon' and abs(n[0]) > .8: img[(iu == np.floor(c['q'][:, 0].mean())) & (em > 1), :3] = C(206, 170, 58)
            s.marks(c, img, em)
        elif mt in ('scar1', 'scar2', 'torn'): return su24(c)
        elif mt in ('nacelle', 'petal'):
            bands = s.nacelle if mt == 'nacelle' else s.petal; img[..., :3] = s.tones(dict(c, mat='skin'), P, n, live) if mt == 'nacelle' else bands[0][1]
            for a, col in bands: img[k >= a, :3] = col
            for a, _ in bands: img[k == a, :3] *= .72; img[k == a+1, :3] *= 1.08
            if mt == 'petal': img[iv % 5 == 0, :3] *= .72; img[iv % 5 == 1, :3] *= 1.10
            else: img[(k == bands[0][0]-3) & (iv % 4 == 1), :3] *= .84
        elif mt == 'burn':
            bx, by, r = s.burner; d = np.hypot(x-np.where(x > 0, bx, -bx) if bx else x, y-by); img[..., :3] = C(24, 21, 21); img[(d > r*.36) & (d < r*.52), :3] = C(92, 60, 40); img[d < r*.17, :3] = C(74, 66, 60)
        elif mt == 'duct':
            t = np.clip((z-s.duct[0])/(s.duct[1]-s.duct[0]), 0, 1)[..., None]; img[..., :3] = C(156, 162, 166)*(.74-.42*np.floor(t*6)/6); img[k % 6 == 0, :3] *= .88
        elif mt == 'fan':
            bx, by = s.fan; ox = x-np.where(x > 0, bx, -bx) if bx else x; d = np.hypot(ox, y-by); a = np.floor(np.arctan2(y-by, ox)*16/math.tau); img[..., :3] = C(50, 54, 58); img[a % 2 == 0, :3] = C(74, 79, 84); img[d < 1.8, :3] = C(120, 125, 128)
        elif mt == 'slot': img[..., :3] = s.tones(dict(c, mat='wing'), P, n, live)*.80; img[iu % 12 == 0, :3] *= .90
        elif mt == 'intake': img[..., :3] = C(118, 124, 129); img[em < .5, :3] *= .86
        elif mt == 'lipmetal': img[..., :3] = C(112, 106, 104); img[em < .6, :3] *= .8
        elif mt == 'lip': img[..., :3] = C(34, 33, 36)
        elif mt == 'bay':
            b = s.flat['bay']; img[..., :3] = b*.62; img[iu % 8 == 0, :3] = b*.42; img[iu % 8 == 1, :3] = b*.78; img[(iv % 9 == 4) & (iu % 8 != 0), :3] = b*.5; img[em < 1, :3] = b*.38
        elif mt == 'cover': img[..., :3] = C(176, 184, 180); img[em < 1, :3] = C(120, 128, 126); img[(iu % 7 == 3) & (em > 1), :3] = C(140, 150, 146); img[(iu % 7 == 4) & (em > 1), :3] = C(198, 204, 200)
        elif mt == 'lamp': img[..., :3] = C(250, 244, 214)
        elif mt == 'grille': img[..., :3] = C(96, 102, 108); img[iv % 3 == 0, :3] = C(48, 52, 57); img[em < 1, :3] = C(120, 126, 132)
        else:
            img[..., :3] = s.flat[mt]*(.86 if live and mt in ('white', 'dome') else 1)
            if min(c['w'], c['h']) >= 4 and mt not in ('dark', 'red', 'green', 'lens', 'nozin'): img[em < 1, :3] *= .84
            if mt == 'tire': img[iv % 3 == 0, :3] *= .8
        return np.clip(img, 0, 255)
