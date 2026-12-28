"""Pixel paint of the Rafale C: French two-tone grey, small roundels, black stencils."""
import zlib
import numpy as np
from su24_paint import C, FLAT, panels

GREY, DARK, LINE = C(150, 156, 160), C(112, 118, 123), C(52, 56, 62)
FONT = {'A': '010101111101101', 'R': '110101110101101', 'M': '1000111011101011000110001', 'E': '111100110100111', 'D': '110101101101110', 'L': '100100100100111', 'I': '11111', "'": '11000',
        '3': '111001011001111', '0': '111101101101111', '-': '000000111000000', 'G': '111100101101111', 'H': '101101111101101', '1': '010110010010111', '2': '110001010100111', '9': '111101111001111', ' ': '0'*10}
FLAT = dict(FLAT, hub=C(196, 200, 202), gear=C(206, 210, 212), white=C(214, 218, 220), bay=C(150, 156, 150))


def text(sx, sy, t, k=1):
    m = np.zeros(sx.shape, bool); X, Y, o = np.floor(sx/k).astype(int), np.floor(sy/k).astype(int), 0
    for c in t:
        g = np.array([int(q) for q in FONT[c]]).reshape(5, -1); w = g.shape[1]; x = X-o; o += w+1; ok = (x >= 0) & (x < w) & (Y >= 0) & (Y < 5); m[ok] |= g[Y[ok], x[ok]] > 0
    return m


def paint(c):
    P, n, E, mt = c['P'], c['n'], c['E'], c['mat']; x, y, z = P[..., 0], P[..., 1], P[..., 2]; X = np.abs(x)
    img = np.empty(x.shape+(4,)); img[..., 3] = 255; em = E.min(0) if len(E) else np.full(x.shape, 9.); iu, iv = np.floor(c['u']), np.floor(c['v']); k = np.floor(z)
    key = (round(float(c['q'][:, 0].min())), round(float(np.abs(c['q'][:, 1]).max())), c['w'], c['h'], mt); seed = zlib.crc32(repr(key).encode())
    def roundel(dx, dy, r):
        d = np.hypot(dx, dy); img[d < r, :3] = C(196, 44, 48); img[d < r*.70, :3] = C(236, 238, 238); img[d < r*.38, :3] = C(34, 66, 140)
    if mt in ('skin', 'wing', 'fin', 'canard', 'pylon'):
        img[..., :3] = GREY
        if mt == 'skin': img[z < 30, :3] = C(126, 130, 131)
        if n[1] < -.5: img[..., :3] = GREY*.97
        if mt == 'wing': img[z < np.where(X < 38, 129+(X-29.8)*3.5, 158+(X-38)*1.0155)+3, :3] = C(124, 131, 137)
        if mt == 'canard': img[z < 104.8+(X-27)*.9+2, :3] = C(124, 131, 137)
        panels(img, c, c['side'] == 0 and abs(n[1]) > .8, seed)
        if mt == 'skin':
            img[k == 30, :3] *= .70
            if abs(n[0]) > .5:
                s = np.sign(n[0])
                t = text((-(z-84) if s > 0 else z-62), 35-y, '30-GH'); img[t, :3] = LINE
                for a, b in ((52, 40), (112, 42), (246, 40)):       # rescue and hazard triangles
                    h = np.floor(b-y); m = (h >= 0) & (h < 3) & (np.abs(k-a) <= 2-h); img[m, :3] = C(206, 58, 48)
                for a in (120, 178, 216): img[(k >= a) & (k < a+5) & (np.floor(y) == 38), :3] = C(70, 74, 80)
        if mt == 'canard' and n[1] > .8: roundel(X-37, z-119, 4.2)
        if mt == 'wing' and abs(n[1]) > .8: roundel(X-(84 if n[1] > 0 else 58), z-(220 if n[1] > 0 else 224), 6.2)
        if mt == 'fin' and abs(n[0]) > .8:
            s = np.sign(n[0]); img[text((-(z-284) if s > 0 else z-231), 61-y, "ARMEE DE L'AIR"), :3] = LINE
            img[text((-(z-291) if s > 0 else z-279), 88-y, '129'), :3] = LINE
            f = (np.abs(z-268) < 4.5) & (np.abs(y-75) < 3.5); img[f, :3] = C(236, 238, 238); img[f & (z < 265.2), :3] = C(34, 66, 140) if s < 0 else C(196, 44, 48); img[f & (z > 270.8), :3] = C(196, 44, 48) if s < 0 else C(34, 66, 140)
        if mt == 'pylon' and abs(n[0]) > .8: img[(iu == np.floor(c['q'][:, 0].mean())) & (em > 1), :3] = C(206, 170, 58)
    elif mt in ('scar1', 'scar2', 'torn'):
        from su24_paint import paint as shared; return shared(c)
    elif mt == 'nacelle':
        img[..., :3] = GREY
        for a, col in ((262, C(118, 114, 110)), (266, C(96, 90, 88)), (270, C(74, 70, 72))): img[k >= a, :3] = col
        for a in (250, 262, 270): img[k == a, :3] *= .74; img[k == a+1, :3] *= 1.08
        img[(k == 259) & (iv % 4 == 1), :3] *= .84
    elif mt == 'lip': img[..., :3] = C(34, 33, 36)
    elif mt == 'petal':
        img[..., :3] = C(78, 74, 78)
        for a, col in ((274, C(66, 63, 71)), (278, C(84, 77, 77)), (281, C(102, 92, 84))): img[k >= a, :3] = col
        img[k == 274, :3] *= .7; img[iv % 4 == 0, :3] *= .72; img[iv % 4 == 1, :3] *= 1.10
    elif mt == 'lipmetal': img[..., :3] = C(112, 106, 104); img[em < .6, :3] *= .8
    elif mt == 'burn':
        cx = np.where(x > 0, 14.6, -14.6); d = np.hypot(x-cx, y-38.4); img[..., :3] = C(24, 21, 21); img[(d > 3) & (d < 4.2), :3] = C(92, 60, 40); img[d < 1.4, :3] = C(74, 66, 60)
    elif mt == 'slot': img[..., :3] = GREY*.80; img[iu % 12 == 0, :3] *= .90
    elif mt == 'duct':              # painted walls that darken with depth
        t = np.clip((z-103)/19, 0, 1)[..., None]; img[..., :3] = GREY*(.74-.42*np.floor(t*5)/5); img[k % 5 == 0, :3] *= .88
    elif mt == 'fan':
        cx = np.where(x > 0, 16.6, -16.6); d = np.hypot(x-cx, y-30); a = np.floor(np.arctan2(y-30, x-cx)*16/(2*np.pi)); img[..., :3] = C(50, 54, 58); img[a % 2 == 0, :3] = C(74, 79, 84); img[d < 1.8, :3] = C(120, 125, 128)
    elif mt == 'intake': img[..., :3] = C(118, 124, 129); img[em < .5, :3] *= .86
    elif mt == 'bay':
        b = FLAT['bay']; img[..., :3] = b*.62; img[iu % 8 == 0, :3] = b*.42; img[iu % 8 == 1, :3] = b*.78; img[(iv % 9 == 4) & (iu % 8 != 0), :3] = b*.5; img[em < 1, :3] = b*.38
    elif mt == 'cover': img[..., :3] = C(190, 194, 194); img[em < 1, :3] = C(128, 134, 136); img[(iu % 7 == 3) & (em > 1), :3] = C(150, 156, 156)
    elif mt == 'lamp': img[..., :3] = C(250, 244, 214)
    elif mt == 'pod': img[..., :3] = DARK; img[(k % 13 == 5), :3] *= .8; img[em < .8, :3] *= .88
    else:
        img[..., :3] = FLAT[mt]
        if min(c['w'], c['h']) >= 4 and mt not in ('duct', 'dark', 'red', 'green', 'lens', 'nozin'): img[em < 1, :3] *= .84
        if mt == 'tire': img[iv % 3 == 0, :3] *= .8
    return np.clip(img, 0, 255)
