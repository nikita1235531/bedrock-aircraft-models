"""Фюзеляж с наплывами, заборник под брюхом, сопло, каплевидный фонарь, мелочь."""
from geo import *
from glazing import *
rc = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
def octo(x, y, r, s, n=8): return [V(x + r * math.cos(math.tau * (i + .5) / n), y + r * math.sin(math.tau * (i + .5) / n), s) for i in range(n)]
belly = lambda y: O if y > -.3 else 'low'
EY, NL = 1.93, 14.55
B0 = [(1.33, 2.0), (1.33, 1.945), (.62, 1.76), (.26, 1.62)]
FORE = [(.35, [(.02, 1.73), (.03, 1.72), (.035, 1.71), (.035, 1.70), (.035, 1.69), (.03, 1.68), (.015, 1.67)]), (1.10, [(.10, 2.0), (.20, 1.93), (.265, 1.80), (.275, 1.755), (.275, 1.72), (.20, 1.59), (.08, 1.53)]),
        (2.10, [(.18, 2.28), (.35, 2.18), (.465, 2.00), (.495, 1.90), (.495, 1.85), (.35, 1.61), (.15, 1.52)]), (2.50, [(.20, 2.37), (.39, 2.24), (.50, 2.04), (.54, 1.93), (.54, 1.88), (.39, 1.63), (.17, 1.525)]),
        (2.85, [(.34, 2.375), (.45, 2.26), (.545, 2.07), (.585, 1.955), (.585, 1.905), (.42, 1.65), (.18, 1.53)]), (3.30, [(.43, 2.38), (.51, 2.26), (.60, 2.09), (.65, 1.98), (.65, 1.93), (.45, 1.665), (.195, 1.545)]),
        (3.90, [(.46, 2.45), (.55, 2.32), (.65, 2.14), (.75, 1.99), (.75, 1.94), (.49, 1.69), (.215, 1.56)]), (4.65, [(.46, 2.55), (.585, 2.38), (.74, 2.17), (.90, 1.995), (.90, 1.94), (.53, 1.715), (.235, 1.575)]),
        (5.35, [(.40, 2.64), (.58, 2.42), (.80, 2.18), (1.07, 2.0), (1.07, 1.945), (.57, 1.735), (.245, 1.595)]), (5.70, [(.33, 2.68), (.55, 2.45), (.83, 2.19), (1.16, 2.0), (1.16, 1.945), (.585, 1.745), (.25, 1.605)])]
BODY = [(5.70, [(.17, 2.795), (.36, 2.655), (.83, 2.19), (1.16, 2.0), (1.16, 1.945), (.585, 1.745), (.25, 1.605)]), (6.35, [(.17, 2.735), (.42, 2.58), (.88, 2.18), *B0]), (6.86, [(.20, 2.69), (.46, 2.53), (.90, 2.20), (1.40, 2.01), (1.40, 1.94), (.66, 1.77), (.26, 1.63)]),
        (9.00, [(.27, 2.65), (.50, 2.53), (.86, 2.28), (1.40, 2.02), (1.40, 1.93), (.72, 1.72), (.26, 1.62)]), (9.84, [(.26, 2.66), (.50, 2.55), (.84, 2.29), (1.40, 2.02), (1.40, 1.93), (.72, 1.70), (.26, 1.60)])]
REAR = [(9.84, [(.26, 2.66), (.50, 2.55), (.80, 2.29), (1.125, 2.03), (1.125, 1.90), (.72, 1.70), (.26, 1.60)]), (12.0, [(.24, 2.60), (.46, 2.48), (.64, 2.28), (1.12, 2.01), (1.12, 1.87), (.62, 1.62), (.24, 1.45)]), (13.3, [(.20, 2.45), (.38, 2.34), (.52, 2.14), (1.10, 2.0), (1.10, 1.88), (.52, 1.70), (.20, 1.43)])]
BL = [(.70, 1.78), (.86, 1.58), (.95, 1.36), (.95, 1.06), (.93, .955)]; LIP = [(.40, 1.49), (.70, 1.585), (.80, 1.42), (.76, 1.14), (.45, .955)]; lip = lambda y: 4.16 + (1.55 - y) * .10
TRUNK = [(4.65, [(.40, 1.72), (.72, 1.76), (.81, 1.46), (.765, 1.15), (.45, .955)]), (5.5, [(.40, 1.75), (.74, 1.80), (.81, 1.48), (.765, 1.15), (.45, .955)]), (7.1, [(.40, 1.75), (.74, 1.82), (.81, 1.50), (.765, 1.15), (.45, .955)]), (7.6, [(.40, 1.75), (.74, 1.82), (.82, 1.52), (.80, 1.17), (.46, .955)]),
         (8.18, BL), (10.06, BL), (10.75, [(.40, 1.80), (.72, 1.86), (.80, 1.52), (.74, 1.20), (.45, 1.0)]), (11.8, [(.40, 1.90), (.66, 1.90), (.72, 1.60), (.62, 1.30), (.36, 1.14)]), (13.0, [(.30, 1.95), (.545, 1.95), (.545, 1.68), (.44, 1.46), (.24, 1.36)])]
def cap(F, T, o, mat, tone='a'): h, s = T[1], T[0]; F.append(f([V(x, y, s) for x, y in h] + [V(-x, y, s) for x, y in h[::-1]], (0, 0, o), mat, lambda p: (p.fill(tone), p.edge()), bevel=False))
def bay(F, R, y0, y1):
    """Ниша шасси: стенки с рёбрами и дно темнее."""
    x0, z0, x1, z1 = R[0][0], R[0][1], R[2][0], R[2][1]
    def w(p): p.fill('s1'); Y = where(p)[1]; tone_at(p, Y > y0 + (y1 - y0) * .55, 's2'); [p.rect(i, 0, 1, p.h, 'b') for i in range(3, p.w - 1, 7)]
    for q, o in (([(x0, z0), (x0, z1)], (1, 0, 0)), ([(x1, z0), (x1, z1)], (-1, 0, 0)), ([(x0, z0), (x1, z0)], (0, 0, 1)), ([(x0, z1), (x1, z1)], (0, 0, -1))): F.append(f([(q[0][0], y0, q[0][1]), (q[1][0], y0, q[1][1]), (q[1][0], y1, q[1][1]), (q[0][0], y1, q[0][1])], o, 'well', w, bevel=False))
    F.append(f([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, -1, 0), 'well', lambda p: (p.fill('s2'), [p.rect(0, j, p.w, 1, 'd') for j in range(3, p.h, 7)]), bevel=False))
def bell(F, C, L, n=8):
    """Нутро сопла: гладкая глубокая воронка без лопаток."""
    R = [[(C[0] + r * math.cos(math.tau * (i + .5) / n), C[1] + r * math.sin(math.tau * (i + .5) / n), z) for i in range(n)] for z, r in L]; K_ = ('h1', 'h2', 'a', 'b', 's1', 's2', 'd')
    for k, (A, B) in enumerate(zip(R, R[1:])):
        for i in range(n):
            j = (i + 1) % n; o = np.mean([A[i], A[j], B[j], B[i]], 0) - (*C, 0); o[2] = 0; l = o[1] / np.linalg.norm(o); t = min(6, (3 if l < -.3 else 4 if l < .5 else 5) + k)
            F.append(f([A[i], A[j], B[j], B[i]], tuple(-o), 'soot', lambda p, t=t: p.fill(K_[t]), bevel=False))
    F.append(f(R[-1], (0, 0, 1), 'soot', lambda p: p.fill('0a0b0c'), bevel=False))
def fuselage(m):
    F = []; hull_loft(F, FORE, mat=belly, mats=lambda k, i: 'nose' if k < 2 else 'pale' if i < 4 else None, skip=lambda k, i: k >= 3 and i == -1); cap(F, FORE[0], -1, 'nose'); m.mesh('forebody', F, origin=V(0, 1.9, 3))
    F = []; hull_loft(F, BODY, mat=belly); cap(F, BODY[0], -1, 'trim', 's1'); hull_loft(F, REAR, mat=belly); cap(F, REAR[-1], 1, O, 's1')
    for s in SX: [F.append(f([V(s * x, y, 9.84) for x, y in q], (0, 0, 1), O, lambda p: p.fill('s1'), bevel=False)) for q in (((.84, 2.29), (1.40, 2.02), (1.125, 2.03), (.80, 2.29)), ((1.40, 2.02), (1.40, 1.93), (1.125, 1.90), (1.125, 2.03)), ((1.40, 1.93), (.72, 1.70), (1.125, 1.90)))]
    m.mesh('centre_body', F, origin=V(0, 2.1, 9))
    F = []; hull_loft(F, TRUNK, mat=lambda y: 'low', skip=lambda k, i: i == -1 or (i == 4 and k in (1, 4))); A = [(s * x, y) for s in SX for x, y in (LIP if s > 0 else LIP[::-1])]; P = [V(x, y, lip(y)) for x, y in A]; Q = [V(x, y, 4.65) for s in SX for x, y in [(s * a, b) for a, b in (TRUNK[0][1] if s > 0 else TRUNK[0][1][::-1])]]
    N1 = [V(s * x, y, lip(y)) for s in SX for x, y in (D1 if s > 0 else D1[::-1])]; N2 = [V(s * x, y, 5.5) for s in SX for x, y in (D2 if s > 0 else D2[::-1])]; N3 = [V(s * x, y, 6.9) for s in SX for x, y in (D3 if s > 0 else D3[::-1])]; c = np.mean(P + Q, 0)
    for i in range(10):
        j = (i + 1) % 10; w = np.mean([P[i], P[j], Q[j], Q[i]], 0) - c; w[2] = 0; patch4(F, [P[i], P[j], Q[j], Q[i]], w, 'low'); [F.append(f(t, (0, 0, -1), 'steel', lambda p: p.fill('b'), bevel=False)) for t in ([P[i], P[j], N1[j]], [P[i], N1[j], N1[i]])]
        for (R, S), t in (((N1, N2), 'a'), ((N2, N3), 's2')): w = np.mean(R, 0) - np.mean([R[i], R[j]], 0); w[2] = 0; patch4(F, [R[i], R[j], S[j], S[i]], w, 'glare', deco=lambda p, t=t: p.fill(t))
    F.append(f(N3, (0, 0, -1), 'glare', lambda p: p.fill('d'), bevel=False))
    h = rect(-.335 * 16, zs(5.62), .335 * 16, zs(6.98)); F += sheet(rect(-.45 * 16, zs(5.5), .45 * 16, zs(7.1)), flat(Yg(.955)), (0, -1, 0), H=[h], mat='low', rim=False); bay(F, h, Yg(.955), Yg(1.385))
    H = [rect(min(s * .19, s * .79) * 16, zs(8.26), max(s * .19, s * .79) * 16, zs(9.98)) for s in SX]; F += sheet(rect(-.93 * 16, zs(8.18), .93 * 16, zs(10.06)), flat(Yg(.955)), (0, -1, 0), H=H, mat='low', rim=False); [bay(F, h, Yg(.955), Yg(1.665)) for h in H]
    cap(F, TRUNK[-1], 1, 'low', 's1'); m.mesh('intake', F, origin=V(0, 1.4, 7))
D1 = [(.36, 1.45), (.655, 1.555), (.745, 1.41), (.705, 1.165), (.42, 1.0)]; D2 = [(.34, 1.68), (.57, 1.70), (.67, 1.56), (.60, 1.435), (.38, 1.40)]; D3 = [(.28, 1.76), (.48, 1.74), (.56, 1.62), (.48, 1.50), (.28, 1.46)]
def engine(m):
    F = []; Q = [octo(0, EY, r, z) for r, z in ((.50, 12.6), (.57, 13.2), (.57, 13.70))]
    for A, B in zip(Q, Q[1:]):
        c = np.mean(A + B, 0)
        for i in range(8): j = (i + 1) % 8; w = np.mean([A[i], A[j], B[j], B[i]], 0) - c; w[2] = 0; patch4(F, [A[i], A[j], B[j], B[i]], w, 'bare')
    F.append(f(Q[-1], (0, 0, 1), 'bare', lambda p: p.fill('s2'), bevel=False)); m.mesh('nacelle', F, origin=V(0, EY, 13)); P0 = V(0, EY, 13.72)
    with m.group('nozzle', P0):
        F = []; Q = [octo(0, EY, r, z) for r, z in ((.535, 13.70), (.545, 13.78), (.53, 13.80), (.53, 14.06), (.43, NL), (.385, NL))]; petal = lambda p: (p.fill('a'), [p.rect(i, 0, 1, p.h, 's2') for i in range(0, p.w, 3)], p.rect(0, p.h - 1, p.w, 1, 'h1'))
        for (A, B), k in zip(zip(Q, Q[1:]), 'pppPr'):
            c = np.mean(A + B, 0)
            for i in range(8): j = (i + 1) % 8; w = np.mean([A[i], A[j], B[j], B[i]], 0) - c; w[2] = 0; F.append(f([A[i], A[j], B[j], B[i]], tuple(w) if k != 'r' else (0, 0, 1), 'hot', petal if k != 'r' else (lambda p: p.fill('h1')), bevel=False, **(dict(v_axis=(0, 0, 1)) if k != 'r' else {})))
        c = V(0, EY, 0); bell(F, c[:2], [(zs(z), r * 16) for z, r in ((NL, .385), (14.1, .43), (13.76, .34))]); m.mesh('nozzle', F, origin=P0)
# ---------------------------------------------------------------- фонарь
def bow(F, A, w, up, dn, mat):                                                              # гнутая рама: брусок вдоль ломаной, стыки без щелей
    G = [[tuple(U3(q) + U3(k) * h + U3((0, 0, z))) for h, z in ((up, -w), (up, w), (-dn, w), (-dn, -w))] for q, k in A]
    for a, b, (_, k0), (_, k1) in zip(G, G[1:], A, A[1:]):
        for i, o in ((0, U3(k0) + k1), (1, U3((0, 0, 1))), (2, -(U3(k0) + k1)), (3, U3((0, 0, -1)))): j = (i + 1) % 4; F.extend(f(t, tuple(o), mat, tone=('a', 's1', 'b', 's1')[i], bevel=False) for t in ([a[i], a[j], b[j]], [a[i], b[j], b[i]]))
    for g_, o in ((G[0], -1), (G[-1], 1)): d_ = U3(A[0][0]) - A[1][0] if o < 0 else U3(A[-1][0]) - A[-2][0]; F.append(f(g_, tuple(d_), mat, tone='s1', bevel=False))
SEC = {2.50: (.20, 2.375, 2.43), 2.85: (.34, 2.38, 2.67), 3.30: (.43, 2.385, 2.905), 3.90: (.46, 2.455, 3.03), 4.80: (.455, 2.57, 2.995), 5.70: (.31, 2.70, 2.80)}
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
        F = []; K = [ring3(s) for s in (2.50, 2.85, 3.30, 3.90, 4.80)]
        for j, (A, B) in enumerate(zip(K, K[1:])): panes(F, A, B, .5 if j == 0 else None, .6 if j == 3 else None, glint=((), (), ('up', 'top'), ())[j])
        hoop(F, K[-1], .6, .3, .95, 'frame'); b = Bag(); b.box(V(-.215, 2.35, 2.455), V(.215, 2.44, 2.525), 'frame', hide='d'); F += b.F; m.mesh('canopy', F, origin=HOOD)
    F = []; A, B = sh(ring3(4.80), 1.25), ring3(5.70); panes(F, A, B, .6, .5, ('up',)); hoop(F, A, .6, .3, .95, 'frame'); hoop(F, sh(B, -.4), .5, .25, .9, 'frame'); m.mesh('rear_glass', F, origin=V(0, 2.7, 5.2))
def details(m):
    B = Bag(); bx = lambda a, b, mat, d=None, **k: B.box(tuple(min(p, q) for p, q in zip(V(*a), V(*b))), tuple(max(p, q) for p, q in zip(V(*a), V(*b))), mat, d, **k)
    B.F += rod(V(0, 1.70, .40), V(0, 1.70, -.05), .55, .55, 6, 'steel'); B.F += rod(V(0, 1.70, -.05), V(0, 1.70, -.25), .28, .28, 6, 'leg')                                                        # ПВД
    for x in (-.24, -.08, .08, .24): y = 2.27 if abs(x) < .1 else 2.215; bx((x - .012, y, 2.20), (x + .012, y + .115, 2.36), 'pale')                                                    # антенны опознавания перед фонарём
    bx((-.016, 2.62, 10.35), (.016, 2.93, 10.52), 'steel', rot=(-24, 0, 0), o=V(0, 2.66, 10.4)); bx((-.016, 1.33, 2.38), (.016, 1.54, 2.52), 'steel')
    for s in SX: bx((s * .44, 1.83, 1.95), (s * .57, 1.86, 2.02), 'steel')
    B.put(m, 'small_parts', V(0, 2.1, 2))
