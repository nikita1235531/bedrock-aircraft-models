"""Фюзеляж с широкой носовой частью, заборники, мотогондолы, сопла, остекление, хвостовая балка, мелочь."""
from geo import *
from nozzle import nozzle, engine_tube
from glazing import *
fr = lambda z, h: (z + 9.25, [(x, y - LIFT) for x, y in h])
def bill(z, w, yc, h, yb):
    """Сечение плоского носа: купол над острым ребром, ребро почти у дна, как утиный клюв."""
    c = lambda t: (w * math.cos(math.radians(t)), yc + h * math.sin(math.radians(t))); return z, [c(78), c(48), c(20), (w, yc), (w, yc - min(.035, (yc - yb) * .4)), (w * .64, yb + (yc - yb) * .22), (w * .34, yb)]
FRONT = [fr(*k) for k in [bill(-9.95, .37, 1.80, .08, 1.71), bill(-9.77, .46, 1.81, .15, 1.685), bill(-9.35, .58, 1.845, .29, 1.665), bill(-8.80, .72, 1.91, .43, 1.66), bill(-8.30, .82, 1.98, .55, 1.665), bill(-7.70, .905, 2.08, .675, 1.69),
         (-7.07, [(.20, 2.955), (.765, 2.655), (.905, 2.44), (.96, 2.185), (.96, 2.15), (.61, 1.825), (.33, 1.725)]), (-6.77, [(.18, 3.03), (.785, 2.66), (.92, 2.455), (.975, 2.21), (.975, 2.175), (.63, 1.845), (.33, 1.745)]), (-6.54, [(.60, 2.80), (.80, 2.67), (.935, 2.46), (.985, 2.23), (.985, 2.195), (.64, 1.865), (.34, 1.765)]),
         (-5.41, [(.755, 2.88), (.845, 2.81), (.98, 2.60), (1.02, 2.34), (1.02, 2.305), (.67, 1.95), (.37, 1.855)]), (-4.87, [(.79, 2.955), (.87, 2.91), (1.01, 2.68), (1.045, 2.395), (1.045, 2.36), (.68, 1.99), (.37, 1.90)]), (-3.94, [(.85, 3.10), (.94, 3.03), (1.05, 2.82), (1.10, 2.49), (1.10, 2.45), (.69, 2.07), (.37, 1.97)]),
         (-2.90, [(.87, 3.07), (.98, 3.00), (1.14, 2.85), (1.30, 2.62), (1.30, 2.57), (.70, 2.14), (.37, 1.97)]), (-2.00, [(.88, 3.03), (1.02, 2.96), (1.36, 2.87), (1.64, 2.73), (1.64, 2.66), (.71, 2.28), (.37, 1.97)]), (-1.30, [(.86, 3.00), (1.05, 2.95), (1.40, 2.88), (1.71, 2.795), (1.71, 2.715), (.72, 2.45), (.37, 1.97)])]]
REAR = [(8.97, [(.42, 3.17), (.68, 2.93), (1.10, 2.74), (1.78, 2.55), (1.78, 2.47), (1.05, 2.28), (.34, 2.18)]), (9.86, [(.405, 3.04), (.665, 2.87), (1.20, 2.74), (2.46, 2.578), (2.46, 2.485), (1.45, 2.31), (.34, 2.195)]), (10.58, [(.39, 2.94), (.65, 2.82), (1.20, 2.73), (2.60, 2.60), (2.60, 2.49), (1.45, 2.31), (.34, 2.20)]),
        (13.42, [(.32, 2.74), (.58, 2.715), (1.20, 2.695), (2.10, 2.59), (2.10, 2.45), (1.50, 2.26), (.34, 2.18)]), (15.2, [(.29, 2.68), (.54, 2.67), (1.20, 2.68), (2.05, 2.56), (2.05, 2.42), (1.50, 2.20), (.34, 2.12)]), (16.6, [(.28, 2.63), (.50, 2.60), (1.05, 2.58), (1.80, 2.48), (1.80, 2.36), (1.40, 2.16), (.32, 2.06)]),
        (17.4, [(.27, 2.56), (.34, 2.51), (.48, 2.43), (.62, 2.34), (.62, 2.22), (.48, 2.08), (.28, 2.02)]), (18.1, [(.22, 2.47), (.29, 2.42), (.33, 2.35), (.335, 2.30), (.335, 2.22), (.31, 2.12), (.20, 2.05)])]
RIDGE = [fr(*k) for k in [(-3.94, [(.25, 4.06), (.64, 3.74), (.85, 3.10)]), (-3.0, [(.27, 4.19), (.70, 3.84), (.94, 3.04)]), (-1.8, [(.29, 4.21), (.73, 3.84), (.98, 2.99)]), (-.2, [(.28, 4.04), (.69, 3.70), (.95, 2.95)]), (2.0, [(.27, 3.63), (.58, 3.42), (.82, 2.92)]), (4.0, [(.26, 3.32), (.52, 3.16), (.70, 2.88)]), (6.0, [(.25, 3.20), (.48, 3.07), (.58, 2.84)]), (7.6, [(.24, 3.18), (.45, 3.04), (.47, 2.80)])]]
EX, EY = 1.22, 2.03
rc = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
def octo(x, y, r, s, n=8): return [V(x + r * math.cos(math.tau * (i + .5) / n), y + r * math.sin(math.tau * (i + .5) / n), s) for i in range(n)]
def hexa(w, y0, y1): c, e = (y0 + y1) / 2, (y1 - y0) * .22; return [(-w, c + e), (-w, c - e), (-w * .5, y0), (w * .5, y0), (w, c - e), (w, c + e), (w * .5, y1), (-w * .5, y1)]
belly = lambda y: O if y > -.3 else 'low'
def cap(F, T, o, mat, tone='a'): h, s = T[1], T[0]; F.append(f([V(x, y, s) for x, y in h] + [V(-x, y, s) for x, y in h[::-1]], (0, 0, o), mat, lambda p: (p.fill(tone), p.edge()), bevel=False))
def bay(F, R, y0, y1, hatch=False):
    """Ниша шасси: стенки с рёбрами и дно темнее."""
    x0, z0, x1, z1 = R[0][0], R[0][1], R[2][0], R[2][1]
    def w(p): p.fill('s1'); Y = where(p)[1]; tone_at(p, Y > y0 + (y1 - y0) * .55, 's2'); [p.rect(i, 0, 1, p.h, 'b') for i in range(3, p.w - 1, 7)]
    for q, o in (([(x0, z0), (x0, z1)], (1, 0, 0)), ([(x1, z0), (x1, z1)], (-1, 0, 0)), ([(x0, z0), (x1, z0)], (0, 0, 1)), ([(x0, z1), (x1, z1)], (0, 0, -1))): F.append(f([(q[0][0], y0, q[0][1]), (q[1][0], y0, q[1][1]), (q[1][0], y1, q[1][1]), (q[0][0], y1, q[0][1])], o, 'well', w, bevel=False))
    hx, h0, h1 = HATCH                                                                                             # потолок ниши, у носовой с люком экипажа
    for a, b, c, d in ((x0, x1, z0, h0), (x0, x1, h1, z1), (x0, -hx, h0, h1), (hx, x1, h0, h1)) if hatch else ((x0, x1, z0, z1),): F.append(f([(a, y1, c), (b, y1, c), (b, y1, d), (a, y1, d)], (0, -1, 0), 'well', lambda p: (p.fill('s2'), [p.rect(0, j, p.w, 1, 'd') for j in range(3, p.h, 7)]), bevel=False))
def deck(F, y1):
    """Пол прохода под гаргротом: верх фюзеляжа с тем же люком и горловина до потолка ниши."""
    hx, h0, h1 = HATCH; Z = [zs(k[0]) for k in FRONT[11:15]]; Y = [Yg(k[1][0][1]) for k in FRONT[11:15]]; X = [k[1][0][0] * 16 for k in FRONT[11:15]]; y = lambda z: float(np.interp(z, Z, Y)); w = lambda z: float(np.interp(z, Z, X)); floor = lambda p: (p.fill('s2'), [p.rect(0, j, p.w, 1, 'd') for j in range(2, p.h, 4)])
    cuts = sorted({*Z, h0, h1})
    for a, b in zip(cuts, cuts[1:]):
        for s, e in (((-w(a), -hx), (-w(b), -hx)), ((hx, w(a)), (hx, w(b)))) if h0 <= a < h1 else (((-w(a), w(a)), (-w(b), w(b))),): F.append(f([(s[0], y(a), a), (s[1], y(a), a), (e[1], y(b), b), (e[0], y(b), b)], (0, 1, 0), 'well', floor, bevel=False))
    for (a, c), (b, d), o in (((-hx, h0), (-hx, h1), (1, 0, 0)), ((hx, h0), (hx, h1), (-1, 0, 0)), ((-hx, h0), (hx, h0), (0, 0, 1)), ((-hx, h1), (hx, h1), (0, 0, -1))): F.append(f([(a, y1, c), (b, y1, d), (b, y(d), d), (a, y(c), c)], o, 'orange', lambda p: p.fill('b'), bevel=False))
def bulkhead(F, R, z, o, mat, paint):
    """Поперечная стенка с проёмом за креслами. R — правая половина контура снизу вверх, в метрах."""
    d, a, b = DOOR; P = lambda q: [(x * 16, y * 16, z) for x, y in q]; top = float(np.interp(d, [x for x, _ in R[::-1]], [y for _, y in R[::-1]])); low = R[0][1]
    for s in SX: F.append(f(P([(s * d, low)] + [(s * x, y) for x, y in R if x > d] + [(s * d, top)]), (0, 0, o), mat, paint, bevel=False))
    if low < a - .01: F.append(f(P([(-d, low), (d, low), (d, a), (-d, a)]), (0, 0, o), mat, paint, bevel=False))
    F.append(f(P([(-d, b), (d, b), (d, top)] + [(x, y) for x, y in R if x <= d] + [(-x, y) for x, y in R[::-1] if x <= d] + [(-d, top)]), (0, 0, o), mat, paint, bevel=False))
def fuselage(m):
    F = []; H = FRONT + REAR; hull_loft(F, H, mat=belly, mats=lambda k, i: 'nose' if k < 6 else 'coam' if k == 7 and i == -1 else 'glare' if (k < 9 and i < 2) or (k < 11 and i < 1) else None, skip=lambda k, i: (8 <= k <= 10 and i == -1) or (11 <= k <= 13 and i == 6) or (k in (16, 17) and i == 4) or (11 <= k <= 13 and i == -1)); cap(F, H[0], -1, 'nose'); q = H[-1][1]
    [F.append(f([V(-a[0], a[1], 18.1), V(a[0], a[1], 18.1), V(b[0], b[1], 18.1), V(-b[0], b[1], 18.1)], (0, 0, 1), O, tone='s1', bevel=False)) for a, b in zip(q, q[1:])]
    w = rect(-.345 * 16, zs(5.35), .345 * 16, zs(7.90)); F += sheet(rect(-.37 * 16, zs(5.31), .37 * 16, zs(7.95)), flat(Yg(1.72)), (0, -1, 0), H=[w], mat='low', rim=False); bay(F, w, Yg(1.72), Yg(2.73), True); deck(F, Yg(2.73)); m.mesh('fuselage', F, origin=(0, 40, 0))
    F = []; hull_loft(F, RIDGE, closed=False); [patch4(F, [V(-a[0], a[1], s0), V(a[0], a[1], s0), V(b[0], b[1], s1), V(-b[0], b[1], s1)], (0, 1, 0)) for (s0, h0), (s1, h1) in zip(RIDGE, RIDGE[1:]) for a, b in ((h0[0], h1[0]),)]; bulkhead(F, [(x, y + LIFT) for x, y in RIDGE[0][1][::-1]], zs(RIDGE[0][0]), -1, 'trim', lambda p: p.fill('s1')); cap(F, RIDGE[-1], 1, O, 's1'); m.mesh('spine', F, origin=(0, 52, 0))
    F = []; tube_loft(F, [(z + 9.25, hexa(w_, a - LIFT, b - LIFT)) for z, w_, a, b in ((5.2, .36, 2.34, 2.98), (7.4, .46, 2.33, 3.17), (10.6, .46, 2.34, 3.17), (11.9, .43, 2.36, 3.13), (12.5, .32, 2.46, 3.03), (12.85, .12, 2.65, 2.86))], mat=belly, cap1=O); m.mesh('tail_sting', F, origin=V(0, 2.3, 17.5))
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
        F.append(f([V(s * x, y, ST[-1][0]) for x, y in ST[-1][1]], (0, 0, 1), 'bare', lambda p: p.fill('s1'), bevel=False))                                    # задний торец канала, из него выходит труба
        F.append(f(n2, (0, 0, -1), 'iron', lambda p: p.fill('d'), bevel=False)); m.mesh('intake_' + n, F, origin=V(s * 1.1, 1.8, 11))
        F = []; X0, X1, yb = 1.575, 2.668, 1.74; b0, b1 = 9.92, 13.42; mir = lambda h: [(s * x, y) for x, y in h]; k = dict(mat=lambda y: 'low')                                                       # гондола ниши основной стойки
        tube_loft(F, [(9.25, mir(rc(1.55, 1.605, 2.38, 2.47))), (b0, mir(rc(X0, X1, yb, 2.50)))], **k, cap0='low'); tube_loft(F, [(b1, mir(rc(X0, X1, yb, 2.50))), (13.94, mir(rc(1.58, 2.10, 2.12, 2.46)))], **k, cap1='low')
        patch4(F, [V(s * 2.25, 2.499, b0), V(s * X1, 2.499, b0), V(s * X1, 2.499, 11.6), V(s * 2.25, 2.499, 11.6)], (0, 1, 0), O)
        for x, g in ((X0, -s), (X1, s)): patch4(F, [V(s * x, 2.50, b0), V(s * x, 2.50, b1), V(s * x, yb, b1), V(s * x, yb, b0)], (g, 0, 0), 'low')
        xs = sorted((s * 1.63 * 16, s * 2.64 * 16)); xo = sorted((s * X0 * 16, s * X1 * 16)); w = rect(xs[0], zs(9.99), xs[1], zs(13.36)); F += sheet(rect(xo[0], zs(b0), xo[1], zs(b1)), flat(Yg(yb)), (0, -1, 0), H=[w], mat='low', rim=False); bay(F, w, Yg(yb), Yg(2.44)); m.mesh('gear_fairing_' + n, F, origin=V(s * 2.1, 2.1, 12))
        F = []; engine_tube(F, V, s * EX, [(12.9, 2.45, .24, 'skin'), (13.8, 2.34, .46, 'skin'), (14.7, 2.275, .57, 'skin'), (15.7, 2.20, .60, 'skin'), (16.6, 2.11, .605, 'bare'), (17.58, 2.03, .598, '')]); m.mesh('nacelle_' + n, F, origin=V(s * EX, EY, 16.8)); P0 = V(s * EX, EY, 17.6)
        with m.group('nozzle_' + n, P0):
            F = []; nozzle(F, s * EX * 16, Yg(EY), [(zs(17.58), 0.6 * 16, 'ring'), (zs(17.76), 0.6 * 16, 'petal'), (zs(18.3), 0.592 * 16, 'petal'), (zs(19.18), 0.5 * 16, '')], [(zs(19.18), 0.405 * 16), (zs(18.7), 0.37 * 16), (zs(18.14), 0.36 * 16)]); m.mesh('nozzle_' + n, F, origin=P0)

# ---------------------------------------------------------------- остекление: лобовое из двух половин, по окну с каждого борта, крыша глухая
R0 = [(.60, 2.805, -6.53), (.42, 2.905, -6.64), (.18, 3.035, -6.77)]; R1 = [(.755, 2.885, -5.42), (.66, 3.43, -5.04), (.24, 3.86, -4.80)]; R2 = [(.85, 3.10, -3.94), (.64, 3.74, -3.94), (.25, 4.06, -3.94)]
mix = lambda a, b, t: tuple(p + (q - p) * t for p, q in zip(a, b))
def pane4(F, Q, o, fr, gl=False): win(F, Q, o, fr, glint=gl)
def metal(F, Q, o):
    """Глухой лист обшивки: снаружи краска самолёта, изнутри отделка кабины."""
    n = np.cross(U3(Q[2]) - Q[0], U3(Q[3]) - Q[1]); n = n / np.linalg.norm(n) * (1 if n @ U3(o) > 0 else -1); patch4(F, Q, o, 'glare', deco=lambda p: p.fill('a')); patch4(F, [tuple(U3(q) - n * .8) for q in Q], tuple(-n), 'trim', deco=lambda p: (p.fill('b'), p.edge()))
def canopy(m):
    F = []; P = lambda q, s: W_(q[0] * s, q[1], q[2]); g2 = [mix(a, b, .82) for a, b in zip(R1, R2)]; q1, q2 = mix(R1[1], R1[2], .88), mix(g2[1], g2[2], .88); c0, c1 = (.05, R0[2][1], R0[2][2]), (.05, R1[2][1], R1[2][2])
    for s in SX:
        pane4(F, [P(q, s) for q in (R0[0], R1[0], R1[1], R0[1])], (s, .5, -.3), (.9, 0, 0, .9)); pane4(F, [P(q, s) for q in (R0[1], R1[1], R1[2], R0[2])], (s * .6, 1, -.6), (0, 0, 0, .9), True); pane4(F, [P(q, s) for q in (R0[2], R1[2], c1, c0)], (0, 1, -.5), (0, 0, .4, .9), True)
        pane4(F, [P(q, s) for q in (R1[0], g2[0], g2[1], R1[1])], (s, .3, 0), (.9, 0, 0, 0)); pane4(F, [P(q, s) for q in (R1[1], g2[1], q2, q1)], (s, 1, 0), (0, 0, .7, 0), True)
        metal(F, [P(q, s) for q in (g2[0], R2[0], R2[1], g2[1])], (s, .3, 0)); metal(F, [P(q, s) for q in (g2[1], R2[1], R2[2], g2[2])], (s, 1, 0)); metal(F, [P(q, s) for q in (q1, q2, g2[2], R1[2])], (s, 1, 0))
    metal(F, [P(R1[2], -1), P(R1[2], 1), P(R2[2], 1), P(R2[2], -1)], (0, 1, 0)); a, b = U3(P(c0, 1)), U3(P(c1, 1)); mx = U3((-1, 1, 1)); u = U3((0, .25, -.12)); d = U3((0, -.9, .4))                                              # стойка посередине
    F += [f([tuple(a + u), tuple(b + u), tuple((b + u) * mx), tuple((a + u) * mx)], (0, 1, -.5), 'glare', lambda p: p.fill('a'), bevel=False), f([tuple(a + d), tuple(b + d), tuple((b + d) * mx), tuple((a + d) * mx)], (0, -1, .5), 'trim', lambda p: p.fill('a'), bevel=False)] + [f([tuple(q * U3((s, 1, 1))) for q in (a + u, b + u, b + d, a + d)], (s, 0, 0), 'glare', tone='a', bevel=False) for s in SX]
    for s in SX:                                                                              # юбка под рамами: щелей между стеклом и бортом нет
        Q = [U3(P(q, s)) for q in ((0, R0[2][1], R0[2][2]), R0[2], R0[1], R0[0], R1[0], g2[0], R2[0])]
        for i, (a, b) in enumerate(zip(Q, Q[1:])):
            o = (s * .3, 0, -1) if i < 3 else (s, 0, 0); d = U3((0, -1.5, .5) if i < 3 else (s * .2, -1.5, 0)); a, b = a - U3(o) * .12, b - U3(o) * .12; q = [tuple(a), tuple(b), tuple(b + d), tuple(a + d)]; [F.append(f(t, tuple(U3(o) * k), 'trim', lambda p: p.fill('s1'), bevel=False)) for t in (q[:3], [q[0], q[2], q[3]]) for k in SX]
    def bow(A, w, up, dn, mat):                                                              # гнутая рама: брусок вдоль ломаной, стыки без щелей
        G = [[tuple(U3(q) + U3(k) * h + U3((0, 0, z))) for h, z in ((up, -w), (up, w), (-dn, w), (-dn, -w))] for q, k in A]
        for a, b, (_, k0), (_, k1) in zip(G, G[1:], A, A[1:]):
            for i, o in ((0, U3(k0) + k1), (1, U3((0, 0, 1))), (2, -(U3(k0) + k1)), (3, U3((0, 0, -1)))): j = (i + 1) % 4; F.extend(f(t, tuple(o), mat, tone=('a', 's1', 'b', 's1')[i], bevel=False) for t in ([a[i], a[j], b[j]], [a[i], b[j], b[i]]))
        for g_, o in ((G[0], -1), (G[-1], 1)): d_ = U3(A[0][0]) - A[1][0] if o < 0 else U3(A[-1][0]) - A[-2][0]; F.append(f(g_, tuple(d_), mat, tone='s1', bevel=False))
    N_ = ((.97, .22, 0), (.84, .54, 0), (.32, .95, 0)); H_ = [(P(q, 1), k) for q, k in zip(R1, N_)]; bow([(tuple(U3(q) * mx), tuple(U3(k) * mx)) for q, k in H_] + H_[::-1], .85, .45, .9, 'glare')      # чёрная дуга между лобовым и боковыми стёклами
    for s in SX: bow([(P(q, s), (s * k[0], k[1], 0)) for q, k in zip((g2[0], g2[1], q2), ((.97, .22), (.84, .54), (.6, .8)))], .4, .12, .7, 'frame')                                                         # задняя рама бокового окна
    m.mesh('glazing', F, origin=W_(0, 3.3, -5.2))
def details(m):
    B = Bag(); bx = lambda a, b, mat, d=None, **k: B.box(tuple(min(p, q) for p, q in zip(W_(*a), W_(*b))), tuple(max(p, q) for p, q in zip(W_(*a), W_(*b))), mat, d, **k); dk = lambda p: p.fill('d')
    bx((-.05, 1.75, -10.35), (.05, 1.84, -9.9), 'nose', dict.fromkeys('newud', lambda p: p.fill('a')), hide='s'); bx((-.03, 1.77, -11.2), (.03, 1.82, -10.35), 'nose', dict.fromkeys('newud', lambda p: p.fill('a')), hide='s'); bx((-.02, 3.03, -7.5), (.02, 3.07, -6.95), 'steel'); bx((-.016, 2.86, -7.2), (.016, 3.035, -7.1), 'steel')                            # ПВД на носу и у стекла
    bx((1.02, 2.80, -3.30), (1.20, 2.92, -2.30), 'leg', dict(n=dk)); bx((1.07, 2.825, -3.40), (1.15, 2.895, -3.30), 'leg', dict(n=dk)); bx((-.93, 2.60, -6.6), (-.84, 2.69, -5.7), 'steel')                                                                             # пушка справа, штанга заправки слева
    bx((-.018, 4.16, -1.6), (.018, 4.60, -1.4), 'steel', rot=(-26, 0, 0), o=W_(0, 4.16, -1.5)); bx((-.04, 3.40, 3.0), (.04, 3.50, 3.15), 'red', dict.fromkeys('unsew', lambda p: lens(p, 'stop')), hide='d'); bx((-.015, 1.60, -6.9), (.015, 1.80, -6.65), 'steel')
    for s in SX:
        bx((s * .88, 2.35, -7.2), (s * 1.12, 2.38, -7.1), 'steel'); bx((s * 1.09, 2.345, -7.5), (s * 1.125, 2.385, -7.1), 'leg');
        for i in range(6): bx((s * .30, 3.09, 10.75 + i * .14), (s * .40, 3.13, 10.83 + i * .14), 'leg', dict(u=dk))
    B.put(m, 'nose_detail', (0, 40, -110))
