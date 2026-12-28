"""Shared pixel paint. An airframe supplies its colours, camouflage and markings, the materials are common."""
import math, zlib
import numpy as np
from su24_paint import C, FLAT, panels, noise, star, camo as pixel_camo, FONT as RU, paint as su24
from rafale_paint import FONT as LATIN

GLYPH = {**{k: v for k, v in RU.items()}, **LATIN, '4': '101101111001001', '2': '111001111100111', '5': '111100110001110', '6': '011100111101111', '7': '111001010010010', '8': '111101111101111',
         'U': '101101101101111', 'S': '011100010001110', 'F': '111100110100100', 'N': '10011101101110011001', 'T': '111010010010010', 'O': '010101101101010', 'V': '101101101101010', 'Y': '101101010010010', 'W': '1000110001101011101110001', 'K': '101101110101101', 'P': '110101110100100', 'C': '011100100100011', 'B': '110101110101110'}
MASK = {}


def text(sx, sy, t, k=1):
    m = np.zeros(sx.shape, bool); X, Y, o = np.floor(sx/k).astype(int), np.floor(sy/k).astype(int), 0
    for c in t:
        g = np.array([int(q) for q in GLYPH[c]]).reshape(5, -1); w = g.shape[1]; x = X-o; o += w+1; ok = (x >= 0) & (x < w) & (Y >= 0) & (Y < 5); m[ok] |= g[Y[ok], x[ok]] > 0
    return m


def width(t, k=1): return sum(len(GLYPH[c])//5+1 for c in t)*k-k


def red_star(img, dx, dy, r):
    s = star(dx, dy, r); img[s > -2, :3] = C(196, 40, 40); img[s > -1.05, :3] = C(240, 242, 242); img[s > -.05, :3] = C(206, 38, 38)


def trident(img, dx, dy, r):
    d = np.hypot(dx, dy); img[d < r*.95, :3] = C(236, 202, 62); img[d < r*.62, :3] = C(38, 98, 176)


def star_bar(img, dx, dy, r, colour):
    """Low-visibility American insignia: only the pale parts are painted."""
    d = np.hypot(dx, dy); disc = d < r; s = star(dx, dy, r*.92) > 0; bar = (np.abs(dy) < r*.36) & (np.abs(dx) < r*2.05) & (d > r+.6); img[(disc & ~s) & (d > r-1.1), :3] = colour; img[s, :3] = colour
    img[bar, :3] = colour; img[bar & (np.abs(dy) < r*.12), :3] = colour*.62


def lettering(img, z, y, n, t, z0, z1, top, colour, k=1, edge=None):
    """Reads correctly on both sides. z0..z1: longitudinal limits, centred. top: upper edge."""
    w = width(t, k); a = (z0+z1-w)/2; sx = (a+w-z) if n[0] > 0 else z-a; m = text(sx, top-y, t, k)
    if edge is not None:
        for i, j in ((-1, 0), (1, 0), (0, -1), (0, 1)): img[text(sx+i, top-y+j, t, k), :3] = edge
    img[m, :3] = colour


class Livery:
    """tones(c, P, n, livery) returns the bare colours. marks(c, img, em) adds stencils on top of the panels."""
    def __init__(s, tones, marks, duct, fan, nacelle, petal, burner, flat={}, pale=1.):
        s.tones, s.marks, s.duct, s.fan, s.nacelle, s.petal, s.burner, s.pale = tones, marks, duct, fan, nacelle, petal, burner, pale; s.flat = {**FLAT, **flat}

    def __call__(s, c):
        P, n, E, mt = c['P'], c['n'], c['E'], c['mat']; x, y, z = P[..., 0], P[..., 1], P[..., 2]
        img = np.empty(x.shape+(4,)); img[..., 3] = 255; em = E.min(0) if len(E) else np.full(x.shape, 9.); iu, iv, k = np.floor(c['u']), np.floor(c['v']), np.floor(z)
        key = (round(float(c['q'][:, 0].min())), round(float(np.abs(c['q'][:, 1]).max())), c['w'], c['h'], mt); seed = zlib.crc32(repr(key).encode()); live = c['livery']
        if mt in ('skin', 'wing', 'fin', 'tail', 'canard', 'pylon', 'pod', 'le', 'spoil'):
            img[..., :3] = s.tones(c, P, n, live)
            if mt == 'spoil': img[em < 1, :3] *= .74; img[(iu % 5 == 2) & (iv % 3 == 0) & (em > 2), :3] *= .86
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
