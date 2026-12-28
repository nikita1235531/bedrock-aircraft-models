"""Bake the Pantsir-S1: tools/aircraft/pantsir.py writes the mesh, the 1024 pixel skin and the item icon.

KamAZ-6560 chassis: 7.14 m from the first to the last axle, 2.55 m wide, about 11 m with the module.
The turret, the radar and the launcher follow the side view of the vehicle. Metres, nose along -Z.
"""
import math, random, zlib
from pathlib import Path
import meshkit
from meshkit import *
meshkit.UNIT = K = 32; Z = K/16       # two texture pixels where a Minecraft block has one

LIVERY = 'pantsir_s1'; OFFSET = (0, 0, 0)
SHIFT = [0, 0]                      # height and length offset of the part being built
M = lambda x, y, z: (x*K, (y+SHIFT[0])*K, (z+SHIFT[1])*K)
AXLES = [-3.62, -1.74, 2.12, 3.62]; R, H = .747, .69      # tyre radius over the corners, axle height
root = Bone('hull')
at = lambda name, parent, x, y, z: Bone(name, parent, (x, y, z), blocks=True)
TZ = 2.1; UP, BACK = .22, .33; piv = lambda n, p, y, z: at(n, p, 0, y+UP, z+BACK)
turret = piv('turret', root, 2.74, TZ); guns = piv('guns', turret, 3.6, TZ); tracker = piv('tracker', turret, 3.58, .45); antenna = piv('antenna', turret, 3.96, 3.72)


def B(bone, x0, x1, y0, y1, z0, z1, mat='skin', skip='', rot=None, org=None):
    return box('b', bone, M(x0, y0, z0), M(x1, y1, z1), mat, rot=rot, org=None if org is None else M(*org), skip=skip)
def S(bone, x0, x1, *a, **k):
    if 'rot' in k:
        r = k.pop('rot'); o = k.pop('org', None)
        B(bone, x0, x1, *a, rot=r, org=o, **k); B(bone, -x1, -x0, *a, rot=(r[0], -r[1], -r[2]), org=None if o is None else (-o[0], *o[1:]), **k)
    else: B(bone, x0, x1, *a, **k); B(bone, -x1, -x0, *a, **k)
def prism(bone, pts, x0, x1, mat='skin', mats=None, ends=True):
    """Solid with a side profile of (z, y) points, from x0 to x1."""
    m = Mesh('prism', bone, mat); m.axis = np.array((1., 0, 0)); a = [M(x0, y, z) for z, y in pts]; b = [M(x1, y, z) for z, y in pts]
    for i in range(len(pts)):
        j = (i+1) % len(pts); m.f(a[i], a[j], b[j], b[i], mat=mats[i] if mats else None)
    m.orient()
    if ends:                                                   # each end is painted as one sheet
        for p, sign in ((a, -1), (b, 1)):
            p = [np.array(q) for q in p]
            if (sum(np.cross(p[i]-p[0], p[i+1]-p[0]) for i in range(1, len(p)-1))[0])*sign*(1 if x1 > x0 else -1) < 0: p = p[::-1]
            for i in range(1, len(p)-1, 2): m.F.append(([p[0], *p[i:i+3]], mat)); m.src[len(m.F)-1] = p
    return m
def tube(bone, x, y, z0, z1, r, mat, cap0=None, cap1=None, n=8):
    ring = lambda z: [M(x+r*math.cos(2*math.pi*(i+.5)/n), y+r*math.sin(2*math.pi*(i+.5)/n), z) for i in range(n)]
    return Mesh('tube', bone, mat).loft([ring(z0), ring(z1)], cap0=cap0, cap1=cap1).orient()
def rhomb(bone, x, y, z0, z1, r, mat, cap0=None, cap1=None, r1=None):
    """Square bar standing on its edge, as every tube and barrel of the turret is."""
    ring = lambda z, r: [M(x+r*c, y+r*s_, z) for c, s_ in ((1, 0), (0, 1), (-1, 0), (0, -1))]
    a, b = ring(z0, r), ring(z1, r1 or r); m = Mesh('rhomb', bone, mat).loft([a, b]).orient()
    for p, mt, sg in ((a, cap0, -1), (b, cap1, 1)):
        if mt: p = p if sg > 0 else p[::-1]; q = Mesh('end', bone, mt).f(*p); q.axis = np.array((math.sqrt(.5), math.sqrt(.5), 0))
    return m
def lozenge(bone, x, y, z0, z1, r, mat):
    for s_ in (1, -1): rhomb(bone, s_*x, y, z0, z1, r, mat, cap0=mat)
def stack(bone, rows, mat, cap='under', mats=None):
    """Body with bevelled front corners. rows: (height, front, half width, bevel, back), from the bottom up."""
    ring = lambda y, zf, w_, v_, zb: [M(-w_, y, zb), M(-w_, y, zf+v_*.62), M(-w_+v_, y, zf), M(w_-v_, y, zf), M(w_, y, zf+v_*.62), M(w_, y, zb)]
    m = Mesh('stack', bone, mat); m.axis = np.array((1., 0, 0)); R_ = [ring(*q) for q in rows]
    for a, b in zip(R_, R_[1:]):
        for i in range(6): j = (i+1) % 6; m.f(a[i], a[j], b[j], b[i], mat=mats[i] if mats else None)
    for p, mt in ((R_[0][::-1], cap), (R_[-1], mat)):
        m.F.append(([np.array(q) for q in p[:4]], mt)); m.F.append(([np.array(p[0]), *[np.array(q) for q in p[3:]]], mt)); m.src[len(m.F)-1] = m.src[len(m.F)-2] = [np.array(q) for q in p]
    return m.orient()
def quad(bone, mat, *p):
    m = Mesh('q', bone, mat); m.axis = np.array((1., 0, 0)); return m.f(*[M(*q) for q in p])
def side(bone, mat, x, z0, z1, y0, y1):
    quad(bone, mat, (x, y1, z1), (x, y0, z1), (x, y0, z0), (x, y1, z0)); quad(bone, mat, (-x, y1, z0), (-x, y0, z0), (-x, y0, z1), (-x, y1, z1))

# ---------------------------------------------------------------- underbody: ladder frame with daylight above it, axles, tanks, mudguards
S(root, .32, .53, 1.10, 1.42, -4.6, 5.95, mat='frame')
for z in (-4.4, -2.68, -.4, .9, 2.87, 4.6, 5.8): B(root, -.32, .32, 1.14, 1.38, z-.08, z+.08, 'frame')
B(root, -.62, .62, 1.42, 1.70, -4.10, -2.90, 'frame'); B(root, -.96, .96, 1.40, 1.70, -2.72, -1.80, 'frame'); S(root, .30, .58, 1.42, 1.70, -1.10, -.84, mat='frame'); S(root, .30, .58, 1.42, 1.70, 1.44, 1.72, mat='frame')
B(root, -1.24, 1.24, 1.44, 1.70, 1.72, 4.08, 'skin'); B(root, -.92, .92, 1.36, 1.44, 5.36, 6.0, 'frame')
B(root, -.13, .13, .84, 1.08, -1.4, 2.2, 'frame'); B(root, -.27, .27, .80, 1.10, -1.72, -1.30, 'frame')
for z in AXLES:
    B(root, -.86, .86, .60, .80, z-.10, z+.10, 'frame'); B(root, -.26, .28, .52, 1.08, z-.2, z+.2, 'frame'); S(root, .46, .60, .80, 1.12, z-.12, z+.12, mat='frame')
    S(root, .42, .58, .80, .90, z-.62, z+.62, mat='frame')
B(root, -.10, .10, .60, .70, 2.2, 3.6, 'frame'); S(root, .62, .72, .62, .72, 2.2, 3.6, mat='frame')
B(root, .56, 1.28, 1.02, 1.42, -.30, .38, 'tank'); rhomb(root, 1.02, .92, -.24, .38, .17, 'tank', 'tank', 'tank'); B(root, .56, 1.32, .80, 1.44, .46, 1.34, 'tank'); B(root, -1.32, -.56, .80, 1.44, -.28, .56, 'tank'); B(root, -1.28, -.56, .98, 1.42, .64, 1.30, 'tank')
for z in (.52, .88, 1.24): B(root, .54, 1.345, .775, 1.45, z, z+.055, 'strap')
for z in (-.20, .14, .46): B(root, -1.345, -.54, .775, 1.45, z, z+.055, 'strap')
for z in (-.18, .26): B(root, .55, 1.30, 1.00, 1.43, z, z+.055, 'strap')
def guard(z, up, tilt):
    """Mudguard in two bent halves. up: height of the upper edge."""
    d = math.copysign(1, tilt); S(root, .74, 1.42, up-.56, up, z-.025, z+.025, mat='flap', rot=(-tilt, 0, 0), org=(0, up, z)); z2 = z+math.sin(math.radians(abs(tilt)))*d*.55; y2 = up-.55*math.cos(math.radians(tilt))
    S(root, .74, 1.42, y2-.56, y2, z2-.025, z2+.025, mat='flap', rot=(-tilt*.35, 0, 0), org=(0, y2, z2))
S(root, .74, 1.42, 1.645, 1.695, 1.75, 4.10, mat='flap'); guard(1.76, 1.68, -32); guard(4.10, 1.68, 32); S(root, .74, 1.42, 1.60, 1.65, -3.95, -2.95, mat='flap'); guard(-2.96, 1.64, 34); guard(-1.20, 1.64, 34)
lozenge(root, .62, 1.06, -2.74, -2.40, .10, 'frame')

# ---------------------------------------------------------------- wheels: one solid octagon, sunk rim, square hub with bolt holes
for i, z in enumerate(AXLES):
    for s, n in ((1, 'r'), (-1, 'l')):
        w = at(f'wheel_{i}_{n}', root, s*1.12, H, z); ring = lambda x, q: [M(x, H+q*math.sin(2*math.pi*(k+.5)/8), z+q*math.cos(2*math.pi*(k+.5)/8)) for k in range(8)]
        rows = [(.84, .60), (.84, 1), (1.40, 1), (1.40, .64), (1.36, .62)]; rr = [ring(s*x, R*q) for x, q in rows]
        for (a, b), mt in zip(zip(rr, rr[1:]), ('tire', 'tread', 'tire', 'rim')):
            m = Mesh(mt, w, mt, s)
            for k in range(8):
                p = [np.array(q) for q in (a[k], a[(k+1) % 8], b[(k+1) % 8], b[k])]; nrm = np.cross(p[1]-p[0], p[2]-p[0]); c0 = sum(p)/4-np.array(M(s*1.12, H, z)); inward = mt == 'rim'
                m.f(*(p if (nrm@c0 > 0) != inward else p[::-1]))
        for q, mt, sg in ((rr[0], 'back', -s), (rr[-1], 'hub', s)):
            p = [np.array(v) for v in q]; m = Mesh(mt, w, mt, s); p = p if np.cross(p[1]-p[0], p[2]-p[0])[0]*sg > 0 else p[::-1]
            for k in range(1, 7, 2): m.F.append(([p[0], *p[k:k+3]], mt)); m.src[len(m.F)-1] = p
        a, b = sorted((s*1.36, s*1.385)); B(w, a, b, H-.16, H+.16, z-.16, z+.16, 'cap', skip='W' if s > 0 else 'E'); a, b = sorted((s*1.385, s*1.41)); B(w, a, b, H-.095, H+.095, z-.095, z+.095, 'cap', skip='W' if s > 0 else 'E')

# ---------------------------------------------------------------- cab: upright hood, greenhouse narrowing to the roof, arch over the first axle
W = 1.30
stack(root, [(1.45, -5.00, W, .26, -4.22), (1.96, -5.06, W, .26, -4.22)], 'cab')
stack(root, [(1.96, -5.05, W, .26, -3.0), (2.36, -5.04, W, .26, -2.80), (2.52, -4.95, W, .24, -2.76)], 'cab')
prism(root, [(-4.24, 1.72), (-4.24, 1.97), (-3.0, 1.97), (-3.04, 1.72)], -W, W, 'cab', mats=['cab', 'cab', 'black', 'under'])
f = lambda y, d=0: float(np.interp(y, (1.45, 1.96, 2.36, 2.52, 3.24), (-5.00, -5.06, -5.04, -4.95, -4.53)))-d       # nose line
top = lambda y: W-max(0, y-2.52)*.13
def slab(y0, y1, za, zb, x0, x1, th=.06):                       # part of the sloping front
    prism(root, [(f(y0), y0), (f(y1), y1), (f(y1)+th, y1), (f(y0)+th, y0)], x0, x1, 'cab')
slab(2.52, 2.62, 0, 0, -1.24, 1.24); slab(3.18, 3.26, 0, 0, -1.20, 1.20)
for s in (1, -1):                                              # pillars, door top and the closed rear quarter of the cab
    a, b = sorted((s*1.14, s*1.26)); slab(2.52, 3.26, 0, 0, a, b)
    m = Mesh('wall', root, 'cab'); wall = lambda pts: [[M(s*(top(y)-d), y, z) for z, y in pts] for d in (0, .07)]
    for pts in ([(-4.95, 2.52), (-4.53, 3.24), (-4.42, 3.24), (-4.72, 2.52)], [(-4.53, 3.18), (-4.36, 3.46), (-3.62, 3.50), (-3.62, 3.18)], [(-3.62, 2.52), (-3.62, 3.50), (-2.84, 3.52), (-2.76, 2.52)], [(-4.80, 2.52), (-4.80, 2.575), (-3.60, 2.575), (-3.60, 2.52)], [(-4.36, 2.55), (-4.36, 3.20), (-4.30, 3.20), (-4.30, 2.55)]):
        o_, i_ = wall(pts); mt = 'black' if pts[0][0] == -4.36 else 'cab'
        for p, sg in ((o_, s), (i_, -s)):
            p = [np.array(q) for q in p]; p = p if np.cross(p[1]-p[0], p[2]-p[0])[0]*sg > 0 else p[::-1]; m.f(*p, mat=mt if sg == s else 'black')
        c0 = sum(np.array(q) for q in o_+i_)/8
        for k in range(4):
            p = [np.array(q) for q in (o_[k], o_[(k+1) % 4], i_[(k+1) % 4], i_[k])]; nn = np.cross(p[1]-p[0], p[2]-p[0]); m.f(*(p if nn@(sum(p)/4-c0) > 0 else p[::-1]), mat='cab')
prism(root, [(-4.55, 3.22), (-4.36, 3.45), (-4.02, 3.52), (-2.84, 3.54), (-2.84, 3.44), (-4.30, 3.40)], -1.18, 1.18, 'cab', mats=['cab', 'cab', 'cab', 'cab', 'black', 'black'])
S(root, 1.17, 1.19, 3.40, 3.50, -4.2, -2.86, mat='cab')
B(root, -1.22, 1.22, 2.50, 3.46, -2.90, -2.78, 'cab'); quad(root, 'cabback', (1.18, 3.42, -2.905), (1.18, 2.53, -2.905), (-1.18, 2.53, -2.905), (-1.18, 3.42, -2.905)); quad(root, 'black', (-1.22, 2.526, -4.8), (-1.22, 2.526, -2.9), (1.22, 2.526, -2.9), (1.22, 2.526, -4.8))
prism(root, [(-4.86, 2.53), (-4.72, 2.72), (-4.44, 2.68), (-4.40, 2.53)], -1.14, 1.14, 'frame')      # dashboard, wheel, three seats
B(root, -.80, -.36, 2.70, 2.74, -4.44, -4.10, 'black', rot=(-24, 0, 0)); B(root, -.61, -.55, 2.55, 2.72, -4.42, -4.30, 'frame')
for x in (-.58, .06, .68): B(root, x-.27, x+.27, 2.53, 2.64, -4.10, -3.50, 'seat'); B(root, x-.27, x+.27, 2.56, 2.98, -3.58, -3.42, 'seat', rot=(-8, 0, 0)); B(root, x-.14, x+.14, 2.96, 3.10, -3.50, -3.40, 'seat', rot=(-8, 0, 0))
q = lambda mat, x0, x1, y0, y1, d: quad(root, mat, (x1*(1 if y1 < 2.6 else .97), y1, f(y1, d)), (x1, y0, f(y0, d)), (x0, y0, f(y0, d)), (x0*(1 if y1 < 2.6 else .97), y1, f(y1, d)))
q('window', -1.14, 1.14, 2.62, 3.18, -.03)
for x0, x1, y0, y1 in ((-1.155, -1.09, 2.61, 3.19), (1.09, 1.155, 2.61, 3.19), (-1.10, 1.10, 2.61, 2.67), (-1.10, 1.10, 3.13, 3.19)): q('frame', x0, x1, y0, y1, -.012)
for s in (1, -1):
    p = [(s*(top(3.18)-.03), 3.18, -3.62), (s*(top(2.575)-.03), 2.575, -3.62), (s*(top(2.575)-.03), 2.575, -4.30), (s*(top(3.18)-.03), 3.18, -4.30)]; quad(root, 'window', *(p if s > 0 else p[::-1]))
for a, b in ((-.82, -.29), (-.25, .25), (.29, .82)): q('grille', a, b, 1.56, 1.90, .014)
for x in (-1.02, .16): B(root, x, x+.76, 2.66, 2.70, -4.93, -4.89, 'black', rot=(0, 0, 14))
B(root, -.30, .30, 1.84, 1.96, -5.085, -5.04, 'frame')
stack(root, [(.86, -5.14, 1.29, .30, -4.62), (1.02, -5.20, 1.29, .30, -4.50), (1.37, -5.20, 1.29, .30, -4.34)], 'cab'); B(root, -1.06, 1.06, 1.36, 1.46, -5.08, -4.5, 'frame'); B(root, -.34, .34, 1.40, 1.50, -5.14, -5.0, 'frame')
for y0, y1, x in ((1.24, 1.36, .48), (1.05, 1.17, .48)): B(root, -x, x, y0, y1, -5.215, -5.15, 'frame')
S(root, .52, .64, .92, 1.02, -5.19, -5.10, mat='black')
lozenge(root, .93, 1.70, -5.085, -5.02, .135, 'lamp'); lozenge(root, .84, 1.22, -5.215, -5.14, .094, 'amber'); S(root, .74, .94, .90, .98, -5.19, -5.10, mat='foglamp')
for x0, x1 in ((-1.45, -1.285), (1.285, 1.45)):
    for p in ([(-4.86, .90), (-4.36, .86), (-4.12, 1.34), (-4.86, 1.38)], [(-4.86, 1.38), (-4.12, 1.34), (-3.80, 1.76), (-4.08, 1.94)], [(-4.08, 1.94), (-3.80, 1.76), (-2.98, 1.78), (-2.98, 1.92)]): prism(root, p, x0, x1, 'cab')
S(root, W, W+.03, 2.02, 2.09, -4.80, -4.73, mat='marker'); S(root, W, W+.035, 2.04, 2.16, -3.48, -3.36, mat='marker'); S(root, W, W+.03, 2.16, 2.22, -3.92, -3.70, mat='black'); S(root, W, W+.05, 2.24, 2.36, -4.52, -4.34, mat='frame')
B(root, -.40, .40, 3.44, 3.52, -4.34, -4.24, 'edge')
for x in (-.20, 0, .20): B(root, x-.035, x+.035, 3.44, 3.515, -4.39, -4.33, 'marker')
rhomb(root, -1.22, 3.34, -4.50, -4.34, .115, 'black', 'lamp', 'black')
S(root, W-.08, W+.16, 3.10, 3.15, -4.62, -4.56, mat='black'); S(root, W-.02, W+.16, 2.38, 2.43, -4.82, -4.76, mat='black'); S(root, W+.10, W+.15, 2.42, 3.14, -4.76, -4.70, mat='black'); S(root, W+.08, W+.30, 2.70, 3.12, -4.86, -4.76, mat='frame'); S(root, W+.08, W+.32, 2.42, 2.62, -4.90, -4.76, mat='frame')
B(root, -.44, .44, 3.52, 3.57, -3.92, -3.20, 'hatch'); B(root, -1.0, 1.0, 1.70, 3.50, -2.80, -2.70, 'frame'); S(root, .62, .74, 1.72, 2.60, -2.86, -2.62, mat='frame')

# ---------------------------------------------------------------- cooler block behind the cab, crew module, deck with screens, power module
W = 1.42
B(root, -1.24, 1.24, 1.68, 3.14, -2.60, -1.80, 'inner'); S(root, 1.24, 1.34, 1.62, 3.10, -2.62, -1.74, mat='louver'); B(root, -1.10, 1.10, 3.12, 3.24, -2.48, -1.80, 'frame'); quad(root, 'net', (-1.26, 3.39, -2.80), (-1.26, 3.39, -1.66), (1.26, 3.39, -1.66), (1.26, 3.39, -2.80))
S(root, 1.24, 1.32, 3.28, 3.40, -2.80, -1.66, mat='edge'); B(root, -1.26, 1.26, 3.30, 3.40, -2.84, -2.78, 'edge')
prism(root, [(-1.66, 1.68), (-1.66, 3.33), (-.70, 3.35), (.14, 3.10), (.14, 1.68)], -W, W, 'back_', mats=['skin', 'skin', 'skin', 'skin', 'under'])
S(root, W, W+.03, 1.84, 3.10, -1.40, -.66, mat='panelside'); S(root, W+.02, W+.07, 1.78, 3.16, -.60, -.54, mat='rail')
for y in (1.96, 2.40): S(root, W+.02, W+.10, y, y+.075, -1.30, -.84, mat='frame')
S(root, W, W+.10, 2.44, 2.80, -1.78, -1.62, mat='skin')
prism(root, [(-1.52, 3.33), (-1.52, 3.365), (-.78, 3.385), (-.78, 3.35)], -1.12, 1.12, 'hatch')
D0, D1 = .18, 3.86
B(root, -W+.04, W-.04, 1.70, 2.99, D0, D1, 'inner', skip='UD'); B(root, -W, W, 3.00, 3.08, D0, D1); B(root, -W, W, 1.68, 1.94, D0, D1)
for z in (D0, 1.98, D1-.06): S(root, W-.10, W, 1.94, 3.00, z, z+.06 if z != 1.98 else z+.10, mat='edge')
S(root, W-.08, W, 2.44, 2.50, D0+.06, D1-.06, mat='edge')
for z0, z1 in ((D0+.06, 1.98), (2.08, D1-.06)):
    for y0, y1 in ((1.94, 2.44), (2.50, 3.00)): side(root, 'net', W-.003, z0, z1, y0, y1)
prism(root, [(3.98, 1.68), (3.98, 3.08), (5.44, 3.10), (5.44, 1.68)], -W, W, 'back_', mats=['skin', 'skin', 'back_', 'under']); B(root, -W+.1, W-.1, 1.76, 3.0, 3.84, 4.0, 'under')
S(root, W, W+.03, 1.84, 2.92, 4.62, 5.32, mat='vent'); B(root, -1.06, 1.06, 3.085, 3.13, 4.20, 5.50, 'hatch'); S(root, 1.02, 1.36, 3.09, 3.14, 5.60, 5.72, mat='edge')
S(root, 1.06, W, 1.68, 3.09, 5.44, 5.80, mat='back_'); B(root, -.98, .98, 1.76, 2.98, 5.44, 5.47, 'panelside')
for s in (1, -1):                                              # two leaning ladders in front of the lockers
    for x in (.66, 1.24): a, b = sorted((s*x, s*(x+.07))); B(root, a, b, 1.52, 3.06, 5.98, 6.05, 'edge', rot=(-11, 0, 0))
    for i, y in enumerate((1.70, 2.02, 2.34, 2.66, 2.96)): a, b = sorted((s*.68, s*1.28)); B(root, a, b, y-.03, y+.035, 5.95+.194*(2.29-y), 6.09+.194*(2.29-y), 'frame')
B(root, -1.12, 1.12, 1.44, 1.50, 5.40, 6.06, 'frame'); S(root, 1.0, 1.12, 1.20, 1.46, 5.6, 6.0, mat='frame')
B(root, -.92, .92, 1.02, 1.34, 6.02, 6.18, 'bumper'); S(root, .88, 1.24, 1.02, 1.34, 5.98, 6.14, mat='bumper', rot=(0, 24, 0), org=(.92, 1.2, 6.1)); S(root, .70, .86, 1.12, 1.24, 6.17, 6.20, mat='tail'); B(root, -.14, .14, .86, 1.10, 5.95, 6.24, 'frame'); B(root, -.24, .24, 1.12, 1.28, 6.17, 6.22, 'frame')

# ---------------------------------------------------------------- jacks
for i, z in enumerate((-.47, 5.46)):
    for s, n in ((1, 'r'), (-1, 'l')):
        a, b = sorted((s*1.27, s*1.52)); B(root, a, b, .86, 1.70, z-.125, z+.125, 'frame'); j = at(f'jack_{i}_{n}', root, s*1.395, 1.0, z)
        a, b = sorted((s*1.34, s*1.45)); B(j, a, b, .58, 1.60, z-.055, z+.055, 'black', skip='U'); a, b = sorted((s*1.21, s*1.58)); B(j, a, b, .53, .59, z-.185, z+.185, 'frame')

SHIFT[:] = UP, BACK
# ---------------------------------------------------------------- turret: long central block, sight head on top, radar rhomb in front
ring = lambda q, y: [M(q*math.cos(2*math.pi*(i+.5)/8), y, TZ-q*math.sin(2*math.pi*(i+.5)/8)) for i in range(8)]
m = Mesh('ring', turret, 'frame'); a, b = ring(1.06, 2.74), ring(1.02, 2.93)
for i in range(8): m.f(a[i], a[(i+1) % 8], b[(i+1) % 8], b[i])
B(turret, -.70, .70, 2.92, 4.08, 1.20, 3.55)
prism(turret, [(.52, 3.02), (.52, 3.70), (.68, 4.02), (1.20, 4.06), (1.20, 3.02)], -.57, .57)
prism(turret, [(.02, 3.12), (.18, 3.80), (.58, 3.68), (.52, 3.12)], -.64, .64); prism(turret, [(.195, 3.806), (.565, 3.695), (.565, 3.69), (.195, 3.80)], -.58, -.08, 'grid'); prism(turret, [(.195, 3.806), (.565, 3.695), (.565, 3.69), (.195, 3.80)], .08, .58, 'grid')
for a, b in ((-.60, -.38), (.38, .60)): quad(turret, 'beacon', (b, 3.72, .150), (b, 3.56, .112), (a, 3.56, .112), (a, 3.72, .150))
S(turret, .12, .47, 4.17, 4.56, 1.34, 1.78); B(turret, -.13, .13, 4.08, 4.60, 1.30, 1.80, 'edge'); S(turret, .17, .41, 4.27, 4.46, 1.325, 1.34, mat='optic'); B(turret, -.36, -.10, 4.35, 4.38, 1.29, 1.325, 'black')
B(turret, -.44, .44, 4.08, 4.12, 1.98, 2.92, 'hatch'); B(turret, -.46, .46, 4.08, 4.11, 3.06, 3.46, 'edge')
S(turret, .49, .58, 4.08, 4.34, 2.50, 2.59, mat='edge'); S(turret, .515, .555, 4.34, 6.30, 2.525, 2.565, mat='whip')
S(turret, .40, .54, 3.42, 4.08, 3.55, 4.28); B(turret, -.44, .44, 3.78, 3.96, 3.55, 4.18, 'edge'); B(turret, -.40, .40, 3.10, 3.50, 3.55, 3.66, 'louver')
S(turret, .41, .53, 3.74, 3.86, 4.20, 4.84, mat='edge', rot=(46, 0, 0), org=(0, 3.80, 4.24)); B(turret, -.41, .41, 3.34, 3.44, 4.58, 4.70, 'edge')
S(turret, 1.20, 1.76, 3.42, 3.50, 3.16, 4.02, mat='edge', rot=(20, 0, 0), org=(0, 3.4, 3.2))
# tracking radar: nested square plates turned on their corner, leaning back
lean, half = math.radians(17), math.radians(45)
for q, z0, z1, mt in ((.42, -.02, .13, 'plate'), (.33, -.05, -.02, 'emitter')):
    e = np.array((math.cos(half), math.sin(half), 0)); g = np.array((-math.sin(half), math.cos(half), 0)); k = np.array((0, 0, 1.)); tip = lambda p: np.array((p[0], p[1]*math.cos(lean)-p[2]*math.sin(lean), p[1]*math.sin(lean)+p[2]*math.cos(lean)))
    e, g, k = tip(e), tip(g), tip(k); o = np.array((0, 3.58, .06)); at_ = lambda a, b, c, e=e, g=g, k=k, q=q: M(*(o+e*a*q+g*b*q+k*c)); m = Mesh(mt, tracker, mt); m.axis = e
    F_ = [[at_(a, b, z0) for a, b in ((1, 1), (1, -1), (-1, -1), (-1, 1))], [at_(a, b, z1) for a, b in ((-1, 1), (-1, -1), (1, -1), (1, 1))]] + [[at_(a, b, z0), at_(a, b, z1), at_(c, d, z1), at_(c, d, z0)] for (a, b), (c, d) in zip(((1, 1), (1, -1), (-1, -1), (-1, 1)), ((1, -1), (-1, -1), (-1, 1), (1, 1)))]
    for p in F_[:1]+F_[2:] if mt == 'emitter' else F_:
        p = [np.array(v) for v in p]; n_ = np.cross(p[1]-p[0], p[2]-p[0]); c0 = sum(p)/4-np.array(M(*(o+k*(z0+z1)/2))); m.f(*(p if n_@c0 > 0 else p[::-1]))
B(tracker, -.15, .15, 3.34, 3.62, .14, .40, 'frame')

# ---------------------------------------------------------------- guns and missile tubes
S(guns, .70, 1.07, 3.44, 3.97, 2.30, 3.55); S(guns, .72, 1.05, 3.02, 3.46, 1.9, 3.1, mat='frame')
for s in (1, -1):
    rhomb(guns, s*.885, 3.71, 1.34, 2.32, .165, 'receiver', cap0='black'); rhomb(guns, s*.885, 3.71, 1.20, 1.36, .115, 'receiver', cap0='black')
    for x in (.825, .945): rhomb(guns, s*x, 3.71, -.30, 1.24, .058, 'barrel', cap0='bore')
ROWS, COLS = (3.90, 3.60, 3.30), (1.26, 1.56)
for y in ROWS:
    for x in COLS:
        for s in (1, -1):
            rhomb(guns, s*x, y, -.31, 3.16 if y > 3.8 else 1.30, .142, 'tubeskin', cap0='bore', cap1='tubeend')
            for z in (-.314, .62, 1.9): 
                if y > 3.8 or z < 1: rhomb(guns, s*x, y, z, z+.11, .153, 'tubering', cap0='tubering' if z > 0 else 'bore', cap1='tubering')
S(guns, 1.08, 1.74, 2.98, 3.75, 1.08, 2.86); S(guns, 1.74, 1.79, 2.98, 3.70, 1.14, 2.72, mat='panelside'); S(guns, 1.66, 1.82, 2.94, 3.80, 2.78, 2.98); S(guns, .98, 1.66, 3.67, 3.83, 3.16, 3.36)
for i in range(12):                                            # stepped front covers, gone once the round has left
    s = 1 if i % 2 == 0 else -1; x = COLS[1] if i % 4 < 2 else COLS[0]; y = ROWS[2-i//4]; c = at(f'cap_{i}', guns, s*x, y+UP, -.31+BACK)
    rhomb(c, s*x, y, -.36, -.31, .156, 'cover', cap0='cover')

# ---------------------------------------------------------------- search radar: thick flat slab on a square neck
B(antenna, -.17, .17, 3.94, 4.52, 3.55, 3.89, rot=(0, 45, 0))
prism(antenna, [(3.33, 4.47), (3.70, 5.48), (4.21, 5.30), (3.84, 4.29)], -1.0, 1.0, mats=['panel', 'skin', 'skin', 'skin'])
prism(antenna, [(3.86, 4.40), (3.98, 5.41), (4.34, 5.37), (4.26, 4.36)], -.70, .70)

# ---------------------------------------------------------------- camouflage net: draped over the cab, the crew module and along the hull
def net():
    rnd = random.Random(17); m = Mesh('net', at('camo_net', root, 0, 0, 0), 'camo'); m.axis = np.array((0, 0, 1.))
    zs = [-4.40+.37*i for i in range(28)]                      # one row of knots every 37 cm
    top_ = lambda z: float(np.interp(z, (-4.40, -4.02, -2.84, -2.76, -1.70, -.72, .14, .5, 5.6), (3.47, 3.60, 3.62, 3.50, 3.44, 3.40, 3.13, 3.09, 3.11)))
    side_ = lambda z: 1.27 if z < -2.8 else 1.49
    sag = lambda i, k, a: a*math.sin(i*1.9+k*2.3)+rnd.uniform(-a, a)*.5
    rows = []
    for i, z in enumerate(zs):
        window, y = z < -3.5, top_(z); w = side_(z); low = y-.30 if window else 2.28+.22*math.sin(i*1.3)+rnd.uniform(-.10, .10); low = max(low, 2.1); z2 = lambda k: z+rnd.uniform(-.05, .05)*(k > 0); half = []
        for k, (x_, y_) in enumerate(((w-.62, y+.03), (w-.25, y+.045), (w+.05, y-.05), (w+.11, y-(y-low)*.45), (w+.13, low), (w+.10, low-.17))):
            half.append((x_+(sag(i, k, .022) if k > 2 else 0), y_+(sag(i, k, .012) if z < .1 and k < 2 else 0), z2(k)))
        rows.append((half, z))
    def sheet_(a, b, c, d, mt):
        for p in ((a, b, c, d), (d, c, b, a)):                 # seen from both sides
            m.f(*[M(*q) for q in p[:3]], mat=mt); m.f(M(*p[0]), M(*p[2]), M(*p[3]), mat=mt)
    for (a, za), (b, zb) in zip(rows, rows[1:]):
        for k in range(5):
            if k < 1 and za > -.1: continue                    # the turret needs the deck
            mt = 'fringe' if k == 4 else 'camo'
            sheet_(a[k], a[k+1], b[k+1], b[k], mt); f_ = lambda q: (-q[0], q[1], q[2]); sheet_(f_(a[k+1]), f_(a[k]), f_(b[k]), f_(b[k+1]), mt)
        if za <= -.1:                                          # across the roof
            (xa, ya, _), (xb, yb, _) = a[0], b[0]; mid_a, mid_b = (0, ya+.02, za), (0, yb+.02, zb); sheet_(mid_a, a[0], b[0], mid_b, 'camo'); sheet_((-xa, ya, a[0][2]), mid_a, mid_b, (-xb, yb, b[0][2]), 'camo')


net()

# ================================================================ paint, after the reference sheets: flat bands, lit edges, pressed frames
C = lambda *c: np.array(c, float)
RIM, LIGHT, MID, LOW = C(68, 79, 51), C(59, 69, 45), C(50, 59, 39), C(42, 50, 34); BASE = MID; DEEP = C(33, 40, 28); WARM = C(80, 90, 60)      # forest greens
IRON = [C(74, 78, 81), C(58, 60, 63), C(44, 46, 48), C(32, 33, 36)]
FLAT = dict(frame=C(46, 48, 50), black=C(26, 27, 28), tank=C(52, 54, 56), strap=C(78, 80, 82), bumper=C(46, 48, 50), lamp=C(226, 232, 226), amber=C(206, 96, 34), tail=C(176, 44, 36), mirror=C(60, 66, 58), step=C(74, 79, 82), rail=C(176, 180, 182),
            under=C(38, 43, 38), inner=C(47, 52, 46), steel=C(150, 155, 158), gun=C(58, 61, 66), bore=C(14, 14, 15), cap=C(96, 103, 86), tubeend=C(66, 73, 61))


# ---------------------------------------------------------------- camouflage sheet
SHEET = Path(__file__).parent/'sheets/pantsir_camo.png'      # supplied by the owner of the mod, kept out of the repository
SHEET = np.asarray(Image.open(SHEET).convert('RGBA')).astype(float) if SHEET.exists() else None
CAMO = [(101, 19, 145, 42), (123, 69, 178, 87), (123, 88, 178, 105), (33, 61, 76, 116), (180, 57, 200, 94), (221, 96, 252, 111), (131, 143, 175, 162)]
PLAIN = [(147, 19, 191, 38), (184, 96, 220, 112), (184, 115, 220, 131), (33, 164, 76, 182), (78, 164, 121, 182), (176, 143, 220, 161), (173, 164, 216, 181), (123, 45, 148, 66), (101, 44, 121, 58), (145, 183, 180, 203)]
TOP = [(33, 185, 76, 199), (33, 61, 76, 116), (123, 69, 178, 87), (123, 88, 178, 105), (131, 143, 175, 162)]
SLATS, HUB, RIBS = (231, 114, 244, 130), (98, 295, 111, 308), (71, 306, 84, 356)


def forest(px):
    """The sheet as dark woodland: sand turns khaki, slate nearly black, olive deep green. Patterns, rivets and shading stay."""
    out = px.copy(); r_, g_, b_ = px[..., 0], px[..., 1], px[..., 2]; k = px[..., :3].mean(-1)
    out[..., :3] = px[..., :3]*(.68, .80, .60)
    sand = (r_-b_ > 26) & (k > 118); out[sand, :3] = C(116, 113, 78)*(k[sand]/196)[:, None]
    slate = (b_ > r_+2) & (k > 34); out[slate, :3] = C(21, 27, 24)*(.55+.45*k[slate]/62)[:, None]
    return out


RAW = SHEET; SHEET = None if SHEET is None else forest(SHEET)


def fit(n, m, rim=3):
    """Which of m source pixels goes to each of n target pixels. The rim with its rivets keeps its size."""
    rim = min(rim, n//3, m//3); mid = n-2*rim; k = np.arange(n); return np.where(k < rim, k, np.where(k >= n-rim, m-(n-k), rim+np.floor((k-rim+.5)*(m-2*rim)/max(1, mid)).astype(int)))


def patch(rect, w, h, rim=3, sheet=None):
    x0, y0, x1, y1 = rect; return (SHEET if sheet is None else sheet)[y0+fit(h, y1-y0, rim)][:, x0+fit(w, x1-x0, rim)]


def panels(w, h, rng, mt, up):
    """Cover a face with whole panels of the sheet, each close to its own size."""
    out = np.empty((h, w, 4)); nx, ny = max(1, round(w/46)), max(1, round(h/34)); xs = [round(i*w/nx) for i in range(nx+1)]; ys = [round(i*h/ny) for i in range(ny+1)]; last = None
    for y0, y1 in zip(ys, ys[1:]):
        for x0, x1 in zip(xs, xs[1:]):
            pool = TOP if up else CAMO if rng.random() < .93 else PLAIN; pw, ph = x1-x0, y1-y0
            cost = lambda q: abs(math.log(pw/(q[2]-q[0])))+abs(math.log(ph/(q[3]-q[1])))+rng.random()*.5+(9 if q == last else 0)
            last = min(pool, key=cost); p = patch(last, pw, ph); p = p[:, ::-1] if rng.random() < .5 else p; out[y0:y1, x0:x1] = p
    return out


def leaves(c):
    """Garnished net: string grid with cut leaves in four greens, holes in between."""
    P, n = c['P'], c['n']; x, y, z = P[..., 0], P[..., 1], P[..., 2]; top = abs(n[1]) > .6; a, b = np.floor(z/2), np.floor((x if top else y)/2);      # square cells, two texture pixels wide
    img = np.empty(x.shape+(4,))
    sx = 1 if float(x.mean()) >= 0 else 7; noise_ = lambda size, seed: soft_(a+a*0, b, size, seed+sx)
    leaf = .55*noise_(2.3, 3)+.45*noise_(1.01, 5); tone = noise_(4.5, 11)*.55+noise_(1.01, 13)*.45
    greens = np.array([C(27, 35, 25), C(44, 55, 33), C(60, 73, 41), C(92, 94, 62)]); img[..., :3] = greens[np.clip((tone*5.6-.8).astype(int), 0, 3)]
    string = (np.mod(a+b, 6) == 0) | (np.mod(a-b, 6) == 0); full_ = leaf > .44
    if c['mat'] == 'fringe': lo_, hi_ = b.min(), b.max(); full_ = leaf > .46+.30*(hi_-b)/max(1, hi_-lo_); string &= np.mod(a, 2) == 0
    img[string & ~full_, :3] = C(44, 50, 34); img[..., 3] = np.where(full_ | string, 255, 0); return np.clip(img, 0, 255)


def soft_(a, b, size, seed):
    a, b = a/size, b/size; i, j = np.floor(a), np.floor(b); f, g = a-i, b-j; f, g = f*f*(3-2*f), g*g*(3-2*g)
    def h_(i, j): v = np.sin(i*127.1+j*311.7+seed*74.7)*43758.5453; return v-np.floor(v)
    return (h_(i, j)*(1-f)+h_(i+1, j)*f)*(1-g)+(h_(i, j+1)*(1-f)+h_(i+1, j+1)*f)*g


def paint(c):
    mt, n = c['mat'], c['n']
    if mt in ('camo', 'fringe'): return leaves(c)
    if SHEET is None or mt not in ('cab', 'front', 'back_', 'skin', 'panelside', 'door', 'hatch', 'cap', 'tubeskin', 'louver', 'vent') or min(c['w'], c['h']) < 6 or n[1] < -.6: return drawn(c)
    q = c['q']; lo = q.min(0); w, h = c['w'], c['h']; i, j = np.clip(np.floor(c['u']-math.floor(lo[0]+1e-6)).astype(int), 0, w-1), np.clip(np.floor(c['v']-math.floor(lo[1]+1e-6)).astype(int), 0, h-1); P = c['P']
    rng = random.Random(zlib.crc32(repr((w, h, round(float(np.abs(P[..., 1]).max())), round(float(P[..., 2].min())), mt)).encode())); up = n[1] > .6
    if mt == 'cap': return patch(HUB, w, h, 1, RAW)[j, i] if abs(n[0]) > .7 else drawn(c)
    if mt == 'tubeskin':                                       # ribs run along the tube
        x0, y0, x1, y1 = RIBS; k = (j if w > h else i); l = (i if w > h else j); m = min(w, h); half = (x1-x0)//2; col = x0+half+np.clip(k*half//m, 0, half-1) if n[1] > 0 else x0+np.clip(k*half//m, 0, half-1); img = SHEET[y0+l % (y1-y0), col].copy(); img[..., :3] *= 1.08 if n[1] > 0 else .80; return np.clip(img, 0, 255)
    if mt in ('louver', 'vent'):
        img = drawn(c); m = 3; inner = (i >= m) & (j >= m) & (i < w-m) & (j < h-m); p = patch(SLATS, w-2*m, h-2*m, 1, RAW); img[inner] = p[np.clip(j-m, 0, h-2*m-1), np.clip(i-m, 0, w-2*m-1)][inner]; return img
    img = panels(w, h, rng, mt, up)[j, i].copy(); img[..., 3] = 255; img[..., :3] *= 1.0 if up else 1.10; return np.clip(img, 0, 255)


def drawn(c):
    P, n, E, mt = c['P'], c['n'], c['E'], c['mat']; x, y, z = P[..., 0], P[..., 1], P[..., 2]; img = np.empty(x.shape+(4,)); img[..., 3] = 255
    q = c['q']; lo, hi = q.min(0), q.max(0); em = np.full(x.shape, 99.)      # distance to the nearest edge
    for p_, r_ in zip(q, np.roll(q, -1, 0)):
        l_ = r_-p_; k = np.clip(((c['u']-p_[0])*l_[0]+(c['v']-p_[1])*l_[1])/max(1e-9, l_@l_), 0, 1); em = np.minimum(em, np.hypot(c['u']-p_[0]-k*l_[0], c['v']-p_[1]-k*l_[1])/Z)
    a, b = c['u']-lo[0], c['v']-lo[1]; w, h = hi-lo; up = n[1] > .6; down = n[1] < -.6     # along the face, and down it or outwards
    rng = random.Random(zlib.crc32(repr((round(float(w)), round(float(h)), round(float(np.abs(P[..., 1]).max())), round(float(z.min())), mt)).encode()))
    fa, fb = np.round(a-a.min()).astype(int), np.round(b-b.min()).astype(int)      # whole pixels, whatever the island offset
    t = b/max(1e-6, h) if not (up or down) else np.abs(x)/max(1e-6, np.abs(x).max())
    whole = len(q) == 4 and abs(sum(q[i][0]*q[(i+1) % 4][1]-q[(i+1) % 4][0]*q[i][1] for i in range(4)))/2 > .93*w*h
    a, b, w, h = a/Z, b/Z, w/Z, h/Z; cw, ch = c['w']/Z, c['h']/Z                # sizes in sixteenths, fa and fb stay in texture pixels
    def bands(k=1.):
        r = np.empty(x.shape+(3,)); r[:] = LOW
        if up: r[:] = LIGHT
        elif not down:                                         # light, shade, light, shade, dark: a soft bulge in five steps
            for lim, col in ((.72, MID), (.56, LIGHT), (.38, MID), (.20, LIGHT)): r[t < lim] = col
        return r*k
    def frame(d, inside=None):
        """Pressed panel: dark groove, lit lip, flat field, with the corner pixels left out."""
        p, q_ = np.minimum(a, w-a)-d, np.minimum(b, h-b)-d; k = np.minimum(p, q_); corner = (p < 1) & (q_ < 1)
        img[(k >= 0) & (k < .5) & ~corner, :3] = LOW; img[(k >= .5) & (k < 1), :3] = RIM
        if inside is not None: img[k >= 1, :3] = inside
    def steps(lines=()):
        """Broad flat steps from light to dark, set in from the sides, every edge one shade lighter."""
        ramp = np.array([WARM, RIM, LIGHT, MID, LOW, DEEP]); sd = np.minimum(fa, fa.max()-fa); n_ = int(fb.max())+1
        if up:
            k = np.minimum(sd, np.minimum(fb, fb.max()-fb)); L = np.full(x.shape, 2)
            if min(w, h) > 26: L[(sd > 10) & (np.minimum(fb, fb.max()-fb) > 14)] = 3; L[(sd > 10) & (sd < 15) & (np.minimum(fb, fb.max()-fb) < 18)] = 2
            L[k == 0] = 1
        elif down: L = np.full(x.shape, 4)
        else:
            table = (1, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 3, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 3) if n_ > 9 else (1, 2, 2, 3, 3, 3, 4, 4, 3) if n_ > 4 else (1, 2, 3, 4)
            t_ = fb/n_; rise = np.floor(3.99*np.clip(sd/max(1, fa.max()*.34), 0, 1))/3 if w > 14 else 0      # the light runs deeper towards the middle, in stairs
            t_ = np.clip(t_-.13*rise*np.sin(np.clip(t_, 0, 1)*math.pi)+.05, 0, .999) if n_ > 14 else t_
            L = np.array(table)[np.clip((t_*len(table)).astype(int), 0, len(table)-1)]; L[(fb == 0)] = 1; deep = (L >= 4) & (sd < 5); L[deep] = 3; L[(L == 3) & (sd < 3)] = 2
            L[(sd == 0) & (fb > 0) & (w > 4)] = np.minimum(L, 2)[(sd == 0) & (fb > 0) & (w > 4)]
        if wall_ and n_ > 14 and w > 14: L[(fb > 1) & (fb < n_*.24) & (sd > fa.max()*.20+2*(fb//3))] = np.minimum(L, 1)[(fb > 1) & (fb < n_*.24) & (sd > fa.max()*.20+2*(fb//3))]; warm = (fb > 1) & (fb < n_*.16) & (sd > fa.max()*.32)
        if mt == 'cab' and wall_: L[(fb == 0) & (n_ > 4)] = 0
        L = L.astype(float)
        if wall_ and n_ > 9: T = L.copy(); T[2:-2] = (L[1:-3]+2*L[2:-2]+L[3:-1])/4; hold = (fb < 2) | (fb > fb.max()-2); T[hold] = L[hold]; L = T      # soft transition between two steps
        for p_, q_, d_ in lines: m_ = (fa >= round(p_)) & (fa < round(q_)) & (fb > 0); L = L.astype(float); L[m_] += d_      # columns woven over the steps
        L = np.clip(L, 0, 5); i_ = np.minimum(L.astype(int), 4); return ramp[i_]+(ramp[i_+1]-ramp[i_])*(L-i_)[..., None]
    wall_ = not (up or down)
    if mt in ('cab', 'front', 'panelside', 'back_'):
        c0 = fa.max()/2; mid_ = abs(n[2]) > .5 and w > 24 or up and w > 24
        N_ = fa.max()+1; col = []
        if w > 9 and wall_ or mid_:
            for p, q_, d in ((3, 5, -.8), (9, 11, -.6), (11, 15, .45)): col += [(p, q_, d), (N_-q_, N_-p, d)]
            if mid_: col += [(c0-9, c0-7, -.9), (c0+8, c0+10, -.9), (c0-7, c0-4, .3), (c0+5, c0+8, .3)]
            elif w > 16:
                p = 20+rng.randrange(6)
                while p < N_-20: d = rng.choice((-.8, .5, .45)); q_ = p+(2 if d < 0 else rng.choice((4, 6))); col.append((p, q_, d)); p = q_+rng.randrange(7, 16)
        img[..., :3] = steps(col)
        if mt == 'panelside' and min(w, h) > 8:
            k = np.minimum(np.minimum(a, w-a), np.minimum(b, h-b)); cn = (np.minimum(a, w-a) < 4) & (np.minimum(b, h-b) < 4); img[(k >= 2.5) & (k < 3) & ~cn, :3] = LOW; img[(k >= 3) & (k < 3.5) & ~cn, :3] = RIM; img[k < .5, :3] = LIGHT
    elif mt in ('skin', 'door', 'hatch', 'tubeskin', 'tubering', 'edge', 'cover'):
        img[..., :3] = steps([(p, q_, d) for a0, a1, d in ((3, 5, -.7), (9, 13, .4)) for p, q_ in ((a0, a1), (fa.max()+1-a1, fa.max()+1-a0))] if w > 14 and wall_ and mt == 'skin' else []) if mt != 'edge' else LIGHT if up else MID if not down else LOW
        if mt in ('tubeskin', 'tubering'):                     # lit edge along the ridge, one shade per side
            hi_, lo_ = (LIGHT, MID) if n[1] > 0 else (LOW, DEEP); r_ = np.abs(x-x.mean()); img[..., :3] = hi_; img[r_ > r_.max()*.45, :3] = lo_
            if mt == 'tubering': img[..., :3] = RIM if n[1] > 0 else MID
        elif mt == 'cover': k = np.minimum(np.minimum(a, w-a), np.minimum(b, h-b)); img[..., :3] = LOW; img[k < 1, :3] = MID; img[k < .5, :3] = LIGHT; img[k > w/2-.6, :3] = MID
        elif mt != 'edge':
            if whole and not down and min(w, h) > 11 and mt in ('door', 'hatch'): frame(2 if min(w, h) < 18 else 3, MID if up else None)
            if False: img[(np.minimum(a, w-a) >= 1) & (np.minimum(a, w-a) < 2) & (np.minimum(b, h-b) >= 1) & (np.minimum(b, h-b) < 2), :3] = LOW*.8      # bolts in the corners
            if mt == 'door' and w > 12: img[(a > w-6) & (a < w-3) & (np.abs(b-h*.45) < 1), :3] = FLAT['black']; img[(a < 1.5) & (a > .8) & ((np.abs(b-h*.2) < 1.6) | (np.abs(b-h*.8) < 1.6)), :3] = LOW*.8
        if min(cw, ch) >= 3 and mt not in ('cover', 'tubeskin', 'tubering'):
            img[em < .5, :3] = RIM if up else MID if down else LIGHT
            if not (up or down): img[(em < .5) & (b < .5), :3] = RIM; img[(em < .5) & (b > h-.5), :3] = MID
    elif mt in ('louver', 'grille'):
        img[..., :3] = C(26, 28, 29) if mt == 'grille' else LOW*.62; s = fb if mt == 'grille' else fa
        if mt == 'grille': img[..., :3] = np.array([C(16, 17, 16), C(13, 14, 13), C(13, 14, 13), MID])[s % 4]
        else: img[..., :3] = np.array([LIGHT, MID, C(24, 27, 27), C(32, 35, 36)])[s % 4]
        if mt == 'louver': k = np.minimum(np.minimum(a, w-a), np.minimum(b, h-b)); img[k < 2, :3] = MID; img[(k >= 1.5) & (k < 2), :3] = LOW; img[k < .5, :3] = RIM
        if mt == 'louver' and h > 12: d = b-h*.52; img[np.abs(d) < .8, :3] = LIGHT; img[(d >= .8) & (d < 1.3) & (k > 2), :3] = LOW
    elif mt == 'net':
        img[..., :3] = C(72, 77, 72); img[t < .45, :3] = C(82, 87, 81); img[(fa+fb) % 2 == 0, 3] = 0; k = np.minimum(np.minimum(a, w-a), np.minimum(b, h-b)); img[k < .5, 3] = 255; img[k < .5, :3] = BASE
    elif mt in ('glass', 'glassside', 'optic'):
        steps = (C(24, 36, 40), C(30, 44, 49), C(24, 36, 40), C(30, 44, 49), C(24, 36, 40)); img[..., :3] = steps[0]
        for i, lim in enumerate((.42, .54, .64, .76)): img[t > lim, :3] = steps[i+1]
        img[(np.minimum(fa, fa.max()-fa) < 4), :3] += 8
        if mt == 'glass':                                      # wheel, seats and dashboard show as a grey strip
            rr_ = random.Random(5); tone = [rr_.choice((30, 30, 41, 52, 52, 68)) for _ in range(128)]; m_ = np.minimum(fa, fa.max()-fa); img[t > .80, :3] = np.array(tone)[m_//2][t > .80][:, None]*np.array((1, 1.01, 1.03))
            for p, q_, col in ((3, 3, C(104, 160, 172)), (4, 2, C(167, 176, 182))): img[(m_ == p) & (fb.max()-fb == q_), :3] = col
        else:
            for p, q_, col in ((2, 3, C(104, 160, 172)), (3, 2, C(167, 176, 182))): img[(fa == p) & (fb.max()-fb == q_) & (w > 6), :3] = col
        img[em < .5, :3] = IRON[1] if mt == 'glass' else IRON[2]
        if mt == 'optic': img[..., :3] = C(56, 122, 136); img[(a < w/2) & (b < h/2), :3] = C(104, 184, 194); img[(a >= w/2) & (b >= h/2), :3] = C(40, 92, 104)
    elif mt in ('plate', 'emitter'):
        k = np.minimum(np.minimum(a, w-a), np.minimum(b, h-b)); front = min(w, h) > 8; img[..., :3] = MID
        if front:
            rings = (RIM, LIGHT, MID, LOW) if mt == 'plate' else (C(104, 117, 86), C(92, 104, 77), C(78, 89, 66), C(92, 104, 77), C(70, 80, 60), C(104, 117, 86))
            for q0, col in enumerate(rings): img[k >= q0, :3] = col
    elif mt == 'window':                                       # clear, with a glint in the lower corners
        img[..., :3] = C(60, 80, 86); img[..., 3] = 0
        for p, q_, col in ((2, 3, C(120, 170, 182)), (3, 2, C(176, 188, 194))): m_ = (np.minimum(fa, fa.max()-fa)//2 == p) & ((fb.max()-fb)//2 == q_); img[m_, :3] = col; img[m_, 3] = 255
    elif mt == 'cabback':
        tone = (C(26, 38, 42), C(32, 46, 51), C(26, 38, 42), C(32, 46, 51), C(28, 36, 39)); img[..., :3] = tone[0]
        for i, lim in enumerate((.40, .52, .64, .78)): img[t > lim, :3] = tone[i+1]
        img[np.minimum(fa, fa.max()-fa) < 6, :3] += 8
    elif mt == 'seat': img[..., :3] = IRON[2]; img[fa % 8 < 2, :3] = IRON[1]; img[(fa % 8 > 3) & (fa % 8 < 6), :3] = IRON[3]; img[em < .5, :3] = IRON[1]
    elif mt == 'vent':
        img[..., :3] = C(22, 22, 22); p, q_ = fa % 4, fb % 4; img[(p == 0) | (q_ == 0), :3] = C(38, 39, 40); img[(p == 0) & (q_ == 0), :3] = C(52, 53, 55); k = np.minimum(np.minimum(a, w-a), np.minimum(b, h-b)); img[k < 1.5, :3] = MID; img[(k >= 1) & (k < 1.5), :3] = LOW; img[k < .5, :3] = RIM
    elif mt == 'grid':
        img[..., :3] = C(22, 22, 22); img[(fa % 4 == 0) | (fb % 4 == 0), :3] = C(46, 48, 49); img[em < .5, :3] = RIM
    elif mt == 'beacon': img[..., :3] = C(96, 116, 78); img[t < .4, :3] = C(116, 137, 95); img[b > h-.5, :3] = C(74, 90, 62)
    elif mt == 'panel':
        img[..., :3] = MID; img[t > .52, :3] = LOW; img[np.abs(x) < .26*K, :3] = LIGHT; img[(np.abs(x) < .26*K) & (t > .52), :3] = MID; k = np.minimum(np.minimum(a, w-a), np.minimum(b, h-b))
        img[(k >= 1) & (k < 3), :3] = np.where((t > .52)[(k >= 1) & (k < 3), None], MID, LIGHT); img[(k >= 3) & (k < 4), :3] = RIM; img[k < 1, :3] = RIM
    elif mt in ('barrel', 'receiver'):
        img[..., :3] = C(34, 35, 38); img[np.floor(z/(6 if mt == 'barrel' else 8)) % 2 == 0, :3] = C(56, 58, 63); img[..., :3] *= 1.18 if n[1] > .5 else .82 if n[1] < -.5 else 1
    elif mt == 'whip': img[..., :3] = C(22, 23, 24); img[np.floor(y/6) % 2 == 0, :3] = C(40, 42, 44)
    elif mt in ('tread', 'tire', 'back', 'rim', 'hub', 'hubplate'):
        zc = min(AXLES, key=lambda q: abs(q*K-float(z.mean())))*K; r = np.hypot(y-H*K, z-zc)/(R*K); g = np.arctan2(y-H*K, z-zc)/(2*math.pi)
        dark, black, grey = C(30, 29, 29), C(19, 19, 19), C(48, 46, 45)
        if mt == 'tread':                                      # staggered blocks two pixels wide
            k = np.floor(g*32+.5).astype(int); j = np.floor((np.abs(x)-.84*K)/Z).astype(int); img[..., :3] = dark; img[(k+j//2) % 2 == 0, :3] = black; img[((k+j//2) % 4 == 1) & (j % 4 < 2), :3] = grey; img[np.abs(j-4) < 1, :3] = black
        elif mt == 'tire': k = np.floor(g*32+.5).astype(int); img[..., :3] = dark; img[(r > .80) & (k % 2 == 0), :3] = black; img[(r > .86) & (k % 4 == 1), :3] = grey; img[(r < .80) & (r > .72), :3] = black
        elif mt == 'back': img[..., :3] = black; img[r < .62, :3] = LOW; img[r < .50, :3] = MID; img[r < .2, :3] = IRON[2]
        elif mt == 'rim': img[..., :3] = LIGHT if n[1] > .1 else MID
        else:                                                  # flat disc: soft blocks, eight outer and four inner bolt holes
            p, q_ = np.floor(np.abs(z-zc)/Z+.5).astype(int), np.floor(np.abs(y-H*K)/Z+.5).astype(int); up_ = y > H*K; img[..., :3] = MID; img[(p <= 1) | (q_ <= 1), :3] = LIGHT; img[(p >= 5) | (q_ >= 5), :3] = LIGHT; img[((p >= 5) | (q_ >= 5)) & ~up_, :3] = LOW; img[(np.maximum(p, q_) == 3) & up_, :3] = LIGHT; img[(p+q_ == 7), :3] = MID
            img[((p == 2) & (q_ == 4)) | ((p == 4) & (q_ == 2)) | ((p == 0) & (q_ == 3)) | ((p == 3) & (q_ == 0)), :3] = C(14, 14, 14)
    elif mt == 'cap': img[..., :3] = LIGHT if abs(n[0]) > .7 else MID; img[(em < .5) & (b < h/2), :3] = RIM; img[(em < .5) & (b >= h/2), :3] = LOW
    elif mt in ('lamp', 'amber', 'marker', 'foglamp', 'tail'):  # little pyramids of light
        ramp = {'lamp': (C(222, 232, 232), C(168, 192, 195), C(110, 148, 155)), 'foglamp': (C(168, 192, 195), C(120, 156, 163), C(96, 130, 138))}.get(mt, (C(226, 82, 44), C(178, 54, 32), C(120, 36, 24)))
        L = np.where(fb*2 < fb.max()+1, 1, 2); L[(np.abs(a-w/2) < w*.2) & (np.abs(b-h/2) < h*.2)] = 0; img[..., :3] = np.array(ramp)[L]
    elif mt in ('frame', 'tank', 'black', 'bumper', 'flap', 'strap'):
        ramp = np.array(IRON); L = np.full(x.shape, 2)
        if up: L[:] = 1
        elif down: L[:] = 3
        else: L[t < .30] = 1; L[t > .66] = 3
        if mt == 'flap': L[:] = 2; L[fa % 8 < 4] = 3; L[fa % 8 == 0] = 1
        if mt == 'tank' and not (up or down): L[(fa % 10 == 0)] -= 1
        if mt == 'strap': L -= 1
        if mt == 'black': L[:] = 3 if not up else 2
        if min(cw, ch) >= 3 and mt != 'flap': L[(fb == 0) & (not down)] = np.maximum(L[(fb == 0) & (not down)]-1, 0)
        img[..., :3] = ramp[np.clip(L, 0, 3)]
    else:
        img[..., :3] = FLAT[mt]; k = 1 if not (up or down) else (1.16 if up else .72); img[..., :3] *= k
        if not (up or down) and h > 5 and mt not in ('lamp', 'amber', 'tail', 'optic', 'inner'): img[t > .6, :3] *= .86; img[t < .2, :3] *= 1.12
        if min(cw, ch) >= 4 and mt not in ('bore', 'inner'): img[em < .5, :3] *= 1.22 if mt not in ('lamp', 'amber') else .8
        if mt == 'lamp': img[(np.floor(a) % 3 == 0), :3] *= .86
        if mt == 'inner': pass
    if mt not in ('lamp', 'foglamp', 'amber', 'marker', 'tail', 'steel', 'rail', 'optic', 'bore', 'grille'): img[..., :3] *= 1.10
    return np.clip(img, 0, 255)


if __name__ == '__main__': save('pantsir_s1', ('pantsir_s1',), paint, OFFSET)
