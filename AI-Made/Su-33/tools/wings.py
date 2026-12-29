"""Складное крыло с носками, закрылками и элеронами, ПГО, кили с рулями, стабилизаторы. Подвески нет."""
from geo import *
ln = lambda *P: (lambda x: float(np.interp(x, [p[0] for p in P], [p[1] for p in P])))
LE, SL, HI, TE, WY, WH = ln((2.08, 9.86), (6.96, 14.13)), ln((2.08, 10.48), (6.96, 14.48)), ln((2.08, 13.97), (6.96, 15.66)), ln((2.08, 15.27), (6.96, 16.10)), ln((2.08, 2.585), (6.96, 2.465)), ln((2.08, .105), (6.96, .042)); g = .006; AX = {}
rc = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
def pivot(nm, x0, x1, s, z): a, b = U3(V(s * x0, WY(x0), z(x0))), U3(V(s * x1, WY(x1), z(x1))); d = (b - a) * s; AX[nm] = tuple(d / np.linalg.norm(d)); return tuple(a)
def wing(m):
    for s, n in ((-1, 'l'), (1, 'r')):
        W = V(s * 2.08, 2.585, 12.5); fx = FOLD - .006; fo = FOLD + .006; body = lambda x: [SL(x), SL(x) + (HI(x) - SL(x)) * .3, SL(x) + (HI(x) - SL(x)) * .65, HI(x) - g]; bh = lambda x: [WH(x) * .72, WH(x), WH(x) * .92, WH(x) * .55]
        slat = lambda x: [LE(x), LE(x) + (SL(x) - LE(x)) * .5, SL(x) - g]; sh = lambda x: [.010, WH(x) * .52, WH(x) * .72]; flap = lambda x: [HI(x) + g, (HI(x) + TE(x)) / 2, TE(x)]; fh = lambda x: [WH(x) * .55, WH(x) * .34, .008]
        def part(nm, xs, hinge, z, h):
            P = pivot(nm, xs[0], xs[-1], s, hinge)
            with m.group(nm, P): F = []; airfoil(F, xs, z, h, WY, s); m.mesh(nm, F, origin=P)
        with m.group('wing_' + n, W):
            F = []; airfoil(F, [1.98, 2.08, 2.66], lambda x: [LE(max(x, 2.0)), SL(max(x, 2.0)), (SL(x) + HI(x)) / 2, HI(x) - g], lambda x: [.010, WH(x) * .72, WH(x), WH(x) * .55], WY, s); airfoil(F, [2.66, fx], body, bh, WY, s); airfoil(F, [1.98, 2.08], lambda x: [HI(x) - g, TE(x)], lambda x: [WH(x) * .55, .012], WY, s); m.mesh('wing_' + n, F, origin=W)
            part('slat_' + n, [2.68, fx - .01], SL, slat, sh); part('flap_' + n, [2.15, fx - .01], HI, flap, fh); H = V(s * FOLD, WY(FOLD) + .07, 13.6)
            with m.group('wing_fold_' + n, H):
                F = []; airfoil(F, [fo, 5.25, 6.96], body, bh, WY, s); q = lambda *k: [(s * x, y) for x, y in rc(*k)]
                tube_loft(F, [(12.2, q(7.08, 7.16, 2.44, 2.49)), (12.65, q(6.95, 7.27, 2.37, 2.56)), (15.9, q(6.95, 7.27, 2.37, 2.56)), (16.1, q(7.0, 7.24, 2.40, 2.53))], mat='cover', cap0='cover', cap1='cover'); m.mesh('wing_fold_' + n, F, origin=H)
                c = V(s * 7.28, 2.465, 13.3); B = Bag(); B.box((c[0] - .6, c[1] - .6, c[2] - 2), (c[0] + .6, c[1] + .6, c[2] + 2), 'lime' if s > 0 else 'red', dict.fromkeys('nsewud', lambda p: p.edge())); B.put(m, 'nav_light_' + n, c)
                part('slat_out_' + n, [fo + .01, 5.25, 6.93], SL, slat, sh); part('aileron_' + n, [fo + .01, 5.25, 6.93], HI, flap, fh)
        a, b = ln((1.79, 7.42), (3.14, 9.17)), ln((1.79, 8.96), (3.14, 9.67)); P = V(s * 1.76, 2.52, 8.45)                                                           # ПГО
        with m.group('canard_' + n, P): F = []; airfoil(F, [1.79, 2.6, 3.14], lambda x: [a(x), a(x) + (b(x) - a(x)) * .15, a(x) + (b(x) - a(x)) * .5, b(x)], lambda x: [.010, .045 - (x - 1.79) * .022, .055 - (x - 1.79) * .026, .010], ln((1.79, 2.52), (3.14, 2.49)), s); B = Bag().add(F); x0, x1 = sorted((s * 1.66 * 16, s * 1.80 * 16)); B.box((x0, P[1] - .6, P[2] - 3), (x1, P[1] + .6, P[2] + 3), 'leg', hide='we'[s < 0]); B.put(m, 'canard_' + n, P)
def tail(m):
    le, te, hi = ln((2.60, 13.80), (2.90, 14.10), (6.20, 16.90)), ln((2.60, 17.52), (5.95, 17.70), (6.20, 16.98)), ln((3.04, 16.47), (5.04, 17.16)); X = 1.97; tk = lambda y: .085 - (y - 2.6) * .014; e_ = .004
    for s, n in ((-1, 'l'), (1, 'r')):
        fm = lambda y, h, z: V(s * (X + h), y, z); C = V(s * X, 2.65, 15.6)
        def fin(F, Y_, z1, h, **kw): airfoil(F, Y_, lambda y: [le(y), le(y) + (z1(y) - le(y)) * .12, le(y) + (z1(y) - le(y)) * .5, z1(y)], h, lambda y: 0, s, fmap=lambda y, h_, z: fm(y, h_, z), low=O, **kw)
        with m.group('fin_' + n, C):
            F = []; a = lambda y: [.012, tk(y) * .7, tk(y), .014]; b = lambda y: [.012, tk(y) * .7, tk(y), tk(y) * .6]; fin(F, [2.60, 2.90, 3.10], te, a); fin(F, [3.10, 5.04], lambda y: hi(y) - e_, b); fin(F, [5.04, 5.62, 5.95, 6.20], te, a); q = lambda *k: [(s * x, y) for x, y in rc(*k)]
            tube_loft(F, [(13.45, q(1.76, 2.06, 2.40, 2.58)), (13.92, q(1.75, 2.13, 2.18, 2.64)), (14.5, q(1.74, 2.13, 1.90, 2.66)), (17.2, q(1.83, 2.13, 1.88, 2.64)), (18.6, q(1.90, 2.12, 1.94, 2.40)), (19.15, q(1.98, 2.07, 2.08, 2.22))], mat=lambda y: O if y > -.2 else 'low', cap0=O, cap1='steel'); m.mesh('fin_' + n, F, origin=C); B = Bag()
            for y in (5.22, 5.42): c = V(s * X, y, 17.62); B.box((c[0] - .6, c[1] - .6, c[2]), (c[0] + .6, c[1] + .6, c[2] + 5), 'white', dict(s=lambda p: p.fill('s2')))
            B.put(m, 'fin_aerial_' + n, V(s * X, 5.3, 17.7)); P = fm(3.12, 0, hi(3.12)); d = U3(fm(5.02, 0, hi(5.02))) - P; AX['rudder_' + n] = tuple(d / np.linalg.norm(d)); be = lambda y: te(y) + .07
            with m.group('rudder_' + n, P): F = []; airfoil(F, [3.12, 5.02], lambda y: [hi(y) + e_, (hi(y) + be(y)) / 2, be(y)], lambda y: [tk(y) * .6, tk(y) * .4, .012], lambda y: 0, s, fmap=lambda y, h_, z: fm(y, h_, z), low=O); m.mesh('rudder_' + n, F, origin=P)
            F = []; v0, v1 = ln((.95, 15.85), (1.92, 15.18)), ln((.95, 17.0), (1.92, 17.06)); airfoil(F, [.95, 1.92], lambda y: [v0(y), v0(y) + .3, (v0(y) + v1(y)) / 2, v1(y)], lambda y: [.012, .035, .045, .014], lambda y: 0, s, fmap=lambda y, h_, z: fm(y, h_, z), top='low', low='low'); m.mesh('ventral_fin_' + n, F, origin=V(s * X, 1.5, 16.1))
        a, b = ln((2.17, 15.77), (4.70, 18.25)), ln((2.17, 18.86), (4.15, 19.10), (4.70, 18.62)); P = V(s * 2.17, 1.96, 17.0)
        with m.group('stabilator_' + n, P): F = []; airfoil(F, [2.15, 4.15, 4.70], lambda x: [a(x), a(x) + (b(x) - a(x)) * .14, a(x) + (b(x) - a(x)) * .5, b(x)], lambda x: [.010, .05 - (x - 2.17) * .012, .064 - (x - 2.17) * .015, .010], ln((2.17, 1.97), (4.70, 1.93)), s); m.mesh('stabilator_' + n, F, origin=P)
