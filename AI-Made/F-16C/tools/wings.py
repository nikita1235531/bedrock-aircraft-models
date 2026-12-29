"""Крыло с носком и флаперонами, рельсы на законцовках, стабилизаторы, тормозные щитки, киль, подфюзеляжные гребни. Подвески нет."""
from geo import *
g = .002; AX = {}; rc = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
ln = lambda a, b: (lambda x: a[1] + (b[1] - a[1]) * (x - a[0]) / (b[0] - a[0])); poly = lambda *P: (lambda x: float(np.interp(x, [p[0] for p in P], [p[1] for p in P])))
LE, SL, HI = ln((1.40, 6.86), (4.73, 9.50)), ln((1.40, 7.54), (4.73, 9.81)), ln((1.13, 9.85), (3.73, 10.28)); TE = lambda x: 10.70; WY = lambda x: 1.975; WH = ln((1.40, .062), (4.73, .026))
def pivot(nm, x0, x1, s, z, y=WY): a, b = U3(V(s * x0, y(x0), z(x0))), U3(V(s * x1, y(x1), z(x1))); d = (b - a) * s; AX[nm] = tuple(d / np.linalg.norm(d)); return tuple(a)
def wing(m):
    for s, n in ((-1, 'l'), (1, 'r')):
        W = V(s * 1.40, 1.975, 9)
        with m.group('wing_' + n, W):
            F = []; airfoil(F, [1.36, 2.65, 3.73], lambda x: [SL(x), SL(x) + (HI(x) - SL(x)) * .30, SL(x) + (HI(x) - SL(x)) * .68, HI(x) - g], lambda x: [WH(x) * .72, WH(x), WH(x) * .86, WH(x) * .56], WY, s)
            airfoil(F, [3.73, 4.73], lambda x: [SL(x), SL(x) + (TE(x) - SL(x)) * .30, SL(x) + (TE(x) - SL(x)) * .68, TE(x)], lambda x: [WH(x) * .72, WH(x), WH(x) * .7, .010], WY, s)
            q = lambda a, b, c, d: [(s * x, y) for x, y in rc(a, b, c, d)]; tube_loft(F, [(8.70, q(4.76, 4.84, 1.93, 1.99)), (9.0, q(4.71, 4.88, 1.90, 2.045)), (10.8, q(4.71, 4.88, 1.90, 2.045)), (11.0, q(4.75, 4.85, 1.93, 2.02))], mat='cover', cap0='cover', cap1='steel'); m.mesh('wing_' + n, F, origin=W)
            c = V(s * 4.885, 1.975, 9.75); B = Bag(); B.box((c[0] - .5, c[1] - .5, c[2] - 1.6), (c[0] + .5, c[1] + .5, c[2] + 1.6), 'lime' if s > 0 else 'red', dict.fromkeys('nsewud', lambda p: p.edge())); B.put(m, 'nav_light_' + n, c)
            nm = 'slat_' + n; P = pivot(nm, 1.46, 4.70, s, SL)
            with m.group(nm, P): F = []; airfoil(F, [1.46, 2.65, 4.70], lambda x: [LE(x), LE(x) + (SL(x) - LE(x)) * .5, SL(x) - g], lambda x: [.010, WH(x) * .48, WH(x) * .72], WY, s); m.mesh(nm, F, origin=P)
            nm = 'flaperon_' + n; P = pivot(nm, 1.15, 3.71, s, HI)
            with m.group(nm, P): F = []; airfoil(F, [1.15, 3.71], lambda x: [HI(x) + g, (HI(x) + TE(x)) / 2, TE(x)], lambda x: [WH(x) * .56, WH(x) * .34, .008], WY, s); m.mesh(nm, F, origin=P)
        a = ln((1.14, 12.0), (2.95, 13.57)); b = poly((1.14, 14.45), (2.67, 14.41), (2.95, 14.14)); y = ln((1.14, 1.945), (2.95, 1.63)); h = ln((1.14, .055), (2.95, .020)); P = V(s * 1.16, 1.945, 13.35)      # цельноповоротный стабилизатор
        with m.group('stabilator_' + n, P): F = []; airfoil(F, [1.14, 2.67, 2.95], lambda x: [a(x), a(x) + (b(x) - a(x)) * .14, a(x) + (b(x) - a(x)) * .5, b(x)], lambda x: [.010, h(x) * .7, h(x), .010], y, s); m.mesh('stabilator_' + n, F, origin=P)
        for k, y0, y1 in (('up', 1.945, 2.0), ('low', 1.885, 1.94)):                                          # тормозной щиток из двух половин
            P = V(s * .86, 1.9425, 13.34); q = lambda c, d: [(s * x, v) for x, v in rc(.60, 1.09, c, d)]
            with m.group(f'airbrake_{k}_{n}', P): F = []; tube_loft(F, [(13.34, q(y0, y1)), (14.15, q(y0 + .012 * (k == 'low'), y1 - .012 * (k == 'up')))], mat=O if k == 'up' else 'low', cap0=O, cap1=O); m.mesh(f'airbrake_{k}_{n}', F, origin=P)
        F = []; q = lambda *k: [(s * x, v) for x, v in k]; tube_loft(F, [(10.52, q((.58, 1.24), (.605, 1.10), (.62, 1.10), (.62, 1.24))), (10.87, q((.565, 1.24), (.735, .55), (.77, .55), (.635, 1.24))), (11.85, q((.56, 1.22), (.70, .78), (.715, .78), (.60, 1.22)))], mat='low', cap0='low', cap1='low'); m.mesh('ventral_' + n, F, origin=V(s * .68, .9, 11))
def tail(m):
    fl, ft, fh = ln((3.0, 11.08), (5.30, 13.85)), ln((3.02, 13.72), (5.30, 14.87)), ln((3.16, 12.97), (5.05, 14.30)); tk = lambda y: .085 - (y - 3.0) * .024; fm = lambda y, h, z: V(h, y, z); C = V(0, 2.8, 12)
    with m.group('fin', C):
        F = []; tube_loft(F, [(s, [(-w, a), (-w * 1.9, b), (w * 1.9, b), (w, a)]) for s, w, a, b in ((8.8, .04, 2.665, 2.60), (9.9, .055, 2.80, 2.58), (11.0, .075, 3.05, 2.52), (12.6, .085, 3.09, 2.46), (13.98, .080, 3.06, 2.62))], mat='pale', cap0='pale', cap1='steel')
        def fin(Y_, z1, last): airfoil(F, Y_, lambda y: [fl(y), fl(y) + (z1(y) - fl(y)) * .12, fl(y) + (z1(y) - fl(y)) * .5, z1(y)], lambda y: [.012, tk(y) * .7, tk(y), last(y)], lambda y: 0, 1, top='pale', fmap=fm, low='pale')
        fin([3.04, 3.17], ft, lambda y: .014); fin([3.17, 5.04], lambda y: fh(y) - g, lambda y: tk(y) * .62); fin([5.04, 5.30], ft, lambda y: .012); m.mesh('fin', F, origin=C); P = fm(3.18, 0, fh(3.18)); d = U3(fm(5.02, 0, fh(5.02))) - P; AX['rudder'] = tuple(d / np.linalg.norm(d))
        with m.group('rudder', P): F = []; airfoil(F, [3.18, 5.03], lambda y: [fh(y) + g, (fh(y) + ft(y)) / 2, ft(y)], lambda y: [tk(y) * .6, tk(y) * .4, .012], lambda y: 0, 1, top='pale', fmap=fm, low='pale'); m.mesh('rudder', F, origin=P)
