"""Фюзеляж с наплывами, заборники, мотогондолы, сопла, фонарь тормозной щиток, гак, мелочь."""
from geo import *
FRONT = [(0, [(.02, 2.06), (.03, 2.05), (.035, 2.04), (.035, 2.035), (.035, 2.03), (.03, 2.02), (.015, 2.01)]), (.8, [(.13, 2.47), (.25, 2.38), (.325, 2.22), (.335, 2.15), (.335, 2.09), (.26, 1.90), (.11, 1.82)]), (1.7, [(.20, 2.83), (.38, 2.70), (.49, 2.47), (.51, 2.34), (.51, 2.27), (.38, 1.92), (.16, 1.78)]),
         (2.45, [(.21, 3.03), (.44, 2.88), (.59, 2.60), (.62, 2.44), (.62, 2.38), (.46, 1.96), (.20, 1.80)]), (3.08, [(.16, 3.18), (.42, 2.98), (.61, 2.66), (.645, 2.46), (.645, 2.40), (.48, 1.97), (.21, 1.82)]), (3.34, [(.425, 2.98), (.51, 2.84), (.62, 2.60), (.66, 2.46), (.66, 2.40), (.49, 1.98), (.24, 1.83)]),
         (4.40, [(.515, 3.22), (.61, 2.95), (.69, 2.66), (.71, 2.48), (.71, 2.41), (.51, 2.00), (.30, 1.88)]), (5.25, [(.465, 3.32), (.61, 3.02), (.72, 2.70), (.79, 2.50), (.79, 2.43), (.54, 2.03), (.34, 1.95)]), (6.07, [(.435, 3.30), (.62, 3.02), (.78, 2.72), (1.02, 2.51), (1.02, 2.44), (.57, 2.07), (.34, 1.95)]),
         (6.90, [(.45, 3.27), (.65, 3.01), (.88, 2.74), (1.45, 2.53), (1.45, 2.46), (.60, 2.10), (.34, 1.95)]), (7.30, [(.445, 3.25), (.66, 2.99), (.94, 2.74), (1.64, 2.54), (1.64, 2.46), (.62, 2.12), (.34, 1.95)]), (8.05, [(.43, 3.21), (.67, 2.96), (1.0, 2.74), (1.70, 2.545), (1.70, 2.465), (.66, 2.16), (.34, 1.95)])]
REAR = [(8.97, [(.42, 3.17), (.68, 2.93), (1.10, 2.74), (1.76, 2.55), (1.76, 2.47), (1.05, 2.28), (.34, 2.18)]), (10.13, [(.40, 3.00), (.66, 2.85), (1.20, 2.73), (2.08, 2.60), (2.08, 2.48), (1.45, 2.32), (.34, 2.20)]), (10.62, [(.39, 2.94), (.65, 2.82), (1.20, 2.725), (2.10, 2.60), (2.10, 2.48), (1.45, 2.31), (.34, 2.20)]),
        (13.42, [(.32, 2.74), (.58, 2.715), (1.20, 2.695), (2.10, 2.59), (2.10, 2.45), (1.50, 2.26), (.34, 2.18)]), (15.2, [(.29, 2.68), (.54, 2.67), (1.20, 2.68), (2.05, 2.56), (2.05, 2.42), (1.50, 2.20), (.34, 2.12)]), (16.6, [(.28, 2.63), (.50, 2.60), (1.05, 2.58), (1.80, 2.48), (1.80, 2.36), (1.40, 2.16), (.32, 2.06)]),
        (17.4, [(.27, 2.56), (.34, 2.51), (.48, 2.43), (.62, 2.34), (.62, 2.22), (.48, 2.08), (.28, 2.02)]), (18.1, [(.22, 2.47), (.29, 2.42), (.33, 2.35), (.335, 2.30), (.335, 2.22), (.31, 2.12), (.20, 2.05)])]
RIDGE = [(6.10, [(.218, 3.70), (.405, 3.54), (.435, 3.30)]), (6.75, [(.17, 3.61), (.40, 3.44), (.48, 3.20)]), (7.4, [(.18, 3.58), (.42, 3.42), (.50, 3.16)]), (9.35, [(.17, 3.34), (.39, 3.20), (.48, 2.98)]), (10.9, [(.16, 3.09), (.36, 3.00), (.46, 2.86)]), (12.4, [(.14, 2.89), (.28, 2.83), (.40, 2.73)]), (14.2, [(.10, 2.74), (.18, 2.72), (.28, 2.64)])]
EX, EY = 1.22, 1.98
rc = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
def octo(x, y, r, s, n=8): return [V(x + r * math.cos(math.tau * (i + .5) / n), y + r * math.sin(math.tau * (i + .5) / n), s) for i in range(n)]
def hexa(w, y0, y1): c, e = (y0 + y1) / 2, (y1 - y0) * .22; return [(-w, c + e), (-w, c - e), (-w * .5, y0), (w * .5, y0), (w, c - e), (w, c + e), (w * .5, y1), (-w * .5, y1)]
belly = lambda y: O if y > -.3 else 'low'
def cap(F, T, o, mat, tone='a'): h, s = T[1], T[0]; F.append(f([V(x, y, s) for x, y in h] + [V(-x, y, s) for x, y in h[::-1]], (0, 0, o), mat, lambda p: (p.fill(tone), p.edge()), bevel=False))
def bay(F, R, y0, y1):
    """Ниша шасси: стенки с рёбрами и дно темнее."""
    x0, z0, x1, z1 = R[0][0], R[0][1], R[2][0], R[2][1]
    def w(p): p.fill('s1'); Y = where(p)[1]; tone_at(p, Y > y0 + (y1 - y0) * .55, 's2'); [p.rect(i, 0, 1, p.h, 'b') for i in range(3, p.w - 1, 7)]
    for q, o in (([(x0, z0), (x0, z1)], (1, 0, 0)), ([(x1, z0), (x1, z1)], (-1, 0, 0)), ([(x0, z0), (x1, z0)], (0, 0, 1)), ([(x0, z1), (x1, z1)], (0, 0, -1))): F.append(f([(q[0][0], y0, q[0][1]), (q[1][0], y0, q[1][1]), (q[1][0], y1, q[1][1]), (q[0][0], y1, q[0][1])], o, 'well', w, bevel=False))
    F.append(f([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, -1, 0), 'well', lambda p: (p.fill('s2'), [p.rect(0, j, p.w, 1, 'd') for j in range(3, p.h, 7)]), bevel=False))
def fuselage(m):
    F = []; H = FRONT + REAR; hull_loft(F, H, mat=belly, skip=lambda k, i: (5 <= k <= 7 and i == -1) or (7 <= k <= 10 and i == 6) or (k == 14 and i == 4)); cap(F, H[0], -1, 'steel'); q = H[-1][1]
    [F.append(f([V(-a[0], a[1], 18.1), V(a[0], a[1], 18.1), V(b[0], b[1], 18.1), V(-b[0], b[1], 18.1)], (0, 0, 1), O, tone='s1', bevel=False)) for a, b in zip(q, q[1:])]
    w = rect(-.31 * 16, zs(5.33), .31 * 16, zs(7.93)); F += sheet(rect(-.34 * 16, zs(5.25), .34 * 16, zs(8.05)), flat(1.95 * 16), (0, -1, 0), H=[w], mat='low', rim=False); bay(F, w, 1.95 * 16, 2.73 * 16); m.mesh('fuselage', F, origin=(0, 40, 0))
    F = []; hull_loft(F, RIDGE, closed=False); [patch4(F, [V(-a[0], a[1], s0), V(a[0], a[1], s0), V(b[0], b[1], s1), V(-b[0], b[1], s1)], (0, 1, 0)) for (s0, h0), (s1, h1) in zip(RIDGE, RIDGE[1:]) for a, b in ((h0[0], h1[0]),)]; cap(F, RIDGE[0], -1, 'trim', 's1'); cap(F, RIDGE[-1], 1, O, 's1'); m.mesh('spine', F, origin=(0, 52, 0))
    F = []; tube_loft(F, [(14.0, hexa(.34, 2.06, 2.66)), (17.4, hexa(.335, 2.04, 2.57)), (18.7, hexa(.31, 2.13, 2.60)), (19.4, hexa(.24, 2.23, 2.60)), (20.0, hexa(.05, 2.38, 2.46))], mat=belly, cap1='white'); m.mesh('tail_sting', F, origin=V(0, 2.3, 17.5))
def bell(F, C, L, n=8):
    """Нутро сопла: гладкая глубокая воронка без лопаток."""
    R = [[(C[0] + r * math.cos(math.tau * (i + .5) / n), C[1] + r * math.sin(math.tau * (i + .5) / n), z) for i in range(n)] for z, r in L]; K_ = ('h1', 'h2', 'a', 'b', 's1', 's2', 'd')
    for k, (A, B) in enumerate(zip(R, R[1:])):
        for i in range(n):
            j = (i + 1) % n; o = np.mean([A[i], A[j], B[j], B[i]], 0) - (*C, 0); o[2] = 0; l = o[1] / np.linalg.norm(o); t = min(6, (1 if l < -.8 else 2 if l < -.3 else 3 if l < .5 else 4) + k * 2)
            F.append(f([A[i], A[j], B[j], B[i]], tuple(-o), 'soot', lambda p, t=t: p.fill(K_[t]), bevel=False))
    F.append(f(R[-1], (0, 0, 1), 'soot', lambda p: p.fill('0a0b0c'), bevel=False))
def ring_(F, A, B, mat, tone=None, deco=None, out=None):
    c = np.mean(A + B, 0)
    for i in range(len(A)):
        j = (i + 1) % len(A); o = np.mean([A[i], A[j], B[j], B[i]], 0) - c; o[2] = 0; l = o[1] / max(1e-6, np.linalg.norm(o)); K_ = ('h1', 'h2', 'a', 'b', 's1', 's2'); t = tone and K_[max(0, min(5, K_.index(tone) - (l > .5) + (l < -.5)))]
        F.append(f([A[i], A[j], B[j], B[i]], tuple(o) if out is None else out, mat, (lambda p, d=deco, l=l: (d(p), shade(p, 1.1 if l > .5 else .86 if l < -.5 else 1))) if deco else (lambda p, t=t: p.fill(t)), bevel=False, **(dict(v_axis=(0, 0, 1)) if out is None else {})))
def engines(m):
    o = [(.57, 2.30), (.66, 1.30), (.76, 1.20), (1.46, 1.20), (1.60, 1.34), (1.60, 1.98), (1.56, 2.36)]; lip = lambda y: 8.22 + (2.24 - y) * 1.42; cx, cy = np.mean(o, 0); inn = lambda q: [(x + (cx - x) * q, y + (cy - y) * q) for x, y in o]
    ST = [(10.4, [(.56, 2.32), (.66, 1.30), (.76, 1.20), (1.46, 1.20), (1.60, 1.34), (1.60, 2.0), (1.56, 2.38)]), (13.4, [(.54, 2.32), (.62, 1.36), (.76, 1.22), (1.46, 1.22), (1.60, 1.38), (1.60, 2.0), (1.58, 2.42)]), (15.4, [(.54, 2.36), (.56, 1.72), (.86, 1.28), (1.54, 1.28), (1.80, 1.60), (1.80, 2.10), (1.66, 2.48)]), (16.7, [(.66, 2.38), (.66, 1.74), (.97, 1.42), (1.47, 1.42), (1.78, 1.74), (1.78, 2.18), (1.47, 2.50)])]
    for s, n in ((-1, 'l'), (1, 'r')):
        T = lambda h, z: [V(s * x, y, z(y) if callable(z) else z) for x, y in h]; R = [T(o, lip)] + [T(h, z) for z, h in ST]; F = []
        for A, B in zip(R, R[1:]):
            for i in range(6): c = np.mean(A + B, 0); w = np.mean([A[i], A[i + 1], B[i + 1], B[i]], 0) - c; w[2] = 0; patch4(F, [A[i], A[i + 1], B[i + 1], B[i]], w, 'low')
        dn = lambda h: [(x, y - (.09 if y > 2.1 else 0)) for x, y in h]; n0, n1, n2 = T(dn(inn(.08)), lip), T(dn(inn(.10)), 10.4), T(dn(inn(.18)), 12.2)                         # потолок канала ниже брюха
        for i in range(7):
            j = (i + 1) % 7; F.append(f([R[0][i], R[0][j], n0[j], n0[i]], (0, -.4, -1), 'steel', lambda p: p.fill('s1'), bevel=False)); dk = lambda p, k0: (p.fill('a'), (lambda Z, Y: ([tone_at(p, Z > zs(q), t) for q, t in ((9.3, 'b'), (9.9, 's1'), (10.6, 's2'), (11.4, 'd'))], k0 == 0 and tone_at(p, (np.mod(np.floor(Y), 4) == 0) & (Z < zs(10.2)), 'h1')))(where(p)[2], where(p)[1]))
            for k0, (A, B) in enumerate(((n0, n1), (n1, n2))): w = np.mean(A, 0) - np.mean([A[i], A[j]], 0); w[2] = 0; patch4(F, [A[i], A[j], B[j], B[i]], w, 'iron', deco=lambda p, k0=k0: dk(p, k0))
        F.append(f(n2, (0, 0, -1), 'iron', lambda p: p.fill('d'), bevel=False)); m.mesh('intake_' + n, F, origin=V(s * 1.1, 1.8, 11))
        F = []; X0, X1, yb = 1.575, 2.668, 1.74; b0, b1 = 10.62, 13.42; mir = lambda h: [(s * x, y) for x, y in h]; k = dict(mat=lambda y: 'low')                                                       # гондола ниши основной стойки
        tube_loft(F, [(9.95, mir(rc(1.52, 2.10, 2.28, 2.50))), (b0, mir(rc(X0, X1, yb, 2.50)))], **k, cap0='low'); tube_loft(F, [(b1, mir(rc(X0, X1, yb, 2.50))), (13.98, mir(rc(1.58, 2.10, 2.12, 2.46)))], **k, cap1='low')
        for x, g in ((X0, -s), (X1, s)): patch4(F, [V(s * x, 2.50, b0), V(s * x, 2.50, b1), V(s * x, yb, b1), V(s * x, yb, b0)], (g, 0, 0), 'low')
        xs = sorted((s * 1.63 * 16, s * 2.64 * 16)); xo = sorted((s * X0 * 16, s * X1 * 16)); w = rect(xs[0], zs(10.68), xs[1], zs(13.38)); F += sheet(rect(xo[0], zs(b0), xo[1], zs(b1)), flat(yb * 16), (0, -1, 0), H=[w], mat='low', rim=False); bay(F, w, yb * 16, 2.44 * 16); m.mesh('gear_fairing_' + n, F, origin=V(s * 2.1, 2.1, 12))
        F = []; Q = [octo(s * EX, EY, r, z) for r, z in ((.50, 16.0), (.585, 16.5), (.60, 17.1), (.585, 17.62))]                                                                                     # отсек двигателя, светлый металл
        def plate_(p): p.fill('a'); Z = where(p)[2]; [tone_at(p, line_at(Z, zs(q)), 's1') for q in (16.55, 16.95, 17.4)]; [tone_at(p, line_at(Z, zs(q) + 1), 'h1') for q in (16.55, 16.95, 17.4)]; p.rect(0, 0, 1, p.h, 's1'); p.w > 6 and p.h > 12 and p.rect(p.w // 2 - 1, p.h // 2, 3, 3, 'c0')
        for A, B in zip(Q, Q[1:]): ring_(F, A, B, 'bare', None, plate_)
        F.append(f(Q[0], (0, 0, -1), 'bare', tone='s1', bevel=False)); m.mesh('nacelle_' + n, F, origin=V(s * EX, EY, 16.8)); P0 = V(s * EX, EY, 17.6)
        with m.group('nozzle_' + n, P0):
            F = []; Q = [octo(s * EX, EY, r, z) for r, z in ((.575, 17.58), (.58, 18.0), (.565, 18.02), (.45, 19.12), (.405, 19.12))]
            petal = lambda p: (p.fill('a'), [p.rect(i, 0, 1, p.h, 's2') for i in range(0, p.w, 4)], [p.rect(i, 0, 1, p.h, 'h1') for i in range(1, p.w, 4)], p.rect(0, p.h - 2, p.w, 1, 's2'))
            ring_(F, Q[0], Q[1], 'hot', None, petal); ring_(F, Q[1], Q[2], 'hot', 's2', out=(0, 0, 1)); ring_(F, Q[2], Q[3], 'hot', None, petal); ring_(F, Q[3], Q[4], 'hot', 'h1', out=(0, 0, 1)); c = V(s * EX, EY, 0); bell(F, c[:2], [(zs(z), r * 16) for z, r in ((19.12, .405), (18.5, .43), (17.9, .41), (17.0, .32))]); m.mesh('nozzle_' + n, F, origin=P0)
def airbrake(m):
    """Тормозной щиток на гаргроте, петля спереди."""
    s0, s1, sm = 8.45, 10.7, 9.35; at_ = lambda s, e: (lambda a, b, c, d: [(-c, d + e * .7), (-a, b + e), (a, b + e), (c, d + e * .7)])(*[float(np.interp(s, [r[0] for r in RIDGE], [r[1][i][j] for r in RIDGE])) for i, j in ((0, 0), (0, 1), (1, 0), (1, 1))]); L = lambda s, e: [V(x, y, s) for x, y in at_(s, e)]; P = tuple(U3(V(0, at_(s0, 0)[1][1], s0))); F = []
    for a, b in ((s0, sm), (sm, s1)):
        A, B, C, D = L(a, .035), L(b, .035), L(a, .012), L(b, .012)
        for i, o in enumerate(((-1, 1, 0), (0, 1, 0), (1, 1, 0))): patch4(F, [A[i], A[i + 1], B[i + 1], B[i]], o, O); patch4(F, [C[i], C[i + 1], D[i + 1], D[i]], tuple(-U3(o)), 'bare', deco=lambda p: (p.fill('s1'), p.edge()))
        for i, g in ((0, -1), (3, 1)): F.append(f([A[i], B[i], D[i], C[i]], (g, 0, 0), O, tone='s1', bevel=False))
    for s, g in ((s0, -1), (s1, 1)): A, C = L(s, .035), L(s, .012); [F.append(f([A[i], A[i + 1], C[i + 1], C[i]], (0, 0, g), O, tone='s1', bevel=False)) for i in range(3)]
    with m.group('airbrake', P): m.mesh('airbrake', F, origin=P)

# ---------------------------------------------------------------- фонарь
SEC = {4.15: (.491, 3.163, 3.71), 5.20: (.468, 3.314, 3.84), 6.07: (.435, 3.30, 3.70)}
def ring3(s): x, y, yt = SEC[s]; return [V(x, y, s), V(x * .93, y + (yt - y) * .60, s), V(x * .50, yt, s)]
def canopy(m):
    F = []; mir = lambda q, s: (q[0] * s, q[1], q[2]); b = ring3(4.15); A0 = V(.20, 3.13, 3.16); A1 = V(.40, 3.0, 3.36); k = .9
    gpane(F, [mir(A0, -1), A0, b[2], mir(b[2], -1)], (0, 1, -1), (k, None, 1.2, None), glint=False)
    for s in SX:
        gpane(F, [mir(A0, s), mir(A1, s), mir(b[2], s)], (s, 1, -.8), (k, None, None), glint=False); gpane(F, [mir(A1, s), mir(b[1], s), mir(b[2], s)], (s, .7, -.6), (None, 1.2, None), glint=False); gpane(F, [mir(A1, s), mir(b[0], s), mir(b[1], s)], (s, .3, -.3), (k, 1.2, None), glint=False)
        I = [V(.40, 3.0, 3.36), V(.491, 3.163, 4.15)]; J = [V(.427, 2.985, 3.35), V(.491, 3.153, 4.15)]; patch4(F, [mir(I[0], s), mir(I[1], s), mir(J[1], s), mir(J[0], s)], (0, 1, 0), O)
    m.mesh('windscreen', F, origin=V(0, 3.3, 3.8))
    with m.group('canopy', HOOD):
        F = []; K = [[(p[0], p[1], p[2] + .18) for p in b], ring3(5.20), ring3(6.07)]
        def pane(Q, o, fr, T1, f1, T2, f2, gl): gpane(F, Q, o, fr, glint=gl) if planar(*Q) else [gpane(F, T, o, fq, glint=False) for T, fq in ((T1, f1), (T2, f2))]
        for j, (A, B) in enumerate(zip(K, K[1:])):
            e0, e1 = (1.2, .5) if j == 0 else (.5, 1.2)
            for s in SX:
                a, q = [mir(t, s) for t in A], [mir(t, s) for t in B]
                pane([a[0], q[0], q[1], a[1]], (s, .3, 0), (1.0, e1, 0, e0), [a[0], q[0], q[1]], (1.0, e1, None), [a[0], q[1], a[1]], (None, 0, e0), j == 0); pane([a[1], q[1], q[2], a[2]], (s, 1, 0), (0, e1, 0, e0), [a[1], q[1], q[2]], (0, e1, None), [a[1], q[2], a[2]], (None, 0, e0), True)
            gpane(F, [mir(A[2], -1), A[2], B[2], mir(B[2], -1)], (0, 1, 0), (e0, 0, e1, 0), glint=False)
        m.mesh('canopy', F, origin=HOOD)
def planar(a, b, c, d): n = np.cross(U3(b) - a, U3(c) - a); return abs((U3(d) - a) @ n / np.linalg.norm(n)) < .1
def details(m):
    B = Bag(); bx = lambda a, b, mat, d=None, **k: B.box(tuple(min(p, q) for p, q in zip(V(*a), V(*b))), tuple(max(p, q) for p, q in zip(V(*a), V(*b))), mat, d, **k)
    bx((-.035, 2.0, -.4), (.035, 2.07, .12), 'steel', hide='s'); bx((-.016, 2.018, -1.1), (.016, 2.052, -.4), 'steel', hide='s'); bx((.11, 3.08, 2.86), (.25, 3.22, 3.1), 'iron', dict(u=lambda p: p.edge())); bx((.13, 3.1, 2.82), (.23, 3.21, 2.86), 'red', dict(n=lambda p: p.edge()), hide='s')                                          # ПВД и ОЛС
    bx((-.62, 2.80, 3.0), (-.53, 2.89, 3.7), 'steel'); bx((.70, 2.575, 5.75), (.84, 2.69, 6.7), 'white', dict(n=lambda p: p.fill('d'))); bx((.73, 2.60, 5.68), (.81, 2.66, 5.75), 'iron', dict(n=lambda p: p.fill('d')))                                                                         # штанга заправки слева, пушка справа
    bx((-.016, 3.50, 7.75), (.016, 3.90, 7.92), 'steel', rot=(-28, 0, 0), o=V(0, 3.52, 7.83)); bx((-.04, 2.86, 12.55), (.04, 2.95, 12.7), 'red', dict.fromkeys('unsew', lambda p: lens(p, 'stop')), hide='d')
    for s in SX:
        bx((s * .60, 2.70, 3.3), (s * .78, 2.72, 3.4), 'steel'); bx((s * .74, 2.69, 2.95), (s * .775, 2.725, 3.4), 'white'); bx((s * .55, 3.07, 6.35), (s * .74, 3.10, 6.45), 'steel'); bx((s * .72, 3.06, 5.95), (s * .755, 3.11, 6.45), 'white')                                               # датчики на бортах
        for i in range(5): bx((s * 1.598, 1.72, 9.42 + i * .2), (s * 1.612, 1.92, 9.54 + i * .2), 'iron', {k: (lambda p: p.fill('d')) for k in 'ew'})
    B.put(m, 'nose_detail', (0, 40, -90))
def hook(m):
    """Посадочный гак под хвостовой балкой."""
    P = V(0, 1.98, 17.75)
    with m.group('hook', P):
        B = Bag(); x, y, z = P; long_ = lambda p: (p.fill('a'), [p.rect(*((i, 0, 3, p.h) if p.w > p.h else (0, i, p.w, 3)), 'd') for i in range(3, max(p.w, p.h), 6)])
        B.box((-.7, y - .8, z - .6), (.7, y + .4, z + 25), 'white', dict.fromkeys('udew', long_)); B.box((-1.3, y - 1.8, z + 25), (1.3, y + .5, z + 28), 'rubber', dict.fromkeys('nsewud', lambda p: p.edge())); B.put(m, 'hook', P)
