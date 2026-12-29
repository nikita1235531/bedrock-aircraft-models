"""Крыло с носком, закрылком и элероном, стабилизаторы, развёрнутые на 28 градусов кили с рулями. Светлые кромки — свои полосы граней."""
from geo import *
g = .002; AX = {}
ln = lambda a, b: (lambda x: a[1] + (b[1] - a[1]) * (x - a[0]) / (b[0] - a[0])); poly = lambda *P: (lambda x: float(np.interp(x, [p[0] for p in P], [p[1] for p in P])))
LE, SW, HI = ln((2.0, 8.375), (6.77, 12.65)), ln((2.34, 9.27), (6.77, 13.12)), ln((2.5, 14.45), (6.77, 13.74)); TE = poly((1.95, 15.0), (2.85, 15.50), (5.93, 14.60), (6.77, 13.84)); WY = ln((2.0, 2.19), (6.77, 1.99)); WH = ln((2.0, .115), (6.77, .032)); ED = .22
def pivot(nm, x0, x1, s, z, y=WY): a, b = U3(V(s * x0, y(x0), z(x0))), U3(V(s * x1, y(x1), z(x1))); d = (b - a) * s; AX[nm] = tuple(d / np.linalg.norm(d)); return tuple(a)
def wing(m):
    for s, n in ((-1, 'l'), (1, 'r')):
        W = V(s * 2.0, 2.19, 11.5); mid = lambda x: [SW(x), SW(x) + (HI(x) - SW(x)) * .30, SW(x) + (HI(x) - SW(x)) * .68, HI(x) - g]; mh = lambda x: [WH(x) * .72, WH(x), WH(x) * .86, WH(x) * .56]
        with m.group('wing_' + n, W):
            F = []; airfoil(F, [2.16, 3.6, 5.55], mid, mh, WY, s)
            airfoil(F, [1.94, 2.16], lambda x: [LE(x), LE(x) + ED, SW(x), SW(x) + (HI(x) - SW(x)) * .5, HI(x)], lambda x: [.012, WH(x) * .4, WH(x) * .72, WH(x), WH(x) * .56], WY, s, mt=lambda i: 'edge' if i == 0 else None)
            airfoil(F, [5.55, 5.93, 6.77], lambda x: [LE(x), LE(x) + ED, LE(x) + (TE(x) - LE(x)) * .5, TE(x) - ED * .8, TE(x)], lambda x: [.010, WH(x) * .5, WH(x), WH(x) * .4, .008], WY, s, mt=lambda i: 'edge' if i in (0, 3) else None); m.mesh('wing_' + n, F, origin=W)
            c = V(s * 6.775, 1.99, 13.1); B = Bag(); B.box((c[0] - .45, c[1] - .45, c[2] - 1.6), (c[0] + .45, c[1] + .45, c[2] + 1.6), 'lime' if s > 0 else 'red', dict.fromkeys('nsewud', lambda p: p.edge())); B.put(m, 'nav_light_' + n, c)
            nm = 'slat_' + n; P = pivot(nm, 2.17, 5.54, s, SW)
            with m.group(nm, P): F = []; airfoil(F, [2.17, 3.6, 5.54], lambda x: [LE(x), LE(x) + ED, SW(x) - g], lambda x: [.010, WH(x) * .42, WH(x) * .72], WY, s, mt=lambda i: 'edge' if i == 0 else None); m.mesh(nm, F, origin=P)
            for k, x0, x1 in (('flap_', 2.17, 4.14), ('aileron_', 4.16, 5.54)):
                nm = k + n; P = pivot(nm, x0, x1, s, HI); xs = [x0, 2.85, x1] if x0 < 2.85 else [x0, x1]
                with m.group(nm, P): F = []; airfoil(F, xs, lambda x: [HI(x) + g, HI(x) + (TE(x) - HI(x)) * .5, TE(x) - ED * .7, TE(x)], lambda x: [WH(x) * .56, WH(x) * .34, WH(x) * .16, .008], WY, s, mt=lambda i: 'edge' if i == 2 else None); m.mesh(nm, F, origin=P)
        a = ln((1.98, 14.97), (4.45, 17.16)); b = poly((1.98, 18.04), (2.80, 18.91), (4.45, 18.40)); y = ln((1.98, 2.02), (4.45, 1.98)); h = ln((1.98, .060), (4.45, .022)); P = V(s * 1.96, 2.02, 16.65)                    # цельноповоротный стабилизатор
        with m.group('stabilator_' + n, P): F = []; airfoil(F, [1.945, 2.80, 4.45], lambda x: [a(x), a(x) + ED, a(x) + (b(x) - a(x)) * .5, b(x) - ED, b(x)], lambda x: [.010, h(x) * .5, h(x), h(x) * .35, .008], y, s, mt=lambda i: 'edge' if i in (0, 3) else None); m.mesh('stabilator_' + n, F, origin=P)
def tail(m):
    CX = lambda y: 1.44 + (y - 2.25) * .531; fl, ft, fh = ln((2.2, 12.90), (5.08, 14.21)), ln((2.2, 16.95), (5.08, 15.66)), ln((2.35, 16.02), (4.86, 14.97)); tk = lambda y: .105 - (y - 2.2) * .022
    for s, n in ((-1, 'l'), (1, 'r')):
        fm = lambda y, h, z: V(s * (CX(y) + h), y, z); C = V(s * 1.44, 2.3, 14.5)
        with m.group('fin_' + n, C):
            def fin(Y_, z1, last, te=False): e = ED * .9; airfoil(F, Y_, lambda y: [fl(y), fl(y) + e, fl(y) + (fh(y) - fl(y)) * .5, z1(y) - (e if te else .3), z1(y)], lambda y: [.012, tk(y) * .46, tk(y), tk(y) * (.35 if te else .74), last(y)], lambda y: 0, 1, fmap=fm, low=O, mt=lambda i: 'edge' if i == 0 or (te and i == 3) else None)
            F = []; fin([2.30, 2.456], ft, lambda y: .014, True); fin([2.46, 4.74], lambda y: fh(y) - g, lambda y: tk(y) * .62); fin([4.74, 5.08], ft, lambda y: .012, True); m.mesh('fin_' + n, F, origin=C)
            nm = 'rudder_' + n; P = fm(2.47, 0, fh(2.47)); d = U3(fm(4.73, 0, fh(4.73))) - P; AX[nm] = tuple(d / np.linalg.norm(d))
            with m.group(nm, P): F = []; airfoil(F, [2.47, 4.73], lambda y: [fh(y) + g, (fh(y) + ft(y)) / 2, ft(y) - ED * .6, ft(y)], lambda y: [tk(y) * .6, tk(y) * .4, tk(y) * .2, .012], lambda y: 0, 1, fmap=fm, low=O, mt=lambda i: 'edge' if i == 2 else None); m.mesh(nm, F, origin=P)
