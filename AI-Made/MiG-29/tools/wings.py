"""Крыло с носками, закрылком и элероном, кили с рулями, стабилизатор, пилоны и ракеты."""
from geo import *
ln = lambda *P: (lambda x: float(np.interp(x, [p[0] for p in P], [p[1] for p in P])))
LE, SL, HI, TE = ln((1.64, 7.58), (4.87, 10.70), (5.25, 11.15), (5.45, 11.5), (5.62, 12.0)), ln((1.64, 8.02), (4.87, 10.98), (5.62, 12.05)), ln((1.64, 10.93), (3.55, 11.55), (4.87, 11.90), (5.62, 12.10)), ln((1.64, 11.76), (4.87, 12.33), (5.62, 12.46))
WY, WH = ln((1.64, 2.03), (5.62, 1.725)), ln((1.64, .115), (4.87, .055), (5.62, .035)); CUT = 4.87
STATIONS = [2.25, 3.10, 3.95]                                                      # пилоны: x; по хорде — между носком и закрылком
AX = {}                                                                                                     # оси петель: стреловидные, поворот считается вокруг самой линии
def pivot(nm, x0, x1, s, z):
    a, b = U3(V(s * x0, WY(x0), z(x0))), U3(V(s * x1, WY(x1), z(x1))); d = (b - a) * s; AX[nm] = tuple(d / np.linalg.norm(d)); return tuple(a)
def wing(m):
    for s, n in ((-1, 'l'), (1, 'r')):
        W = V(s * 1.64, 2.03, 9.6)
        with m.group('wing_' + n, W):
            F = []; g = .02
            airfoil(F, [1.66, 2.6, 3.55, CUT], lambda x: [SL(max(x, 1.64)), SL(max(x, 1.64)) + .5, (SL(max(x, 1.64)) + HI(max(x, 1.64))) / 2 + .2, HI(max(x, 1.64)) - g], lambda x: [WH(x) * .72, WH(x), WH(x) * .95, WH(x) * .55], WY, s, xs_=[s * q * 16 for q in (2.1, 3.1, 4.1)])
            airfoil(F, [CUT, 5.25, 5.45, 5.62], lambda x: [LE(x), LE(x) + (TE(x) - LE(x)) * .3, LE(x) + (TE(x) - LE(x)) * .7, TE(x)], lambda x: [.008, WH(x), WH(x) * .8, .008], WY, s, xs_=[s * 5.35 * 16]); airfoil(F, [1.66, 1.77], lambda x: [HI(x) - g, TE(x)], lambda x: [WH(1.7) * .55, .01], WY, s)
            m.mesh('wing_' + n, F, origin=W); B = Bag()
            c = V(s * 5.60, 1.728, 11.95); B.box((c[0] - .7, c[1] - .5, c[2] - 2), (c[0] + .7, c[1] + .5, c[2] + 2), 'lime' if s > 0 else 'red', dict.fromkeys('nsewud', lambda p: p.edge())); B.put(m, 'nav_light_' + n, c)
            for nm, x0, x1 in (('slat_' + n, 1.70, CUT - .01),):
                P = pivot(nm, x0, x1, s, SL)
                with m.group(nm, P): F = []; airfoil(F, [x0, 2.75, 3.85, x1], lambda x: [LE(x), LE(x) + (SL(x) - LE(x)) * .5, SL(x) - g], lambda x: [.010, WH(x) * .52, WH(x) * .72], WY, s); m.mesh(nm, F, origin=P)
            for nm, x0, x1 in (('flap_' + n, 1.78, 3.54), ('aileron_' + n, 3.56, CUT - .01)):
                P = pivot(nm, x0, x1, s, HI)
                with m.group(nm, P): F = []; airfoil(F, [x0, x1], lambda x: [HI(x) + g, (HI(x) + TE(x)) / 2, TE(x)], lambda x: [WH(x) * .55, WH(x) * .34, .008], WY, s, xs_=[s * q * 16 for q in ((2.66,) if nm[0] == 'f' else (4.2,))]); m.mesh(nm, F, origin=P)
            for i, x in enumerate(STATIONS): stores(m, s, n, i, x, SL(x) + .05, min(30, (HI(x) - SL(x)) * 16 - 1.8))

def tail(m):
    cant = lambda y: 1.60 + (y - 2.10) * .105; tk = lambda y: .075 - (y - 2.1) * .018; le, te, hi = ln((2.02, 10.95), (2.52, 11.55), (4.42, 13.72), (4.80, 14.02)), ln((2.0, 14.35), (2.6, 14.42), (4.55, 14.62), (4.80, 14.30)), ln((2.5, 13.80), (3.86, 14.18)); g = .015
    for s, n in ((-1, 'l'), (1, 'r')):
        fm = lambda y, h, z: V(s * (cant(y) + h), y, z); C = V(s * 1.66, 2.1, 12.8)
        def fin(F, ys, z0, z1, h, **kw): airfoil(F, ys, lambda y: [z0(y), z0(y) + (z1(y) - z0(y)) * .3, z0(y) + (z1(y) - z0(y)) * .62, z1(y)], h, lambda y: 0, s, fmap=lambda y, h_, z: fm(y, h_, z), low=kw.get('top', O), **kw)
        with m.group('fin_' + n, C):
            F = []; a = lambda y: [.010, tk(y) * .8, tk(y), .012]; b = lambda y: [.010, tk(y) * .8, tk(y), tk(y) * .6]; fin(F, [2.02, 2.52], le, te, a, seams=[V(0, 0, 13.6)[2]]); fin(F, [2.52, 3.86], le, lambda y: hi(y) - g, b, seams=[V(0, 0, 12.9)[2]]); fin(F, [3.86, 4.42], le, te, a); fin(F, [4.42, 4.80], le, te, a, top='radome')
            tube_loft(F, [(9.3, [(s * x, y) for x, y in ((1.46, 2.12), (1.46, 2.0), (1.54, 2.0), (1.54, 2.12))]), (9.75, [(s * x, y) for x, y in ((1.45, 2.24), (1.45, 1.95), (1.56, 1.95), (1.56, 2.24))]), (10.9, [(s * x, y) for x, y in ((1.43, 2.24), (1.43, 1.90), (1.60, 1.90), (1.60, 2.24))]), (11.6, [(s * x, y) for x, y in ((1.40, 2.14), (1.40, 1.84), (1.74, 1.84), (1.74, 2.14))]), (14.1, [(s * x, y) for x, y in ((1.42, 2.10), (1.42, 1.85), (1.74, 1.85), (1.74, 2.10))]), (14.7, [(s * x, y) for x, y in ((1.50, 2.04), (1.50, 1.92), (1.68, 1.92), (1.68, 2.04))])], cap0=O, cap1='metal')
            m.mesh('fin_' + n, F, origin=C); c = fm(4.10, 0, 14.0); B = Bag(); B.box((c[0] - .9, c[1] - .9, c[2]), (c[0] + .9, c[1] + .9, c[2] + 13), 'white', {'s': lambda p: p.fill('s2')}); B.put(m, 'fin_sensor_' + n, c); P = fm(2.54, 0, hi(2.54)); d = U3(fm(3.84, 0, hi(3.84))) - P; AX['rudder_' + n] = tuple(d / np.linalg.norm(d))
            with m.group('rudder_' + n, P): F = []; airfoil(F, [2.54, 3.84], lambda y: [hi(y) + g, (hi(y) + te(y)) / 2, te(y)], lambda y: [tk(y) * .6, tk(y) * .4, .010], lambda y: 0, s, ys=[q * 16 for q in (2.95, 3.4)], fmap=lambda y, h_, z: fm(y, h_, z), low=O); m.mesh('rudder_' + n, F, origin=P)
        a, b = ln((1.60, 12.60), (3.45, 14.72), (3.80, 15.35)), ln((1.60, 14.95), (3.45, 15.90), (3.80, 15.72)); P = V(s * 1.76, 1.965, 14.05)
        with m.group('stabilator_' + n, P):
            F = []; airfoil(F, [1.78, 3.45, 3.80], lambda x: [a(x), a(x) + (b(x) - a(x)) * .3, a(x) + (b(x) - a(x)) * .62, b(x)], lambda x: [.008, .055 - (x - 1.7) * .016, .058 - (x - 1.7) * .016, .008], ln((1.60, 1.97), (3.80, 1.84)), s, xs_=[s * q * 16 for q in (2.7,)]); B = Bag().add(F); x0, x1 = sorted((s * 1.70 * 16, s * 1.80 * 16)); B.box((x0, P[1] - .7, P[2] - 3), (x1, P[1] + .7, P[2] + 3), 'iron', hide='we'[s < 0]); B.put(m, 'stabilator_' + n, P)

# ---------------------------------------------------------------- подвеска: на внутренних Р-27Р, на внешних Р-73
def body(B, c, z0, z1, r, mat, bands=()):
    x, y = c; T = dict(u=rail('c0', 'h1', 'a'), d=rail('s1', 's2', 'd'), e=rail('h1', 'a', 's1'), w=rail('h1', 'a', 's1'))
    B.box((x - r, y - r, z0), (x + r, y + r, z1), mat, {k: (lambda p, t=t: (t(p), [tone_at(p, line_at(where(p)[2], z), 'd') for z in bands])) for k, t in T.items()} | dict(n=lambda p: (p.fill('a'), p.edge()), s=lambda p: (p.fill('b'), p.edge())), bevel=False)
def fins(B, c, z0, z1, r, R, mat, sweep=2):
    x, y = c
    for a, b in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
        k = .7071; P = [(x + a * r * .9, y + b * r * .9, z0), (x + a * R * k, y + b * R * k, z0 + sweep), (x + a * R * k, y + b * R * k, z1), (x + a * r * .9, y + b * r * .9, z1)]; B.add(slab(P, (b, -a, 0), .4, mat, lambda p: (p.fill('a'), p.edge()), lambda p: (p.fill('b'), p.edge())))
def stores(m, s, n, i, x, s0, N):
    r27 = i == 0; z = V(0, 0, s0)[2]; X = s * x * 16; yw = (WY(x) - WH(x)) * 16; yp = yw - 5.6; r = 1.85 if r27 else 1.4; c = (X, yp - r - .5); L = (62 if r27 else 46); zc = z + (10 if r27 else 13); z0, z1 = zc - L * .5, zc + L * .5
    B = Bag(); P = [(z, yw + .4), (z + N, yw + .4), (z + N - 3, yp + .6), (z + 4, yp + .6)]
    for g in SX: B.add(sheet(P, side(X + g * 1.1), (g, 0, 0), bolts=[(z + 9, yp + 3), (z + N - 7, yp + 3)]))
    B.add(band([(X + 1.1, y, q) for q, y in P], [(X - 1.1, y, q) for q, y in P], O)); B.box((X - .8, yp - .5, z + 3), (X + .8, yp + .6, z + N - 2), 'iron', dict(d=lambda p: p.edge())); o = (X, yw, z + N / 2)
    with m.group(f'pylon_{n}{i + 1}', o):
        B.put(m, f'pylon_{n}{i + 1}', o); k = (X, c[1], zc)
        with m.group(f'missile_{n}{i + 1}', k):
            B = Bag(); w = 'white'
            if r27:
                body(B, c, z0 + 9, z1, r, w, (z0 + 17, z0 + 30, z1 - 9)); body(B, c, z0 + 4, z0 + 9, 1.3, w); body(B, c, z0, z0 + 4, .7, w); fins(B, c, z0 + 11, z0 + 14, r, 3.6, w, 1.6); fins(B, c, z0 + 21, z0 + 31, r, 8.2, w, 8); fins(B, c, z1 - 7, z1, r, 6.6, w, 4)
            else:
                body(B, c, z0 + 3.4, z1, r, w, (z0 + 9, z0 + 15, z1 - 8)); body(B, c, z0 + 1, z0 + 3.4, .95, 'iron'); B.box((X - .7, c[1] - .7, z0), (X + .7, c[1] + .7, z0 + 1), 'glass', dict(n=pane)); fins(B, c, z0 + 5, z0 + 7, r, 2.7, w, 1.4); fins(B, c, z0 + 10, z0 + 13, r, 4.2, w, 2.4); fins(B, c, z1 - 8, z1 - .5, r, 5.2, w, 5)
            B.box((X - .8, c[1] - .8, z1), (X + .8, c[1] + .8, z1 + .8), 'iron', dict(s=lambda p: (p.fill('d'), p.edge()))); B.put(m, f'missile_{n}{i + 1}', k)
