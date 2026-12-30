"""Bake the rounds of the ground launchers: 9M317 (Buk), 57E6 (Pantsir) and 9M338 (Tor).

Lengths and body diameters follow published figures: 9M317 5.55 m by 0.40 m, 57E6 3.16 m with a
90 mm sustainer in front of a 170 mm booster, 9M338 2.94 m by 0.16 m. One block is one metre. Writes meshes, 128 pixel
skins and both icons. Run from Standalone: python tools/sam_missiles.py
"""
import gzip, io, math, struct
from pathlib import Path
import numpy as np
from PIL import Image

A = Path('resources/assets/flightblocks')
N = 8
# rings: z from the nose, radius. fins: (z leading root, z trailing root, z leading tip, z trailing tip, radius root, radius tip, turn)
ROUNDS = {
    '9m317': dict(length=5.55, rings=[(0, .012), (.22, .075), (.55, .135), (.95, .175), (1.35, .2), (5.42, .2), (5.55, .17)],
                  fins=[(2.55, 4.45, 3.05, 4.45, .2, .43, 0), (4.72, 5.42, 5.02, 5.5, .2, .5, 0)],
                  body=(214, 217, 214), nose=(236, 237, 232), nose_end=1.32, bands=[(1.36, 1.44, (52, 56, 60)), (2.1, 2.16, (150, 60, 48)), (4.5, 4.56, (96, 100, 102))], fin=(188, 192, 190), tail=(74, 74, 76), tail_from=5.3),
    '57e6': dict(length=3.16, rings=[(0, .008), (.14, .026), (.34, .045), (1.58, .045), (1.72, .085), (3.08, .085), (3.16, .07)],
                 fins=[(.62, .74, .66, .74, .045, .12, 0), (1.36, 1.56, 1.43, 1.56, .045, .15, 0), (2.8, 3.08, 2.92, 3.1, .085, .24, 0)],
                 body=(206, 208, 196), nose=(120, 124, 122), nose_end=.33, bands=[(1.0, 1.04, (186, 150, 52)), (1.74, 1.8, (60, 64, 62)), (2.3, 2.34, (186, 150, 52))], fin=(150, 156, 148), tail=(70, 70, 70), tail_from=3.0),
    '9m338': dict(length=2.94, rings=[(0, .01), (.10, .034), (.28, .062), (.52, .08), (2.86, .08), (2.94, .068)],
                  fins=[(.66, .86, .74, .86, .08, .20, 0), (2.42, 2.84, 2.62, 2.88, .08, .27, 0)],
                  body=(196, 199, 190), nose=(88, 92, 88), nose_end=.5, bands=[(.52, .56, (54, 57, 56)), (1.1, 1.14, (168, 140, 58)), (1.95, 1.99, (120, 124, 118))], fin=(142, 147, 138), tail=(66, 66, 67), tail_from=2.8),
}


def build(name, r):
    L = r['length']; mid = L/2; quads = []
    px = lambda z: 2+124*z/L
    def quad(p, uv):
        p = [np.array(q, float) for q in p]; n = np.cross(p[1]-p[0], p[2]-p[0]); n = n/(np.linalg.norm(n)+1e-12); quads.append((p, uv, n))
    ring = lambda z, rad: [(rad*math.cos(2*math.pi*(i+.5)/N), rad*math.sin(2*math.pi*(i+.5)/N), z-mid) for i in range(N)]
    R = [(z, ring(z, rad)) for z, rad in r['rings']]
    for (z0, a), (z1, b) in zip(R, R[1:]):
        for i in range(N):
            j = (i+1) % N; v0, v1 = 2+7*i, 2+7*i+7
            quad((a[i], a[j], b[j], b[i]), ((px(z0), v0), (px(z0), v1), (px(z1), v1), (px(z1), v0)))
    end = R[-1][1]
    for i in range(0, N-2, 2): quad((end[0], end[i+1], end[i+2], end[(i+3) % N]), ((70, 118),)*4)
    for zl, zt, tl, tt, r0, r1, turn in r['fins']:
        for k in range(4):
            t = math.radians(45+90*k+turn); u = np.array((math.cos(t), math.sin(t), 0)); w = np.array((-u[1], u[0], 0))*.012
            P = [u*r0+(0, 0, zl-mid), u*r1+(0, 0, tl-mid), u*r1+(0, 0, tt-mid), u*r0+(0, 0, zt-mid)]
            uv = [(px(z), 64+44*(q-r0)/(r1-r0)) for z, q in ((zl, r0), (tl, r1), (tt, r1), (zt, r0))]
            quad([p+w for p in P], uv); quad([p-w for p in P][::-1], uv[::-1])
            for a, b in zip(P, P[1:]+P[:1]): quad((a+w, a-w, b-w, b+w), ((90, 118),)*4)
    d = io.BytesIO(); w = lambda f, *a: d.write(struct.pack(f, *a)); w('>i', 1)
    for t in ('body', ''): w('>H', len(t)); d.write(t.encode())
    w('>3fii', 0, 0, 0, 0, 4*len(quads))
    for p, uv, n in quads:
        for q, t in zip(p, uv): w('>9f', *q, t[0]/128, t[1]/128, *n, 0xffffff)
    (A/f'aircraft/{name}.mesh').write_bytes(gzip.compress(d.getvalue(), mtime=0))

    img = np.zeros((128, 128, 4), np.uint8); img[..., 3] = 255; rng = np.random.default_rng(len(name)); Z = (np.arange(128)-2)*L/124
    img[..., :3] = r['body']
    img[:64, Z < r['nose_end'], :3] = r['nose']
    for a, b, c in r['bands']: img[:64, (Z >= a) & (Z < max(b, a+L/124)), :3] = c
    img[:64, Z >= r['tail_from'], :3] = r['tail']
    img[64:112, :, :3] = r['fin']; img[106:112, :, :3] = np.array(r['fin'])*.8; img[112:, :80, :3] = (30, 27, 27); img[112:, 80:, :3] = np.array(r['fin'])*.82
    f = img[..., :3].astype(float); f[:112] *= 1+rng.integers(-2, 3, (112, 128, 1))*.012
    for z in np.arange(1, L, L/5): f[:58, int(px(z))] *= .82                    # joints of the body sections
    for i in range(N): f[2+7*i:3+7*i] *= .93
    f[4:58:14, 20:110:9] *= .75                                                 # screws
    img[..., :3] = np.clip(f, 0, 255); Image.fromarray(img).save(A/f'textures/bedrock/projectile/{name}.png')
    icons(name, r, quads, img)


def icons(name, r, quads, img):
    def shot(w, h, turn, scale, off):
        out = np.zeros((h*4, w*4, 4), np.uint8); depth = np.full((h*4, w*4), -1e9); c, s = math.cos(turn), math.sin(turn); tilt = math.radians(24)
        for p, uv, n in quads:
            P = []
            for x, y, z in p:
                y, x = y*math.cos(tilt)-x*math.sin(tilt), y*math.sin(tilt)+x*math.cos(tilt); P.append((z*c+y*s, y*c-z*s, x))
            P = np.array(P); S = np.stack([w*2+off[0]*4+P[:, 0]*scale*4, h*2+off[1]*4-P[:, 1]*scale*4], 1); shade = .62+.38*abs(n[1]*.8+n[0]*.6)
            for t in ((0, 1, 2), (0, 2, 3)):
                a, b, e = S[list(t)]; x0, y0 = np.floor(np.minimum(np.minimum(a, b), e)).astype(int); x1, y1 = np.ceil(np.maximum(np.maximum(a, b), e)).astype(int)
                x0, y0, x1, y1 = max(x0, 0), max(y0, 0), min(x1, w*4-1), min(y1, h*4-1); area = (b[0]-a[0])*(e[1]-a[1])-(b[1]-a[1])*(e[0]-a[0])
                if abs(area) < 1e-9 or x1 < x0 or y1 < y0: continue
                X, Y = np.meshgrid(np.arange(x0, x1+1)+.5, np.arange(y0, y1+1)+.5); k1 = ((X-a[0])*(e[1]-a[1])-(Y-a[1])*(e[0]-a[0]))/area; k2 = ((b[0]-a[0])*(Y-a[1])-(b[1]-a[1])*(X-a[0]))/area; k0 = 1-k1-k2
                D = k0*P[t[0], 2]+k1*P[t[1], 2]+k2*P[t[2], 2]; m = (k0 >= 0) & (k1 >= 0) & (k2 >= 0) & (D > depth[y0:y1+1, x0:x1+1])
                U = sum(k*uv[i][0] for k, i in zip((k0, k1, k2), t)); W_ = sum(k*uv[i][1] for k, i in zip((k0, k1, k2), t))
                col = img[np.clip(W_, 0, 127).astype(int), np.clip(U, 0, 127).astype(int)].astype(float); col[..., :3] *= shade
                out[y0:y1+1, x0:x1+1][m] = np.clip(col, 0, 255)[m]; depth[y0:y1+1, x0:x1+1][m] = D[m]
        o = np.array(Image.fromarray(out).resize((w, h), Image.BOX)); o[o[..., 3] < 90] = 0; o[o[..., 3] > 0, 3] = 255; return Image.fromarray(o)
    shot(64, 64, math.radians(38), 62/r['length'], (0, 0)).save(A/f'textures/item/{name}.png')
    o = Image.new('RGBA', (300, 64)); o.paste(shot(160, 41, 0, 152/r['length'], (0, 0)), (27, 5)); o.save(A/f'textures/overlay/{name}.png')


for k, v in ROUNDS.items():
    build(k, v)
    (A/f'models/item/{k}.json').write_text((A/'models/item/r77.json').read_text().replace('item/r77', f'item/{k}'))
