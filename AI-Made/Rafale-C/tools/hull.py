"""Фюзеляж с наплывами, заборники под ними, мотогондолы, сопла, фонарь, штанга дозаправки, мелочь."""
from geo import *
rc = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
def octo(x, y, r, s, n=8): return [V(x + r * math.cos(math.tau * (i + .5) / n), y + r * math.sin(math.tau * (i + .5) / n), s) for i in range(n)]
def hexa(w, y0, y1): c, e = (y0 + y1) / 2, (y1 - y0) * .22; return [(-w, c + e), (-w, c - e), (-w * .5, y0), (w * .5, y0), (w, c - e), (w, c + e), (w * .5, y1), (-w * .5, y1)]
belly = lambda y: O if y > -.3 else 'low'
EX, EY, NL = .73, 1.92, 14.20
FORE = [(0, [(.02, 1.55), (.04, 1.545), (.045, 1.53), (.03, 1.51), (.015, 1.505)]), (.8, [(.10, 1.80), (.20, 1.73), (.25, 1.60), (.17, 1.48), (.07, 1.44)]), (1.5, [(.18, 2.04), (.35, 1.92), (.42, 1.72), (.30, 1.46), (.13, 1.38)]),
        (2.32, [(.42, 2.32), (.55, 2.17), (.59, 1.87), (.43, 1.44), (.20, 1.33)]), (3.1, [(.57, 2.335), (.69, 2.20), (.72, 1.93), (.54, 1.46), (.26, 1.28)]), (4.2, [(.655, 2.35), (.84, 2.25), (.90, 2.02), (.62, 1.50), (.30, 1.22)]),
        (4.5, [(.655, 2.35), (.88, 2.26), (.94, 2.04), (.62, 1.50), (.30, 1.10)]), (5.08, [(.645, 2.36), (.98, 2.30), (1.05, 2.12), (.33, 1.90), (.30, 1.10)]), (5.75, [(.60, 2.40), (1.02, 2.33), (1.17, 2.12), (.33, 1.93), (.30, 1.10)]), (6.6, [(.55, 2.44), (1.04, 2.36), (1.28, 2.10), (.33, 1.95), (.30, 1.10)])]
BODY = [(6.14, [(.50, 2.36), (1.0, 2.30), (1.20, 2.08), (1.24, 1.50), (1.02, 1.10)]), (6.6, [(.55, 2.46), (1.05, 2.38), (1.30, 2.12), (1.33, 1.50), (1.02, 1.10)]), (10.5, [(.50, 2.50), (1.02, 2.42), (1.32, 2.10), (1.32, 1.55), (1.02, 1.10)]), (12.2, [(.45, 2.48), (1.0, 2.40), (1.28, 2.08), (1.26, 1.65), (.98, 1.28)]), (13.1, [(.30, 2.42), (.88, 2.35), (1.16, 2.08), (1.16, 1.72), (.80, 1.50)]), (13.5, [(.10, 2.20), (.70, 2.22), (1.0, 2.0), (1.0, 1.78), (.70, 1.62)])]
RIDGE = [(5.76, [(.27, 2.72), (.52, 2.61), (.60, 2.40)]), (6.6, [(.25, 2.76), (.50, 2.66), (.62, 2.44)]), (7.8, [(.20, 2.73), (.42, 2.64), (.56, 2.46)]), (9.5, [(.16, 2.67), (.34, 2.61), (.50, 2.49)]), (11.8, [(.14, 2.64), (.24, 2.60), (.40, 2.46)])]
def cap(F, T, o, mat, tone='a'): h, s = T[1], T[0]; F.append(f([V(x, y, s) for x, y in h] + [V(-x, y, s) for x, y in h[::-1]], (0, 0, o), mat, lambda p: (p.fill(tone), p.edge()), bevel=False))
def bay(F, R, y0, y1):
    """Ниша шасси: стенки с рёбрами и дно темнее."""
    x0, z0, x1, z1 = R[0][0], R[0][1], R[2][0], R[2][1]
    def w(p): p.fill('s1'); Y = where(p)[1]; tone_at(p, Y > y0 + (y1 - y0) * .55, 's2'); [p.rect(i, 0, 1, p.h, 'b') for i in range(3, p.w - 1, 7)]
    for q, o in (([(x0, z0), (x0, z1)], (1, 0, 0)), ([(x1, z0), (x1, z1)], (-1, 0, 0)), ([(x0, z0), (x1, z0)], (0, 0, 1)), ([(x0, z1), (x1, z1)], (0, 0, -1))): F.append(f([(q[0][0], y0, q[0][1]), (q[1][0], y0, q[1][1]), (q[1][0], y1, q[1][1]), (q[0][0], y1, q[0][1])], o, 'well', w, bevel=False))
    F.append(f([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, -1, 0), 'well', lambda p: (p.fill('s2'), [p.rect(0, j, p.w, 1, 'd') for j in range(3, p.h, 7)]), bevel=False))
def fuselage(m):
    F = []; hull_loft(F, FORE, mat=belly, mats=lambda k, i: 'nose' if k < 2 else None, skip=lambda k, i: (3 <= k <= 7 and i == -1) or (k >= 6 and i == 4)); cap(F, FORE[0], -1, 'nose'); w = rect(-.275 * 16, zs(4.58), .275 * 16, zs(6.55))
    for s in SX: F += sheet(rect(min(s * .30, s * .49) * 16, zs(5.17), max(s * .30, s * .49) * 16, zs(6.14)), flat(Yg(1.10)), (0, -1, 0), mat='low', rim=False)
    F += sheet(rect(-.30 * 16, zs(4.5), .30 * 16, zs(6.6)), flat(Yg(1.10)), (0, -1, 0), H=[w], mat='low', rim=False); bay(F, w, Yg(1.10), Yg(1.77)); m.mesh('forebody', F, origin=V(0, 1.8, 3))
    F = []; hull_loft(F, BODY, mat=belly, skip=lambda k, i: k < 2 and i == 4); H = [rect(min(s * .40, s * .975) * 16, zs(7.75), max(s * .40, s * .975) * 16, zs(9.89)) for s in SX]
    for x0, x1, a, b, h in ((-1.02, -.30, 6.14, 6.6, []), (.30, 1.02, 6.14, 6.6, []), (-1.02, 1.02, 6.6, 10.5, H)): F += sheet(rect(x0 * 16, zs(a), x1 * 16, zs(b)), flat(Yg(1.10)), (0, -1, 0), H=h, mat='low', rim=False)
    [bay(F, h, Yg(1.10), Yg(2.10)) for h in H]
    for s in SX: F.append(f([V(s * x, y, 6.14) for x, y in ((.30, 1.10), (.30, 2.36), (.50, 2.36), (1.0, 2.30), (1.20, 2.08), (1.24, 1.50), (1.02, 1.10))], (0, 0, -1), 'glare', lambda p: p.fill('a'), bevel=False))
    F.append(f([V(x, y, 6.14) for x, y in ((-.30, 1.79), (-.30, 2.36), (.30, 2.36), (.30, 1.79))], (0, 0, -1), 'glare', lambda p: p.fill('a'), bevel=False)); cap(F, BODY[-1], 1, O, 's1'); m.mesh('centre_body', F, origin=V(0, 1.8, 9.5))
    F = []; hull_loft(F, RIDGE, closed=False); [patch4(F, [V(-a[0], a[1], s0), V(a[0], a[1], s0), V(b[0], b[1], s1), V(-b[0], b[1], s1)], (0, 1, 0)) for (s0, h0), (s1, h1) in zip(RIDGE, RIDGE[1:]) for a, b in ((h0[0], h1[0]),)]; cap(F, RIDGE[0], -1, 'trim', 's1'); cap(F, RIDGE[-1], 1, O, 's1'); m.mesh('spine', F, origin=V(0, 2.6, 8))
    F = []; tube_loft(F, [(z, rc(-w_, w_, a, b)) for z, w_, a, b in ((11.0, .10, 2.50, 2.655), (11.9, .20, 2.40, 2.69), (14.34, .20, 2.38, 2.69), (14.5, .15, 2.42, 2.65))], cap0=O, cap1='steel'); m.mesh('chute_box', F, origin=V(0, 2.55, 13))
def bell(F, C, L, n=8):
    """Нутро сопла: гладкая глубокая воронка без лопаток."""
    R = [[(C[0] + r * math.cos(math.tau * (i + .5) / n), C[1] + r * math.sin(math.tau * (i + .5) / n), z) for i in range(n)] for z, r in L]; K_ = ('h1', 'h2', 'a', 'b', 's1', 's2', 'd')
    for k, (A, B) in enumerate(zip(R, R[1:])):
        for i in range(n):
            j = (i + 1) % n; o = np.mean([A[i], A[j], B[j], B[i]], 0) - (*C, 0); o[2] = 0; l = o[1] / np.linalg.norm(o); t = min(6, (3 if l < -.3 else 4 if l < .5 else 5) + k)
            F.append(f([A[i], A[j], B[j], B[i]], tuple(-o), 'soot', lambda p, t=t: p.fill(K_[t]), bevel=False))
    F.append(f(R[-1], (0, 0, 1), 'soot', lambda p: p.fill('0a0b0c'), bevel=False))
def ring_(F, A, B, mat, tone=None, deco=None, out=None):
    c = np.mean(A + B, 0)
    for i in range(len(A)):
        j = (i + 1) % len(A); o = np.mean([A[i], A[j], B[j], B[i]], 0) - c; o[2] = 0; l = o[1] / max(1e-6, np.linalg.norm(o)); K_ = ('h1', 'h2', 'a', 'b', 's1', 's2'); t = tone and K_[max(0, min(5, K_.index(tone) - (l > .5) + (l < -.5)))]
        F.append(f([A[i], A[j], B[j], B[i]], tuple(o) if out is None else out, mat, (lambda p, d=deco, l=l: (d(p), shade(p, 1.1 if l > .5 else .86 if l < -.5 else 1))) if deco else (lambda p, t=t: p.fill(t)), bevel=False, **(dict(v_axis=(0, 0, 1)) if out is None else {})))
def engines(m):
    o = [(.40, 1.86), (.37, 1.34), (.48, 1.08), (1.02, 1.07), (1.27, 1.34), (1.30, 1.72), (1.14, 1.92)]; o1 = [(.42, 1.95), (.37, 1.34), (.48, 1.09), (1.03, 1.09), (1.33, 1.46), (1.33, 1.88), (1.20, 2.10)]; lip = lambda y: 5.15 + (y - 1.08) * .12; cx, cy = np.mean(o, 0); inn = lambda q: [(x + (cx - x) * q, y + (cy - y) * q) for x, y in o]
    for s, n in ((-1, 'l'), (1, 'r')):
        T = lambda h, z: [V(s * x, y, z(y) if callable(z) else z) for x, y in h]; A, B, C, D, E = T(o, lip), T(o1, 6.9), T(inn(.07), lip), T(inn(.12), 5.7), T(inn(.20), 6.12); F = []; c = np.mean(A + B, 0)
        for i in range(7):
            j = (i + 1) % 7; w = np.mean([A[i], A[j], B[j], B[i]], 0) - c; w[2] = 0; patch4(F, [A[i], A[j], B[j], B[i]], w, O if w[1] > .55 * np.linalg.norm(w) else 'low'); F.append(f([A[i], A[j], C[j], C[i]], (0, 0, -1), 'steel', lambda p: p.fill('b'), bevel=False))
            for (P, Q), t in (((C, D), 'a'), ((D, E), 's2')): w = np.mean(P, 0) - np.mean([P[i], P[j]], 0); w[2] = 0; patch4(F, [P[i], P[j], Q[j], Q[i]], w, 'glare', deco=lambda p, t=t: p.fill(t))
        F.append(f(E, (0, 0, -1), 'glare', lambda p: p.fill('d'), bevel=False)); m.mesh('intake_' + n, F, origin=V(s * .85, 1.5, 6))
        F = []; Q = [octo(s * EX, EY, r, z) for r, z in ((.43, 12.2), (.485, 12.6), (.485, 13.1), (.46, 13.55))]
        for A, B in zip(Q, Q[1:]):
            c = np.mean(A + B, 0)
            for i in range(8): j = (i + 1) % 8; w = np.mean([A[i], A[j], B[j], B[i]], 0) - c; w[2] = 0; patch4(F, [A[i], A[j], B[j], B[i]], w, O if w[1] > -.3 * np.linalg.norm(w) else 'low')
        m.mesh('nacelle_' + n, F, origin=V(s * EX, EY, 12.9)); P0 = V(s * EX, EY, 13.5)
        with m.group('nozzle_' + n, P0):
            F = []; Q = [octo(s * EX, EY, r, z) for r, z in ((.445, 13.50), (.45, 13.68), (.43, 13.70), (.375, NL), (.335, NL))]; petal = lambda p: (p.fill('a'), [p.rect(i, 0, 1, p.h, 's2') for i in range(0, p.w, 3)], p.rect(0, p.h - 1, p.w, 1, 'h1'))
            for (A, B), mat, k in zip(zip(Q, Q[1:]), ('hot',) * 4, 'prpr'):
                c = np.mean(A + B, 0)
                for i in range(8): j = (i + 1) % 8; w = np.mean([A[i], A[j], B[j], B[i]], 0) - c; w[2] = 0; F.append(f([A[i], A[j], B[j], B[i]], tuple(w) if k == 'p' else (0, 0, 1), mat, (petal if k == 'p' else (lambda p: p.fill('h1'))), bevel=False, **(dict(v_axis=(0, 0, 1)) if k == 'p' else {})))
            c = V(s * EX, EY, 0); bell(F, c[:2], [(zs(z), r * 16) for z, r in ((NL, .335), (13.86, .345), (13.53, .29))]); m.mesh('nozzle_' + n, F, origin=P0)
        F = []; q = lambda *k: [(s * x, y) for x, y in rc(*k)]; tube_loft(F, [(4.75, q(.90, .98, 2.08, 2.20)), (5.35, q(.95, 1.30, 2.04, 2.31)), (6.4, q(1.0, 1.36, 2.04, 2.33)), (7.3, q(1.1, 1.30, 2.06, 2.30))], mat=lambda y: O if y > -.3 else 'low', cap0=O, cap1=O); m.mesh('canard_fairing_' + n, F, origin=V(s * 1.15, 2.2, 6))
# ---------------------------------------------------------------- фонарь
mix = lambda a, b, t: tuple(p + (q - p) * t for p, q in zip(a, b))
def shine(F, Q, o, bands=((.30, .40), (.45, .485)), inside=True):
    """Косые блики на всё стекло: полосы обрезаны по его граням, поэтому края ровные и на сгибе не рвутся. Снаружи широкие, изнутри одна тонкая."""
    Q = [U3(q) for q in Q]; n = np.cross(Q[1] - Q[0], Q[2] - Q[0]); n = n / np.linalg.norm(n); n = n if n @ U3(o) > 0 else -n; up = U3((0, 1, 0)) - n * n[1] if abs(n[1]) < .9 else U3((1, 0, 0)) - n * n[0]; up /= np.linalg.norm(up); e = np.cross(up, n); e = e if e[2] > 0 else -e
    d = e * .80 + up * .60; g = [q @ d for q in Q]; lo, hi = min(g), max(g); T_ = [Q] if len(Q) == 3 or planar(*Q) else [Q[:3], [Q[0], Q[2], Q[3]]]
    def clip(P, k, s):
        R = []
        for a, b in zip(P, P[1:] + P[:1]):
            u, v = (a @ d - k) * s, (b @ d - k) * s
            if u >= 0: R.append(a)
            if u * v < 0: R.append(a + (b - a) * u / (u - v))
        return R
    for t in T_:
        m = np.cross(t[1] - t[0], t[2] - t[0]); m = m / np.linalg.norm(m); m = m if m @ n > 0 else -m;
        for side, h, B, al in ((1, -.06, bands, 200), (-1, -.24, bands[1:] if inside else (), 110)):
            for a, b in B:
                P = clip(clip(list(t), lo + (hi - lo) * a, 1), lo + (hi - lo) * b, -1)
                if len(P) < 3: continue
                def pt(p, al=al): p.fill('b9d0d6'); p.img[..., 3] = al
                A = .5 * np.linalg.norm(sum((np.cross(P[i] - P[0], P[i + 1] - P[0]) for i in range(1, len(P) - 1)), U3((0, 0, 0))))
                if A > .3: F.append(f([tuple(q + m * h) for q in P], tuple(m * side), 'glass', pt, bevel=False))
def pane4(F, Q, o, fr, gl=False):
    pane4_(F, Q, o, fr); shine(F, Q, o, inside=not gl)
def pane4_(F, Q, o, fr, gl=False):
    if planar(*Q): return gpane(F, Q, o, fr, glint=False)
    gpane(F, Q[:3], o, (fr[0], fr[1], None), glint=False); gpane(F, [Q[0], Q[2], Q[3]], o, (None, fr[2], fr[3]), glint=False)
def planar(a, b, c, d): n = np.cross(U3(b) - a, U3(c) - a); return abs((U3(d) - a) @ n / np.linalg.norm(n)) < .1
def bow(F, A, w, up, dn, mat):                                                              # гнутая рама: брусок вдоль ломаной, стыки без щелей
    G = [[tuple(U3(q) + U3(k) * h + U3((0, 0, z))) for h, z in ((up, -w), (up, w), (-dn, w), (-dn, -w))] for q, k in A]
    for a, b, (_, k0), (_, k1) in zip(G, G[1:], A, A[1:]):
        for i, o in ((0, U3(k0) + k1), (1, U3((0, 0, 1))), (2, -(U3(k0) + k1)), (3, U3((0, 0, -1)))): j = (i + 1) % 4; F.extend(f(t, tuple(o), mat, tone=('a', 's1', 'b', 's1')[i], bevel=False) for t in ([a[i], a[j], b[j]], [a[i], b[j], b[i]]))
    for g_, o in ((G[0], -1), (G[-1], 1)): d_ = U3(A[0][0]) - A[1][0] if o < 0 else U3(A[-1][0]) - A[-2][0]; F.append(f(g_, tuple(d_), mat, tone='s1', bevel=False))
SEC = {3.62: (.655, 2.35, 2.93, 2.734), 4.10: (.655, 2.35, 2.99), 4.80: (.655, 2.35, 2.945, 2.734), 5.75: (.60, 2.40, 2.72)}
def ring3(s): x, y, yt, *k = SEC[s]; return [V(x, y, s), V(x * .92, k[0] if k else y + (yt - y) * .60, s), V(x * .46, yt, s)]
N_ = ((.97, .22, 0), (.80, .60, 0), (.30, .95, 0))
def hoop(F, R, w, up, dn, mat): mx = U3((-1, 1, 1)); H = list(zip(R, N_)); bow(F, [(tuple(U3(q) * mx), tuple(U3(k) * mx)) for q, k in H] + H[::-1], w, up, dn, mat)
def canopy(m):
    F = []; mir = lambda q, s: (q[0] * s, q[1], q[2]); b = ring3(3.62); A0, A1 = V(.20, 2.325, 2.31), V(.42, 2.32, 2.33)
    pane4(F, [mir(A0, -1), A0, b[2], mir(b[2], -1)], (0, 1, -1), (0, 0, 0, 0), True)
    for s in SX:
        pane4(F, [mir(A0, s), mir(A1, s), mir(b[1], s), mir(b[2], s)], (s * .6, 1, -.8), (0, 0, 0, 0), True); gpane(F, [mir(A1, s), mir(b[0], s), mir(b[1], s)], (s, .3, -.3), (.8, 0, 0), glint=False); shine(F, [mir(A1, s), mir(b[0], s), mir(b[1], s)], (s, .3, -.3), ((.45, .53), (.57, .60)))
        for k in SX: F.append(f([mir(q, s) for q in (V(.42, 2.32, 2.32), V(.62, 2.33, 3.62), b[0], A1)], (s * k, .6 * k, 0), O if k > 0 else 'trim', lambda p: p.fill('a'), bevel=False)) if planar(V(.42, 2.32, 2.32), V(.62, 2.33, 3.62), b[0], A1) else None
    hoop(F, b, .7, .35, 1.0, 'frame'); B = Bag(); B.box(V(-.435, 2.29, 2.285), V(.435, 2.342, 2.345), 'frame', hide='d'); F += B.F; m.mesh('windscreen', F, origin=V(0, 2.6, 3))
    with m.group('canopy', HOOD):
        F = []; K = [[(p[0], p[1], p[2] + .75) for p in b], ring3(4.10), ring3(4.80), ring3(5.75)]
        for j, (A, B) in enumerate(zip(K, K[1:])):
            for s in SX: pane4(F, [mir(q, s) for q in (A[0], B[0], B[1], A[1])], (s, .3, 0), (.8, 0, 0, 0)); pane4(F, [mir(q, s) for q in (A[1], B[1], B[2], A[2])], (s, 1, 0), (0, 0, 0, 0))
            pane4(F, [mir(A[2], -1), A[2], B[2], mir(B[2], -1)], (0, 1, 0), (0, 0, 0, 0))
        hoop(F, [(p[0], p[1], p[2] + 1.49) for p in b], .75, .3, 1.0, 'frame'); hoop(F, ring3(4.80), .6, .25, .95, 'frame'); hoop(F, [(p[0], p[1], p[2] - .6) for p in ring3(5.75)], .6, .2, .95, 'frame'); m.mesh('canopy', F, origin=HOOD)
def details(m):
    B = Bag(); bx = lambda a, b, mat, d=None, **k: B.box(tuple(min(p, q) for p, q in zip(V(*a), V(*b))), tuple(max(p, q) for p, q in zip(V(*a), V(*b))), mat, d, **k); dk = lambda p: p.fill('d')
    bx((-.24, 2.18, 1.92), (-.08, 2.42, 2.16), O); bx((-.21, 2.27, 1.90), (-.11, 2.39, 1.92), 'glass', dict(n=pane), hide='s'); bx((.07, 2.18, 1.92), (.23, 2.38, 2.14), 'steel'); bx((.09, 2.24, 1.90), (.21, 2.36, 1.92), 'gold', dict(n=lambda p: p.edge()), hide='s')                      # OSF: тепловизор и лазер
    pts = [V(.47, 2.19, 2.26), V(.48, 2.42, 2.02), V(.48, 2.60, 1.80), V(.48, 2.665, 1.64)]; B.tube(pts, 1.0, O, (1, 0, 0)); bx((.445, 2.63, 1.20), (.515, 2.70, 1.67), 'steel', hide='s'); bx((.455, 2.64, 1.10), (.505, 2.69, 1.20), 'leg', dict(n=dk), hide='s')                                          # штанга дозаправки
    bx((-.016, 2.70, 7.3), (.016, 3.12, 7.5), 'steel', rot=(-24, 0, 0), o=V(0, 2.72, 7.4)); bx((-.016, .98, 3.9), (.016, 1.24, 4.1), 'steel')
    for s in SX: bx((s * .40, 1.56, 1.40), (s * .545, 1.585, 1.47), 'steel'); bx((s * .53, 1.555, 1.15), (s * .56, 1.59, 1.48), 'leg')
    B.put(m, 'nose_detail', V(0, 1.9, 2))
