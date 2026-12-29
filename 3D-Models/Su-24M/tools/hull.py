"""Фюзеляж, воздухозаборники, центроплан, гаргрот, хвост с соплами, фонарь и мелкие детали."""
from geo import *
NOSE_ = st([(-205, [(.8, 40.6), (1.6, 40), (1.6, 38.8), (.8, 38.2)]), (-190, [(3.4, 46), (6.4, 43), (6.4, 36.8), (3.4, 33.8)]), (-170, [(6, 52), (11.6, 47), (11.6, 35), (6, 30)]), (-150, [(8, 56), (15.2, 50), (15.2, 34), (8, 27.8)]), (-136, [(10, 58), (16.8, 52), (16.8, 34), (10, 27.3)])])
FORE = st([(-136, [(10, 58), (16.8, 52), (16.8, 34), (10, 27.3)]), (-126, [(15.6, 58.8), (17.6, 53), (17.2, 34), (10, 27.3)]), (-122, [(16.9, 59), (17.6, 53), (17.2, 34), (10, 27.3)]), (-84, [(16.9, 59), (17.6, 53), (17.2, 34), (10, 27.3)]), (-34, [(15.4, 60), (17.2, 54), (17.2, 34), (10, 27.3)])])
MID = st([(-34, [(26, 60.5), (28.7, 58), (28.7, 32.5), (26, 29.5), (10, 27.3)]), (-18, [(25, 63), (28.7, 60.5), (28.7, 32.5), (25.6, 28), (17, 28)]), (0, [(25, 64), (28.7, 60.5), (28.7, 32.5), (25.6, 28), (17, 28)]), (110, [(25, 64), (28.7, 60.5), (28.7, 32.5), (25.6, 28), (17, 28)]), (182, [(25, 64), (28.7, 60), (28.7, 35), (25, 30.5), (17, 30.5)])])
TAIL = st([(182, [(14, 64), (25, 64), (28.7, 60), (28.7, 35), (25, 30.5), (14, 30.5)]), (198, [(13.4, 63.2), (23.8, 62.2), (28.2, 57), (28.2, 40), (23, 33.4), (13, 32.2)]), (221, [(7.2, 61.6), (17.7, 61.6), (25.0, 54.3), (25.0, 43.7), (17.7, 36.4), (7.2, 36.4)])])
SPINE = st([(-84, [(8.2, 73.2), (14.9, 66.8), (16.6, 59)]), (-61, [(8.8, 74), (15, 67), (16.6, 58.5)]), (-35, [(8.5, 73.6), (13.5, 67.5), (16.5, 60)]), (0, [(7.5, 72.4), (11, 68.5), (15, 63.5)]), (60, [(6, 71), (9, 68), (13, 63.7)]), (113, [(5, 70.2), (7.5, 67.4), (11, 63.7)]), (190, [(4, 69.7), (6, 67), (9, 62)]), (218, [(3.5, 69), (5.5, 66), (7, 60.8)])])
EX, EY = 12.4, 49.                                                                          # ось двигателя, px
def octp(x, y, r, z, n=8): return [U(x + r * math.cos(math.tau * (i + .5) / n), y + r * math.sin(math.tau * (i + .5) / n), z) for i in range(n)]
belly = lambda y: O if y > -.35 else 'low'
def cap(F, T, o, mat, tone='a', mir=True): h, z = T[1], T[0]; P = [V(x, y, z) for x, y in h] + [V(-x, y, z) for x, y in h[::-1]]; F.append(f(P, (0, 0, o), mat, lambda p: (p.fill(tone), p.edge()), bevel=False))
def bay(F, R, y0, y1):
    """Ниша шасси: стенки с рёбрами и дно темнее."""
    x0, z0, x1, z1 = R[0][0], R[0][1], R[2][0], R[2][1]
    def w(p): p.fill('s1'); Y = where(p)[1]; tone_at(p, Y > y0 + (y1 - y0) * .55, 's2'); [p.rect(i, 0, 1, p.h, 'h2') for i in range(3, p.w - 1, 7)]
    for q, o in (([(x0, z0), (x0, z1)], (1, 0, 0)), ([(x1, z0), (x1, z1)], (-1, 0, 0)), ([(x0, z0), (x1, z0)], (0, 0, 1)), ([(x0, z1), (x1, z1)], (0, 0, -1))): F.append(f([(q[0][0], y0, q[0][1]), (q[1][0], y0, q[1][1]), (q[1][0], y1, q[1][1]), (q[0][0], y1, q[0][1])], o, 'low', w, bevel=False))
    F.append(f([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, -1, 0), 'low', lambda p: (p.fill('s2'), [p.rect(0, j, p.w, 1, 'd') for j in range(3, p.h, 7)]), bevel=False))

def fuselage(m):
    F = []; hull_loft(F, NOSE_, mat=belly, seams=[U(0, 0, -168)[2]], rows=False); cap(F, NOSE_[0], -1, 'steel')
    hull_loft(F, FORE, mat=belly, skip=lambda k, i: (k in (1, 2) and i == -1) or (k >= 1 and i == 3)); yn = 1.535 * 16; z = lambda q: U(0, 0, q)[2]
    well = rect(-.335 * 16, V(0, 0, -6.87)[2], .335 * 16, V(0, 0, -4.42)[2]); F += sheet(rect(-8, z(-126), 8, z(-34)), flat(yn), (0, -1, 0), H=[well], mat='low', seams=[('z', z(-56))]); bay(F, well, yn, 2.315 * 16); m.mesh('fuselage', F, origin=(0, 32, -90))
    F = []; hull_loft(F, MID, mat=belly, skip=lambda k, i: k in (1, 2) and i in (3, 4)); cap(F, MID[0], -1, O, 's1'); ym = 1.57 * 16; e = 25.6 / 20 * 16; z0, z1 = z(-18), z(110); W = []
    for s in SX: a, b = sorted((s * .392 * 16, s * 1.208 * 16)); W.append(rect(a, V(0, 0, -.44)[2], b, V(0, 0, 2.42)[2]))
    F += sheet(rect(-e, z0, e, z1), flat(ym), (0, -1, 0), H=W, mat='low', seams=[('z', z(66)), ('z', z(94))]); [bay(F, w, ym, 2.66 * 16) for w in W]; m.mesh('centre', F, origin=(0, 40, 20))
    F = []; tube = lambda h: h + [(-x, y) for x, y in h[::-1]]; tube_loft(F, [(s, tube(h)) for s, h in TAIL], mat=belly); h = TAIL[-1][1]; o8 = lambda s: [tuple(q[:2]) for q in octp(s * EX, EY, 12.1, 0)]; F += sheet([(x * 16, y * 16) for x, y in h] + [(-x * 16, y * 16) for x, y in h[::-1]], wall(TAIL[-1][0] * 16), (0, 0, 1), H=[o8(-1), o8(1)], mat='iron', tone='s2', rim=False, hrim=False); m.mesh('tail_body', F, origin=(0, 40, 140))
    F = []; hull_loft(F, SPINE, closed=False); [patch4(F, [V(-a[0], a[1], s0), V(a[0], a[1], s0), V(b[0], b[1], s1), V(-b[0], b[1], s1)], (0, 1, 0)) for (s0, h0), (s1, h1) in zip(SPINE, SPINE[1:]) for a, b in ((h0[0], h1[0]),)]; cap(F, SPINE[0], -1, 'trim', 's1'); cap(F, SPINE[-1], 1, O, 's1'); [patch4(F, [V(x0, y0 + .012, s0) for x0, y0, s0 in Q], (g * w_, 1 - w_ * .5, 0), 'cover', deco=lambda p: (p.fill('a'), p.edge())) for g in SX for w_, Q in ((0, [(0, 3.837, mz(-83.6)), (g * .41, 3.837, mz(-83.6)), (g * .415, 3.85, mz(-74)), (0, 3.85, mz(-74))]),)]; m.mesh('spine', F, origin=(0, 58, 0))

def intakes(m):
    o = [(18, 60.5), (18, 29.5), (26, 29.5), (28.7, 32.5), (28.7, 58), (26, 60.5)]; i_ = [(19, 59.3), (19, 30.7), (25.4, 30.7), (27.6, 33), (27.6, 57.4), (25.4, 59.3)]; zf = lambda x, y: -57 + (x - 18) * 1.2 + (60.5 - y) * .06
    for s, n in ((-1, 'l'), (1, 'r')):
        F = []; T = lambda h, z: [U(s * x, y, z(x, y) if callable(z) else z) for x, y in h]; A, B, C, D = T(o, zf), T(o, -34), T(i_, zf), T(i_, -35)
        for k in range(6):
            j = (k + 1) % 6; w = np.mean([A[k], A[j]], 0) - np.mean(B, 0); w[2] = 0; hi = (A[k], B[k]) if A[k][1] >= A[j][1] else (A[j], B[j]); patch4(F, [A[k], A[j], B[j], B[k]], w, 'low' if w[1] < -9 else O, edges=[(*hi, 'h1')], seams=[]); patch4(F, [C[k], C[j], D[j], D[k]], -w, 'iron', deco=lambda p: (p.fill('a'), (lambda Z, Y: ([tone_at(p, Z > z, t) for z, t in ((-58, 'b'), (-53, 's1'), (-48, 's2'), (-43, 'd'))], tone_at(p, (np.mod(np.floor(Y), 4) == 0) & (Z < -46), 'h1')))(where(p)[2], where(p)[1]))); F.append(f([A[k], A[j], C[j], C[k]], (0, 0, -1), 'steel', lambda p: p.fill('s1'), bevel=False))
        F.append(f(D, (0, 0, -1), 'iron', lambda p: (p.fill('d'), [p.rect(i, 0, 1, p.h, 's2') for i in range(1, p.w, 3)]), bevel=False)); m.mesh('intake_' + n, F, origin=U(s * 23, 45, -50))
        B_ = Bag(); xs = sorted((U(s * 16.6, 0, 0)[0], U(s * 18.05, 0, 0)[0])); a, b = U(0, 33, -55), U(0, 60, -34.5); g = lambda p: [p.px(i, j, 'd') for i in range(1, p.w - 1, 2) for j in range(2, p.h - 2, 2)]; B_.box((xs[0], a[1], a[2]), (xs[1], b[1], b[2]), 'steel', dict(e=g, w=g, n=lambda p: p.fill('h1')), hide='s'); B_.put(m, 'intake_plate_' + n, a)

def glove(m):
    """Неподвижная часть крыла. Наружная кромка скошена сверху и снизу, крыло выходит из неё без ступеньки."""
    T = [(26, 63.7, -6), (32, 63.5, 11), (48.6, 62.7, 54), (48.6, 62.5, 97), (26, 63.6, 113)]; B = [(26, 57.2, -6), (32, 57.2, 11), (48.6, 57.0, 54), (48.6, 57.2, 97), (26, 57.2, 113)]; E = [(52.2, 61.0, 55), (52.2, 60.8, 96.5)]; G = [(52.2, 58.0, 55), (52.2, 58.2, 96.5)]; L = [(26, 60.4, -22), (52.6, 59.5, 49.4)]
    for s, n in ((-1, 'l'), (1, 'r')):
        q = lambda P: [U(s * x, y, z) for x, y, z in P]; F = []; up, dn, ou = (0, 1, 0), (0, -1, 0), (s, 0, 0); e = lambda P, o, mat, **k: patch4(F, q(P), o, mat, **k)
        e([T[0], T[4], T[1]], up, O); e([T[1], T[4], T[3], T[2]], up, O); e([B[0], B[1], B[4]], dn, 'low'); e([B[1], B[2], B[3], B[4]], dn, 'low'); W = dict(seams=[], rows=False); K = dict(deco=lambda p: p.fill('b')); N = dict(deco=lambda p: p.fill('s1'))
        e([L[0], T[0], T[1]], (s * .5, 1, -1), 'white', **W); e([L[0], T[1], T[2], L[1]], (s * .5, 1, -1), 'white', **W); e([L[0], B[1], B[0]], (s * .5, -1, -1), 'white', **W); e([L[0], L[1], B[2], B[1]], (s * .5, -1, -1), 'white', **W)
        e([L[1], T[2], E[0]], (s * .5, 1, -.5), 'white', **W); e([L[1], G[0], B[2]], (s * .5, -1, -.5), 'white', **W); e([L[1], E[0], G[0]], ou, 'white', **W)
        e([T[2], E[0], E[1], T[3]], (s, 1.5, 0), O, **K); e([B[2], G[0], G[1], B[3]], (s, -1.5, 0), 'low', **K); e([E[0], E[1], G[1], G[0]], ou, O, **N)
        R = [(26, 61.4, 119), (49, 60.4, 101.5)]; Q = [(26, 59.4, 119), (49, 58.8, 101.5)]                    # задняя кромка сходит на нет
        e([T[4], T[3], R[1], R[0]], (0, 1, .4), O, **W); e([B[4], B[3], Q[1], Q[0]], (0, -1, .4), 'low', **W); e([R[0], R[1], Q[1], Q[0]], (0, 0, 1), O, **N); e([T[3], E[1], R[1]], (s, 1, .6), O, **K); e([B[3], G[1], Q[1]], (s, -1, .6), 'low', **K); e([E[1], G[1], Q[1], R[1]], (s, 0, 1), O, **N)
        m.mesh('wing_glove_' + n, F, origin=U(s * 38, 60, 50))

def bell(F, C, L, n=8):
    """Нутро сопла: гладкая глубокая воронка без лопаток. L — [(глубина z, радиус)], от среза внутрь; низ светлее, вглубь темнее."""
    R = [[(C[0] + r * math.cos(math.tau * (i + .5) / n), C[1] + r * math.sin(math.tau * (i + .5) / n), z) for i in range(n)] for z, r in L]; K_ = ('h1', 'h2', 'a', 'b', 's1', 's2', 'd')
    for k, (A, B) in enumerate(zip(R, R[1:])):
        for i in range(n):
            j = (i + 1) % n; o = np.mean([A[i], A[j], B[j], B[i]], 0) - (*C, 0); o[2] = 0; l = o[1] / np.linalg.norm(o); t = min(6, (1 if l < -.8 else 2 if l < -.3 else 3 if l < .5 else 4) + k * 2)
            F.append(f([A[i], A[j], B[j], B[i]], tuple(-o), 'soot', lambda p, t=t: p.fill(K_[t]), bevel=False))
    F.append(f(R[-1], (0, 0, 1), 'soot', lambda p: p.fill('0a0b0c'), bevel=False))
def ring_(F, A, B, mat, tone=None, deco=None, inward=False, out=None):
    c = np.mean(A + B, 0)
    for i in range(len(A)):
        j = (i + 1) % len(A); o = np.mean([A[i], A[j], B[j], B[i]], 0) - c; o[2] = 0; o = -o if inward else o; l = o[1] / max(1e-6, np.linalg.norm(o)); K_ = ('h1', 'h2', 'a', 'b', 's1', 's2'); t = tone and K_[max(0, min(5, K_.index(tone) - (l > .5) + (l < -.5)))]
        F.append(f([A[i], A[j], B[j], B[i]], tuple(o) if out is None else out, mat, (lambda p, d=deco, l=l: (d(p), shade(p, 1.1 if l > .5 else .86 if l < -.5 else 1))) if deco else (lambda p, t=t: p.fill(t)), bevel=False, **(dict(v_axis=(0, 0, 1)) if out is None else {})))
def nozzles(m):
    for s, n in ((-1, 'l'), (1, 'r')):
        P0 = U(s * EX, EY, 220)
        with m.group('nozzle_' + n, P0):
            F = []; R_ = [octp(s * EX, EY, r, z) for r, z in ((12.5, 220.4), (12.4, 228.6), (12.0, 230), (11.2, 230))]
            wall_ = lambda p: (p.fill('a'), [p.rect(i, 0, 1, p.h, 's2') for i in range(0, p.w, 4)], [p.rect(i, 0, 1, p.h, 'h1') for i in range(1, p.w, 4)], p.rect(0, p.h - 2, p.w, 1, 's2'))
            ring_(F, R_[0], R_[1], 'hot', None, wall_); ring_(F, R_[1], R_[2], 'hot', 'h2'); ring_(F, R_[2], R_[3], 'hot', 'h1', out=(0, 0, 1))
            c = U(s * EX, EY, 0); bell(F, c[:2], [(U(0, 0, z)[2], r * .8) for z, r in ((230, 11.2), (219, 10.2), (208, 9.2), (196, 7.4))])
            m.mesh('nozzle_' + n, F, origin=P0)

# ---------------------------------------------------------------- фонарь: козырёк из двух стёкол и две створки вверх-назад
BOW, REAR = [(16.4, 59.0), (14.7, 66.2), (8.0, 72.4)], [(16.5, 59.0), (14.8, 66.7), (8.1, 73.1)]
W0, W1, W2 = (0, 58.9, -131), (6.5, 58.4, -131), (14.5, 58.9, -119)
def canopy(m):
    F = []; q = lambda p, s: U(s * p[0], p[1], p[2]); a = [(*p, -105) for p in BOW]; top = (0, 72.4, -105); k = 1.0
    for s in SX:
        gpane(F, [q(W0, s), q(W1, s), q(a[2], s), q(top, s)], (0, 1, -1), (k, None, 1.2, .9), glint=False, over=0) if planar(q(W0, s), q(W1, s), q(a[2], s), q(top, s)) else [gpane(F, [q(W0, s), q(W1, s), q(a[2], s)], (0, 1, -1), (k, None, None), glint=False), gpane(F, [q(W0, s), q(a[2], s), q(top, s)], (0, 1, -1), (None, 1.2, .9), glint=False, over=0)]
        gpane(F, [q(W1, s), q(W2, s), q(a[2], s)], (s, 1, -.8), (k, None, None), glint=False); gpane(F, [q(W2, s), q(a[1], s), q(a[2], s)], (s, .7, -.6), (None, 1.2, None), glint=False); gpane(F, [q(W2, s), q(a[0], s), q(a[1], s)], (s, .2, -.2), (k, 1.2, None), glint=False)
        I = [(9.8, 58.65, -126), (12.5, 58.78, -122), (14.5, 58.9, -119), (16.4, 59, -105), (16.5, 59, -84)]; J = [(15.6, 58.8, -126), (16.9, 59, -122), (16.9, 59, -119), (16.9, 59, -105), (16.9, 59, -84)]; [patch4(F, [q(I[i], s), q(J[i], s), q(J[i + 1], s), q(I[i + 1], s)], (0, 1, 0), O, seams=[], rows=False) for i in range(4)]
    m.mesh('windscreen', F, origin=U(0, 66, -115))
    for s, n in ((-1, 'l'), (1, 'r')):
        P0 = tuple(U3(HOOD) + (s * 3.2, 0, 0))
        with m.group('canopy_' + n, P0):
            F = []; a = [(*p, -104.8) for p in BOW]; b = [(*p, -86.5) for p in REAR]; e = .03; t0, t1 = (e, 72.4, -104.8), (e, 73.1, -86.5)
            gpane(F, [q(a[0], s), q(b[0], s), q(b[1], s), q(a[1], s)], (s, .2, 0), (1, 1.1, 0, 1.1)); gpane(F, [q(a[1], s), q(b[1], s), q(b[2], s), q(a[2], s)], (s, 1, 0), (0, 1.1, 0, 1.1)); gpane(F, [q(a[2], s), q(b[2], s), q(t1, s), q(t0, s)], (0, 1, 0), (0, 1.1, 1.1, 1.1), glint=False, over=0); m.mesh('canopy_' + n, F, origin=P0)
    F = []; h0, h1 = [(0, 73.1), (8.1, 73.1), (14.8, 66.7), (16.5, 59)], SPINE[0][1]; A = [(0, 73.1, -86.4)] + [(*p, -86.4) for p in REAR[::-1]]; B = [(0, 73.2, -84), (8.2, 73.2, -84), (14.9, 66.8, -84), (16.6, 59, -84)]      # задняя дуга за створками
    for s in SX: [patch4(F, [q(A[i], s), q(A[i + 1], s), q(B[i + 1], s), q(B[i], s)], ((0, 1, 0), (s, 1, 0), (s, .2, 0))[i], 'cover', seams=[], rows=False) for i in range(3)]
    P = [q(p, 1) for p in A] + [q(p, -1) for p in A[:0:-1]]; F.append(f(P, (0, 0, -1), 'trim', lambda p: (p.fill('a'), p.edge()), bevel=False)); m.mesh('rear_arch', F, origin=U(0, 66, -85))
def planar(a, b, c, d): n = np.cross(U3(b) - a, U3(c) - a); return abs((U3(d) - a) @ n / np.linalg.norm(n)) < .1

def details(m):
    B = Bag(); u = U; bx = lambda a, b, mat, d=None, **k: B.box(tuple(min(p, q) for p, q in zip(u(*a), u(*b))), tuple(max(p, q) for p, q in zip(u(*a), u(*b))), mat, d, **k)
    bx((-1.1, 38.3, -211), (1.1, 40.5, -203.5), 'iron', hide='s'); bx((-.7, 38.7, -222), (.7, 40.1, -211), 'iron', hide='s'); bx((-.35, 39.1, -246), (.35, 39.8, -222), 'iron', hide='s'); bx((-2.4, 39.2, -218), (2.4, 39.6, -216), 'iron')
    bx((-1.3, 57.6, -147), (1.3, 60.2, -134), 'white', dict(u=lambda p: p.edge())); bx((-1, 58, -151), (1, 59.8, -147), 'iron'); bx((-.5, 58.4, -152.5), (.5, 59.4, -151), 'iron'); bx((3.6, 57.4, -146), (4, 60, -143), 'steel')         # заправочная штанга и антенна
    bx((-4, 25.0, -137), (0, 27.8, -120), 'white', dict(n=lambda p: p.fill('d'))); bx((-3.4, 25.4, -137.4), (-.6, 27.4, -137), 'glass', dict(n=pane), hide='s')                                                                  # окно «Кайры»
    for s in SX: bx((s * 17, 50.6, -122), (s * 21.6, 51.2, -118.6), O, dict(u=lambda p: p.edge())); bx((s * 21.2, 50.7, -130), (s * 21.7, 51.1, -120), 'steel'); bx((s * 17, 46, -139), (s * 18.6, 46.4, -138), 'steel')
    bx((9, 24, -56), (14, 28, -24), 'low', dict(n=lambda p: (p.fill('a'), p.rect(1, 1, p.w - 2, p.h - 2, 'd')))); bx((10, 25, -64), (13, 27, -56), 'iron', {k: (lambda p: [p.px(i, 0, 'd') for i in range(1, p.w, 2)]) for k in 'ewd'}); bx((-14, 24.6, -56), (-9, 28, -24), 'low')      # пушка ГШ-6-23 и отсек камеры
    bx((-.35, 73, -55), (.35, 80, -52.6), 'steel', rot=(-16, 0, 0), o=u(0, 73, -54)); bx((-3, 79.6, -54.6), (3, 80.2, -53), 'steel'); bx((-2.2, 71, -28), (2.2, 73.4, -23.6), 'iron', dict(u=lambda p: p.edge())); bx((-4.4, 73.75, -52), (4.4, 74.15, -42), 'white', dict(u=lambda p: p.fill('h1'))); bx((-.8, 71.6, -4), (.8, 73.6, -2), 'red', dict.fromkeys('unsew', lambda p: lens(p, 'stop')), hide='d')
    B.put(m, 'nose_detail', (0, 32, -100)); F = []; sym = lambda h: h + [(-x, y) for x, y in h[::-1]]; T = lambda L: [(mz(z), [(x / 20, y / 20 + .17) for x, y in sym(h)]) for z, h in L]
    tube_loft(F, T([(40, [(1.8, 74.4), (3.2, 74), (3.2, 70)]), (47, [(2, 75), (3.4, 73.4), (3.4, 69)]), (63, [(1.6, 73.8), (2.8, 72.4), (2.8, 68)]), (74, [(.4, 70.9), (.8, 70.6), (1, 68)])]), mat='white', cap0='iron', seams=[], rows=False)               # заборник на гаргроте
    for s in SX:
        R = [[U(s * 20.5 + a, 63.6 + b, z) for a, b in ((-w, 0), (-w * .6, h), (w * .6, h), (w, 0))] for z, w, h in ((80, 1.2, 2.2), (86, 2.2, 3.4), (110, 2.0, 2.8), (122, .5, .9))]
        for a, b in zip(R, R[1:]): [patch4(F, [a[i], a[i + 1], b[i + 1], b[i]], ((-1, .6, 0), (0, 1, 0), (1, .6, 0))[i], O, edges=[(a[1], b[1], 'h1')] if i == 1 else [], seams=[], rows=False) for i in range(3)]
        F.append(f(R[0], (0, 0, -1), 'iron', lambda p: p.fill('d'), bevel=False)); F.append(f([U(s * 28.85, 46, 140), U(s * 28.85, 46, 156), U(s * 28.85, 51.5, 156), U(s * 28.85, 51.5, 140)], (s, 0, 0), O, lambda p: (p.fill('s1'), [p.rect(0, j, p.w, 1, 'd') for j in range(1, p.h, 2)]), bevel=False))
    octs = lambda y, L: [(mz(z), [(r / 20 * math.cos(math.tau * (i + .5) / 8), y / 20 + .17 + r / 20 * math.sin(math.tau * (i + .5) / 8)) for i in range(8)]) for z, r in L]
    tube_loft(F, octs(70.6, [(170, 2.8), (190, 5.8), (229, 6.1)]), seams=[U(0, 0, 208)[2]], rows=False); tube_loft(F, octs(70.6, [(229, 6.1), (234, 5.7), (239, 3.4)]), mat='white', cap1='white', seams=[], rows=False)                           # контейнер парашюта с белым колпаком
    tube_loft(F, octs(37, [(176, 1.6), (192, 4), (208, 4.4), (220, 3), (225, 1.2)]), mat='low', cap1='low', seams=[], rows=False); m.mesh('tail_detail', F, origin=U(0, 66, 100))
    for s, n in ((-1, 'l'), (1, 'r')):                                                      # тормозные щитки под заборниками
        a, b = sorted((s * .40 * 16, s * 1.10 * 16)); y = 1.57 * 16; z = V(0, 0, 2.62)[2]; P0 = ((a + b) / 2, y - .3, z); sk = lambda p: (p.fill('a'), p.edge(), corners(p, 1), [p.px(i, 1, 's1') for i in range(4, p.w - 2, 6)])
        with m.group('airbrake_' + n, P0): B = Bag(); B.box((a, y - .5, z), (b, y - .05, z + 14), 'low', dict(d=sk, u=lambda p: (p.fill('s1'), p.edge()))); B.put(m, 'airbrake_' + n, P0)
