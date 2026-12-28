"""Cockpits. Every aircraft states its glass line, crew stations and instrument layout, this file builds the parts.

Layouts follow photographs and the published cockpit overviews listed in docs/cockpits.md. Units are blocks (metres),
nose at -Z, right at +X. Live instruments sample the panel canvas of PanelPixels: four pages in the top row, the
horizon below them and a strip of eight dials.
"""
import gzip, io, struct
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT/'resources/assets/flightblocks'
C = lambda *v: np.array(v, float)
PANEL, PLAIN = 100, 40      # pixels per block on instruments and on structure
BLACK, WHITE, RED, AMBER, GREEN = C(20, 22, 25), C(206, 212, 210), C(178, 44, 34), C(208, 146, 44), C(88, 168, 96)


class Cab:
    def __init__(s, name, colour, rail, floor, dark=C(38, 41, 46)):
        s.name, s.colour, s.dark, s.floor = name, colour, dark, floor
        s.rail = np.array(rail, float)       # z, half width, height, from nose to tail
        s.faces, s.pivot, s.parent, s.images, s.rng = {}, {}, {}, {}, np.random.default_rng(len(name)*7+3)

        s.skin, s.pane = hull(name), hull(name, True)

    def lid(s, x, z):
        """Height of the glass above a point."""
        t = np.concatenate([cast(s.pane, C(x, -5, q), C(0, 1, 0)) for q in (z-.012, z+.012)]); return t.max()-5 if len(t) else 99

    def side(s, y, z, want):
        """Half width that stays inside the skin at this height."""
        if y > s.edge(z)[1]-.03: return want
        best = want
        for sd in (-1, 1):
            for q in (z-.02, z+.02):
                t = cast(s.skin, C(0, y, q), C(sd, 0, 0)); t = t[t > .12]
                if len(t): best = min(best, t.min()-.012)
        return best
    def bottom(s, x, z):
        """Highest thing of the airframe below the seats: skin, wheel bay."""
        y = s.edge(z)[1]-.12; t = cast(s.skin, C(x, y, z), C(0, -1, 0)); return y-t.min() if len(t) else -9

    def base(s, z, *xs): return max([s.floor]+[s.bottom(x, z+q)+.03 for x in xs for q in (-.05, 0, .05)])

    def edge(s, z):
        r = s.rail; return np.interp(z, r[:, 0], r[:, 1]), np.interp(z, r[:, 0], r[:, 2])

    def bone(s, name, parent='', pivot=(0, 0, 0)):
        s.faces.setdefault(name, []); s.pivot[name] = pivot; s.parent[name] = parent; return name

    # ---- geometry
    def quad(s, bone, p, img, uv=None, live=None, glass=False):
        """p: corners top left, top right, bottom right, bottom left as the pilot sees them. uv: the same in pixels."""
        p = [np.array(q, float) for q in p]; n = np.cross(p[3]-p[0], p[1]-p[0])
        if np.linalg.norm(n) < 1e-9: n = np.cross(p[2]-p[1], p[0]-p[1])*-1
        n = n/(np.linalg.norm(n)+1e-12)
        if live is None and not glass:
            img = np.clip(img, 0, 255).astype(np.uint8); key = img.shape[:2]+(img.tobytes(),); s.images.setdefault(key, img)
            h, w = img.shape[:2]; uv = uv or ((0, 0), (w, 0), (w, h), (0, h))
        else: key = 'live' if live else 'glass'
        if bone not in s.faces: s.bone(bone)
        s.faces[bone].append((p, n, key, uv))

    def surface(s, w, h, base, face='front', noise=True):
        """Plain painted metal: a light upper edge, a dark lower one and a few flat patches."""
        w, h = max(1, round(w*PLAIN)), max(1, round(h*PLAIN)); img = np.ones((h, w, 3))*base
        if noise and min(w, h) > 5:
            for _ in range(w*h//90+1):
                a, b = s.rng.integers(0, w), s.rng.integers(0, h); img[b:b+s.rng.integers(1, 4), a:a+s.rng.integers(2, 7)] *= s.rng.choice([.95, 1.045])
        if h > 3: img[0] *= 1.22; img[-1] *= .72
        if w > 3: img[:, 0] *= 1.07; img[:, -1] *= .86
        return img

    def box(s, bone, lo, hi, base, turn=None, skip='', art=None):
        """turn: (axis point, pitch degrees). art: image for the face 'z' towards the pilot or 't' on top."""
        a, b = np.minimum(lo, hi).astype(float), np.maximum(lo, hi).astype(float); base = np.array(base, float); art = art or {}
        V = lambda x, y, z: C((a, b)[x][0], (a, b)[y][1], (a, b)[z][2])
        d = b-a
        F = dict(z=((V(0, 1, 1), V(1, 1, 1), V(1, 0, 1), V(0, 0, 1)), d[0], d[1], 1.0), n=((V(1, 1, 0), V(0, 1, 0), V(0, 0, 0), V(1, 0, 0)), d[0], d[1], .82),
                 t=((V(0, 1, 0), V(1, 1, 0), V(1, 1, 1), V(0, 1, 1)), d[0], d[2], 1.12), b=((V(0, 0, 1), V(1, 0, 1), V(1, 0, 0), V(0, 0, 0)), d[0], d[2], .6),
                 l=((V(0, 1, 0), V(0, 1, 1), V(0, 0, 1), V(0, 0, 0)), d[2], d[1], .88), r=((V(1, 1, 1), V(1, 1, 0), V(1, 0, 0), V(1, 0, 1)), d[2], d[1], .88))
        for k, (p, w, h, shade) in F.items():
            if k in skip: continue
            if turn: p = [spin(q, *turn) for q in p]
            s.quad(bone, p, art[k] if k in art else s.surface(w, h, base*shade))

    def beam(s, bone, a, b, t, base, wide=None):
        """Square bar between two points."""
        a, b = np.array(a, float), np.array(b, float); d = (b-a)/np.linalg.norm(b-a); up = C(0, 1, 0) if abs(d[1]) < .8 else C(0, 0, 1)
        e = np.cross(d, up); e /= np.linalg.norm(e); f = np.cross(e, d); e, f = e*(wide or t)/2, f*t/2; L = np.linalg.norm(b-a)
        c = [(-e+f), (e+f), (e-f), (-e-f)]
        for i, sh in zip(range(4), (1.12, .9, .7, .9)):
            m, n = c[i], c[(i+1) % 4]; s.quad(bone, (a+m, a+n, b+n, b+m), s.surface(t, L, np.array(base)*sh, noise=False))
        s.quad(bone, (a+c[1], a+c[0], a+c[3], a+c[2]), s.surface(t, t, base)); s.quad(bone, (b+c[0], b+c[1], b+c[2], b+c[3]), s.surface(t, t, base))

    # ---- output
    def save(s, copies=()):
        atlas = np.zeros((1024, 1024, 4), np.uint8); atlas[..., 3] = 255; at = {}; x = y = row = 0
        for key, img in sorted(s.images.items(), key=lambda q: (-q[1].shape[0], -q[1].shape[1])):
            h, w = img.shape[:2]
            if x+w+2 > 1024: x, y, row = 0, y+row, 0
            assert y+h+2 <= 1024, s.name+' atlas is full'
            atlas[y:y+h+2, x:x+w+2, :3] = np.pad(img, ((1, 1), (1, 1), (0, 0)), 'edge'); at[key] = (x+1, y+1); x += w+2; row = max(row, h+2)
        out = io.BytesIO(); W = lambda f, *v: out.write(struct.pack(f, *v))
        def text(t): b = t.encode(); W('>H', len(b)); out.write(b)
        bones = []
        for n, F in s.faces.items():
            for mat, pick in ((0, lambda k: k not in ('live', 'glass')), (2, lambda k: k == 'live'), (1, lambda k: k == 'glass')):
                G = [f for f in F if pick(f[2])]
                if G or (mat == 0 and not F): bones.append((n if mat == 0 or not any(b[0] == n for b in bones) else n+('_live' if mat == 2 else '_glass'), n, mat, G))
        W('>i', len(bones))
        for label, n, mat, G in bones:
            text(label); text(s.parent[n] if label == n else (n if any(b[0] == n for b in bones) else s.parent[n])); W('>3f', *s.pivot[n]); W('>ii', mat, 4*len(G))
            for p, nn, key, uv in G:
                for q, t in zip(p, uv):
                    if mat == 0: u, v = (at[key][0]+t[0])/1024, (at[key][1]+t[1])/1024
                    else: u, v = t[0]/512, t[1]/512
                    c = 255
                    if mat == 0:
                        top = s.edge(q[2])[1]; c = int(255*np.clip(1.0-.62*max(0, top-.04-q[1])/max(.3, top-s.floor), .40, 1))
                    W('>9f', *q, u, v, *nn, c << 16 | c << 8 | c)
        for name in (s.name,)+tuple(copies):
            (ASSETS/f'aircraft/cab_{name}.mesh').write_bytes(gzip.compress(out.getvalue(), 9, mtime=0)); Image.fromarray(atlas).save(ASSETS/f'textures/cockpit/{name}.png', optimize=True)
        print(s.name, 'quads', sum(len(b[3]) for b in bones), 'atlas rows', y+row, 'images', len(s.images))


def hull(name, glass=False):
    d = io.BytesIO(gzip.decompress((ASSETS/f'aircraft/{name}.mesh').read_bytes())); u = lambda f: struct.unpack(f, d.read(struct.calcsize(f))); out = []
    for _ in range(u('>i')[0]):
        n = d.read(u('>H')[0]).decode(); d.read(u('>H')[0]); *_, m, k = u('>3fii'); v = np.frombuffer(d.read(36*k), '>f4').reshape(-1, 4, 9)[:, :, :3].astype(float)
        if glass:
            if k and m == 1: out.append(v)
        elif k and m != 1 and not any(q in n for q in ('canopy', 'glass', 'frame', 'boarding', 'door_', 'seal', 'pylon', 'move_gear', 'strut', 'hatch')) or n == 'airframe' and k: out.append(v)
    q = np.concatenate(out); return np.concatenate([q[:, [0, 1, 2]], q[:, [0, 2, 3]]])


def cast(T, o, d):
    """Distances along a ray to every triangle it meets."""
    a, e, f = T[:, 0], T[:, 1]-T[:, 0], T[:, 2]-T[:, 0]; p = np.cross(d, f); det = (e*p).sum(1); ok = np.abs(det) > 1e-10; inv = 1/np.where(ok, det, 1)
    t = o-a; u = (t*p).sum(1)*inv; q = np.cross(t, e); v = (q*d).sum(1)*inv; w = (f*q).sum(1)*inv; return w[ok & (u >= -1e-6) & (v >= -1e-6) & (u+v <= 1.000001) & (w > 1e-6)]


def spin(q, at, pitch):
    """Turn about the x axis. Positive leans the top away from the pilot."""
    a = np.radians(pitch); q, at = np.array(q, float), np.array(at, float); d = q-at; return at+C(d[0], d[1]*np.cos(a)+d[2]*np.sin(a), -d[1]*np.sin(a)+d[2]*np.cos(a))


# ---------------------------------------------------------------- instruments
class Board:
    """An instrument board, drawn flat and then stood up. x runs right from the middle, y down from the top edge."""
    def __init__(s, cab, bone, at, w, h, lean, colour=None, low=None, notch=None):
        s.cab, s.bone, s.at, s.h, s.lean = cab, bone, np.array(at, float), h, lean; s.top, s.low = w, low or w; w = s.w = max(w, s.low)
        s.c = np.array(cab.colour if colour is None else colour, float); W, H = round(w*PANEL), round(h*PANEL); s.img = np.ones((H, W, 3))*s.c
        for _ in range(W*H//130): a, b = cab.rng.integers(0, W), cab.rng.integers(0, H); s.img[b:b+cab.rng.integers(1, 4), a:a+cab.rng.integers(2, 9)] *= cab.rng.choice([.955, 1.04])
        s.img[0] *= .55; s.img[1:3] *= .75; s.live = []; s.notch = notch
    def px(s, x, y): return (x+s.w/2)*PANEL, y*PANEL
    def world(s, x, y, out=0.): return spin(s.at+C(x, -y, out), s.at, s.lean)
    def rect(s, x, y, w, h, colour, edge=None):
        a, b = s.px(x-w/2, y-h/2); a, b, c, d = round(a), round(b), max(1, round(w*PANEL)), max(1, round(h*PANEL)); a, b = max(0, a), max(0, b)
        s.img[b:b+d, a:a+c] = colour
        if edge is not None: s.img[b, a:a+c] = edge; s.img[b:b+d, a] = edge
    def seam(s, x, y, w, h):
        a, b = s.px(x-w/2, y-h/2); a, b, c, d = round(a), round(b), round((x+w/2+s.w/2)*PANEL), round((y+h/2)*PANEL); a, b = max(0, a), max(0, b); d = min(d, s.img.shape[0]-1); c = min(c, s.img.shape[1]-1)
        for q in (b, d): s.img[q, a:c] = s.c*.62; s.img[min(q+1, s.img.shape[0]-1), a:c] = s.c*1.16
        for q in (a, c): s.img[b:d, q] = s.c*.62
    def gauge(s, x, y, r, needle=30, arc=None, face=None, marks=WHITE):
        cx, cy = s.px(x, y); R = r*PANEL; H, W = s.img.shape[:2]; yy, xx = np.mgrid[0:H, 0:W]+.5; d = np.hypot(xx-cx, yy-cy); a = np.degrees(np.arctan2(xx-cx, cy-yy)) % 360
        s.img[d < R+1.6] = C(74, 78, 82); s.img[(d < R+1.6) & (yy < cy-R*.55)] = C(120, 125, 128); s.img[d < R] = BLACK if face is None else face
        X, Y = int(cx), int(cy); q = max(2, int(R-1.4))
        for k in range(8):                                     # one pixel per mark
            t = k*np.pi/4; hot = arc and (k*45-arc[0]) % 360 < arc[1]; s.img[int(round(Y-np.cos(t)*q)), int(round(X+np.sin(t)*q))] = RED*1.25 if hot else marks*.9
        t = np.radians(needle)
        for q in np.arange(0, R-2.4, .5): s.img[int(round(Y-np.cos(t)*q)), int(round(X+np.sin(t)*q))] = C(240, 116, 60)
        s.img[Y, X] = C(170, 190, 200)
    def horizon(s, x, y, r):
        """Live attitude indicator."""
        s.bezel(x, y, 2*r+.018, 2*r+.018); s.panes(x, y, r, 128, 194, 36, .004)
    def compass(s, x, y, r): s.bezel(x, y, 2*r+.018, 2*r+.018); s.panes(x, y, r, 480, 288, 31, .004)
    def dial(s, x, y, r, cell):
        """Live needle. 0 speed, 1 engine, 2 altitude, 3 fuel, 4 load, 5 climb, 6 gear."""
        cx, cy = s.px(x, y); H, W = s.img.shape[:2]; yy, xx = np.mgrid[0:H, 0:W]+.5; d = np.hypot(xx-cx, yy-cy); s.img[d < r*PANEL+2.2] = C(70, 74, 78); s.img[(d < r*PANEL+2.2) & (yy < cy-r*PANEL*.5)] = C(122, 127, 130)
        s.panes(x, y, r, 32+64*cell, 288, 31, .004)
    def panes(s, x, y, r, u, v, q, out):
        """A round window made of three strips."""
        k = r*.45; m = q*.45
        for a, b in (((-k, -r), (k, -r)), ((-r, -k), (r, -k)), ((-r, k), (r, k))): pass
        def strip(P): s.cab.quad(s.bone, [s.world(x+a, y+b, out) for a, b in P], None, uv=[(u+a/r*q, v+b/r*q) for a, b in P], live=True)
        strip(((-k, -r), (k, -r), (r, -k), (-r, -k))); strip(((-r, -k), (r, -k), (r, k), (-r, k))); strip(((-r, k), (r, k), (k, r), (-k, r)))
    def bezel(s, x, y, w, h, colour=C(30, 32, 36)):
        s.rect(x, y, w, h, colour, colour*1.9)
    def screen(s, x, y, w, h, page, keys=True, deep=.016, rim=.022, frame=C(38, 41, 45), row=None):
        """A display in a raised frame with keys around it."""
        W, H = w+2*rim, h+2*rim; a, b = round(W*PANEL), round(H*PANEL); img = np.ones((b, a, 3))*frame; img[0] *= 1.7; img[:, 0] *= 1.4; img[-1] *= .6; img[:, -1] *= .7
        i0, j0 = round(rim*PANEL), round(rim*PANEL); img[j0:b-j0, i0:a-i0] = C(6, 9, 12); img[j0-1, i0:a-i0] *= .5
        if keys:
            for t in np.linspace(.2, .8, 4):
                for u, v in ((t*a, .6), (t*a, b-1.4), (.6, t*b), (a-1.4, t*b)): img[int(v), int(u)] = C(150, 154, 154)
        P = [s.world(x-W/2, y-H/2, deep), s.world(x+W/2, y-H/2, deep), s.world(x+W/2, y+H/2, deep), s.world(x-W/2, y+H/2, deep)]; s.cab.quad(s.bone, P, img)
        for i in range(4):
            q = [(-W/2, -H/2), (W/2, -H/2), (W/2, H/2), (-W/2, H/2)]; u, v = q[i], q[(i+1) % 4]
            s.cab.quad(s.bone, [s.world(x+u[0], y+u[1], 0), s.world(x+v[0], y+v[1], 0), P[(i+1) % 4], P[i]], np.ones((1, 1, 3))*frame*(1.3, .8, .5, .8)[i])
        u0, v0, u1, v1 = row or (128*page+2, 1, 128*page+126, 127)
        s.cab.quad(s.bone, [s.world(x+i*w/2, y+j*h/2, deep+.002) for i, j in ((-1, -1), (1, -1), (1, 1), (-1, 1))], None, uv=[(u0, v0), (u1, v0), (u1, v1), (u0, v1)], live=True)
    def switches(s, x, y, w, h, nx, ny, tone=None, red=0):
        """A sub-panel with a few square buttons."""
        base = (s.c*.80 if tone is None else tone); s.rect(x, y, w, h, base); s.seam(x, y, w, h)
        for i in range(nx):
            for j in range(ny):
                a, b = s.px(x-w/2+(i+.5)*w/nx, y-h/2+(j+.5)*h/ny); a, b = int(a), int(b); s.img[b-1:b+1, a-1:a+1] = RED*1.2 if i+j*nx < red else C(186, 188, 184); s.img[b+1, a-1:a+1] = s.c*.45
    def lamps(s, x, y, w, h, nx, ny, on=(), body=C(24, 26, 29)):
        s.rect(x, y, w, h, body, body*1.8); cw, ch = w*PANEL/nx, h*PANEL/ny; a, b = s.px(x-w/2, y-h/2)
        for i in range(nx):
            for j in range(ny):
                u, v = int(a+i*cw+1), int(b+j*ch+1); col = {0: C(66, 70, 72), 1: AMBER, 2: RED*1.1, 3: GREEN}[dict(on).get((i, j), 0)]; s.img[v:v+max(1, int(ch)-1), u:u+max(1, int(cw)-1)] = col
    def warning(s, x, y, r):
        """Radar warning set: the outline of an aircraft and four lamps."""
        s.rect(x, y, 2*r, 2*r, C(18, 20, 22), C(90, 94, 96)); cx, cy = map(int, s.px(x, y)); R = int(r*PANEL)
        s.img[cy-R//2:cy+R//2+1, cx] = GREEN*.9; s.img[cy, cx-R//2:cx+R//2+1] = GREEN*.9
        for u, v in ((-1, -1), (1, -1), (-1, 1), (1, 1)): s.img[int(cy+v*R*.62), int(cx+u*R*.62)] = AMBER if v < 0 else RED*1.2
    def knob(s, x, y, r=.012, colour=C(30, 32, 35)): 
        cx, cy = s.px(x, y); H, W = s.img.shape[:2]; yy, xx = np.mgrid[0:H, 0:W]+.5; d = np.hypot(xx-cx, yy-cy); s.img[d < r*PANEL+.8] = colour*.6; s.img[d < r*PANEL] = colour*1.5; s.img[int(cy-r*PANEL*.5), int(cx)] = WHITE
    def line(s, x, y, w, h): s.rect(x, y, w, h, WHITE*.95)
    def build(s):
        a, d, h = s.top/2, s.low/2, s.h
        P = [(-a, 0), (a, 0), (d, h), (-d, h)]; s.cab.quad(s.bone, [s.world(*q) for q in P], s.img, uv=[tuple(s.px(*q)) for q in P])


# ---------------------------------------------------------------- the room around the crew
def tub(c, front, back, deck=None):
    """Walls from the glass line to the floor, floor and both ends. All of it stays inside the skin of the airframe."""
    b = c.bone('pilot_tub'); r = c.rail; zs = sorted({front, back, *[z for z in r[:, 0] if front < z < back], *np.arange(front+.24, back-.05, .24)}); img = c.surface; rows = []
    for z in zs:
        w, y = c.edge(z); f = min(max([c.floor]+[c.bottom(x, z+q)+.015 for x in (-.25, 0, .25) for q in (-.03, .03)]), y-.12); L = [y, y-.05, y-.18, (y-.18)*.5+f*.5, f+.02]
        L = [max(v, f+.02) for v in L]; rows.append((z, f, [(max(.10, c.side(v, z, w-.004)) if k else w-.004, v) for k, v in enumerate(L)]))
    for (z0, f0, A), (z1, f1, B) in zip(rows, rows[1:]):
        for k in range(4):
            art = img(z1-z0, max(A[k][1]-A[k+1][1], B[k][1]-B[k+1][1], .02), c.colour*(.86-.05*k), noise=k > 1); art[:, 0] *= .8
            for sd in (-1, 1):
                P = [(sd*A[k][0], A[k][1], z0), (sd*B[k][0], B[k][1], z1), (sd*B[k+1][0], B[k+1][1], z1), (sd*A[k+1][0], A[k+1][1], z0)]; c.quad(b, P if sd > 0 else [P[1], P[0], P[3], P[2]], art if sd > 0 else art[:, ::-1])
        w0, w1 = A[4][0], B[4][0]; c.quad(b, [(-w0, A[4][1], z0), (w0, A[4][1], z0), (w1, B[4][1], z1), (-w1, B[4][1], z1)], img(2*max(w0, w1), z1-z0, c.dark*.9))
    for (z, f, L), sg in ((rows[0], 1), (rows[-1], -1)):
        for (w0, y0), (w1, y1) in zip(L, L[1:]):
            P = [(-w0, y0, z), (w0, y0, z), (w1, y1, z), (-w1, y1, z)]; c.quad(b, P if sg > 0 else [P[1], P[0], P[3], P[2]], img(2*w0, max(.02, y0-y1), (c.dark if sg > 0 else c.colour)*.8, noise=False))
    if deck is not None: shelf(c, back, r[-1, 0], c.dark*1.1, sink=.012)


def shelf(c, z0, z1, colour, sink=.0, crown=None, flat=.80):
    """Closes the space under the glass between two stations. crown(z): height of the flat middle part."""
    b = c.bone('pilot_tub'); r = c.rail; zs = sorted({z0, z1, *[z for z in r[:, 0] if z0 < z < z1]})
    for a, d in zip(zs, zs[1:]):
        (w0, y0), (w1, y1) = c.edge(a), c.edge(d); m0, m1 = (max(crown(a), y0) if crown else y0-sink), (max(crown(d), y1) if crown else y1-sink); y0, y1 = y0-sink, y1-sink; u0, u1 = w0*flat, w1*flat
        m0, m1 = (max(y, min(m, *(c.lid(x, z)-.025 for x in (0, u)))) for m, y, u, z in ((m0, y0, u0, a), (m1, y1, u1, d)))
        c.quad(b, [(-u0, m0, a), (u0, m0, a), (u1, m1, d), (-u1, m1, d)], c.surface(2*max(u0, u1), d-a, colour)); art = c.surface(max(w0, w1)*(1-flat)+.03, d-a, colour*.85)
        c.quad(b, [(-w0, y0, a), (-u0, m0, a), (-u1, m1, d), (-w1, y1, d)], art); c.quad(b, [(u0, m0, a), (w0, y0, a), (w1, y1, d), (u1, m1, d)], art[:, ::-1])


def coaming(c, z, top, nose, colour, lip=.06, flat=.80, thick=.030):
    """Glare shield from the windscreen to the board: a flat slab with bevelled shoulders and a lip over the instruments."""
    zf = c.rail[0, 0]; zk = zf+.30*(z-zf); shelf(c, zf, z, colour, crown=lambda q: np.interp(q, [zf, zk, z], [c.edge(zf)[1], max(c.edge(zk)[1], c.edge(zf)[1]+.30*(top-c.edge(zf)[1])+.02), top]), flat=flat)
    b = c.bone('pilot_tub'); w, y = c.edge(z); u = w*flat; e = lip
    for (x0, y0), (x1, y1), sh in (((-w, y), (-u, top), .85), ((-u, top), (u, top), 1.12), ((u, top), (w, y), .85)):
        P = [(x0, y0, z), (x1, y1, z), (x1, y1, z+e), (x0, y0, z+e)]; q = [C(*p)-C(0, thick, 0) for p in P]; L = np.hypot(x1-x0, y1-y0)
        c.quad(b, P, c.surface(L, e, colour*sh, noise=False)); c.quad(b, [P[3], P[2], q[2], q[3]], c.surface(L, thick, colour*sh*.8, noise=False)); c.quad(b, [q[3], q[2], q[1], q[0]], c.surface(L, e, colour*.45, noise=False))
    # Dark backing behind the board up to the shield.
    c.quad(b, [(-u, top, z), (u, top, z), (w, y, z), (-w, y, z)], c.surface(2*w, top-y, colour*.5, noise=False)); c.quad(b, [(-w, y, z), (w, y, z), (w, y-.3, z-.02), (-w, y-.3, z-.02)], c.surface(2*w, .3, colour*.4, noise=False))


def consoles(c, z0, z1, y, inner, cx=0., sides=(-1, 1), base=None, red=1, inside=None, plates=4):
    """Side consoles with rows of switches. inner: distance of the inner edge from the middle of the seat."""
    b = c.bone('console_boxes'); base = c.colour*.92 if base is None else base; zs = np.linspace(z0, z1, plates+1)
    for sd in sides:
        for i, (a, d) in enumerate(zip(zs, zs[1:])):
            w = min(c.edge(a)[0], c.edge(d)[0])-.006; xi, xo = cx+sd*inner, (sd*w if inside is None or sd*cx > 0 or cx == 0 or sd*np.sign(cx) > 0 else sd*inside)
            lo, hi = min(xi, xo), max(xi, xo)
            if hi-lo < .03: continue
            tone = base*(.80 if (i+(sd > 0)) % 2 else .95); c.box(b, (lo, min(y-.05, max(c.base(a, lo, hi), c.base(d, lo, hi))), a), (hi, y, d), tone, skip='nb')
            # Two or three cubes on every plate, one of them coloured.
            t = .024; m = (lo+hi)/2; step = (d-a)/3
            for k in range(2+(i+(sd > 0)) % 2):
                q = a+step*(k+.8); u = m+(-1) ** k*min(.022, (hi-lo)*.2); col = (RED if red and i == 0 and k == 0 else AMBER if (i+k) % 4 == 2 else GREEN*.8 if (i+k) % 5 == 4 else C(168, 172, 170) if k % 2 else C(34, 36, 40)); c.box(b, (u-t/2, y, q-t/2), (u+t/2, y+t*.7, q+t/2), col, skip='b')


def seat(c, cx, cushion, back, top, kind='k36', width=.36):
    """Ejection seats: K-36DM, ACES II and Mk 16."""
    n = c.bone('pilot_seat_%s' % ('l' if cx < 0 else 'r' if cx > 0 else 'main' if 'pilot_seat_main' not in c.faces else 'rear')); w = width/2
    frame, pad, strap = dict(k36=(C(40, 43, 46), C(104, 98, 72), C(150, 132, 96)), aces=(C(92, 96, 98), C(70, 78, 62), C(88, 92, 74)), mk16=(C(46, 48, 52), C(58, 62, 58), C(112, 114, 104)))[kind]
    z0 = back-.43; f = min(cushion-.14, max(c.base(z0, cx-w, cx, cx+w), c.base(back-.2, cx-w, cx, cx+w), c.base(back, cx-w, cx, cx+w)))
    c.box(n, (cx-w, cushion-.10, z0), (cx+w, cushion-.03, back), frame, skip='b'); c.box(n, (cx-w+.02, f, z0+.05), (cx+w-.02, cushion-.10, back), frame*.7, skip='bt')
    c.box(n, (cx-w+.03, cushion-.03, z0+.01), (cx+w-.03, cushion, back), pad, skip='b')
    for sd in (-1, 1): c.box(n, (cx+sd*(w-.03), cushion-.03, z0+.03), (cx+sd*w, cushion+.055, back), frame*1.05, skip='b')
    c.box(n, (cx-w+.03, cushion, back), (cx+w-.03, top-.23, back+.07), pad*.92, skip='b'); c.box(n, (cx-w+.005, cushion-.05, back+.05), (cx+w-.005, top-.12, back+.13), frame*.85, skip='b')
    hw = .115 if kind != 'aces' else .125
    c.box(n, (cx-hw, top-.24, back-.02), (cx+hw, top-.02, back+.13), frame*(1.0 if kind != 'aces' else .8)); c.box(n, (cx-hw+.03, top-.21, back-.045), (cx+hw-.03, top-.06, back-.02), pad*.75 if kind != 'k36' else C(30, 31, 33), skip='n')
    for sd in (-1, 1):
        c.box(n, (cx+sd*.075-.02, cushion+.10, back-.008), (cx+sd*.075+.02, top-.24, back+.001), strap, skip='n')
        if kind == 'k36':
            c.box(n, (cx+sd*(hw+.028)-.022, cushion+.30, back+.03), (cx+sd*(hw+.028)+.022, top, back+.10), C(58, 62, 64)); c.box(n, (cx+sd*(hw+.028)-.014, top-.13, back+.022), (cx+sd*(hw+.028)+.014, top-.05, back+.031), RED*.9, skip='n')
        if kind == 'aces': c.box(n, (cx+sd*(w+.004)-.012, cushion-.02, z0+.02), (cx+sd*(w+.004)+.012, cushion+.10, z0+.05), AMBER)
    if kind == 'k36':                                      # twin red loops between the knees
        for sd in (-1, 1):
            x = cx+sd*.033
            for u0, u1, v0, v1 in ((-.026, .026, .075, .090), (-.026, -.014, 0, .078), (.014, .026, 0, .078)): c.box(n, (x+u0, cushion+v0, z0-.012), (x+u1, cushion+v1, z0+.004), RED*1.12)
    if kind == 'mk16':
        for u0, u1, v0, v1 in ((-.045, .045, .070, .086), (-.045, -.031, 0, .072), (.031, .045, 0, .072)): c.box(n, (cx+u0, cushion+v0, z0-.012), (cx+u1, cushion+v1, z0+.004), C(214, 178, 40))
    return n


def stick(c, name, x, y, z, high, grip=C(40, 43, 47), boot=C(34, 36, 40), side=False):
    if not side: low = max(y, c.base(z, x-.04, x+.04)); high -= low-y; y = low
    n = c.bone('move_fb_stick_'+name, pivot=(x, y, z)); t = .030 if not side else .032; b = c.bone('pilot_tub')
    if not side:
        c.box(n, (x-.045, y-.02, z-.045), (x+.045, y+.05, z+.045), boot, skip='b'); c.box(n, (x-.030, y+.05, z-.030), (x+.030, y+.09, z+.030), boot*1.2, skip='b')
        c.box(n, (x-.014, y+.09, z-.014), (x+.014, y+high-.12, z+.014), grip*1.3)
    else: c.box(n, (x-.032, y, z-.032), (x+.032, y+.025, z+.032), boot, skip='b')
    g = y+high; c.box(n, (x-t/2, g-.13, z-.018), (x+t/2, g-.02, z+.018), grip, turn=((x, g-.13, z), 8)); c.box(n, (x-t*.72, g-.035, z-.030), (x+t*.72, g+.012, z+.012), grip*1.15, turn=((x, g-.13, z), 8))
    c.box(n, (x-.006, g+.010, z-.018), (x+.006, g+.020, z-.006), RED*1.2, turn=((x, g-.13, z), 8)); c.box(n, (x-t*.55, g-.012, z+.006), (x-t*.15, g+.004, z+.018), C(190, 192, 188), turn=((x, g-.13, z), 8))


def throttle(c, name, x, y, z, levers=2, colour=C(44, 47, 51)):
    n = c.bone('move_fb_power_'+name, pivot=(x, y-.03, z)); w = .034 if levers == 2 else .05
    for k in range(levers):
        u = x+(k-(levers-1)/2)*(w+.004); c.box(n, (u-.007, y-.03, z-.010), (u+.007, y+.06, z+.010), colour*1.5); c.box(n, (u-w/2, y+.055, z-.030), (u+w/2, y+.095, z+.022), colour); c.box(n, (u-.004, y+.062, z+.022), (u+.004, y+.074, z+.027), RED*1.1 if k == 0 else AMBER)
    b = c.bone('console_boxes'); c.box(b, (x-.045, y-.002, z-.10), (x+.045, y+.012, z+.07), colour*.8, skip='b')


def gear_lever(c, name, x, y, z, long=.10):
    n = c.bone('move_fb_selector_'+name, pivot=(x, y, z)); c.box(n, (x-.005, y-.005, z), (x+.005, y+.005, z+long), C(168, 172, 170)); c.box(n, (x-.012, y-.020, z+long-.008), (x+.012, y+.020, z+long+.014), C(48, 50, 52)); c.box(n, (x-.014, y-.008, z+long-.002), (x+.014, y+.008, z+long+.008), RED)


def lamps(c, x, y, z, gx, gy, gz):
    """Master warning on the shield, three gear lights by the lever."""
    n = c.bone('move_fb_warn'); c.box(n, (x-.016, y, z-.03), (x+.016, y+.022, z), C(240, 50, 34), skip='b')
    n = c.bone('move_fb_gear')
    for k in range(3): c.box(n, (gx-.008, gy+.030*k, gz-.004), (gx+.008, gy+.030*k+.016, gz+.006), C(96, 220, 104), skip='n')


def pedals(c, cx, y, z, apart=.11, metal=C(112, 116, 116)):
    y = max(y, c.base(z, cx-apart, cx+apart))
    for sd, k in ((-1, 'l'), (1, 'r')):
        n = c.bone('move_fb_pedal%d_%s' % (0 if cx == 0 else 1 if cx < 0 else 2, k) if 'move_fb_pedal0_'+k not in c.faces or cx else 'move_fb_pedal3_'+k, pivot=(cx+sd*apart, y+.12, z)); x = cx+sd*apart
        c.box(n, (x-.045, y, z-.012), (x+.045, y+.13, z+.008), metal, turn=((x, y, z), 18), art=dict(z=grid(.09, .13, metal))); c.box(n, (x-.008, y+.05, z-.10), (x+.008, y+.07, z), metal*.7)


def grid(w, h, base):
    W, H = round(w*PLAIN), round(h*PLAIN); a = np.ones((H, W, 3))*base*.8; a[::2, ::2] *= 1.35; a[0] = base*1.2; return a


def hud(c, cx, y, z, w=.17, h=.17, body=.17, high=.075, posts=True, lean=30, colour=C(34, 36, 40), pane=True, deep=.17):
    """Head-up display: a box on the shield, the frame and a tinted combiner."""
    b = c.bone('pilot_hud'); c.box(b, (cx-body/2, y-.03, z-deep), (cx+body/2, y+high, z), colour, skip='b', art=dict(z=hud_face(body, high+.03, colour)))
    c.box(b, (cx-body*.36, y+high, z-deep*.8), (cx+body*.36, y+high+.006, z-.03), C(66, 60, 28), skip='b')
    at = (cx, y+high, z-deep*.62); P = lambda x, v: spin(C(cx+x, y+high+v, z-deep*.62), at, -lean+0.)
    if posts:
        for sd in (-1, 1): c.beam(b, P(sd*w/2, -.01), P(sd*w/2, h), .010, colour*1.25)
        c.beam(b, P(-w/2, h), P(w/2, h), .008, colour*1.1)
    if pane:
        q = [P(-w/2, h), P(w/2, h), P(w/2, 0), P(-w/2, 0)]; uv = [(505, 505)]*4; c.quad(b, q, None, uv=uv, glass=True); c.quad(b, [q[1], q[0], q[3], q[2]], None, uv=uv, glass=True)


def hud_face(w, h, base):
    W, H = round(w*PANEL), round(h*PANEL); a = np.ones((H, W, 3))*base; a[0] *= 1.6; a[-1] *= .6; m = H//2
    a[m-2:m+2, W//2-2:W//2+2] = base*.5; a[m, W//2] = WHITE; return a
