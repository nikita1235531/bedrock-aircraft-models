"""Cockpits in the plain cube style of the reference models: one texture pixel is a sixteenth of a block.

A faceted shield runs from the windscreen to the board. The board carries one wide screen, the horizon with a screen on
either side, frames of small cubes, a few toggles and a pedestal with a sloping screen. Plain ledges follow the walls.
Every room is fitted to the glass line and the skin of its airframe. Units are blocks, nose at -Z, right at +X.
"""
import gzip, io, struct
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT/'resources/assets/flightblocks'
C = lambda *v: np.array(v, float)
PLAIN = 16      # pixels per block
SEAL = .066     # the rubber strip of the canopy reaches this far inside the glass line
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
        if np.linalg.norm(p[2]-p[3]) < 1e-9: n = np.cross(p[2]-p[0], p[1]-p[0])
        n = n/(np.linalg.norm(n)+1e-12)
        if live is None and not glass:
            img = np.clip(img, 0, 255).astype(np.uint8); key = img.shape[:2]+(img.tobytes(),); s.images.setdefault(key, img)
            h, w = img.shape[:2]; uv = uv or ((0, 0), (w, 0), (w, h), (0, h))
        else: key = 'live' if live else 'glass'
        if bone not in s.faces: s.bone(bone)
        s.faces[bone].append((p, n, key, uv))

    def surface(s, w, h, base, noise=True, line=False):
        """Flat paint. Larger plates carry a lighter line one pixel inside the edge."""
        w, h = max(1, round(w*PLAIN)), max(1, round(h*PLAIN)); img = np.ones((h, w, 3))*base
        if line and min(w, h) > 3:
            hi = np.minimum(base*1.22+10, 255); img[1, 1:-1] = hi; img[1:-1, 1] = hi
            if w > 7: img[2:-1, w//2:w//2+2] = base*1.07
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

    def bevel(s, bone, lo, hi, base, r=.0156, art=None, skip='', put=None, tint=None):
        """Cube with one flat bevel along its edges.
        put: optional map of points, for boxes that stand at an angle."""
        a, b = np.minimum(lo, hi).astype(float), np.maximum(lo, hi).astype(float); r = min(r, .48*(b-a).min()); base = np.array(base, float); art = art or {}; put = put or (lambda q: q); o = np.array(put(C(0, 0, 0)))
        D = dict(z=(2, 1), n=(2, 0), t=(1, 1), b=(1, 0), l=(0, 0), r=(0, 1)); dirs = {k: (lambda v: v)(np.eye(3)[i]*(1 if hi_ else -1)) for k, (i, hi_) in D.items()}; turn = lambda v: np.array(put(v))-o
        def P(k, *signs):
            """Point of face k. signs: which side on every axis, the axis of the face itself is flush."""
            i = D[k][0]; return C(*[(a[j] if sg < 0 else b[j])+(0 if j == i else -sg*r) for j, sg in enumerate(signs)])
        N = {'z': 1., 'n': .85, 't': 1.06, 'b': .7, 'l': .92, 'r': .92}
        order = dict(z=((-1, 1, 1), (1, 1, 1), (1, -1, 1), (-1, -1, 1)), n=((1, 1, -1), (-1, 1, -1), (-1, -1, -1), (1, -1, -1)), t=((-1, 1, -1), (1, 1, -1), (1, 1, 1), (-1, 1, 1)), b=((-1, -1, 1), (1, -1, 1), (1, -1, -1), (-1, -1, -1)), l=((-1, 1, -1), (-1, 1, 1), (-1, -1, 1), (-1, -1, -1)), r=((1, 1, 1), (1, 1, -1), (1, -1, -1), (1, -1, 1)))
        for k, c4 in order.items():
            if k in skip: continue
            q = [put(P(k, *c)) for c in c4]; s.quad(bone, q, art[k] if k in art else s.surface(np.linalg.norm(q[1]-q[0]), np.linalg.norm(q[3]-q[0]), base*N[k]))
        side = lambda i, sg: 'lbn'[i] if sg < 0 else 'rtz'[i]
        flat = np.ones((1, 1, 3))
        for i in range(3):                             # edges parallel to axis i
            j, k = [q for q in range(3) if q != i]
            for sj in (-1, 1):
                for sk in (-1, 1):
                    A, B = side(j, sj), side(k, sk)
                    if A in skip and B in skip: continue
                    e = lambda F, si: P(F, *[si if q == i else sj if q == j else sk for q in range(3)]); p = [e(A, -1), e(A, 1), e(B, 1), e(B, -1)]; m = [dirs[A], dirs[A], dirs[B], dirs[B]]
                    if np.dot(np.cross(p[3]-p[0], p[1]-p[0]), dirs[A]+dirs[B]) < 0: p, m = [p[1], p[0], p[3], p[2]], [m[1], m[0], m[3], m[2]]
                    s.quad(bone, [put(q) for q in p], flat*base*(N[A]+N[B])/2*1.05)
        for sg in np.ndindex(2, 2, 2):
            g = [2*v-1 for v in sg]; F = [side(i, g[i]) for i in range(3)]
            if sum(k in skip for k in F) > 1: continue
            p = [P(k, *g) for k in F]; m = [dirs[k] for k in F]
            if np.dot(np.cross(p[2]-p[0], p[1]-p[0]), sum(m)) < 0: p, m = p[::-1], m[::-1]
            s.quad(bone, [put(q) for q in (p[0], p[1], p[2], p[2])], flat*base)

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
                        top = s.edge(q[2])[1]; c = int(255*np.clip(1.0-.40*max(0, top-.14-q[1])/max(.3, top-s.floor), .66, 1))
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


# ---------------------------------------------------------------- the room around the crew
def tub(c, front, back, deck=None):
    """Walls from the glass line to the floor, floor and both ends. All of it stays inside the skin of the airframe."""
    b = c.bone('pilot_tub'); r = c.rail; zs = sorted({front, back, *[z for z in r[:, 0] if front < z < back], *np.arange(front+.24, back-.05, .24)}); img = c.surface; rows = []
    for z in zs:
        w, y = c.edge(z); f = min(max([c.floor]+[c.bottom(x, z+q)+.015 for x in (-.25, 0, .25) for q in (-.03, .03)]), y-.12); L = [y-.004, y-.005, y-.18, (y-.18)*.5+f*.5, f+.02]
        L = [max(v, f+.02) for v in L]; rows.append((z, f, [(max(.10, c.side(v, z, w-SEAL)) if k else w-.004, v) for k, v in enumerate(L)]))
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


def facets(c, z, m, sink=0.):
    """Cross section under the glass: sill, shoulder, flat top, shoulder, sill."""
    w, y = c.edge(z); y -= sink; m = max(m, y); out = []
    for x, h in ((-1, 0), (-.92, .55), (-.70, 1), (.70, 1), (.92, .55), (1, 0)): out.append(C(x*w, max(y, min(y+(m-y)*h, c.lid(x*w*.99, z)-.025)), z))
    return out


def shelf(c, z0, z1, colour, sink=.0, crown=None, line=False):
    """Closes the space under the glass between two stations. crown(z): height of the flat top."""
    b = c.bone('pilot_tub'); r = c.rail; zs = sorted({z0, z1, *[z for z in r[:, 0] if z0 < z < z1], *([z0+(z1-z0)*t for t in (.3, .65)] if crown else [])}); rows = [facets(c, z, crown(z) if crown else -9, sink) for z in zs]; hi = np.minimum(colour*1.22+10, 255)
    for k, (A, B) in enumerate(zip(rows, rows[1:])):
        for i, sh in enumerate((.80, .92, 1., .92, .80)):
            q = [A[i], A[i+1], B[i+1], B[i]]
            if max(np.linalg.norm(np.cross(q[1]-q[0], q[3]-q[0])), np.linalg.norm(np.cross(q[2]-q[1], q[3]-q[2]))) < 1e-7: continue
            art = c.surface(max(np.linalg.norm(q[1]-q[0]), np.linalg.norm(q[2]-q[3])), zs[k+1]-zs[k], colour*sh)
            if line:
                if i == 2 and art.shape[1] > 5: art[:, 1] = hi; art[:, -2] = hi
                if k == len(rows)-2 and art.shape[0] > 2: art[-2] = hi*sh
            c.quad(b, q, art)


class Board:
    """The face under the shield. k scales the reference layout, whose screens are three pixels wide."""
    def __init__(s, c, z, top, colour, k=1., lean=16, cx=0., high=.50, tag='', turn=0):
        s.c, s.z, s.k, s.lean, s.cx, s.turn, s.colour = c, z, k, lean, cx, turn, np.array(colour, float); s.bone = c.bone('instrument_board'+tag); s.u = .1875*k; s.q = .031*k; s.high = high; s.y = top; s.inner = s.u/2+s.q+.016
    def at(s, x, y, out=0.):
        """Board to world. The outer parts turn towards the crew."""
        if abs(x) > s.inner: a = np.radians(s.turn); d = abs(x)-s.inner; sx = np.sign(x); x = sx*(s.inner+d*np.cos(a)-out*np.sin(a)); out = d*np.sin(a)+out*np.cos(a)
        return spin(C(s.cx+x, s.y-y, s.z+out), C(s.cx, s.y, s.z), s.lean)
    def block(s, x, y, w, h, deep, colour, base=0., face=None, live=None):
        """A cube standing on the board."""
        q = [(-w/2, -h/2), (w/2, -h/2), (w/2, h/2), (-w/2, h/2)]; P = [s.at(x+a, y+b, base+deep) for a, b in q]; O = [s.at(x+a, y+b, base) for a, b in q]; colour = np.array(colour, float)
        s.c.quad(s.bone, P, np.ones((1, 1, 3))*colour if face is None else face)
        for i, sh in enumerate((1.18, .8, .6, .8)): s.c.quad(s.bone, [O[i], O[(i+1) % 4], P[(i+1) % 4], P[i]], np.ones((1, 1, 3))*colour*sh)
        if live: a, n = live; m = .10*h; W, H = w-2*m, h-2*m; s.c.quad(s.bone, [s.at(x+i*W/2, y+j*H/2, base+deep+.003) for i, j in ((-1, -1), (1, -1), (1, 1), (-1, 1))], None, uv=[(a*8+.02, 448.02), ((a+n)*8-.02, 448.02), ((a+n)*8-.02, 487.98), (a*8+.02, 487.98)], live=True)
    def keys(s, x, y, n, across, cols):
        """A row or a column of cubes. cols: colours by position, everything else is grey."""
        p = s.u/n
        for i in range(n):
            t = (i-(n-1)/2)*p; s.block(x+(t if across else 0), y+(0 if across else t), (p if across else s.q)*.84, (s.q if across else p)*.84, .022, cols.get(i, C(84, 84, 84)))
    def toggles(s, x, y, cols):
        for i, col in enumerate(cols):
            u = x+(i-(len(cols)-1)/2)*.034; s.block(u, y, .020, .020, .018, C(120, 120, 120)); P = lambda v, o: s.at(u, v, o); s.c.beam(s.bone, P(y, .018), P(y+.028, .050), .016, col)
    def build(s, cols, twin=False):
        """The face fills the whole section: the outline of the shield above the sills, wall to wall below them."""
        u, q, k, c, f = s.u, s.q, s.k, s.c, s.colour; h1 = .205*k; y1 = .014; y2 = y1+h1+.014+q+u/2; s.under = y2+u/2+.012; s.bottom = s.under+.050; tilt = np.cos(np.radians(s.lean))
        edge = [(p[0], (s.y-p[1])/tilt) for p in facets(c, s.z, s.y)]; W, sill = edge[-1]; down = lambda y: (c.side(s.at(0, y)[1], s.at(0, y)[2], c.edge(s.at(0, y)[2])[0]-SEAL), y); right = [edge[3], edge[4], (W-.004, sill), down(sill+.004), down(max(s.under, sill+.03)), down(s.bottom)]; s.half = down(y2)[0]
        c.quad(s.bone, [s.at(-s.inner, 0), s.at(s.inner, 0), s.at(s.inner, s.bottom), s.at(-s.inner, s.bottom)], c.surface(2*s.inner, s.bottom, f*.96))
        for sd in (-1, 1):
            for (x0, v0), (x1, v1) in zip(right, right[1:]):
                p = [(sd*s.inner, v0), (sd*x0, v0), (sd*x1, v1), (sd*s.inner, v1)]; p = p if sd > 0 else [p[1], p[0], p[3], p[2]]; c.quad(s.bone, [s.at(*q_) for q_ in p], c.surface(max(x0, x1)-s.inner, max(v1-v0, .01), f*.86))
        # The wide screen spans the flat top of the shield, never more than the row below.
        x = s.inner+u/2+.006; row = x+u/2+q+.004+(u+2*q+.012 if twin else 0); s.row = row; s.wide(0, y1+h1/2, 2*min(row, edge[3][0]+(edge[4][0]-edge[3][0])*min(1, y1/max(.01, edge[4][1]))-.008), h1); s.block(0, y2, u, u, .008, C(16, 16, 16), live=(17, 5))
        for sd in (-1, 1): s.keys(sd*(u/2+q/2+.003), y2, 6, False, cols.get('mid', {}))
        for sd, cell in ((-1, 12), (1, 22)):
            n = 'left' if sd < 0 else 'right'; s.block(sd*x, y2, u, u, .010, C(16, 16, 16), live=(cell, 5)); s.keys(sd*x, y2-u/2-q/2-.002, 6, True, cols.get(n+'_top', {})); s.keys(sd*(x+u/2+q/2+.002), y2, 6, False, cols.get(n, {}))
            if twin: X = x+u+q+.012; s.block(sd*X, y2, u, u, .010, C(16, 16, 16), live=(22 if sd < 0 else 12, 5)); s.keys(sd*X, y2-u/2-q/2-.002, 6, True, {}); s.keys(sd*(X+u/2+q/2+.002), y2, 6, False, cols.get(n, {}))
            s.toggles(sd*(s.inner+(.075 if twin else .036)), s.under+.012, cols.get('toggles', [C(145, 145, 145)]*2)*(2 if twin else 1))
        return s
    def wide(s, x, y, w, h):
        """The wide screen stands a little proud and hides the edge of the shield."""
        P = lambda a, b, o: spin(C(s.cx+a, s.y-b, s.z+o), C(s.cx, s.y, s.z), s.lean); c = s.c; q = [(-w/2, y-h/2), (w/2, y-h/2), (w/2, y+h/2), (-w/2, y+h/2)]; f = [P(a, b, .052) for a, b in q]; o = [P(a, b, 0) for a, b in q]
        c.quad(s.bone, f, np.ones((1, 1, 3))*C(16, 16, 16))
        for i, sh in enumerate((46, 26, 14, 26)): c.quad(s.bone, [o[i], o[(i+1) % 4], f[(i+1) % 4], f[i]], np.ones((1, 1, 3))*sh)
        m = .012; r = [P(a, b, .055) for a, b in ((-w/2+m, y-h/2+m), (w/2-m, y-h/2+m), (w/2-m, y+h/2-m), (-w/2+m, y+h/2-m))]; c.quad(s.bone, r, None, uv=[(.02, 448.02), (95.98, 448.02), (95.98, 487.98), (.02, 487.98)], live=True)
    def pedestal(s, long=.30, slope=34, cols={}, width=None):
        """Between the knees: a sloping box with the small screen."""
        c = s.c; u = s.u; w = 2*s.inner; top = s.at(0, s.bottom-.004); a = np.radians(slope); d = C(0, -np.sin(a), np.cos(a)); n = C(0, np.cos(a), np.sin(a)); o = C(s.cx, top[1], top[2]); R = C(1, 0, 0); b = s.bone; f = s.colour
        P = lambda x, t, h=0.: o+R*x+d*t+n*h; low = min(max(c.base(q, s.cx-w/2, s.cx, s.cx+w/2) for q in (top[2], P(0, long/2)[2], P(0, long)[2])), P(0, long)[1]-.02); F = [P(-w/2, 0), P(w/2, 0), P(w/2, long), P(-w/2, long)]; c.quad(b, F, c.surface(w, long, f))
        G = [C(p[0], low, p[2]) for p in F]
        for i, sh in ((1, .7), (2, .85), (3, .7)): j = (i+1) % 4; c.quad(b, [F[j], F[i], G[i], G[j]], c.surface(np.linalg.norm(F[i]-F[j]), F[i][1]-low, f*sh))
        def cube(x, t, W, T, h, col, live=None):
            q = [P(x+i*W/2, t+j*T/2, h) for i, j in ((-1, -1), (1, -1), (1, 1), (-1, 1))]; g = [P(x+i*W/2, t+j*T/2) for i, j in ((-1, -1), (1, -1), (1, 1), (-1, 1))]; c.quad(b, q, np.ones((1, 1, 3))*col)
            for i, sh in enumerate((.9, .8, .65, .8)): c.quad(b, [g[i], g[(i+1) % 4], q[(i+1) % 4], q[i]], np.ones((1, 1, 3))*col*sh)
            if live: m = .1*T; c.quad(b, [P(x+i*(W/2-m), t+j*(T/2-m), h+.003) for i, j in ((-1, -1), (1, -1), (1, 1), (-1, 1))], None, uv=[(live*8+.02, 448.02), ((live+5)*8-.02, 448.02), ((live+5)*8-.02, 487.98), (live*8+.02, 487.98)], live=True)
        m = .040+s.q+u/2; cube(0, m, u, u, .008, C(16, 16, 16), 27); p = u/6
        for i in range(6):
            e = (i-2.5)*p; cube(e, m-u/2-s.q/2-.003, p*.84, s.q*.84, .018, cols.get(('t', i), C(84, 84, 84)))
            for sd in (-1, 1): cube(sd*(u/2+s.q/2+.003), m+e, s.q*.84, p*.84, .018, cols.get(('l' if sd < 0 else 'r', i), C(84, 84, 84)))


def shield(c, z, top, lean, colour, lip=.050):
    zf = c.rail[0, 0]; y0 = c.edge(zf)[1]; shelf(c, zf, z, colour, crown=lambda q: np.interp(q, [zf, zf+.3*(z-zf), zf+.65*(z-zf), z], [y0, y0+.50*(top-y0), y0+.82*(top-y0), top]), line=True)
    rim(c, z, top, lean, colour, lip)


def rim(c, z, top, lean, colour, lip=.050):
    """The end of the shield lies in the plane of the board and frames it."""
    b = c.bone('pilot_tub'); t = .024; w, y = c.edge(z); L0 = facets(c, z, top); A = [C(p[0], p[1], z+(top-p[1])*np.tan(np.radians(lean))) for p in L0]
    for i, (p, v) in enumerate(zip(A, A[1:])):
        sh = (.80, .92, 1., .92, .80)[i]; c.quad(b, [L0[i], L0[i+1], v, p], c.surface(np.linalg.norm(v-p), .06, colour*sh)); F = [p, v, v+C(0, -.012, lip*.6), p+C(0, -.012, lip*.6)]; q = [g-C(0, t, 0) for g in F]; L = np.linalg.norm(v-p)
        c.quad(b, F, c.surface(L, lip, np.minimum(colour*1.1, 255)*sh)); c.quad(b, [F[3], F[2], q[2], q[3]], c.surface(L, t, colour*sh*.75)); c.quad(b, [q[3], q[2], q[1], q[0]], c.surface(L, lip, colour*.5))


def ledges(c, z0, z1, level, wide, colour):
    """A plain sill on both sides with one light line along the inner edge. Returns its height at any z."""
    b = c.bone('console_boxes'); zs = sorted({z0, z1, *[z for z in c.rail[:, 0] if z0 < z < z1]}); hi = np.minimum(colour*1.25+12, 255)
    for a, d in zip(zs, zs[1:]):
        (w0, _), (w1, _) = c.edge(a), c.edge(d); y0 = y1 = level; L = d-a; W = max(3, round(wide*PLAIN)); H = max(1, round(L*PLAIN)); top = np.ones((H, W, 3))*colour; top[:, 1] = hi
        for sd in (-1, 1):
            o0, o1 = c.side(y0, a, w0-SEAL)+.004, c.side(y1, d, w1-SEAL)+.004; i0, i1 = o0-wide, o1-wide; f0, f1 = (min(y-.08, c.base(z, sd*i)) for y, z, i in ((y0, a, i0), (y1, d, i1))); r = [(sd*o0, y0, a), (sd*i0, y0, a), (sd*i1, y1, d), (sd*o1, y1, d)]
            e = .0312; r = [(sd*o0, y0, a), (sd*(i0+e), y0, a), (sd*(i1+e), y1, d), (sd*o1, y1, d)]; k = [(sd*(i0+e), y0, a), (sd*i0, y0-e, a), (sd*i1, y1-e, d), (sd*(i1+e), y1, d)]; v = [(sd*i0, y0-e, a), (sd*i1, y1-e, d), (sd*i1, f1, d), (sd*i0, f0, a)]; flip = lambda q: [q[1], q[0], q[3], q[2]]
            c.quad(b, r if sd < 0 else flip(r), np.ones((H, W, 3))*colour); c.quad(b, k if sd < 0 else flip(k), c.surface(.03, L, hi)); c.quad(b, v if sd > 0 else flip(v), c.surface(L, max(y0-f0, y1-f1), colour*.68))


def cluster(c, x, y, z, cols, n=3, m=3, p=.034):
    """A little field of cubes on the ledge."""
    b = c.bone('console_boxes')
    for i in range(n):
        for j in range(m): u, v = x+(i-(n-1)/2)*p, z+(j-(m-1)/2)*p; c.box(b, (u-p*.42, y-.004, v-p*.42), (u+p*.42, y+.012, v+p*.42), cols.get((i, j), C(78, 78, 78)), skip='b')


def grip(c, bone, x, y, z, colour=C(56, 56, 56), flip=1, high=.16):
    """Hand grips: a base, a metal stalk, a block with a smaller one on top and a red pad towards the crew."""
    n = c.bone(bone, pivot=(x, y, z)); B = lambda w, y0, y1, d, col, dz=0, r=0: (c.bevel if r else c.box)(n, (x-w, y+y0, z+dz-d), (x+w, y+y1, z+dz+d), col, skip='b', **(dict(r=r) if r else {}))
    B(.031, -.01, .012, .031, colour*.8); B(.016, .012, .070, .016, C(145, 145, 145)); B(.036, .062, .138, .038, colour, r=.010); B(.024, .138, .158, .026, colour*1.15, -.006)
    c.box(n, (x-flip*.036-.005, y+.076, z-.022), (x-flip*.036+.005, y+.122, z+.022), RED*1.1)


def seat(c, cx, cushion, back, top, width, frame, pad, style='check'):
    """Two padded slabs in a frame and a head block."""
    tag = 'l' if cx < 0 else 'r' if cx > 0 else 'main' if 'pilot_seat_main' not in c.faces else 'rear'; n = c.bone('pilot_seat_'+tag); w = width/2; z0 = back-.46; f = min(cushion-.12, max(c.base(z, cx-w, cx, cx+w) for z in (z0, back-.2, back)))
    def quilt(W, H):
        W, H = max(3, round(W*PLAIN)), max(3, round(H*PLAIN)); a = np.ones((H, W, 3))*pad; y, x = np.mgrid[0:H, 0:W]
        if style == 'check': a[(x+y) % 2 == 0] = pad*1.16
        elif style == 'stripe': a[:, ::2] = pad*1.14
        elif style == 'cross': a[(y % 2 == 0) & (np.abs(x-(W-1)/2) > .6)] = pad*1.25
        a[0] = np.minimum(pad*1.35+6, 255); return a
    c.box(n, (cx-w, f, z0), (cx+w, cushion-.018, back+.10), frame*.8, skip='b'); c.bevel(n, (cx-w+.031, cushion-.05, z0-.012), (cx+w-.031, cushion, back+.01), pad, r=.0156, art=dict(t=quilt(width-.09, .45)), skip='bn')
    # Back: two steps of the frame, the pad, a shoulder block and the head block.
    m = top-.25; c.bevel(n, (cx-w, cushion-.02, back+.02), (cx+w, m, back+.16), frame, skip='b'); c.box(n, (cx-w+.0625, m, back+.03), (cx+w-.0625, m+.047, back+.15), frame*.94, skip='b')
    c.bevel(n, (cx-w+.045, cushion-.02, back-.006), (cx+w-.045, m-.045, back+.05), pad, art=dict(z=quilt(width-.12, m-.045-cushion)), skip='bn')
    h = min(.125, w*.62); c.bevel(n, (cx-h, m+.03, back+.005), (cx+h, top, back+.145), frame*1.06, skip='b'); c.box(n, (cx-h+.031, m+.062, back-.010), (cx+h-.031, top-.031, back+.006), pad*1.05, skip='n')


