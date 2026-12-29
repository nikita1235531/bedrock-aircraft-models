"""Фюзеляж с широкой носовой частью, заборники, мотогондолы, сопла, остекление, хвостовая балка, мелочь."""
from geo import *
fr = lambda z, h: (z + 9.25, [(x, y - LIFT) for x, y in h])
def bill(z, w, yc, h, yb):
    """Сечение плоского носа: купол над острым ребром, ребро почти у дна, как утиный клюв. К концу клюв опущен."""
    d = .05 * max(0, -6.54 - z); yc, yb = yc - d, yb - d
    c = lambda t: (w * math.cos(math.radians(t)), yc + h * math.sin(math.radians(t))); return z, [c(78), c(48), c(20), (w, yc), (w, yc - min(.035, (yc - yb) * .4)), (w * .64, yb + (yc - yb) * .22), (w * .34, yb)]
FRONT = [fr(*k) for k in [bill(-10.35, .10, 2.00, .05, 1.965), bill(-10.15, .25, 2.005, .11, 1.935), bill(-9.83, .42, 2.02, .21, 1.89), bill(-9.36, .60, 2.045, .35, 1.84), bill(-8.73, .74, 2.08, .51, 1.80), bill(-7.95, .88, 2.13, .67, 1.775), bill(-7.07, .96, 2.19, .78, 1.765),
         (-6.77, [(.18, 3.03), (.50, 2.83), (.90, 2.48), (.975, 2.21), (.975, 2.175), (.64, 1.86), (.33, 1.765)]), (-6.54, [(.70, 2.605), (.80, 2.56), (.93, 2.42), (.985, 2.225), (.985, 2.19), (.64, 1.86), (.34, 1.765)]),
         (-5.41, [(.755, 2.74), (.86, 2.70), (.98, 2.55), (1.02, 2.32), (1.02, 2.285), (.67, 1.86), (.37, 1.765)]), (-4.87, [(.79, 2.86), (.89, 2.81), (1.01, 2.64), (1.045, 2.37), (1.045, 2.335), (.68, 1.87), (.37, 1.763)]), (-3.94, [(.85, 3.07), (.94, 3.00), (1.05, 2.80), (1.10, 2.47), (1.10, 2.43), (.68, 1.90), (.37, 1.76)]),
         (-2.90, [(.86, 3.04), (.98, 2.98), (1.14, 2.84), (1.30, 2.61), (1.30, 2.56), (.70, 2.00), (.37, 1.76)]), (-2.00, [(.88, 3.02), (1.02, 2.95), (1.36, 2.86), (1.64, 2.73), (1.64, 2.66), (.71, 2.20), (.37, 1.76)]), (-1.30, [(.86, 3.00), (1.05, 2.95), (1.40, 2.88), (1.71, 2.795), (1.71, 2.715), (.72, 2.42), (.37, 1.76)])]]
REAR = [(8.97, [(.42, 3.17), (.68, 2.93), (1.10, 2.74), (1.78, 2.55), (1.78, 2.47), (1.05, 2.28), (.34, 2.18)]), (9.86, [(.405, 3.04), (.665, 2.87), (1.20, 2.74), (2.46, 2.578), (2.46, 2.485), (1.45, 2.31), (.34, 2.195)]), (10.58, [(.39, 2.94), (.65, 2.82), (1.20, 2.73), (2.60, 2.60), (2.60, 2.49), (1.45, 2.31), (.34, 2.20)]),
        (13.42, [(.32, 2.74), (.58, 2.715), (1.20, 2.695), (2.10, 2.59), (2.10, 2.45), (1.50, 2.26), (.34, 2.18)]), (15.2, [(.29, 2.68), (.54, 2.67), (1.20, 2.68), (2.05, 2.56), (2.05, 2.42), (1.50, 2.20), (.34, 2.12)]), (16.6, [(.28, 2.63), (.50, 2.60), (1.05, 2.58), (1.80, 2.48), (1.80, 2.36), (1.40, 2.16), (.32, 2.06)]),
        (17.4, [(.27, 2.56), (.34, 2.51), (.48, 2.43), (.62, 2.34), (.62, 2.22), (.48, 2.08), (.28, 2.02)]), (18.1, [(.22, 2.47), (.29, 2.42), (.33, 2.35), (.335, 2.30), (.335, 2.22), (.31, 2.12), (.20, 2.05)])]
RIDGE = [fr(*k) for k in [(-3.925, [(.25, 3.985), (.64, 3.67), (.855, 3.05)]), (-3.0, [(.27, 4.08), (.69, 3.75), (.93, 3.02)]), (-1.8, [(.29, 4.11), (.72, 3.76), (.97, 2.98)]), (-.2, [(.28, 3.96), (.68, 3.64), (.95, 2.95)]), (2.0, [(.27, 3.58), (.58, 3.38), (.82, 2.92)]), (4.0, [(.26, 3.32), (.52, 3.16), (.70, 2.88)]), (6.0, [(.25, 3.20), (.48, 3.07), (.58, 2.84)]), (7.6, [(.24, 3.18), (.45, 3.04), (.47, 2.80)])]]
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
    F = []; H = FRONT + REAR; hull_loft(F, H, mat=belly, skip=lambda k, i: (8 <= k <= 10 and i == -1) or (11 <= k <= 13 and i == 6) or (k in (16, 17) and i == 4)); cap(F, H[0], -1, 'steel'); q = H[-1][1]
    [F.append(f([V(-a[0], a[1], 18.1), V(a[0], a[1], 18.1), V(b[0], b[1], 18.1), V(-b[0], b[1], 18.1)], (0, 0, 1), O, tone='s1', bevel=False)) for a, b in zip(q, q[1:])]
    w = rect(-.345 * 16, zs(5.43), .345 * 16, zs(7.85)); F += sheet(rect(-.37 * 16, zs(5.31), .37 * 16, zs(7.95)), flat(Yg(1.51)), (0, -1, 0), H=[w], mat='low', rim=False); bay(F, w, Yg(1.51), Yg(2.47)); m.mesh('fuselage', F, origin=(0, 40, 0))
    F = []; hull_loft(F, RIDGE, closed=False); [patch4(F, [V(-a[0], a[1], s0), V(a[0], a[1], s0), V(b[0], b[1], s1), V(-b[0], b[1], s1)], (0, 1, 0)) for (s0, h0), (s1, h1) in zip(RIDGE, RIDGE[1:]) for a, b in ((h0[0], h1[0]),)]; cap(F, RIDGE[0], -1, 'trim', 's1'); cap(F, RIDGE[-1], 1, O, 's1'); m.mesh('spine', F, origin=(0, 52, 0))
    F = []; tube_loft(F, [(z + 9.25, hexa(w_, a - LIFT, b - LIFT)) for z, w_, a, b in ((5.2, .36, 2.34, 2.98), (7.4, .46, 2.33, 3.17), (10.6, .46, 2.34, 3.17), (11.9, .43, 2.36, 3.13), (12.5, .32, 2.46, 3.03), (12.85, .12, 2.65, 2.86))], mat=belly, cap1='white'); m.mesh('tail_sting', F, origin=V(0, 2.3, 17.5))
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
        n0, n1, n2 = T(inn(.08), lip), T(inn(.10), 10.4), T(inn(.18), 12.2)
        for i in range(7):
            j = (i + 1) % 7; F.append(f([R[0][i], R[0][j], n0[j], n0[i]], (0, -.4, -1), 'steel', lambda p: p.fill('s1'), bevel=False)); dk = lambda p, k0: (p.fill('a'), (lambda Z, Y: ([tone_at(p, Z > zs(q), t) for q, t in ((9.3, 'b'), (9.9, 's1'), (10.6, 's2'), (11.4, 'd'))], k0 == 0 and tone_at(p, (np.mod(np.floor(Y), 4) == 0) & (Z < zs(10.2)), 'h1')))(where(p)[2], where(p)[1]))
            for k0, (A, B) in enumerate(((n0, n1), (n1, n2))): w = np.mean(A, 0) - np.mean([A[i], A[j]], 0); w[2] = 0; patch4(F, [A[i], A[j], B[j], B[i]], w, 'iron', deco=lambda p, k0=k0: dk(p, k0))
        F.append(f(n2, (0, 0, -1), 'iron', lambda p: p.fill('d'), bevel=False)); m.mesh('intake_' + n, F, origin=V(s * 1.1, 1.8, 11))
        F = []; X0, X1, yb = 1.575, 2.668, 1.74; b0, b1 = 9.92, 13.42; mir = lambda h: [(s * x, y) for x, y in h]; k = dict(mat=lambda y: 'low')                                                       # гондола ниши основной стойки
        tube_loft(F, [(9.25, mir(rc(1.52, 1.72, 2.30, 2.50))), (b0, mir(rc(X0, X1, yb, 2.50)))], **k, cap0='low'); tube_loft(F, [(b1, mir(rc(X0, X1, yb, 2.50))), (13.94, mir(rc(1.58, 2.10, 2.12, 2.46)))], **k, cap1='low')
        patch4(F, [V(s * 2.25, 2.499, b0), V(s * X1, 2.499, b0), V(s * X1, 2.499, 11.6), V(s * 2.25, 2.499, 11.6)], (0, 1, 0), O)
        for x, g in ((X0, -s), (X1, s)): patch4(F, [V(s * x, 2.50, b0), V(s * x, 2.50, b1), V(s * x, yb, b1), V(s * x, yb, b0)], (g, 0, 0), 'low')
        xs = sorted((s * 1.63 * 16, s * 2.64 * 16)); xo = sorted((s * X0 * 16, s * X1 * 16)); w = rect(xs[0], zs(9.99), xs[1], zs(13.36)); F += sheet(rect(xo[0], zs(b0), xo[1], zs(b1)), flat(Yg(yb)), (0, -1, 0), H=[w], mat='low', rim=False); bay(F, w, Yg(yb), Yg(2.44)); m.mesh('gear_fairing_' + n, F, origin=V(s * 2.1, 2.1, 12))
        F = []; Q = [octo(s * EX, EY, r, z) for r, z in ((.50, 16.0), (.585, 16.5), (.60, 17.1), (.585, 17.62))]                                                                                     # отсек двигателя, светлый металл
        def plate_(p): p.fill('a'); Z = where(p)[2]; [tone_at(p, line_at(Z, zs(q)), 's1') for q in (16.55, 16.95, 17.4)]; [tone_at(p, line_at(Z, zs(q) + 1), 'h1') for q in (16.55, 16.95, 17.4)]; p.rect(0, 0, 1, p.h, 's1'); p.w > 6 and p.h > 12 and p.rect(p.w // 2 - 1, p.h // 2, 3, 3, 'c0')
        for A, B in zip(Q, Q[1:]): ring_(F, A, B, 'bare', None, plate_)
        F.append(f(Q[0], (0, 0, -1), 'bare', tone='s1', bevel=False)); m.mesh('nacelle_' + n, F, origin=V(s * EX, EY, 16.8)); P0 = V(s * EX, EY, 17.6)
        with m.group('nozzle_' + n, P0):
            F = []; Q = [octo(s * EX, EY, r, z) for r, z in ((.575, 17.58), (.58, 18.0), (.565, 18.02), (.45, 19.12), (.405, 19.12))]
            petal = lambda p: (p.fill('a'), [p.rect(i, 0, 1, p.h, 's2') for i in range(0, p.w, 4)], [p.rect(i, 0, 1, p.h, 'h1') for i in range(1, p.w, 4)], p.rect(0, p.h - 2, p.w, 1, 's2'))
            ring_(F, Q[0], Q[1], 'hot', None, petal); ring_(F, Q[1], Q[2], 'hot', 's2', out=(0, 0, 1)); ring_(F, Q[2], Q[3], 'hot', None, petal); ring_(F, Q[3], Q[4], 'hot', 'h1', out=(0, 0, 1)); c = V(s * EX, EY, 0); bell(F, c[:2], [(zs(z), r * 16) for z, r in ((19.12, .405), (18.5, .43), (17.9, .41), (17.0, .32))]); m.mesh('nozzle_' + n, F, origin=P0)

# ---------------------------------------------------------------- остекление: лобовое из двух половин, по окну с каждого борта, крыша глухая
R0 = [(.70, 2.605, -6.56), (.50, 2.83, -6.76), (.18, 3.03, -6.77)]; R1 = [(.755, 2.74, -5.42), (.66, 3.40, -5.04), (.24, 3.83, -4.80)]; R2 = [(.85, 3.07, -3.94), (.64, 3.67, -3.94), (.25, 3.985, -3.94)]
mix = lambda a, b, t: tuple(p + (q - p) * t for p, q in zip(a, b))
def pane4(F, Q, o, fr, gl=False):
    if planar(*Q): return gpane(F, Q, o, fr, glint=gl)
    gpane(F, Q[:3], o, (fr[0], fr[1], None), glint=False); gpane(F, [Q[0], Q[2], Q[3]], o, (None, fr[2], fr[3]), glint=False)
def metal(F, Q, o):
    """Глухой лист обшивки: снаружи краска самолёта, изнутри отделка кабины."""
    n = np.cross(U3(Q[2]) - Q[0], U3(Q[3]) - Q[1]); n = n / np.linalg.norm(n) * (1 if n @ U3(o) > 0 else -1); patch4(F, Q, o, O); patch4(F, [tuple(U3(q) - n * .8) for q in Q], tuple(-n), 'trim', deco=lambda p: (p.fill('b'), p.edge()))
def canopy(m):
    F = []; P = lambda q, s: W_(q[0] * s, q[1], q[2]); g2 = [mix(a, b, .74) for a, b in zip(R1, R2)]; q1, q2 = mix(R1[1], R1[2], .80), mix(g2[1], g2[2], .80); c0, c1 = (.05, R0[2][1], R0[2][2]), (.05, R1[2][1], R1[2][2])
    for s in SX:
        pane4(F, [P(q, s) for q in (R0[0], R1[0], R1[1], R0[1])], (s, .5, -.3), (.9, .7, 0, .9)); pane4(F, [P(q, s) for q in (R0[1], R1[1], R1[2], R0[2])], (s * .6, 1, -.6), (0, .7, 0, .9), True); pane4(F, [P(q, s) for q in (R0[2], R1[2], c1, c0)], (0, 1, -.5), (0, .7, .4, .9))
        pane4(F, [P(q, s) for q in (R1[0], g2[0], g2[1], R1[1])], (s, .3, 0), (.9, .7, 0, .7)); pane4(F, [P(q, s) for q in (R1[1], g2[1], q2, q1)], (s, 1, 0), (0, .7, .7, .7), True)
        metal(F, [P(q, s) for q in (g2[0], R2[0], R2[1], g2[1])], (s, .3, 0)); metal(F, [P(q, s) for q in (g2[1], R2[1], R2[2], g2[2])], (s, 1, 0)); metal(F, [P(q, s) for q in (q1, q2, g2[2], R1[2])], (s, 1, 0))
    metal(F, [P(R1[2], -1), P(R1[2], 1), P(R2[2], 1), P(R2[2], -1)], (0, 1, 0)); a, b = U3(P(c0, 1)), U3(P(c1, 1)); mx = U3((-1, 1, 1)); u = U3((0, .25, -.12)); d = U3((0, -.9, .4))                                              # стойка посередине
    F += [f([tuple(a + u), tuple(b + u), tuple((b + u) * mx), tuple((a + u) * mx)], (0, 1, -.5), 'frame', lambda p: p.edge(), bevel=False), f([tuple(a + d), tuple(b + d), tuple((b + d) * mx), tuple((a + d) * mx)], (0, -1, .5), 'trim', lambda p: p.fill('a'), bevel=False)] + [f([tuple(q * U3((s, 1, 1))) for q in (a + u, b + u, b + d, a + d)], (s, 0, 0), 'frame', tone='s1', bevel=False) for s in SX]
    for s in SX:                                                                              # юбка под рамами: щелей между стеклом и бортом нет
        Q = [U3(P(q, s)) for q in ((0, R0[2][1], R0[2][2]), R0[2], R0[1], R0[0], R1[0], g2[0], R2[0])]
        for i, (a, b) in enumerate(zip(Q, Q[1:])):
            o = (s * .3, 0, -1) if i < 3 else (s, 0, 0); d = U3((0, -1.5, .5) if i < 3 else (s * .2, -1.5, 0)); a, b = a - U3(o) * .12, b - U3(o) * .12; q = [tuple(a), tuple(b), tuple(b + d), tuple(a + d)]; [F.append(f(t, tuple(U3(o) * k), 'trim', lambda p: p.fill('s1'), bevel=False)) for t in (q[:3], [q[0], q[2], q[3]]) for k in SX]
    m.mesh('glazing', F, origin=W_(0, 3.3, -5.2))
def planar(a, b, c, d): n = np.cross(U3(b) - a, U3(c) - a); return abs((U3(d) - a) @ n / np.linalg.norm(n)) < .1
def details(m):
    B = Bag(); bx = lambda a, b, mat, d=None, **k: B.box(tuple(min(p, q) for p, q in zip(W_(*a), W_(*b))), tuple(max(p, q) for p, q in zip(W_(*a), W_(*b))), mat, d, **k); dk = lambda p: p.fill('d')
    bx((-.035, 1.775, -10.75), (.035, 1.845, -10.23), 'steel', hide='s'); bx((-.016, 1.794, -11.5), (.016, 1.826, -10.77), 'steel', hide='s'); bx((-.02, 3.03, -7.5), (.02, 3.07, -6.95), 'steel'); bx((-.016, 2.86, -7.2), (.016, 3.035, -7.1), 'steel')                            # ПВД на носу и у стекла
    bx((1.02, 2.80, -3.30), (1.20, 2.92, -2.30), 'leg', dict(n=dk)); bx((1.07, 2.825, -3.40), (1.15, 2.895, -3.30), 'leg', dict(n=dk)); bx((-.83, 2.58, -6.9), (-.72, 2.68, -5.7), 'steel')                                                                             # пушка справа, штанга заправки слева
    bx((-.018, 4.06, -1.6), (.018, 4.55, -1.4), 'steel', rot=(-26, 0, 0), o=W_(0, 4.06, -1.5)); bx((-.04, 3.40, 3.0), (.04, 3.50, 3.15), 'red', dict.fromkeys('unsew', lambda p: lens(p, 'stop')), hide='d'); bx((-.015, 1.60, -6.9), (.015, 1.80, -6.65), 'steel')
    for s in SX:
        bx((s * .88, 2.35, -7.2), (s * 1.12, 2.38, -7.1), 'steel'); bx((s * 1.09, 2.345, -7.5), (s * 1.125, 2.385, -7.1), 'leg'); bx((s * 1.598, 1.67, .55), (s * 1.612, 1.87, .67), 'leg', {k: dk for k in 'ew'})
        for i in range(4): bx((s * 1.598, 1.67, .75 + i * .2), (s * 1.612, 1.87, .87 + i * .2), 'leg', {k: dk for k in 'ew'})
        for i in range(6): bx((s * .30, 3.09, 10.75 + i * .14), (s * .40, 3.13, 10.83 + i * .14), 'leg', dict(u=dk))
    B.put(m, 'nose_detail', (0, 40, -110))
