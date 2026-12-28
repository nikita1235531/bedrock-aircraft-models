"""Pixel paint of the Rafale C: French two-tone grey."""
import zlib
import numpy as np
from su24_paint import C, FLAT, panels

GREY, DARK, PALE, RADOME = C(132, 143, 156), C(112, 118, 123), C(214, 220, 223), C(84, 92, 102)
def paint(c):
    P, n, E, mt = c['P'], c['n'], c['E'], c['mat']; x, y, z = P[..., 0], P[..., 1], P[..., 2]; X = np.abs(x)
    img = np.empty(x.shape+(4,)); img[..., 3] = 255; em = E.min(0) if len(E) else np.full(x.shape, 9.); iu, iv = np.floor(c['u']), np.floor(c['v']); k = np.floor(z)
    key = (round(float(c['q'][:, 0].min())), round(float(np.abs(c['q'][:, 1]).max())), c['w'], c['h'], mt); seed = zlib.crc32(repr(key).encode())
    if mt in ('skin', 'wing', 'fin', 'canard', 'pylon'):
        img[..., :3] = GREY
        if n[1] < -.5: img[..., :3] = PALE
        if mt == 'skin': img[(y < 27) & (n[1] < .5), :3] = PALE; img[z < 30, :3] = RADOME
        if mt == 'wing': img[z < np.where(X < 38, 129+(X-29.8)*3.5, 158+(X-38)*1.0155)+6, :3] = PALE
        if mt == 'fin': q = y/20; img[z < np.where(q >= 3.06, 11.33+(q-3.06)*1.386, 10.2+(q-2.6)*2.456)*20+6, :3] = PALE
        if mt == 'canard': img[z < 104.8+(X-27)*.9+5, :3] = PALE
        panels(img, c, c['side'] == 0 and abs(n[1]) > .8, seed)
        if mt == 'skin':
            img[k == 30, :3] *= .70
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
