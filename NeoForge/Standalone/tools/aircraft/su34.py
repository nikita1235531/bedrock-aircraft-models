"""Bake the Su-34: tools/aircraft/su34.py writes su_34.mesh and its livery. See flanker.py for the common parts.

The side-by-side nose is authored in blocks through B(). The crew climbs through the nose wheel bay, so the leg folds
aft below the hatch, and the tandem main wheels end flat under their leg.
"""
import meshkit
meshkit.LIVERIES = 1
from flanker import *

OFFSET = (0, .25, -9.25); old = Donor('su_34', ('su_34',), 'a630d36'); A = Flanker(OFFSET, old); A.MAIN = (2.1125, .4875, .72, 4.09)
B = lambda z, h: (z+9.25, [(x, y-.25) for x, y in h])
FRONT = [B(*k) for k in [
    (-10.35, [(.02, 2.03), (.04, 2.02), (.05, 2.01), (.055, 2.00), (.055, 1.995), (.04, 1.98), (.02, 1.97)]),
    (-9.60, [(.14, 2.28), (.30, 2.22), (.46, 2.13), (.55, 2.07), (.55, 2.03), (.36, 1.88), (.15, 1.83)]),
    (-8.70, [(.20, 2.56), (.42, 2.46), (.64, 2.31), (.76, 2.22), (.76, 2.17), (.50, 1.91), (.22, 1.81)]),
    (-7.60, [(.24, 2.82), (.50, 2.69), (.76, 2.49), (.88, 2.38), (.88, 2.33), (.58, 1.93), (.28, 1.79)]),
    (-6.77, [(.20, 3.03), (.58, 2.77), (.84, 2.57), (.96, 2.47), (.96, 2.42), (.62, 1.94), (.32, 1.78)]),
    (-6.54, [(.675, 2.54), (.78, 2.54), (.88, 2.52), (.98, 2.48), (.98, 2.43), (.63, 1.94), (.34, 1.775)]),
    (-5.41, [(.755, 2.72), (.86, 2.72), (.95, 2.66), (1.02, 2.57), (1.02, 2.52), (.66, 1.94), (.37, 1.77)]),
    (-4.87, [(.775, 2.95), (.88, 2.91), (.98, 2.79), (1.04, 2.63), (1.04, 2.58), (.67, 1.94), (.37, 1.765)]),
    (-3.94, [(.85, 3.07), (.94, 3.01), (1.02, 2.88), (1.09, 2.72), (1.09, 2.66), (.68, 1.95), (.37, 1.76)]),
    (-2.90, [(.86, 3.04), (.98, 2.98), (1.12, 2.88), (1.30, 2.77), (1.30, 2.70), (.70, 2.03), (.37, 1.76)]),
    (-2.00, [(.88, 3.02), (1.02, 2.95), (1.35, 2.87), (1.64, 2.79), (1.64, 2.71), (.71, 2.20), (.37, 1.76)]),
    (-1.30, [(.86, 3.00), (1.05, 2.95), (1.40, 2.88), (1.71, 2.795), (1.71, 2.715), (.72, 2.42), (.37, 1.76)])]]
# The leading-edge extension runs out to the bay blisters, wider than on the other types.
AFT = [(8.97, [(.42, 3.17), (.68, 2.93), (1.10, 2.74), (1.78, 2.55), (1.78, 2.47), (1.05, 2.28), (.34, 2.18)]), (9.86, [(.405, 3.04), (.665, 2.87), (1.20, 2.74), (2.46, 2.578), (2.46, 2.485), (1.45, 2.31), (.34, 2.195)]),
       (10.58, [(.39, 2.94), (.65, 2.82), (1.20, 2.73), (2.60, 2.60), (2.60, 2.49), (1.45, 2.31), (.34, 2.20)])]+REAR[3:]
A.hull(FRONT, (2.71, 5.31), (5.31, 7.95, .37, 1.51), AFT, (9.80, 13.4)); NOSE = (0, .365, -3.82, -1.40); P = A.P
Mesh('belly', A.root).cut(A.nose_belly, [A.well(*NOSE)])
# ---------------------------------------------------------------- cabin lining, open towards the entry shaft
c = Mesh('cabin_wall', A.root, 'inner'); W_ = [(-6.50, .60, 2.50), (-5.41, .71, 2.69), (-4.87, .74, 2.91), (-3.99, .81, 3.03)]; F = 2.33
for s in (1, -1):
    for (z0, x0, y0), (z1, x1, y1) in zip(W_, W_[1:]): c.f(*[P(s*x, y, z) for x, y, z in ((x0, F, z0), (x1, F, z1), (x1, y1, z1), (x0, y0, z0))][::s])
    c.f(*[P(s*x, y, -3.99) for x, y in ((.365, F), (.365, 3.55), (.62, 3.60), (.81, 3.03), (.81, F))][::s])
c.f(*[P(x, y, -3.99) for x, y in ((-.365, 3.53), (-.62, 3.60), (-.25, 3.90), (.25, 3.90), (.62, 3.60), (.365, 3.53))][::-1])
for (z0, x0, _), (z1, x1, _) in zip(W_, W_[1:-1]+[(-4.16, .79, 0)]): c.f(P(-x0, F, z0), P(x0, F, z0), P(x1, F, z1), P(-x1, F, z1))
for s in (1, -1): c.f(*[P(s*x, F, z) for x, z in ((.36, -4.16), (.79, -4.16), (.81, -3.99), (.36, -3.99))][::s])
# Posts and sills between the panes, and the strip that joins the glass to the back
m = Mesh('window_frame', A.spine, 'skin'); O = .008
for s in (1, -1):
    for q in ([(.665, 2.52, -6.56), (.675, 2.535, -6.54), (.755, 2.715, -5.47), (.742, 2.862, -5.50)], [(.792, 3.055, -4.92), (.775, 2.935, -4.875), (.85, 3.065, -3.93)]):
        m.f(*[P(s*(x+O), y, z) for x, y, z in q][::-s])
G, H_ = [(0, 3.985, -4.12), (.25, 3.985, -4.12), (.64, 3.67, -4.05), (.85, 3.06, -3.94)], [(0, 3.985, -3.92), (.25, 3.985, -3.92), (.645, 3.675, -3.92), (.86, 3.05, -3.92)]
for s in (1, -1):
    for i in range(3): m.f(*[P(s*x, y, z) for x, y, z in (G[i], H_[i], H_[i+1], G[i+1])][::s])
# ---------------------------------------------------------------- humped back that runs into the tail sting
BACK = [(-3.925, [(.25, 3.98), (.64, 3.67), (.855, 3.05)]), (-3.0, [(.27, 4.08), (.69, 3.75), (.93, 3.02)]), (-1.8, [(.29, 4.11), (.72, 3.76), (.97, 2.98)]), (-.2, [(.28, 3.96), (.68, 3.64), (.95, 2.95)]), (2.0, [(.27, 3.58), (.58, 3.38), (.82, 2.92)]), (4.0, [(.26, 3.32), (.52, 3.16), (.70, 2.88)]), (6.0, [(.25, 3.20), (.48, 3.07), (.58, 2.84)]), (7.6, [(.24, 3.18), (.45, 3.04), (.47, 2.80)])]
loft('spine', A.spine, [B(*k) for k in BACK], cap0='inner', cap1='skin')
ring = lambda w, y0, y1: [(x, y-.25) for x, y in hexa(w, y0, y1)]
tube('sting', A.root, [(z+9.25, ring(*r)) for z, r in ((5.2, (.36, 2.34, 2.98)), (7.4, (.46, 2.33, 3.17)), (10.6, (.46, 2.34, 3.17)), (11.9, (.43, 2.36, 3.13)), (12.5, (.32, 2.46, 3.03)), (12.85, (.12, 2.65, 2.86)))], cap0='skin', cap1='white')
A.engines(); W = A.wing(); A.canards(); A.tail(ventral=False); A.fairing((9.25, 9.92, 13.42, 13.94)); A.pitot(1.75, 1.2, z=-1.10)
X = A.extra
box('muzzle', X, P(1.02, 2.80, -3.30), P(1.20, 2.92, -2.30), 'metal', 1); box('muzzle', X, P(1.07, 2.825, -3.32), P(1.15, 2.895, -3.29), 'dark', 1); box('antenna', X, P(-.018, 4.0, -1.6), P(.018, 4.55, -1.4), 'metal', rot=[-26, 0, 0]); box('beacon', X, P(-.04, 3.40, 3.0), P(.04, 3.50, 3.15), 'red')
box('probe', X, P(-.80, 2.62, -6.9), P(-.68, 2.72, -5.7), 'metal', -1); box('blade', X, P(-.015, 1.60, -6.9), P(.015, 1.80, -6.65), 'dark')
for s in (1, -1):
    box('aoa', X, P(s*.92, 2.40, -7.2), P(s*1.12, 2.42, -7.12), 'metal', s)
    for i in range(5): box('cell', X, P(s*.05, 3.165, 8.3+i*.2), P(s*.15, 3.20, 8.43+i*.2), 'dark', s)
# ---------------------------------------------------------------- gear
A.nose_gear(-3.62, 2.06, NOSE, 2.52, r=.34, half=.135, single=0, aft=True)
m = Mesh('bay_step', Bone('hatch_frame'), 'bay'); q = lambda x, y, z: P(x, y, z)          # low roof around the crew hatch, step up over the wheels
for a, b, u, v in ((-.365, .365, -3.82, -3.435), (-.365, -.352, -3.435, -2.505), (.352, .365, -3.435, -2.505), (-.365, .365, -2.505, -2.46)): m.f(q(a, 2.215, u), q(b, 2.215, u), q(b, 2.215, v), q(a, 2.215, v))
m.f(q(-.365, 2.215, -2.46), q(.365, 2.215, -2.46), q(.365, 2.52, -2.46), q(-.365, 2.52, -2.46))
kit, bar = A.kit, A.bar
for leg in (-1, 1): kit.bay(leg, A.main_belly[leg], A.MAIN, 2.67, single=leg)
R = .465; AY = R*.924
for s in (1, -1):
    h, e = (s*2.11, 2.55, 3.85), (s*1.95, AY, 3.85); g, st, bo = kit.leg_bones(s, h, e); t = lambda f, dx=0, dz=0: tuple(V(*h)+(V(*e)-V(*h))*f+V(s*dx, 0, dz))
    bar(st, t(-.02), t(.54), .15, .16); bar(st, t(.54), t(1.0), .11, .12, 'strut'); bar(st, t(.49), t(.57), .18, .19, 'metal'); bar(st, t(.02, 0, -.07), t(.46, 0, -.09), .05, .05, 'strut')
    bar(bo, (e[0], AY, e[2]-.50), (e[0], AY, e[2]+.50), .12, .13, 'gear')
    for n, dz in ((f'move_fb_wheel_{s}', -.485), (f'move_fb_wheel_rear_{s}', .485)):
        ax = (e[0]+s*.27, AY, e[2]+dz); w = Bone(n, bo, P(*ax)); bar(bo, (e[0]-s*.05, AY, e[2]+dz), (ax[0]-s*.10, AY, e[2]+dz), .09, .09, 'strut'); kit.wheel(w, ax[0]-.165, ax[0]+.165, AY, ax[2], R)
for n in ('move_fb_canopy', 'entry_hatch', 'access_liner', 'detail_access_cabin', 'glass', 'seal_glass', 'move_boarding_0'): old.take(n)
# The small pane on the left had lost a corner: mirror the right one.
low = [q for q, *_ in next(b for b in BONES if b.name == 'glass').raw if q[:, 1].max() < 3.1 and q[:, 2].max() < -4.8]; assert len(low) == 2
a, b = sorted(low, key=lambda q: q[0, 0]); a[:] = b[::-1]*np.array([-1, 1, 1, 1, 1, -1, 1, 1, 1])
STATIONS, RAILS = [(3.65, 2.187, 3.851), (5.34, 2.233, 5.339), (4.49, 2.221, 4.382), (3.01, 2.10, 3.32)], [(.119, .43, 1.50), (.10, .40, 1.12), (.10, .41, 1.32), (.119, .53, 1.62)]
A.pylons(STATIONS, RAILS)

# ================================================================ paint
NAVY, INK, TEAL, WHITE = C(64, 90, 114), C(54, 78, 101), C(112, 158, 168), C(214, 216, 212)
def tones(c, Q, n, live):
    x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; mt = c['mat']; r = np.empty(x.shape+(3,)); b = np.floor((x+(y-40)*.7)/3)*3; zz = np.floor(z/3)
    r[:] = NAVY; r[.7*noise(zz/11, b/36+7, 5)+.3*noise(zz/4, b/14, 8) > .53] = INK
    if n[1] < (-.02 if mt == 'skin' else -.4) and y.min() < 52: r[:] = TEAL
    if mt == 'skin':
        r[z < 44] = TEAL; r[z < 0] = WHITE; low = (y < 43) & (z > 160) & (np.abs(x) < 34); r[low] = TEAL; bare_metal(r, x, y, z, 45)
        r[(np.abs(x) < 11) & (z > 432)] = WHITE
    if mt == 'fin': r[y > 5.62*20] = WHITE
    if mt == 'pod': r[z < 253] = TEAL
    return r
def marks(c, img, em):
    Q, n, mt = c['P'], c['n'], c['mat']; x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; X = np.abs(x); k = np.floor(z); red = C(204, 44, 42)
    if mt == 'skin':
        img[(k == -1) | (k == 25), :3] *= .74
        if abs(n[0]) > .5 and n[1] > -.1 and y.max() > 64 and 90 < k.min() and k.max() < 152: lettering(img, z, y, n, '22', 111, 129, 67, red, 2, WHITE)
    if mt == 'wing' and abs(n[1]) > .8: red_star(img, X-(100 if n[1] > 0 else 96), -(z-(280 if n[1] > 0 else 274)), 6.6)
    if mt == 'fin' and abs(n[0]) > .8 and y.max() > 60: red_star(img, z-324, y-86, 6.6); lettering(img, z, y, n, '22', 330, 346, 110.5, red, 2, WHITE)
paint = Livery(tones, marks, duct=(166, 248), fan=(21.8, 34.6), nacelle=NACELLE, petal=PETAL, burner=(EX, EY, 8.4))
def fit(x, y, z):
    """The coaming used to stick out through the windscreen: pull its front edge below the glass."""
    if z > -5.6 or y < 2.4: return x, y, z
    w = .62+(z+6.55)*.075-.05; x = math.copysign(min(abs(x), w), x); y0 = 3.0+(z+6.75)*.442-max(0, abs(x)-.18)*.70-.07
    return x, min(y, max(y0, 2.42)), z
if __name__ == '__main__':
    shift_mesh('aircraft/cab_su_34.mesh', 'a630d36', fit=fit)
    save('su_34', ('su_34',), paint, OFFSET)
