"""Фюзеляж со скулой и плоским брюхом, косые заборники, плоские сопла, цельный фонарь, отсеки вооружения."""
from geo import *
from glazing import *
from gear import bays
rc = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
def octo(x, y, r, s, n=8): return [V(x + r * math.cos(math.tau * (i + .5) / n), y + r * math.sin(math.tau * (i + .5) / n), s) for i in range(n)]
belly = lambda y: O if y > -.3 else 'low'
FORE = [(-.08, [(.015, 1.97), (.02, 1.965), (.025, 1.96), (.03, 1.955), (.03, 1.95), (.025, 1.94), (.02, 1.93), (.01, 1.925)]), (.55, [(.10, 2.20), (.21, 2.14), (.29, 2.04), (.335, 1.975), (.335, 1.95), (.27, 1.84), (.19, 1.72), (.08, 1.64)]),
        (1.45, [(.17, 2.42), (.35, 2.32), (.50, 2.16), (.58, 2.03), (.58, 2.0), (.47, 1.80), (.34, 1.58), (.16, 1.49)]), (2.20, [(.20, 2.53), (.40, 2.42), (.58, 2.22), (.69, 2.05), (.69, 2.02), (.57, 1.76), (.41, 1.48), (.20, 1.41)]),
        (2.60, [(.33, 2.55), (.47, 2.44), (.62, 2.24), (.73, 2.07), (.73, 2.035), (.59, 1.74), (.43, 1.42), (.21, 1.35)]), (3.20, [(.43, 2.60), (.54, 2.49), (.66, 2.28), (.785, 2.085), (.785, 2.045), (.63, 1.73), (.45, 1.36), (.222, 1.26)]),
        (3.95, [(.46, 2.69), (.575, 2.53), (.70, 2.31), (.835, 2.10), (.835, 2.055), (.68, 1.72), (.46, 1.29), (.225, 1.10)]), (4.80, [(.46, 2.80), (.60, 2.59), (.75, 2.34), (.88, 2.12), (.88, 2.07), (.70, 1.72), (.45, 1.28), (.225, 1.10)]),
        (5.30, [(.41, 2.85), (.64, 2.61), (.94, 2.37), (1.40, 2.17), (1.40, 2.115), (.84, 2.05), (.47, 1.33), (.225, 1.10)]), (5.60, [(.34, 2.90), (.66, 2.655), (1.05, 2.39), (1.75, 2.165), (1.75, 2.11), (.84, 2.05), (.50, 1.30), (.225, 1.10)])]
NECK = [(5.60, [(.17, 3.12), (.66, 2.655), (1.05, 2.39), (1.75, 2.165), (1.75, 2.11), (.84, 2.05), (.50, 1.30), (.225, 1.10)]), (6.0, [(.22, 3.06), (.62, 2.77), (1.14, 2.41), (1.91, 2.17), (1.91, 2.11), (.84, 2.05), (.50, 1.235), (.225, 1.10)]), (6.87, [(.26, 2.92), (.66, 2.74), (1.25, 2.43), (1.99, 2.195), (1.99, 2.13), (.84, 2.05), (.50, 1.103), (.225, 1.10)])]
A_ = [(1.94, 2.08), (1.20, 1.10)]
BODY = [(6.87, [(.26, 2.92), (.66, 2.74), (1.25, 2.43), (1.99, 2.195), (1.99, 2.13), *A_]), (8.50, [(.28, 2.80), (.72, 2.70), (1.36, 2.45), (2.14, 2.235), (2.14, 2.155), *A_]), (11.42, [(.26, 2.74), (.74, 2.66), (1.36, 2.43), (2.07, 2.24), (2.07, 2.14), *A_]), (13.62, [(.24, 2.67), (.69, 2.605), (1.31, 2.41), (1.97, 2.21), (1.97, 2.10), *A_]),
        (14.35, [(.22, 2.64), (.66, 2.58), (1.28, 2.40), (1.93, 2.20), (1.93, 2.08), (1.90, 2.06), (1.24, 1.34)]), (15.87, [(.17, 2.40), (.22, 2.39), (1.26, 2.36), (1.31, 2.20), (1.31, 2.05), (1.30, 2.03), (1.27, 1.60)])]
def cap(F, T, o, mat, tone='a'): h, s = T[1], T[0]; F.append(f([V(x, y, s) for x, y in h] + [V(-x, y, s) for x, y in h[::-1]], (0, 0, o), mat, lambda p: (p.fill(tone), p.edge()), bevel=False))
def bay(F, R, y0, y1):
    """Ниша шасси: стенки с рёбрами и дно темнее."""
    x0, z0, x1, z1 = R[0][0], R[0][1], R[2][0], R[2][1]
    def w(p): p.fill('s1'); Y = where(p)[1]; tone_at(p, Y > y0 + (y1 - y0) * .55, 's2'); [p.rect(i, 0, 1, p.h, 'b') for i in range(3, p.w - 1, 7)]
    for q, o in (([(x0, z0), (x0, z1)], (1, 0, 0)), ([(x1, z0), (x1, z1)], (-1, 0, 0)), ([(x0, z0), (x1, z0)], (0, 0, 1)), ([(x0, z1), (x1, z1)], (0, 0, -1))): F.append(f([(q[0][0], y0, q[0][1]), (q[1][0], y0, q[1][1]), (q[1][0], y1, q[1][1]), (q[0][0], y1, q[0][1])], o, 'well', w, bevel=False))
    F.append(f([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, -1, 0), 'well', lambda p: (p.fill('s2'), [p.rect(0, j, p.w, 1, 'd') for j in range(3, p.h, 7)]), bevel=False))
def fuselage(m):
    F = []; hull_loft(F, FORE, mat=belly, mats=lambda k, i: 'nose' if k < 2 else None, skip=lambda k, i: (k >= 3 and i == -1) or (k in (6, 7, 8) and i == 7)); cap(F, FORE[0], -1, 'nose'); w = rect(-.222 * 16, zs(3.98), .222 * 16, zs(5.86)); F += sheet(rect(-.225 * 16, zs(3.95), .225 * 16, zs(6.0)), flat(Yg(1.10)), (0, -1, 0), H=[w], mat='low', rim=False); bay(F, w, Yg(1.10), Yg(1.94)); m.mesh('forebody', F, origin=V(0, 2, 3))
    F = []; hull_loft(F, NECK, mat=belly, skip=lambda k, i: k == 0 and i == 7); cap(F, (5.60, [(.17, 3.12), (.35, 2.949), (.35, 2.40)]), -1, 'trim', 's1'); [F.append(f([V(s * x, y, 5.60) for x, y in ((.35, 2.949), (.66, 2.655), (.35, 2.80))], (0, 0, -1), O, lambda p: p.fill('b'), bevel=False)) for s in SX]; F.append(f([V(x, y, 6.87) for x, y in ((-1.20, 1.10), (1.20, 1.10), (1.94, 2.08), (1.99, 2.13), (-1.99, 2.13), (-1.94, 2.08))], (0, 0, -1), 'glare', lambda p: p.fill('a'), bevel=False))
    hull_loft(F, BODY, mat=belly, skip=lambda k, i: (k in (0, 1) and i == 6) or (k == 2 and i == 5)); cap(F, BODY[-1], 1, O, 's1'); H = [rect(min(s * .05, s * .87) * 16, zs(7.67), max(s * .05, s * .87) * 16, zs(11.35)) for s in SX]
    F += sheet(rect(-1.20 * 16, zs(6.87), 1.20 * 16, zs(11.42)), flat(Yg(1.10)), (0, -1, 0), H=H, mat='low', rim=False, hrim=False); [bay(F, h, Yg(1.10), Yg(2.0)) for h in H]
    for s in SX:                                                                              # скошенный борт с нишей основной стойки
        t3 = lambda u, z: SL(u, 0, z, s); F += sheet([(0, 11.42), (LS, 11.42), (LS, 13.62), (0, 13.62)], t3, (s * DV, -DU, 0), H=[[(.004, 11.50), (1.19, 11.50), (1.19, 13.55), (.004, 13.55)]], mat='low', rim=False)
        def w_(p): p.fill('s1'); p.edge(); [p.rect(i, 0, 1, p.h, 'b') for i in range(3, p.w - 1, 7)]
        C = [(.004, 0), (.004, .50), (.80, .56), (1.19, .41), (1.19, 0)]; c = U3(SL(.60, .28, 12.5, s))
        for (u0, w0), (u1, w1) in zip(C, C[1:]): q = [SL(u0, w0, 11.50, s), SL(u1, w1, 11.50, s), SL(u1, w1, 13.55, s), SL(u0, w0, 13.55, s)]; F.append(f(q, tuple(c - np.mean(q, 0)), 'well', w_, bevel=False))
        for z, o in ((11.50, 1), (13.55, -1)): F.append(f([SL(u, w__, z, s) for u, w__ in C], (0, 0, o), 'well', lambda p: (p.fill('s1'), p.edge()), bevel=False))
    m.mesh('centre_body', F, origin=V(0, 2, 11)); bays(m)
LIP = [(.93, 2.10), (.50, 1.36), (1.10, 1.16), (1.84, 2.07)]; zl = lambda x, y: 4.83 + (x - .87) * .87 + (2.15 - y) * .95; cx, cy = 1.09, 1.67; inn = lambda q: [(x + (cx - x) * q, y + (cy - y) * q) for x, y in LIP]
def intakes(m):
    for s, n in ((-1, 'l'), (1, 'r')):
        T = lambda h, z: [V(s * x, y, z(x, y) if callable(z) else z) for x, y in h]; A, B, C = T(LIP, zl), T([(.93, 2.12), (.50, 1.10), (1.20, 1.10), (1.94, 2.08)], 6.87), T(inn(.10), zl); D, E = T([(.95, 2.0), (.64, 1.34), (1.12, 1.20), (1.64, 1.97)], 6.45), T([(.95, 1.98), (.70, 1.36), (1.10, 1.24), (1.52, 1.94)], 6.80); F = []; c = np.mean(A + B, 0)
        R = [(U3(b) - a) for a, b in zip(A, B)]; K = [tuple(U3(a) + d * (3.2 / np.linalg.norm(d))) for a, d in zip(A, R)]                                     # светлый кант губы — своя полоса граней
        for i in range(4):
            j = (i + 1) % 4; w = np.mean([A[i], A[j], B[j], B[i]], 0) - c; w[2] = 0; i != 3 and [patch4(F, [A[i], A[j], K[j], K[i]], w, 'edge'), patch4(F, [K[i], K[j], B[j], B[i]], w, 'low' if w[1] < 0 or i == 2 else O)]; [F.append(f(t, (0, 0, -1), 'edge', lambda p: p.fill('b'), bevel=False)) for t in ([A[i], A[j], C[j]], [A[i], C[j], C[i]])]
            for (P, Q), t in (((C, D), 'a'), ((D, E), 's2')): v = np.mean(P, 0) - np.mean([P[i], P[j]], 0); v[2] = 0; patch4(F, [P[i], P[j], Q[j], Q[i]], v, 'glare', deco=lambda p, t=t: p.fill(t))
        F.append(f(E, (0, 0, -1), 'glare', lambda p: p.fill('d'), bevel=False)); m.mesh('intake_' + n, F, origin=V(s * 1.2, 1.6, 6))
X0, X1, XM, NY = .205, 1.255, .73, 1.965
def nozzles(m):
    hy = lambda z: float(np.interp(z, (15.87, 16.20, 16.95), (.355, .35, .245)))
    for s, n in ((-1, 'l'), (1, 'r')):
        P0 = V(s * XM, NY, 16.0)
        with m.group('nozzle_' + n, P0):
            F = []; dc = lambda p: (p.fill('a'), [p.rect(i, 0, 1, p.h, 's2') for i in range(1, p.w, 5)], p.edge()); vx = dict(v_axis=(0, 0, 1))
            for t in SX:
                pt = lambda x, z, d=0: V(s * x, NY + t * (hy(z) - d), z); O_ = [(X0, 15.87), (X0, 16.22), (X0, 16.50), (XM, 16.95), (X1, 16.50), (X1, 16.22), (X1, 15.87)]
                for q in (((X0, 15.87), (X1, 15.87), (X1, 16.22), (X0, 16.22)), ((X0, 16.22), (X1, 16.22), (X1, 16.50), (X0, 16.50)), ((X0, 16.50), (X1, 16.50), (XM, 16.95))): F.append(f([pt(*a) for a in q], (0, t, .1 * t), 'hot', dc, bevel=False, **vx)); F.append(f([pt(*a, .05) for a in q], (0, -t, 0), 'soot', lambda p: p.fill('s2'), bevel=False, **vx))
                for a, b in zip(O_, O_[1:]): q = [pt(*a), pt(*b), pt(*b, .05), pt(*a, .05)]; o = U3(np.mean(q, 0)) - pt(XM, 16.2); o[1] = 0; F.append(f(q, tuple(o), 'hot', lambda p: p.fill('h1'), bevel=False))
            for x, o in ((X0, -1), (X1, 1)):
                q = lambda e: [V(s * (x + o * e), y, z) for y, z in ((NY - hy(15.87), 15.87), (NY + hy(15.87), 15.87), (NY + .34, 16.30), (NY + .17, 16.62), (NY - .17, 16.62), (NY - .34, 16.30))]; F.append(f(q(.03), (s * o, 0, 0), 'hot', lambda p: (p.fill('a'), p.edge()), bevel=False)); F.append(f(q(0), (-s * o, 0, 0), 'soot', lambda p: p.fill('s2'), bevel=False)); a, b = q(.03), q(0)
                for i in range(1, 5): F.append(f([a[i], a[i + 1], b[i + 1], b[i]], (0, (1, 1, 0, -1, -1)[i] if i != 3 else -1, 1), 'hot', lambda p: p.fill('h1'), bevel=False))
            F.append(f([V(s * x, y, 15.89) for x, y in ((X0, NY - .354), (X1, NY - .354), (X1, NY + .354), (X0, NY + .354))], (0, 0, 1), 'soot', lambda p: p.fill('0c0c0d'), bevel=False)); m.mesh('nozzle_' + n, F, origin=P0)
    q = lambda *k: rc(*k); F = []; tube_loft(F, [(15.20, q(-.165, .165, 1.72, 2.41)), (16.65, q(-.16, .16, 1.76, 2.28)), (17.25, q(-.11, .11, 1.81, 2.16)), (17.57, q(-.03, .03, 1.93, 2.04))], cap1='steel'); m.mesh('sting', F, origin=V(0, 2, 16.4))
    for s, n in ((-1, 'l'), (1, 'r')):                                                            # балка под стабилизатор, срезана по его задней кромке
        F = []; R = [[V(s * x, y, z) for x, y in rc(1.30, 1.93, a, b)] for z, a, b in ((14.25, 1.95, 2.17), (15.35, 1.90, 2.14))] + [[V(s * 1.30, 2.10, 17.37), V(s * 1.30, 1.93, 17.37), V(s * 1.93, 1.94, 17.93), V(s * 1.93, 2.09, 17.93)]]
        for A, B in zip(R, R[1:]):
            c = np.mean(A + B, 0)
            for i in range(4): j = (i + 1) % 4; w = np.mean([A[i], A[j]], 0) - np.mean(A, 0); w[2] = 0; patch4(F, [A[i], A[j], B[j], B[i]], w, O if w[1] > -.3 else 'low')
        F.append(f(R[-1], (-s * .6, 0, 1), 'edge', lambda p: (p.fill('a'), p.edge()), bevel=False)); m.mesh('boom_' + n, F, origin=V(s * 1.6, 2, 16))
# ---------------------------------------------------------------- фонарь
def bow(F, A, w, up, dn, mat):                                                              # гнутая рама: брусок вдоль ломаной, стыки без щелей
    G = [[tuple(U3(q) + U3(k) * h + U3((0, 0, z))) for h, z in ((up, -w), (up, w), (-dn, w), (-dn, -w))] for q, k in A]
    for a, b, (_, k0), (_, k1) in zip(G, G[1:], A, A[1:]):
        for i, o in ((0, U3(k0) + k1), (1, U3((0, 0, 1))), (2, -(U3(k0) + k1)), (3, U3((0, 0, -1)))): j = (i + 1) % 4; F.extend(f(t, tuple(o), mat, tone=('a', 's1', 'b', 's1')[i], bevel=False) for t in ([a[i], a[j], b[j]], [a[i], b[j], b[i]]))
    for g_, o in ((G[0], -1), (G[-1], 1)): d_ = U3(A[0][0]) - A[1][0] if o < 0 else U3(A[-1][0]) - A[-2][0]; F.append(f(g_, tuple(d_), mat, tone='s1', bevel=False))
SEC = {2.25: (.20, 2.54, 2.60), 2.60: (.33, 2.56, 2.80), 3.20: (.43, 2.61, 3.15), 3.55: (.445, 2.65, 3.32), 4.10: (.46, 2.715, 3.38), 4.80: (.46, 2.805, 3.32), 5.60: (.34, 2.905, 3.13)}
def ring3(s): x, y, yt = SEC[s]; return [V(x, y, s), V(x * .94, y + (yt - y) * .60, s), V(x * .50, yt, s)]
N_ = ((.97, .22, 0), (.80, .60, 0), (.30, .95, 0)); mir = lambda q, s: (q[0] * s, q[1], q[2])
def hoop(F, R, w, up, dn, mat): mx = U3((-1, 1, 1)); H = list(zip(R, N_)); bow(F, [(tuple(U3(q) * mx), tuple(U3(k) * mx)) for q, k in H] + H[::-1], w, up, dn, mat)
def panes(F, A, B, fa, fb, glint=()):
    """Пояс стёкол между дугами A и B. fa, fb — отступ канта от передней и задней дуги, None — рамы там нет."""
    e = lambda *k: tuple((i, d) for i, d in k if d is not None)
    for s in SX:
        window_(F, [mir(q, s) for q in (A[0], B[0], B[1], A[1])], (s, .3, 0), (.8, 0, 0, 0), e((0, .8), (1, fb), (3, fa)), at_=3, glint=False); window_(F, [mir(q, s) for q in (A[1], B[1], B[2], A[2])], (s, 1, 0), (0, 0, 0, 0), e((1, fb), (3, fa)), at_=3, glint='up' in glint, inglint=True)
    window_(F, [mir(A[2], -1), A[2], B[2], mir(B[2], -1)], (0, 1, 0), (0, 0, 0, 0), e((0, fa), (2, fb)), at_=0, glint='top' in glint)
def canopy(m):
    sh = lambda R, d: [(p[0], p[1], p[2] + d) for p in R]
    with m.group('canopy', HOOD):
        F = []; K = [ring3(s) for s in (2.25, 2.60, 3.20, 3.55, 4.10, 4.80, 5.60)]; K[-1] = sh(K[-1], -.6)
        for j, (A, B) in enumerate(zip(K, K[1:])): panes(F, A, B, .5 if j == 0 else None, .6 if j == 5 else None, glint=('up', 'top') if j == 3 else ())
        hoop(F, K[-1], .55, .3, .95, 'frame'); b = Bag(); b.box(V(-.215, 2.50, 2.205), V(.215, 2.61, 2.275), 'frame', hide='d'); F += b.F; m.mesh('canopy', F, origin=HOOD)
def details(m):
    B = Bag(); bx = lambda a, b, mat, d=None, **k: B.box(tuple(min(p, q) for p, q in zip(V(*a), V(*b))), tuple(max(p, q) for p, q in zip(V(*a), V(*b))), mat, d, **k)
    for s in SX: bx((s * .40, 1.655, 1.63), (s * .535, 1.695, 1.71), 'steel'); bx((s * .535, 1.66, 1.38), (s * .565, 1.69, 1.70), 'leg')                                                         # приёмники давления
    bx((-.02, 2.78, 9.6), (.02, 2.84, 9.8), 'red', dict.fromkeys('unsew', lambda p: p.edge()), hide='d'); B.put(m, 'small_parts', V(0, 2, 2))
