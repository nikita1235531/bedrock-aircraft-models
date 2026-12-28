"""Bake the carrier-borne Su-33: tools/aircraft/su33.py writes su_33.mesh and its livery. See flanker.py for the common parts."""
import meshkit
meshkit.LIVERIES = 1
from flanker import *

OFFSET = (0, 0, -9.80); FOLD = 3.55; old = Donor('su_33', ('su_33',), 'a630d36'); A = Flanker(OFFSET, old)
FRONT = [(0, [(.02, 2.06), (.03, 2.05), (.035, 2.04), (.035, 2.035), (.035, 2.03), (.03, 2.02), (.015, 2.01)]),
         (.8, [(.13, 2.47), (.25, 2.38), (.325, 2.22), (.335, 2.15), (.335, 2.09), (.26, 1.90), (.11, 1.82)]),
         (1.7, [(.20, 2.83), (.38, 2.70), (.49, 2.47), (.51, 2.34), (.51, 2.27), (.38, 1.92), (.16, 1.78)]),
         (2.45, [(.21, 3.03), (.44, 2.88), (.59, 2.60), (.62, 2.44), (.62, 2.38), (.46, 1.96), (.20, 1.80)]),
         (3.08, [(.15, 3.20), (.41, 2.99), (.61, 2.67), (.645, 2.46), (.645, 2.40), (.48, 1.97), (.21, 1.82)]),
         (3.34, [(.415, 2.74), (.51, 2.67), (.62, 2.54), (.66, 2.46), (.66, 2.40), (.49, 1.98), (.24, 1.83)]),
         (4.40, [(.515, 3.22), (.61, 2.95), (.69, 2.66), (.71, 2.48), (.71, 2.41), (.51, 2.00), (.30, 1.88)]),
         (5.25, [(.465, 3.32), (.61, 3.02), (.72, 2.70), (.79, 2.50), (.79, 2.43), (.54, 2.03), (.34, 1.95)]),
         (6.07, [(.435, 3.30), (.62, 3.02), (.78, 2.72), (1.02, 2.51), (1.02, 2.44), (.57, 2.07), (.34, 1.95)]),
         (6.90, [(.45, 3.27), (.65, 3.01), (.88, 2.74), (1.45, 2.53), (1.45, 2.46), (.60, 2.10), (.34, 1.95)]),
         (7.30, [(.445, 3.25), (.66, 2.99), (.94, 2.74), (1.64, 2.54), (1.64, 2.46), (.62, 2.12), (.34, 1.95)]),
         (8.05, [(.43, 3.21), (.67, 2.96), (1.0, 2.74), (1.70, 2.545), (1.70, 2.465), (.66, 2.16), (.34, 1.95)])]
A.hull(FRONT, (3.34, 6.07), (5.25, 8.05, .34, 1.95)); NOSE = (0, .335, -4.47, -1.87)
Mesh('belly', A.root).cut(A.nose_belly, [A.well(*NOSE)])
c = Mesh('cabin_wall', A.root, 'inner'); k, y0, y1, z0, zs, z1 = 8.2, 49.8, 55.2, 67, 106.2, 121.2       # lining, stepped over the nose wheel bay
for s in (1, -1):
    c.f(*[(s*p[0], *p[1:]) for p in ((7.0, y0, z0), (k, y0, 88), (k, 62.8, 88), (7.0, 52.6, z0))][::s]); c.f(*[(s*k, *p) for p in ((y0, 88), (y0, zs), (66, zs), (62.8, 88))][::s]); c.f(*[(s*k, *p) for p in ((y1, zs), (y1, z1), (66, z1), (66, zs))][::s])
c.f((-k, y0, zs), (k, y0, zs), (k, y1, zs), (-k, y1, zs)); c.f((-k, y1, z1), (k, y1, z1), (k, 66, z1), (-k, 66, z1)); c.f((-k, y0, z0), (k, y0, z0), (k, y0, zs), (-k, y0, zs)); c.f((-k, y1, zs), (k, y1, zs), (k, y1, z1), (-k, y1, z1))
c.f(*[(x*20, y*20, 122.4) for x, y in ((-.37, 3.28), (.37, 3.28), (.34, 3.45), (.14, 3.62), (-.14, 3.62), (-.34, 3.45))])
RIDGE = [(6.16, [(.12, 3.46), (.34, 3.38), (.42, 3.28)]), (6.62, [(.16, 3.60), (.40, 3.44), (.48, 3.20)]), (7.4, [(.18, 3.60), (.42, 3.44), (.50, 3.16)]), (9.35, [(.17, 3.34), (.39, 3.20), (.48, 2.98)]), (10.9, [(.16, 3.09), (.36, 3.00), (.46, 2.86)]), (12.4, [(.14, 2.89), (.28, 2.83), (.40, 2.73)]), (14.2, [(.10, 2.74), (.18, 2.72), (.28, 2.64)])]
loft('spine', A.spine, RIDGE, cap0='inner', cap1='skin')
top = lambda z: tuple(float(np.interp(z, [r[0] for r in RIDGE], [r[1][i][j] for r in RIDGE])) for i, j in ((0, 0), (0, 1), (1, 0), (1, 1)))
A.dorsal_brake(8.45, 10.75, top); A.engines(); W = A.wing(fold=FOLD, flaps=True); A.canards(); A.tail(); A.fairing()
tube('sting', A.root, [(14.0, hexa(.34, 2.06, 2.66)), (17.4, hexa(.335, 2.04, 2.57)), (18.7, hexa(.31, 2.13, 2.60)), (19.4, hexa(.24, 2.23, 2.60)), (20.0, hexa(.05, 2.38, 2.46))], cap0='skin', cap1='white')
H = Bone('move_fb_hook', '', (0, 39.4, 352)); hb = lambda a, b, m: box('hook', H, a, b, m)
hb((-1.1, 38.2, 351), (1.1, 40.4, 391), 'gear'); hb((-1.25, 38.05, 380), (1.25, 40.55, 386), 'white'); hb((-2.0, 36.0, 390), (2.0, 40.2, 394), 'dark')
A.pitot(2.035)
Mesh('irst', A.extra, 'white').loft([octo(3.8, 62.8, r, z, 8) for r, z in ((1.1, 51.6), (2.0, 53), (2.0, 58.4))], cap0='lens', cap1='white')
box('probe', A.extra, (-11.4, 55.6, 58), (-9.0, 57.8, 80), 'metal', -1); box('muzzle', A.extra, (13.6, 51.4, 92), (16.4, 53.4, 106), 'metal', 1); box('muzzle', A.extra, (14.3, 51.8, 91.6), (15.7, 53.0, 92.2), 'dark', 1)
box('antenna', A.extra, (-.35, 69, 156), (.35, 80, 160), 'metal', rot=[-26, 0, 0]); box('blade', A.extra, (-.3, 32.8, 62), (.3, 36.4, 67), 'dark'); box('beacon', A.extra, (-.8, 57.4, 250), (.8, 59.0, 253), 'red')
for s in (1, -1):
    box('aoa', A.extra, (s*11.6, 47, 53), (s*15.4, 47.4, 54.6), 'metal', s)
    for i in range(4): box('cell', A.extra, (s*.9, 51.0, 352+i*4), (s*2.7, 51.9, 354.6+i*4), 'dark', s)
A.main_gear(); A.nose_gear(-2.16, 2.25, NOSE, 2.72)
for n in ('move_fb_canopy', 'glass', 'canopy_arch', 'fixed_glass', 'seal_glass', 'seal_fixed_glass', 'move_boarding_0'): old.take(n)
STATIONS, RAILS = [(3.30, 1.993, 3.041), (5.34, 2.049, 4.330), (4.31, 2.037, 3.679)], [(.119, .40, 1.45), (.10, .36, 1.12), (.10, .37, 1.25)]
A.pylons(STATIONS, RAILS, FOLD)

# ================================================================ paint
SKY, BLUE, DEEP, UNDER, WHITE = C(138, 182, 202), C(98, 150, 178), C(74, 116, 142), C(158, 192, 206), C(208, 210, 206)
def tones(c, Q, n, live):
    x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; mt = c['mat']; r = np.empty(x.shape+(3,)); b = np.floor((x+(y-40)*.7)/3)*3; zz = np.floor(z/3)
    a = .72*noise(zz/10, b/33+7, 5)+.28*noise(zz/4, b/14, 8); d = .72*noise(zz/9+40, b/30+3, 11)+.28*noise(zz/4, b/12, 6); r[:] = SKY; r[a > .53] = BLUE; r[(d > .60)] = DEEP
    if n[1] < -.4: r[:] = UNDER
    if mt == 'skin': r[z < 49] = WHITE; bare_metal(r, x, y, z)
    if mt == 'fin': r[y > 5.62*20] = WHITE
    if mt == 'pod': r[z < 253] = WHITE
    return r
def marks(c, img, em):
    Q, n, mt = c['P'], c['n'], c['mat']; x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; X = np.abs(x); k = np.floor(z); red = C(204, 44, 42); ink = C(240, 242, 242)
    if mt == 'skin':
        img[(k == 49) | (k == 24), :3] *= .74
        if abs(n[0]) > .5 and 60 < k.min() and k.max() < 112: lettering(img, z, y, n, '78', 85, 103, 60, red, 2, ink)
    if mt == 'wing' and abs(n[1]) > .8: red_star(img, X-(96 if n[1] > 0 else 96), -(z-(272 if n[1] > 0 else 270)), 6.6)
    if mt == 'fin' and abs(n[0]) > .8 and y.max() > 60:
        red_star(img, z-324, y-84, 6.6); lettering(img, z, y, n, '78', 330, 346, 110.5, red, 2, ink); u, v = np.floor(z-302), np.floor(73-y); m = (u >= 0) & (u < 15) & (v >= 0) & (v < 9)     # naval ensign
        img[m, :3] = ink; d = np.minimum(np.abs(u*8/14-v), np.abs((14-u)*8/14-v)); img[m & (d < .8), :3] = C(40, 84, 160)
paint = Livery(tones, marks, duct=(166, 248), fan=(21.8, 34.6), nacelle=NACELLE, petal=PETAL, burner=(EX, EY, 8.4))
if __name__ == '__main__':
    # The coaming of the cabin used to stick out through the windscreen.
    shift_mesh('aircraft/cab_su_33.mesh', 'a630d36', limit=lambda y, z: .355+(z+6.46)*.094 if z < -5.5 and y > 2.6 else None)
    save('su_33', ('su_33',), paint, OFFSET)
