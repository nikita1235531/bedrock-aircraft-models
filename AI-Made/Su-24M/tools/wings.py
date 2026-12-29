"""Крыло изменяемой стреловидности, стабилизаторы, киль, подвеска. Панель крыла построена развёрнутой и повёрнута в сложенное положение."""
from geo import *
zL, zT, yc = (lambda x: 51 + (x - 53) * .2867), (lambda x: min(109 + (x - 42) * .015, 72 + (x - 38) * 1.68)), (lambda x: 60 - max(0, x - 42) * .0787); TH = lambda x: 2.3 - (x - 33) / 143.4 * 1.35; prof = lambda c: float(np.interp(c, [0, .13, .4, .72, 1], [.16, .74, 1, .72, .14]))
AX = {}
def swept(s): R = rotm((0, -s * SWEEP, 0)); return R, (lambda p: tuple(U3((s * WP[0], WP[1], WP[2])) + R @ (U3(p) - (s * WP[0], WP[1], WP[2]))))
def wing(m):
    for s, n in ((-1, 'l'), (1, 'r')):
        W = (s * WP[0], WP[1], WP[2]); R, Q = swept(s); rot = (0, -s * SWEEP, 0)
        def surf(F, xs, cs, **kw):
            airfoil(F, [x / 20 for x in xs], lambda X: [mz(zL(X * 20) + (zT(X * 20) - zL(X * 20)) * c) for c in cs], lambda X: [TH(X * 20) * prof(c) / 20 for c in cs], lambda X: yc(X * 20) / 20 + .17, s, **kw)
        at = lambda x, c: U(s * x, yc(x), zL(x) + (zT(x) - zL(x)) * c)
        with m.group('wing_' + n, W):
            F = []; X_ = [s * q * 16 for q in (2.75, 3.8, 5.0, 6.05, 7.2)]; surf(F, (38, 47, 55), (0, .13, .4, .72, 1), le='white', seams=[]); surf(F, (55, 100, 159), (.135, .4, .715), xs_=X_, seams=[]); surf(F, (159, 173), (.135, .4, .72, 1), xs_=X_, seams=[]); surf(F, (173, 176.4), (.1, .45, .72, .97), seams=[], top='white', low='white')
            m.mesh('wing_' + n, F, origin=W, rot=rot); c = U(s * 175.6, yc(175), 96); B = Bag(); B.box((c[0] - .7, c[1] - .5, c[2] - 2), (c[0] + .7, c[1] + .5, c[2] + 2), 'lime' if s > 0 else 'red', dict.fromkeys('nsewud', lambda p: p.edge())); m.mesh('nav_light_' + n, B.F, origin=W, rot=rot)
            def flapper(nm, x0, x1, cs, hinge, **kw):
                a, b = U3(at(x0, hinge)), U3(at(x1, hinge)); d = R @ ((b - a) * s); AX[nm] = tuple(d / np.linalg.norm(d)); P = Q(a)
                with m.group(nm, P): F = []; surf(F, (x0, x1), cs, seams=[], **kw); m.mesh(nm, F, origin=W, rot=rot)
            flapper('slat_' + n, 55.2, 172.8, (0, .06, .128), .13, top='white', low='white'); flapper('flap_' + n, 55.2, 104.6, (.722, .86, 1), .72, xs_=[s * 4.0 * 16]); flapper('flap_out_' + n, 105, 158.6, (.722, .86, 1), .72, xs_=[s * 6.6 * 16])
            for k, (p, q) in enumerate(((60, 92), (93, 125))):                              # интерцепторы
                hi = lambda x, c: U(s * x, yc(x) + TH(x) * prof(c) + .35, zL(x) + (zT(x) - zL(x)) * c); a, b = U3(hi(p, .5)), U3(hi(q, .5)); nm = f'spoiler_{n}{k + 1}'; d = R @ ((b - a) * s); AX[nm] = tuple(d / np.linalg.norm(d))
                with m.group(nm, Q(a)): F = []; patch4(F, [hi(p, .5), hi(q, .5), hi(q, .695), hi(p, .695)], (0, 1, 0), O, edges=[(hi(p, .5), hi(q, .5), 'h1'), (hi(p, .695), hi(q, .695), 's1')], seams=[], rows=False); lo = lambda x, c: tuple(U3(hi(x, c)) - (0, .3, 0)); patch4(F, [lo(p, .5), lo(q, .5), lo(q, .695), lo(p, .695)], (0, -1, 0), 'low', deco=lambda p: p.fill('s1')); m.mesh(nm, F, origin=W, rot=rot)
            for i, x in enumerate((118,)):                                               # поворотные пилоны: всегда смотрят вперёд
                c = Q(at(x, .42)); bomb_station(m, s, n, i + 2, c, 'kab' if i == 0 else 'x')
        tank(m, s, n)
def tail(m):
    a, b = (lambda x: 137 + (x - 28.7) * 1.463), (lambda x: 212 if x < 25 else 222 + (x - 24) * .125 if x <= 72 else 218); h = lambda x: 1.9 - (x - 20) / 62 * 1.2; g = lambda q: (lambda X: q(X * 20))
    for s, n in ((-1, 'l'), (1, 'r')):
        P = U(s * 26, 55, 190)
        with m.group('stabilator_' + n, P): F = []; airfoil(F, [28.9 / 20, 72 / 20, 82 / 20], g(lambda x: [mz(a(x) + (b(x) - a(x)) * c) for c in (0, .09, .55, 1)]), g(lambda x: [.25 / 20, h(x) * .62 / 20, h(x) / 20, .25 / 20]), lambda X: 55 / 20 + .17, s, le='white', seams=[], xs_=[s * q * 16 for q in (1.85, 2.3, 2.8, 3.3)]); m.mesh('stabilator_' + n, F, origin=P)
    fl, ft, fh, th = (lambda y: float(np.interp(y, (69, 78, 123, 135), (116, 147.5, 216.7, 235)))), (lambda y: float(np.interp(y, (72, 123, 135), (223, 248, 256)))), (lambda y: 191 + (y - 75) * .881), (lambda y: 2.1 - (y - 66) / 70 * 1.4); fm = lambda y, h_, z: V(h_, y, z); C = U(0, 70, 180)
    def fin(F, Y_, end, full=True, **kw): airfoil(F, [y / 20 + .17 for y in Y_], lambda Y: (lambda y, e: [mz(q) for q in (fl(y), fl(y) + 7, fl(y) + (e - fl(y)) * .5, e)])((Y - .17) * 20, end((Y - .17) * 20)), lambda Y: (lambda y: [.3 / 20, th(y) * .7 / 20, th(y) / 20, (.3 if full else th(y) * .62) / 20])((Y - .17) * 20), lambda Y: 0, 1, fmap=fm, low=kw.pop('top', O), top=kw.pop('t2', O), **kw)
    with m.group('fin', C):
        F = []; ln = [U(0, y, 0)[1] for y in (88, 104)]; fin(F, (69, 75), ft, le='white', seams=[U(0, 0, 186)[2]]); fin(F, (75, 78), lambda y: fh(y) - .3, False, le='white', seams=[]); fin(F, (78, 121.5), lambda y: fh(y) - .3, False, le='white', ys=ln, seams=[U(0, 0, 176)[2]]); fin(F, (121.5, 129), ft, le='white', seams=[]); fin(F, (129, 135), ft, top='white', t2='white', seams=[]); m.mesh('fin', F, origin=C); B = Bag(); bx = lambda p, q, mat, d=None: B.box(U(*p), U(*q), mat, d)
        bx((-2.4, 122, 212), (2.4, 123.8, 256), 'white', dict(u=lambda p: p.edge(), d=lambda p: p.edge())); bx((-1.9, 83, 140), (1.9, 86.6, 158), 'white', dict(n=lambda p: p.fill('d'))); bx((-1.2, 82.8, 224), (1.2, 85.2, 240), 'steel'); B.put(m, 'fin_detail', C); P = U(0, 75.4, fh(75.4)); d = U3(U(0, 121, fh(121))) - P; AX['rudder'] = tuple(d / np.linalg.norm(d))
        with m.group('rudder', P): F = []; airfoil(F, [75.5 / 20 + .17, 121.3 / 20 + .17], lambda Y: (lambda y: [mz(q) for q in (fh(y) + .3, (fh(y) + ft(y)) / 2, ft(y))])((Y - .17) * 20), lambda Y: (lambda y: [th(y) * .62 / 20, th(y) * .4 / 20, .25 / 20])((Y - .17) * 20), lambda Y: 0, 1, fmap=fm, low=O, ys=[U(0, y, 0)[1] for y in (91, 106)], seams=[]); m.mesh('rudder', F, origin=P)
    for s, n in ((-1, 'l'), (1, 'r')): F = []; airfoil(F, [24.5 / 20 + .17, 32 / 20 + .17], lambda Y: (lambda y: [mz(q) for q in (np.interp(y, (24.5, 32), (122, 112)), np.interp(y, (24.5, 32), (129, 121)), np.interp(y, (24.5, 32), (177, 183)))])((Y - .17) * 20), lambda Y: [.3 / 20, 1.0 / 20, .3 / 20], lambda Y: 0, 1, fmap=lambda y, h_, z, s=s: V(s * (21 + (32 - (y - .17) * 20) * .27) / 20 + h_, y, z), low='white', top='white', seams=[]); m.mesh('ventral_fin_' + n, F, origin=U(s * 23, 26, 140))

# ---------------------------------------------------------------- подвеска
def octs(c, L): return [[(c[0] + r * math.cos(math.tau * (i + .5) / 8), c[1] + r * math.sin(math.tau * (i + .5) / 8), z) for i in range(8)] for z, r in L]
def body(F, c, L, mat, caps=(None, None), bands=()):
    """Гранёное тело: верх светлый, бок основа, низ тёмный, пояски в пиксель."""
    R = octs(c, L)
    for A, B in zip(R, R[1:]):
        for i in range(8): j = (i + 1) % 8; o = np.mean([A[i], A[j], B[j], B[i]], 0) - (*c, 0); o[2] = 0; l = o[1] / np.linalg.norm(o); F.append(f([A[i], A[j], B[j], B[i]], tuple(o), mat, lambda p, l=l: (p.fill('h1' if l > .8 else 'a' if l > -.2 else 's1' if l > -.8 else 's2'), [tone_at(p, line_at(where(p)[2], z), 's2' if l < 0 else 's1') for z in bands]), bevel=False))
    for P, q, z in ((R[0], caps[0], -1), (R[-1], caps[1], 1)): q and F.append(f(P, (0, 0, z), q, lambda p: (p.fill('a'), p.edge()), bevel=False))
def fins(B, c, z0, z1, r, R, mat, sweep=2, x=True):
    for a, b in ((1, 1), (-1, 1), (1, -1), (-1, -1)): k = .7071; P = [(c[0] + a * r * .6, c[1] + b * r * .6, z0), (c[0] + a * R * k, c[1] + b * R * k, z0 + sweep), (c[0] + a * R * k, c[1] + b * R * k, z1), (c[0] + a * r * .6, c[1] + b * r * .6, z1)]; B.add(slab(P, (b, -a, 0), .4, mat, lambda p: (p.fill('a'), p.edge()), lambda p: (p.fill('b'), p.edge())))
def pylon(m, nm, o, top, bot, z0, z1, w=1.1):
    B = Bag(); P = [(z0, top), (z1, top), (z1 - 3, bot), (z0 + 5, bot)]
    for g in SX: B.add(sheet(P, side(o[0] + g * w), (g, 0, 0), bolts=[(z0 + 9, bot + 2), (z1 - 7, bot + 2)]))
    B.add(band([(o[0] + w, y, z) for z, y in P], [(o[0] - w, y, z) for z, y in P], O)); B.box((o[0] - .8, bot - .8, z0 + 7), (o[0] + .8, bot + .2, z1 - 5), 'iron'); B.put(m, nm, o)
def tank(m, s, n):
    """Подвесной бак ПТБ-3000 под неподвижной частью крыла."""
    X = s * 2.42 * 16; top = U(0, 57.1, 0)[1]; o = (X, top, 32)
    with m.group(f'pylon_{n}1', o):
        pylon(m, f'pylon_{n}1', o, top + .1, top - 5.6, 16.5, 50, 1.2); r = 6.8; c = (X, top - 5.9 - r * .92)
        with m.group('tank_' + n, (c[0], c[1], 9)): F = []; body(F, c, [(-46, .8), (-38, 3.2), (-24, 5.8), (-8, r), (24, r), (42, 5.6), (56, 2.6), (64, .9)], 'white', ('white', 'white'), (-8, 8, 24, 42)); B = Bag().add(F); fins(B, c, 46, 62, 3.6, 10, 'white', 7); B.put(m, 'tank_' + n, (c[0], c[1], 9))
def bomb(m, nm, c, zc, big=True):
    B = Bag(); F = []; r = 2.8 if big else 2.6; L = 25 if big else 17
    if big: body(F, c, [(zc - L, 1.5), (zc - L + 4, 2.1), (zc - L + 9, 2.1), (zc - L + 13, r), (zc + L - 9, r), (zc + L, 1.7)], 'bomb', ('glass', 'iron'), (zc - L + 13, zc - 2, zc + L - 9)); fins(B, c, zc - L + 5, zc - L + 10, 1.8, 5.2, 'bomb', 3); fins(B, c, zc + L - 12, zc + L - 1, 2.4, 7.4, 'bomb', 5)
    else: body(F, c, [(zc - L, 1), (zc - L + 6, r), (zc + L - 11, r), (zc + L, 1.2)], 'bomb', ('iron', 'iron'), (zc - 4, zc + 3)); fins(B, c, zc + L - 9, zc + L, 1.6, 4.4, 'bomb', 3)
    B.add(F); B.put(m, nm, (c[0], c[1], zc))
def bomb_station(m, s, n, i, p, kind):
    top = p[1] - 1.3; o = (p[0], top, p[2])
    with m.group(f'pylon_{n}{i}', o):
        pylon(m, f'pylon_{n}{i}', o, top + .9, top - 3.6, p[2] - 13, p[2] + 13); c = (p[0], top - 4.4 - 2.7)
        with m.group(f'missile_{n}{i}', (c[0], c[1], p[2])): bomb(m, f'missile_{n}{i}', c, p[2])
def belly_bombs(m):
    y = 1.57 * 16
    for k, z in enumerate((-2.55, 3.95)):
        z = z * 16; o = (0, y, z)
        with m.group(f'pylon_c{k + 1}', o):
            pylon(m, f'pylon_c{k + 1}', o, y + .2, y - 2.6, z - 11, z + 11); c = (0, y - 3.4 - 2.5)
            with m.group(f'missile_c{k + 1}', (0, c[1], z)): bomb(m, f'missile_c{k + 1}', c, z, False)
