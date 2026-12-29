"""Дельта-крыло с носками и элевонами, переднее оперение, киль с рулём и антеннами. Подвески нет."""
from geo import *
ln = lambda *P: (lambda x: float(np.interp(x, [p[0] for p in P], [p[1] for p in P]))); g = .002; AX = {}
rc = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
LE = lambda x: 6.46 + (x - 1.49) * 3.5 if x < 1.9 else 7.895 + (x - 1.9) * 1.0155
HI = 12.0; TE = lambda x: 12.9 - (x - 1.45) * .065; WY = lambda x: 1.93 - (x - 1.25) * .098; WH = lambda x: .115 - (x - 1.25) * .0205; SL = lambda x: LE(x) + .30
def pivot(nm, x0, x1, s, z): a, b = U3(V(s * x0, WY(x0), z(x0))), U3(V(s * x1, WY(x1), z(x1))); d = (b - a) * s; AX[nm] = tuple(d / np.linalg.norm(d)); return tuple(a)
def wing(m):
    for s, n in ((-1, 'l'), (1, 'r')):
        W = V(s * 1.25, 1.93, 10); F = []; hi = lambda x: HI
        with m.group('wing_' + n, W):
            airfoil(F, [1.18, 1.49, 1.93], lambda x: [LE(x), LE(x) + (HI - LE(x)) * .10, LE(x) + (HI - LE(x)) * .35, LE(x) + (HI - LE(x)) * .70, HI - g], lambda x: [.012, WH(x) * .62, WH(x), WH(x) * .86, WH(x) * .56], WY, s)
            airfoil(F, [1.93, 3.40, 5.17], lambda x: [SL(x), SL(x) + (HI - SL(x)) * .30, SL(x) + (HI - SL(x)) * .68, HI - g], lambda x: [WH(x) * .62, WH(x), WH(x) * .86, WH(x) * .56], WY, s); airfoil(F, [1.18, 1.36], lambda x: [HI - g, TE(x)], lambda x: [WH(x) * .56, .012], WY, s)
            y = WY(5.2); q = lambda a, b: [(s * x, v) for x, v in rc(5.255 - a, 5.255 + a, y - b, y + b)]; tube_loft(F, [(10.15, q(.03, .02)), (10.55, q(.09, .055)), (12.75, q(.09, .055)), (13.0, q(.06, .035))], mat='cover', cap0='cover', cap1='steel'); m.mesh('wing_' + n, F, origin=W)
            c = V(s * 5.35, y, 11.0); B = Bag(); B.box((c[0] - .5, c[1] - .5, c[2] - 1.6), (c[0] + .5, c[1] + .5, c[2] + 1.6), 'lime' if s > 0 else 'red', dict.fromkeys('nsewud', lambda p: p.edge())); B.put(m, 'nav_light_' + n, c)
            nm = 'slat_' + n; P = pivot(nm, 1.95, 5.14, s, SL)
            with m.group(nm, P): F = []; airfoil(F, [1.95, 3.40, 5.14], lambda x: [LE(x), LE(x) + .15, SL(x) - g], lambda x: [.010, WH(x) * .42, WH(x) * .62], WY, s); m.mesh(nm, F, origin=P)
            for k, x0, x1 in (('elevon_in_', 1.38, 3.19), ('elevon_out_', 3.21, 5.14)):
                nm = k + n; P = pivot(nm, x0, x1, s, hi)
                with m.group(nm, P): F = []; airfoil(F, [x0, x1], lambda x: [HI + g, (HI + TE(x)) / 2, TE(x)], lambda x: [WH(x) * .56, WH(x) * .34, .008], WY, s); m.mesh(nm, F, origin=P)
        P = V(s * 1.36, 2.19, 6.0); a = lambda x: 5.24 + (x - 1.35) * .9 + max(0, x - 2.40) * 1.6; b = lambda x: 6.46 + (x - 1.35) * .36; h = lambda x: .052 - (x - 1.3) * .026                               # переднее оперение
        with m.group('canard_' + n, P): F = []; airfoil(F, [1.28, 2.40, 2.56], lambda x: [a(x), a(x) + (b(x) - a(x)) * .12, a(x) + (b(x) - a(x)) * .5, b(x)], lambda x: [.010, h(x) * .7, h(x), .010], lambda x: 2.19 + (x - 1.35) * .17, s); m.mesh('canard_' + n, F, origin=P)
def tail(m):
    fl = lambda y: 11.33 + (y - 3.06) * 1.386 if y >= 3.06 else 10.2 + (y - 2.6) * 2.456; ft = lambda y: 14.05 + (y - 2.68) * .465; fh = lambda y: 13.18 + (y - 2.68) * .62; tk = lambda y: .085 - (y - 2.6) * .024; fm = lambda y, h, z: V(h, y, z); C = V(0, 2.65, 12.5)
    def fin(F, Y_, z1, last): airfoil(F, Y_, lambda y: [fl(y), fl(y) + (z1(y) - fl(y)) * .10, fl(y) + (z1(y) - fl(y)) * .5, z1(y)], lambda y: [.012, tk(y) * .7, tk(y), last(y)], lambda y: 0, 1, fmap=fm, low=O)
    with m.group('fin', C):
        F = []; fin(F, [2.58, 2.74], ft, lambda y: .014); fin(F, [2.74, 3.06, 4.66], lambda y: fh(y) - g, lambda y: tk(y) * .62); fin(F, [4.66, 4.78], lambda y: ft(y) - .15, lambda y: .02)
        tube_loft(F, [(z, rc(-w, w, a, b)) for z, w, a, b in ((13.30, .05, 4.74, 4.88), (13.46, .11, 4.67, 4.95), (15.0, .11, 4.67, 4.95), (15.17, .08, 4.70, 4.92))], mat='cover', cap0='glare', cap1='glare')
        airfoil(F, [4.94, 5.18, 5.29], ln_([13.67, 13.95, 14.40, 15.10], [14.05, 14.25, 14.55, 15.03], [14.35, 14.45, 14.60, 14.85]), lambda y: [.012, tk(4.9) * .9, tk(4.9) * .9, .012], lambda y: 0, 1, fmap=fm, low=O); m.mesh('fin', F, origin=C)
        P = fm(2.76, 0, fh(2.76)); d = U3(fm(4.64, 0, fh(4.64))) - P; AX['rudder'] = tuple(d / np.linalg.norm(d))
        with m.group('rudder', P): F = []; airfoil(F, [2.76, 4.64], lambda y: [fh(y) + g, (fh(y) + ft(y)) / 2, ft(y)], lambda y: [tk(y) * .6, tk(y) * .4, .012], lambda y: 0, 1, fmap=fm, low=O); m.mesh('rudder', F, origin=P)
def ln_(a, b, c): return lambda y: [float(np.interp(y, (4.94, 5.18, 5.29), k)) for k in zip(a, b, c)]
