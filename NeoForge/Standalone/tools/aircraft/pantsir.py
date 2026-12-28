"""Bake the Pantsir-S1: tools/aircraft/pantsir.py writes the mesh, the 1024 pixel skin and the item icon.

KamAZ-6560 chassis: 7.14 m from the first to the last axle, 2.55 m wide, about 11 m with the module.
The turret, the radar and the launcher follow the side view of the vehicle. Metres, nose along -Z.
"""
import math, random, zlib
import meshkit
from meshkit import *
meshkit.UNIT = K = 32                # texture pixels to the metre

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
        a, b = sorted((s*1.36, s*1.40)); B(w, a, b, H-.095, H+.095, z-.095, z+.095, 'cap', skip='W' if s > 0 else 'E')

# ---------------------------------------------------------------- cab: upright hood, greenhouse narrowing to the roof, arch over the first axle
W = 1.30
prism(root, [(-5.02, 1.45), (-5.06, 1.98), (-5.05, 2.36), (-4.95, 2.52), (-2.76, 2.52), (-2.76, 2.30), (-3.02, 1.72), (-3.92, 1.72), (-4.24, 1.45)], -W, W, 'cab', mats=['front', 'cab', 'cab', 'cab', 'cab', 'cab', 'black', 'cab', 'under'])
top = lambda y: W+.0-(y-2.52)*.13 if y > 2.52 else W
m = Mesh('greenhouse', root, 'cab'); m.axis = np.array((1., 0, 0)); G = [(-4.95, 2.52), (-4.53, 3.24), (-4.36, 3.44), (-4.02, 3.51), (-2.84, 3.53), (-2.76, 2.52)]
a, b = ([M(s*top(y), y, z) for z, y in G] for s in (-1, 1))
for i in range(5): m.f(a[i], a[i+1], b[i+1], b[i])
m.f(a[5], a[0], b[0], b[5]); m.orient()
for p, sg in ((a, -1), (b, 1)):
    p = [np.array(q) for q in p]; p = p if sum(np.cross(p[i]-p[0], p[i+1]-p[0]) for i in range(1, 5))[0]*sg > 0 else p[::-1]
    for i in (1, 3): m.F.append(([p[0], *p[i:i+3]], 'cab')); m.src[len(m.F)-1] = p
f = lambda y, d=0: float(np.interp(y, (1.45, 1.98, 2.36, 2.52, 3.24), (-5.02, -5.06, -5.05, -4.95, -4.53)))-d       # nose line
q = lambda mat, x0, x1, y0, y1, d: quad(root, mat, (x1*(1 if y1 < 2.6 else .95), y1, f(y1, d)), (x1, y0, f(y0, d)), (x0, y0, f(y0, d)), (x0*(1 if y1 < 2.6 else .95), y1, f(y1, d)))
q('glass', -1.17, 1.17, 2.60, 3.19, .016)
for a, b in ((-.82, -.29), (-.25, .25), (.29, .82)): q('grille', a, b, 1.56, 1.90, .014)
for x in (-1.02, .16): B(root, x, x+.76, 2.66, 2.69, -4.92, -4.89, 'black', rot=(0, 0, 14))
B(root, -.30, .30, 1.84, 1.96, -5.085, -5.04, 'frame')
prism(root, [(-5.20, 1.37), (-5.16, .88), (-4.62, .86), (-4.34, 1.37)], -1.285, 1.285, 'cab', mats=['cab', 'under', 'under', 'cab']); B(root, -1.20, 1.20, 1.36, 1.46, -5.08, -4.5, 'frame')
for y0, y1, x in ((1.24, 1.36, .48), (1.05, 1.17, .48)): B(root, -x, x, y0, y1, -5.215, -5.15, 'frame')
S(root, .52, .64, .92, 1.02, -5.19, -5.14, mat='black')
lozenge(root, .99, 1.70, -5.075, -5.02, .125, 'lamp'); lozenge(root, .97, 1.21, -5.205, -5.14, .088, 'amber'); S(root, .92, 1.10, .94, 1.01, -5.19, -5.14, mat='foglamp')
prism(root, [(-4.90, .86), (-4.36, .86), (-4.04, 1.50), (-3.80, 1.74), (-3.80, 1.92), (-4.08, 1.92), (-4.90, 1.36)], -1.45, -1.285, 'cab'); prism(root, [(-4.90, .86), (-4.36, .86), (-4.04, 1.50), (-3.80, 1.74), (-3.80, 1.92), (-4.08, 1.92), (-4.90, 1.36)], 1.285, 1.45, 'cab')
S(root, W, W+.03, 2.02, 2.09, -4.98, -4.91, mat='marker'); S(root, W, W+.035, 2.04, 2.16, -3.48, -3.36, mat='marker'); S(root, W, W+.03, 2.16, 2.22, -3.92, -3.70, mat='black'); S(root, W, W+.05, 2.24, 2.36, -4.52, -4.34, mat='frame')
B(root, -.40, .40, 3.44, 3.52, -4.34, -4.24, 'edge')
for x in (-.20, 0, .20): B(root, x-.035, x+.035, 3.44, 3.515, -4.39, -4.33, 'marker')
rhomb(root, -1.26, 3.34, -4.46, -4.30, .10, 'black', 'lamp', 'black')
for s in (1, -1):                                              # window with its rubber frame, leaning with the cab side
    x = lambda y, d: s*(top(y)+d)
    for mt, z0, z1, y0, y1, d in (('frame', -4.56, -3.62, 2.54, 3.16, .010), ('glassside', -4.50, -4.33, 2.59, 3.11, .018), ('glassside', -4.28, -3.68, 2.59, 3.11, .018)):
        p = [(x(y1, d), y1, z1), (x(y0, d), y0, z1), (x(y0, d), y0, z0), (x(y1, d), y1, z0 if z0 > -4.45 else z0+.20)]; quad(root, mt, *(p if s > 0 else p[::-1]))
S(root, W-.06, W+.16, 3.08, 3.13, -4.80, -4.74, mat='black'); S(root, W-.06, W+.16, 2.38, 2.43, -4.98, -4.92, mat='black'); S(root, W+.05, W+.30, 2.66, 3.14, -4.88, -4.76, mat='frame'); S(root, W+.05, W+.34, 2.42, 2.64, -4.96, -4.80, mat='frame')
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
B(root, -W+.05, W-.05, 1.70, 2.99, D0, D1, 'inner', skip='UD'); B(root, -W, W, 3.00, 3.08, D0, D1); B(root, -W, W, 1.68, 1.94, D0, D1)
for z in (D0, 1.98, D1-.06): S(root, W-.10, W, 1.94, 3.00, z, z+.06 if z != 1.98 else z+.10, mat='edge')
S(root, W-.08, W, 2.44, 2.50, D0+.06, D1-.06, mat='edge')
for z0, z1 in ((D0+.06, 1.98), (2.08, D1-.06)):
    for y0, y1 in ((1.94, 2.44), (2.50, 3.00)): side(root, 'net', W-.003, z0, z1, y0, y1)
prism(root, [(3.98, 1.68), (3.98, 3.08), (5.78, 3.10), (5.78, 1.68)], -W, W, 'back_', mats=['skin', 'skin', 'back_', 'under']); B(root, -W+.1, W-.1, 1.76, 3.0, 3.84, 4.0, 'under')
S(root, W, W+.03, 1.84, 2.92, 4.62, 5.32, mat='vent'); B(root, -1.06, 1.06, 3.085, 3.13, 4.20, 5.50, 'hatch'); S(root, 1.02, 1.36, 3.09, 3.14, 5.60, 5.72, mat='edge')
for a, b in ((-1.24, -.06), (.06, 1.24)): B(root, a, b, 1.80, 2.96, 5.77, 5.80, 'panelside')
for x0, x1 in ((.52, 1.20), (-1.20, -.52)):                    # two leaning ladders
    for x in (x0, x1-.07): B(root, x, x+.07, 1.78, 3.12, 5.88, 5.95, 'edge', rot=(-8, 0, 0))
    for y in (1.92, 2.22, 2.52, 2.82): B(root, x0, x1, y, y+.07, 5.86+.14*(2.4-y), 5.97+.14*(2.4-y), 'edge')
B(root, -1.20, 1.20, 1.02, 1.36, 6.02, 6.18, 'bumper'); S(root, .92, 1.14, 1.12, 1.24, 6.17, 6.20, mat='tail'); B(root, -.14, .14, .86, 1.10, 5.95, 6.24, 'frame')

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

# ================================================================ paint: 32 pixels to the metre, smooth shading, fine seams, rivets and wear
C = lambda *c: np.array(c, float)
OLIVE, IRON, DUST = C(70, 76, 64), C(47, 49, 51), C(104, 98, 82)
BLACK, RUBBER = C(17, 18, 19), C(32, 32, 32)


def soft(a, b, size, seed):
    """Smooth value noise, 0 to 1, without visible squares."""
    a, b = a/size, b/size; i, j = np.floor(a), np.floor(b); f, g = a-i, b-j; f, g = f*f*(3-2*f), g*g*(3-2*g)
    def at_(i, j): h = np.sin(i*127.1+j*311.7+seed*74.7)*43758.5453; return h-np.floor(h)
    return (at_(i, j)*(1-f)+at_(i+1, j)*f)*(1-g)+(at_(i, j+1)*(1-f)+at_(i+1, j+1)*f)*g


def paint(c):
    P, n, E, mt = c['P'], c['n'], c['E'], c['mat']; x, y, z = P[..., 0], P[..., 1], P[..., 2]; img = np.empty(x.shape+(4,)); img[..., 3] = 255
    q = c['q']; em = np.full(x.shape, 99.)                                     # distance to the nearest edge, right for hollow outlines too
    for p_, r_ in zip(q, np.roll(q, -1, 0)):
        l_ = r_-p_; k = np.clip(((c['u']-p_[0])*l_[0]+(c['v']-p_[1])*l_[1])/max(1e-9, l_@l_), 0, 1); em = np.minimum(em, np.hypot(c['u']-p_[0]-k*l_[0], c['v']-p_[1]-k*l_[1]))
    lo, hi = q.min(0), q.max(0); a, b = c['u']-lo[0], c['v']-lo[1]; w, h = hi-lo
    up, down = n[1] > .6, n[1] < -.6; wall = not (up or down); fa, fb = np.round(a-a.min()).astype(int), np.round(b-b.min()).astype(int)
    seed = zlib.crc32(repr((round(float(w)), round(float(h)), round(float(np.abs(P[..., 1]).max())), round(float(z.min())), mt)).encode()); rng = random.Random(seed)
    t = np.clip(b/max(1e-6, h), 0, 1); s = np.clip(a/max(1e-6, w), 0, 1); big = min(w, h) > 14
    box_ = np.minimum(np.minimum(a, w-a), np.minimum(b, h-b))                  # distance to the frame of the sheet
    p0, p1 = (z, y) if abs(n[0]) > .6 else (x, y) if wall else (z, x); grain = soft(p0, p1, 11, 3)*.6+soft(p0, p1, 4, 5)*.4-.5
    def mul(m, k): img[m, :3] *= k
    def line(d):
        """Seam: dark groove with a lit lip. d: distance in pixels from the groove, lip on the positive side."""
        mul((d >= 0) & (d < 1), .74); mul((d >= 1) & (d < 2), 1.09)
    def body(col, contrast=1.):
        img[..., :3] = col; k = 1.13 if up else .74 if down else 1.08-.24*t**1.2
        img[..., :3] *= np.asarray(1+(k-1)*contrast)[..., None] if np.ndim(k) else 1+(k-1)*contrast; img[..., :3] *= (1+.10*grain)[..., None]
    def dust():
        k = np.clip((1.75*K-y)/(1.2*K), 0, 1)*.42+(.05 if up else 0); k = k*(.75+.7*(grain+.5)*.6); img[..., :3] = img[..., :3]*(1-k[..., None])+DUST*.72*k[..., None]
    def rounded(d, r):
        """Distance inside a rounded frame set d pixels in from the sheet edge."""
        dx, dy = np.minimum(a, w-a)-d, np.minimum(b, h-b)-d; k = np.minimum(dx, dy); cn = (dx < r) & (dy < r); k[cn] = (r-np.hypot(r-dx, r-dy))[cn]; return k
    def pressed(d, r=4, depth=.93):
        k = rounded(d, r); mul((k >= 0) & (k < 1), .72); mul((k >= 1) & (k < 2), 1.13); mul(k >= 2, depth); return k
    def rivets(m, step=5): mul(m & (np.floor(p0).astype(int) % step == 2) if wall or up else m & False, .78)

    if mt in ('skin', 'cab', 'front', 'back_', 'edge', 'panelside', 'door', 'hatch'):
        body(OLIVE)
        if big and mt != 'edge' and not down:
            if mt in ('panelside', 'door', 'hatch'):
                k = pressed(4 if min(w, h) < 34 else 6, 4); m = min(w, h)
                if m > 34 and mt == 'hatch': pressed(12, 4, 1.05)
                if mt == 'panelside' and m > 24:                # hinges and a latch
                    for f_ in (.24, .76): mul((np.abs(b-h*f_) < 2.2) & (a > 1) & (a < 4.5), .62)
                    mul((np.abs(b-h*.5) < 1.2) & (w-a > 7) & (w-a < 12), .35)
            else:                                              # seams follow a grid in world space, so they run across the joints
                u_, v_ = p0/K, p1/K; key = ('z' if abs(n[0]) > .6 or up else 'x')
                for at0 in ((-4.62, -3.52, -1.22, -.30, 4.36, 5.42) if key == 'z' else (-.62, .62)):
                    d = (u_-at0)*K
                    line(np.where((d > -1) & (d < 3), d, -9)); mul((np.floor(d) == -3) & (np.floor(p1).astype(int) % 6 == 2) & (em > 2), .80)
                if wall and h > 26:
                    for at0 in (2.62, 2.02):
                        d = (at0-v_)*K; line(np.where((d > -1) & (d < 3), d, -9)); mul((np.floor(d) == -3) & (np.floor(p0).astype(int) % 6 == 2) & (em > 2), .80)
                if whole_ok(q, w, h) and min(w, h) > 30 and mt != 'front':      # one or two service flaps
                    for _ in range(1+(w > 60)):
                        cx, cy, hw, hh = rng.uniform(.2, .8)*w, rng.uniform(.3, .7)*h, rng.choice((5, 7, 9)), rng.choice((4, 5)); k = np.minimum(hw-np.abs(a-cx), hh-np.abs(b-cy)); mul((k >= 0) & (k < 1), .76); mul((k >= 1) & (k < 2) & (b < cy), 1.10); mul((np.abs(a-cx-hw+3) < 1) & (np.abs(b-cy) < 1), .6)
        if wall and h > 12:                                    # rain streaks below the upper edge
            st = soft(p0, p0*0, 2.2, 11+seed % 7); ln = soft(p0, p0*0, 5, 17)*.7+.15; mul((st > .72) & (t < ln), .945)
        dust()
        if min(w, h) >= 4:                                     # edges: worn on top, shaded below
            wear = soft(p0+p1, p0-p1, 3, 23); mul(em < 1, 1.14 if up else 1.05); mul((em < 1) & (wear > .62) & (not down), 1.16)
            if wall: mul((em < 1) & (b > h-1), .74); mul((em < 1) & (b < 1), 1.12)
    elif mt in ('tubeskin', 'tubering', 'cover', 'tubeend'):
        if mt in ('tubeskin', 'tubering'):
            r = np.abs(x-x.mean())/max(1e-6, np.abs(x-x.mean()).max()); base = OLIVE*(1.10 if n[1] > 0 else .76); img[..., :3] = base; img[..., :3] *= (1.06-.18*r+.07*grain)[..., None]; mul(em < 1, 1.10)
            if mt == 'tubering': img[..., :3] *= 1.10; mul(np.minimum(z-z.min(), z.max()-z) < 1.2, .78)
        else: img[..., :3] = OLIVE*.92; k = box_; mul(k < 1, 1.20); mul((k >= 1) & (k < 2), .70); img[..., :3] *= (1+.12*(1-t))[..., None]; mul((k > w/2-1.6), .7)
    elif mt == 'louver':
        body(OLIVE*.98); k = rounded(4, 2); inside = k >= 0; pos = fa % 5; slat = np.array((.30, .30, 1.10, .92, .62))[pos]; img[inside, :3] = (OLIVE*.92)*slat[inside][:, None]; mul(inside & (t < .5), 1.06); mul((k < 0) & (k > -1), .74); mid = np.abs(b-h*.5) < 2; img[mid & inside, :3] = OLIVE*1.05; mul((np.floor(b-h*.5) == 2) & inside, .6); mul(em < 1, 1.12); dust()
    elif mt == 'grille':
        img[..., :3] = np.array([BLACK*.8, BLACK, OLIVE*1.06, OLIVE*.66])[fb % 4]
    elif mt == 'net':                                          # expanded metal over the coolers
        wire = ((fa+fb) % 4 == 0) | ((fa-fb) % 4 == 0); img[..., :3] = C(86, 90, 86)*(1.08-.22*t)[..., None]; img[(fa+fb) % 4 == 0, :3] *= .84; img[~wire, 3] = 0; f_ = em < 1.6; img[f_, 3] = 255; img[f_, :3] = OLIVE*.86
    elif mt in ('vent', 'grid'):
        k = rounded(0, 2); img[..., :3] = C(20, 21, 22); bar = (fa % 4 == 0) | (fb % 4 == 0); img[bar, :3] = C(58, 61, 62); img[(fa % 4 == 0) & (fb % 4 != 0), :3] = C(46, 48, 49); img[..., :3] *= (1.1-.3*t)[..., None]; m = k < 3; img[m, :3] = OLIVE; mul(m & (k < 1), 1.14); mul((k >= 2) & (k < 3), .62)
    elif mt in ('glass', 'glassside'):
        img[..., :3] = C(20, 30, 34)+(C(52, 70, 77)-C(20, 30, 34))*(np.clip(1-t*1.25, 0, 1)**1.4)[..., None]
        d = (a+b*.8)/max(h, 1); glow = np.exp(-((d-w/h*.34)/.16)**2)*.30+np.exp(-((d-w/h*.34-.42)/.06)**2)*.20; img[..., :3] += (C(120, 146, 154)-img[..., :3])*(glow*(1-t*.55))[..., None]
        if mt == 'glass':                                      # dashboard and seats behind the glass
            top_ = .80-.10*np.exp(-((np.abs(a-w/2)-w*.24)/(w*.07))**2)-.03*np.exp(-((a-w*.5)/(w*.2))**2); m = t > top_; img[m, :3] = C(24, 26, 27); mul((t > top_) & (t < top_+.05), 1.7)
        k = rounded(0, 3); img[k < 2, :3] = BLACK*1.3; mul((k < 1), 1.5)
    elif mt == 'optic':
        img[..., :3] = C(18, 24, 27); k = rounded(1, 2); img[k > 0, :3] = C(34, 92, 106); g = np.clip(1-np.hypot(a-w*.36, b-h*.34)/(.62*max(w, h)), 0, 1); img[..., :3] += (C(150, 214, 222)-img[..., :3])*(np.where(k > 0, g**1.6*.85, 0))[..., None]
    elif mt in ('plate', 'emitter'):
        img[..., :3] = OLIVE*(.98 if mt == 'plate' else 1.0); img[..., :3] *= (1.06-.16*t+.06*grain)[..., None]
        if min(w, h) > 12:
            if mt == 'plate': mul(box_ < 1, 1.16); mul((box_ >= 3) & (box_ < 4), .72)
            else:
                img[..., :3] = C(98, 110, 82)*(1.05-.14*t+.05*grain)[..., None]
                for d0, k in ((0, 1.18), (2, .80), (3, 1.08), (6, .84), (7, 1.08)): mul((box_ >= d0) & (box_ < d0+1), k)
                cn = np.maximum(np.abs(a-w/2), np.abs(b-h/2)); mul(cn < 2.4, 1.18); mul((cn >= 2.4) & (cn < 3.4), .72)
    elif mt == 'beacon': img[..., :3] = C(112, 132, 92)*(1.14-.36*t)[..., None]; mul(em < 1, .72)
    elif mt == 'panel':                                        # antenna face: flat cover with ribs
        body(OLIVE*.98, .7); k = pressed(5, 5, .95); m = k > 6; ribs = np.minimum(np.abs(np.abs(a-w/2)-w*.16), 99); line(np.where(m & (np.abs(a-w/2-w*.16) < 3), a-w/2-w*.16, -9)); line(np.where(m & (np.abs(a-w/2+w*.16) < 3), a-w/2+w*.16, -9)); mul((np.floor(box_) == 2) & ((fa % 6 == 2) | (fb % 6 == 2)), .76); mul(em < 1, 1.16)
    elif mt in ('barrel', 'receiver'):
        img[..., :3] = C(54, 56, 59) if mt == 'barrel' else C(60, 63, 65); img[..., :3] *= 1.22 if n[1] > .3 else .72 if n[1] < -.3 else 1; img[..., :3] *= (1+.08*grain)[..., None]; zz = z-z.min(); L_ = z.max()-z.min()
        if mt == 'barrel': mul(zz < 5, .55); mul((zz > 5) & (zz < 6), 1.3); mul(np.floor(zz) == np.floor(L_*.55), .6)
        else: zi = np.floor(zz).astype(int); mul(zi % 9 == 0, .62); mul(zi % 9 == 1, 1.15)
    elif mt == 'whip': img[..., :3] = C(34, 36, 37); mul(np.floor(y) % 24 < 1, 1.5)
    elif mt in ('tread', 'tire', 'back', 'rim', 'hub'):
        zc = min(AXLES, key=lambda v: abs(v*K-float(z.mean())))*K; oy, oz = y-H*K, z-zc; r = np.hypot(oy, oz)/(R*K); g = np.arctan2(oy, oz)/math.tau; img[..., :3] = RUBBER; img[..., :3] *= (1+.14*grain)[..., None]
        if mt == 'tread':                                      # directional lugs with deep grooves
            e = (np.abs(x)-.84*K)/(.56*K); lug = (g*28+np.abs(e-.5)*1.1) % 1; img[..., :3] *= 1.18; m = lug < .34; mul(m, .52); mul((lug >= .34) & (lug < .46), 1.22); mul(np.abs(e-.5) < .045, .5); img[..., :3] = img[..., :3]*.86+DUST*.30*.14
        elif mt == 'tire':
            octo = np.maximum.reduce([np.abs(oy), np.abs(oz), (np.abs(oy)+np.abs(oz))/math.sqrt(2)])/(H*K); mul(octo > .86, 1.12); m = (octo > .86) & ((g*28+.1) % 1 < .36); mul(m, .58); mul((octo > .835) & (octo < .865), .6); mul((octo > .76) & (octo < .79), 1.30); mul((octo > .70) & (octo < .72), .7); k = (.18*np.clip(1-octo*.4, 0, 1)); img[..., :3] = img[..., :3]*(1-k[..., None])+DUST*.55*k[..., None]
        elif mt == 'back': img[r < .60, :3] = OLIVE*.62; mul((r > .30) & (r < .34), .7); img[r < .20, :3] = IRON*.9
        elif mt == 'rim': img[..., :3] = OLIVE*(1.18 if n[1] > .1 else .82)
        else:
            img[..., :3] = OLIVE*(1.02+.10*np.clip(oy/(.45*K), -1, 1)+.08*grain)[..., None]; d = r*R*K
            mul((d > 12.4) & (d < 13.4), .70); mul((d > 11.4) & (d <= 12.4), 1.12); mul((d > 5.4) & (d < 6.4), .74); mul((d > 4.4) & (d <= 5.4), 1.14)
            ph = (np.floor(g*8)+.5)/8; gx, gy = np.floor(oz), np.floor(oy); bx, by = gx-np.round(9*np.cos(ph*math.tau))+.5, gy-np.round(9*np.sin(ph*math.tau))+.5; hole = np.maximum(np.abs(bx), np.abs(by)); img[hole < 1, :3] = BLACK; mul((np.abs(bx) < 1) & (by == -1.5), 1.16)
            k = .16; img[..., :3] = img[..., :3]*(1-k)+DUST*.7*k
    elif mt == 'cap': img[..., :3] = OLIVE*1.06 if abs(n[0]) > .7 else OLIVE*.8; mul(em < 1, 1.12); mul(box_ > 2, .84)
    elif mt in ('lamp', 'foglamp', 'amber', 'marker', 'tail'):
        dark, mid, hot = {'lamp': (C(88, 104, 110), C(176, 194, 198), C(244, 249, 250)), 'foglamp': (C(84, 104, 110), C(150, 174, 180), C(222, 234, 236))}.get(mt, (C(112, 36, 20), C(204, 78, 36), C(248, 150, 92))) if mt != 'tail' else (C(88, 20, 18), C(172, 38, 32), C(232, 92, 78))
        d = np.hypot((a-w*.45)/max(w, 1), (b-h*.40)/max(h, 1))*1.7; k = np.clip(d, 0, 1); img[..., :3] = np.where((k < .5)[..., None], hot+(mid-hot)*(k*2)[..., None], mid+(dark-mid)*((k-.5)*2)[..., None])
        if min(w, h) > 5: img[em < 1, :3] = C(48, 51, 52)
    elif mt in ('steel', 'rail'):
        img[..., :3] = C(150, 154, 156); img[..., :3] *= (1.16-.42*np.abs(s-.38))[..., None]
    elif mt == 'flap': body(IRON*.84, .6); mul(fa % 6 == 0, 1.22); mul(fa % 6 == 1, .74); dust(); mul(em < 1, 1.12)
    elif mt == 'inner':
        img[..., :3] = C(38, 42, 40)*(1.10-.4*t)[..., None]; zz = np.floor(p0).astype(int); mul(zz % 22 < 2, 1.5); mul(np.abs(b-h*.5) < 2, 1.35)
    elif mt in ('under', 'bore', 'black'): img[..., :3] = {'under': C(40, 44, 39), 'bore': C(12, 12, 13), 'black': C(29, 30, 31)}[mt]; img[..., :3] *= (1+.12*grain)[..., None]
    else:                                                      # dark iron: frame, tanks, bumper, steps, straps
        body({'tank': IRON*1.14, 'strap': IRON*1.55, 'step': IRON*1.3, 'mirror': IRON}.get(mt, IRON), .9)
        if mt == 'tank' and big: mul(box_ < 1, 1.16); mul((box_ >= 2) & (box_ < 3), .84)
        dust(); mul((em < 1) & (not down), 1.14)
    return np.clip(img, 0, 255)


def whole_ok(q, w, h): return len(q) == 4 and abs(sum(q[i][0]*q[(i+1) % 4][1]-q[(i+1) % 4][0]*q[i][1] for i in range(4)))/2 > .93*w*h


if __name__ == '__main__': save('pantsir_s1', ('pantsir_s1',), paint, OFFSET)
