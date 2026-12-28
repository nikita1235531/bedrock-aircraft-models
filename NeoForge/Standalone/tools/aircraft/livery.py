"""Shared pixel paint. An airframe supplies its colours, camouflage and joints, the materials are common."""
import math, random, zlib
import numpy as np
from su24_paint import C, FLAT, noise, camo as pixel_camo, paint as su24

WHITE = C(222, 227, 228)


def scheme(top, belly, patches=(), under=(), nose=WHITE, radome=None, low=None, tip=WHITE, fin_top=None, hot=None, pod=None):
    """Colours of the turntable model that an airframe follows.

    patches, under: camouflage of the upper and lower side, (size in pixels, share, seed, colour). low: function of Z,
    the height below which the sides take the belly colour. radome: end of the nose cone. hot: start of the heated tail.
    """
    def camouflage(r, where, spots, Q, n):
        x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; b = np.floor((x if abs(n[1]) > .5 else x+(y-40)*1.3)/2); a = np.floor(z/2)
        for size, share, seed, col in spots: r[where & (.86*noise(a*2/size, b*2/size+9, seed)+.14*noise(a*2/9, b*2/9, seed+1) > 1-share)] = col
    def tones(c, Q, n, live):
        x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; mt = c['mat']; r = np.empty(x.shape+(3,)); r[:] = top; down = np.full(x.shape, mt != 'fin' and n[1] < (-.5 if mt == 'skin' else -.4))
        if mt == 'skin' and low is not None: down |= (y < low(z)) & (n[1] < .5)
        r[down] = belly; camouflage(r, ~down, patches, Q, n); camouflage(r, down, under, Q, n)
        if mt == 'skin':
            if hot is not None: r[z > hot] *= .88
            if radome is not None: r[z < radome] = nose
        if mt == 'fin' and fin_top is not None: r[y > fin_top] = tip
        if mt == 'pod' and pod is not None: r[:] = pod
        return r
    return tones


FRAMES = {}
def detail(img, c, n, P):
    """Panel lines with a lit edge, rivets and hatches on a grid in world space, so they run on across every facet."""
    x, y, z = np.abs(P[..., 0]), P[..., 1], P[..., 2]; side = abs(n[0]) > .72 or c['mat'] == 'fin'; v = np.floor(y if side else x).astype(int); k = np.floor(z).astype(int); f = np.ones(k.shape); glint = np.zeros(k.shape)
    key = (c['mat'], side, n[1] > 0)
    if key not in FRAMES:
        r = random.Random(zlib.crc32(repr(key).encode())); q, bays = -170, []
        while q < 460:
            w = r.randint(15, 25); cuts, p = [], r.randint(4, 13)
            while p < 170: cuts.append(p); p += r.randint(9, 19)
            marks = [(r.randint(3, 5), r.randint(2, 4), r.randint(5, 8), r.randint(4, 6), r.random(), r.random(), r.choice((1, 1, 1, 1.022, .978)), r.random() < .72, r.random() < .76) for _ in cuts]; bays.append((q, w, cuts, marks)); q += w
        FRAMES[key] = bays
    for z0, w, cuts, marks in FRAMES[key]:
        bay = (k >= z0) & (k < z0+w)
        if not bay.any(): continue
        for (a, b, (dz, dv, hw, hh, chance, dot, tone, seam, frame)) in zip(cuts, cuts[1:]+[999], marks):
            cell = bay & (v >= a) & (v < b)
            if not cell.any(): continue
            f[cell] = tone; f[cell & (k == z0+w-2) & (v % 4 == 1)] = .80
            if seam: f[cell & (v == b-2) & (k % 5 == 2)] = .80
            if seam: f[cell & (v == a)] = .77; m = cell & (v == a+1); f[m] = 1.08; glint[m] = 4
            if frame: f[cell & (k == z0)] = .77; m = cell & (k == z0+1); f[m] = 1.08; glint[m] = 4
            if chance < .42 and dz+hw < w-3 and dv+hh < b-a-2:      # access hatch, sometimes with a coloured latch
                h = cell & (k >= z0+dz) & (k < z0+dz+hw) & (v >= a+dv+1) & (v < a+dv+1+hh); core = h & (k > z0+dz) & (k < z0+dz+hw-1) & (v > a+dv+1) & (v < a+dv+hh); f[h & ~core] = .82
                if dot < .22: q = core & (v == a+dv+2) & (k < z0+dz+3); f[q] = 1; img[q, :3] = C(200, 60, 50) if dot < .10 else C(214, 176, 60)
    img[..., :3] = img[..., :3]*f[..., None]+glint[..., None]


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
            else: detail(img, c, n, P)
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
