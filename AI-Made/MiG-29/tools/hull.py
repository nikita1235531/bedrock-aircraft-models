"""Фюзеляж с наплывами, воздухозаборники, мотогондолы, сопла, фонарь, ниши шасси."""
from geo import *
HULL = [(0, [(.02, 1.75), (.03, 1.74), (.035, 1.73), (.035, 1.725), (.035, 1.72), (.03, 1.71), (.015, 1.70)]), (.8, [(.10, 2.05), (.19, 1.98), (.235, 1.88), (.245, 1.82), (.245, 1.79), (.19, 1.65), (.08, 1.56)]),
        (2.05, [(.18, 2.50), (.37, 2.36), (.47, 2.12), (.49, 1.98), (.49, 1.92), (.37, 1.61), (.16, 1.47)]), (2.68, [(.20, 2.70), (.40, 2.50), (.51, 2.17), (.54, 2.00), (.54, 1.94), (.40, 1.62), (.17, 1.48)]),
        (2.84, [(.39, 2.53), (.445, 2.42), (.52, 2.18), (.55, 2.02), (.55, 1.96), (.41, 1.63), (.18, 1.49)]), (3.62, [(.39, 2.69), (.50, 2.46), (.60, 2.25), (.70, 2.14), (.70, 2.09), (.48, 1.72), (.22, 1.53)]),
        (4.95, [(.385, 2.83), (.56, 2.55), (.70, 2.32), (1.02, 2.16), (1.02, 2.11), (.58, 1.86), (.30, 1.63)]), (5.75, [(.40, 2.76), (.58, 2.55), (.80, 2.33), (1.20, 2.15), (1.20, 2.09), (.62, 1.92), (.32, 1.68)]),
        (8.3, [(.37, 2.54), (.60, 2.41), (1.0, 2.28), (1.66, 2.10), (1.66, 1.97), (1.15, 1.88), (.32, 1.68)]), (10.4, [(.335, 2.41), (.56, 2.32), (1.05, 2.25), (1.66, 2.10), (1.66, 1.94), (1.2, 1.86), (.32, 1.70)]),
        (11.6, [(.31, 2.30), (.54, 2.14), (1.03, 2.10), (1.63, 2.04), (1.63, 1.91), (1.2, 1.83), (.32, 1.72)]), (12.4, [(.29, 2.18), (.52, 2.03), (1.02, 1.99), (1.60, 1.98), (1.60, 1.86), (1.2, 1.80), (.34, 1.76)]), (13.05, [(.28, 1.99), (.36, 1.985), (1.0, 1.95), (1.44, 1.95), (1.44, 1.86), (1.2, 1.80), (.36, 1.79)])]
SPINE = [(4.95, [(.12, 3.10), (.29, 2.99), (.40, 2.80)]), (5.34, [(.14, 3.12), (.35, 2.95), (.43, 2.76)]), (5.75, [(.17, 3.05), (.38, 2.88), (.46, 2.70)]), (8.05, [(.16, 2.74), (.36, 2.63), (.46, 2.48)]), (10.6, [(.14, 2.46), (.28, 2.41), (.40, 2.32)]), (12.2, [(.10, 2.32), (.20, 2.27), (.30, 2.10)]), (13.3, [(.05, 2.06), (.10, 2.04), (.16, 1.98)])]
rc = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
def octo(x, y, r, s, n=8): return [V(x + r * math.cos(math.tau * (i + .5) / n), y + r * math.sin(math.tau * (i + .5) / n), s) for i in range(n)]
EX, EY = .90, 1.58                                                                       # ось двигателя
TY, TB = 1.985, 1.79                                                                    # верх и низ плоского хвоста между соплами
def nosecone(y): return 'radome'

def fuselage(m):
    F = []; hull_loft(F, HULL[:3], mat=lambda y: 'radome', seams=[V(0, 0, 1.45)[2]], rows=False)
    cab = lambda k, i: (k in (2, 3) and i == -1)                                                             # проём кабины
    hull_loft(F, HULL[2:], skip=lambda k, i: (k == 0 and i == -1) or (k in (0, 1) and i == 0) or cab(k, i) or (k == 5 and i == 6) or (k == 6 and i == 4), lit=(3,), dark=(4,))
    for a, b in ((2, 3), (3, 4)):                                                                            # чёрная антибликовая дорожка от обтекателя до козырька
        A, B, sa, sb = HULL[a][1], HULL[b][1], HULL[a][0], HULL[b][0]; a == 2 and patch4(F, [V(-A[0][0], A[0][1], sa), V(A[0][0], A[0][1], sa), V(B[0][0], B[0][1], sb), V(-B[0][0], B[0][1], sb)], (0, 1, 0), 'blk', seams=[], rows=False)
        for q in SX: patch4(F, [V(q * A[0][0], A[0][1], sa), V(q * A[1][0], A[1][1], sa), V(q * B[1][0], B[1][1], sb), V(q * B[0][0], B[0][1], sb)], (q, 1, 0), 'blk', seams=[], rows=False)
    F.append(f([V(s * x, y, 0) for s in (1,) for x, y in HULL[0][1]] + [V(-x, y, 0) for x, y in HULL[0][1][::-1]], (0, 0, -1), 'radome', tone='s1', bevel=False))
    h = HULL[-1][1]
    for a, b in zip(h[:-1], h[1:-1]): F.append(f([V(-a[0], a[1], 13.05), V(a[0], a[1], 13.05), V(b[0], b[1], 13.05), V(-b[0], b[1], 13.05)], (0, 0, 1), 'low', tone='s2', bevel=False))       # задний торец
    z0, z1 = V(0, 0, 5.75)[2], V(0, 0, 8.3)[2]; W = 4.6; yb = 1.68 * 16                               # днище между заборниками с нишей передней стойки
    well = rect(-W, V(0, 0, 5.80)[2], W, V(0, 0, 8.24)[2]); F += sheet(rect(-.32 * 16, z0, .32 * 16, z1), flat(yb), (0, -1, 0), H=[well], mat='low'); bay(F, well, yb, 2.43 * 16)
    m.mesh('fuselage', F, origin=(0, 30, 0)); F = []; hull_loft(F, SPINE, closed=False); [patch4(F, [V(-a[0], a[1], s0), V(a[0], a[1], s0), V(b_[0], b_[1], s1), V(-b_[0], b_[1], s1)], (0, 1, 0)) for (s0, h0), (s1, h1) in zip(SPINE, SPINE[1:]) for a, b_ in ((h0[0], h1[0]),)]
    h = SPINE[0][1]; F.append(f([V(x, y, 4.95) for x, y in h] + [V(-x, y, 4.95) for x, y in h[::-1]], (0, 0, -1), 'trim', tone='s1', bevel=False))
    h = SPINE[-1][1]; F.append(f([V(x, y, 13.3) for x, y in h] + [V(-x, y, 13.3) for x, y in h[::-1]], (0, 0, 1), O, tone='s1', bevel=False)); m.mesh('spine', F, origin=(0, 44, 0))
    F = []; tube_loft(F, [(13.0, rc(-.37, .37, TB, TY)), (14.0, rc(-.37, .37, TB + .02, TY - .02))], mat=lambda y: O if y > -.5 else 'low', cap1='low', seams=[V(0, 0, 13.1)[2]], rows=False)
    for q in SX: x = sorted((q * .17, q * .37)); tube_loft(F, [(14.0, rc(*x, TB + .02, TY - .02)), (14.18, rc(*x, TB + .06, TY - .06))], mat=lambda y: O if y > -.5 else 'low', cap1=O, seams=[], rows=False)      # два выступа по краям
    m.mesh('tail_beam', F, origin=V(0, 1.88, 13.5)); B = Bag(); z = V(0, 0, 14.0)[2]; y = 1.888 * 16; B.box((-1.1, y - 1.1, z), (1.1, y + 1.1, z + 2.4), 'iron', dict(s=lambda p: (p.fill('d'), p.edge())), hide='n'); B.put(m, 'chute_box', (0, y, z))      # контейнер тормозного парашюта
def bay(F, R, y0, y1):
    """Ниша шасси: стенки с рёбрами и дно темнее, к кромке светлее."""
    x0, z0, x1, z1 = R[0][0], R[0][1], R[2][0], R[2][1]
    def w(p): p.fill('s1'); Y = where(p)[1]; tone_at(p, Y > y0 + (y1 - y0) * .55, 's2'); [p.rect(i, 0, 1, p.h, 'h2') for i in range(3, p.w - 1, 7)]; p.rect(0, 0, p.w, 1, 'd') if Y[0, 0] > Y[-1, 0] else p.rect(0, p.h - 1, p.w, 1, 'd')
    for q, o in (([(x0, z0), (x0, z1)], (1, 0, 0)), ([(x1, z0), (x1, z1)], (-1, 0, 0)), ([(x0, z0), (x1, z0)], (0, 0, 1)), ([(x0, z1), (x1, z1)], (0, 0, -1))): F.append(f([(q[0][0], y0, q[0][1]), (q[1][0], y0, q[1][1]), (q[1][0], y1, q[1][1]), (q[0][0], y1, q[0][1])], o, 'low', w, bevel=False))
    F.append(f([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0, -1, 0), 'low', lambda p: (p.fill('s2'), [p.rect(0, j, p.w, 1, 'd') for j in range(3, p.h, 7)]), bevel=False))

def engines(m):
    o = [(.38, 1.90), (.38, 1.02), (.47, .93), (.93, .93), (1.05, 1.08), (1.13, 1.48), (1.13, 2.06)]; lip = lambda y: 5.60 + (1.90 - y) * 1.85; cx, cy = np.mean(o, 0); inn = lambda q: [(x + (cx - x) * q, y + (cy - y) * q) for x, y in o]
    ST = [(8.0, [(.36, 1.90), (.35, 1.03), (.46, .93), (.95, .93), (1.08, 1.08), (1.14, 1.45), (1.14, 2.06)]), (10.4, [(.34, 1.90), (.30, 1.18), (.48, 1.0), (.95, 1.0), (1.12, 1.20), (1.14, 1.5), (1.14, 1.92)]), (12.0, [(.35, 1.90), (.31, 1.40), (.56, 1.06), (1.08, 1.03), (1.32, 1.24), (1.40, 1.55), (1.40, 1.92)]), (13.05, [(.373, 1.85), (.373, 1.362), (.682, 1.053), (1.118, 1.053), (1.427, 1.362), (1.427, 1.60), (1.427, 1.90)])]
    for s, n in ((-1, 'l'), (1, 'r')):
        T = lambda h, z: [V(s * x, y, z(y) if callable(z) else z) for x, y in h]; R = [T(o, lip)] + [T(h, z) for z, h in ST]; F = []
        for A, B in zip(R, R[1:]):
            for i in range(6):
                c = np.mean(A + B, 0); w = np.mean([A[i], A[i + 1], B[i + 1], B[i]], 0) - c; w[2] = 0; hi = (A[i], B[i]) if A[i][1] >= A[i + 1][1] else (A[i + 1], B[i + 1]); patch4(F, [A[i], A[i + 1], B[i + 1], B[i]], w, 'low' if w[1] < -4 else O, edges=[(*hi, 'h1')])
        n0, n1, n2 = T(inn(.09), lip), T(inn(.12), 7.6), T(inn(.20), 9.3)
        for i in range(7):
            j = (i + 1) % 7; F.append(f([R[0][i], R[0][j], n0[j], n0[i]], (0, -.4, -1), 'metal', lambda p: p.fill('a'), bevel=False))
            for A, B, t in ((n0, n1, 's1'), (n1, n2, 'd')): w = np.mean(A, 0) - np.mean([A[i], A[j]], 0); w[2] = 0; patch4(F, [A[i], A[j], B[j], B[i]], w, 'low', deco=lambda p, t=t: (p.fill(t), [tone_at(p, line_at(where(p)[2], z), 's2') for z in range(-36, 20, 9)]))
        F.append(f(n2, (0, 0, -1), 'iron', lambda p: (p.fill('s2'), [p.rect(i, 0, 1, p.h, 'a') for i in range(1, p.w, 3)]), bevel=False)); m.mesh('intake_' + n, F, origin=V(s * .75, 1.4, 8))
        F = []; X0, X1 = 1.13, 1.67; yb = 1.08; b0, b1 = 8.24, 10.32                                          # обтекатель ниши основной стойки
        k = dict(mat=lambda y: O if y > -.5 else 'low'); mir = lambda h: [(s * x, y) for x, y in h]; tube_loft(F, [(7.0, mir(rc(X0 + .02, 1.36, 1.62, 1.98))), (b0, mir(rc(X0, X1, yb, 2.02)))], **k, cap0=O); tube_loft(F, [(b1, mir(rc(X0, X1, yb, 2.02))), (11.5, mir(rc(1.14, 1.42, 1.62, 1.98)))], **k, cap1=O)
        for x, g in ((X0, -s), (X1, s)): patch4(F, [V(s * x, 2.02, b0), V(s * x, 2.02, b1), V(s * x, yb, b1), V(s * x, yb, b0)], (g, 0, 0), O, edges=[(V(s * x, yb, b0), V(s * x, yb, b1), 's1')])
        xs = sorted((s * (X0 * 16 + .7), s * (X1 * 16 - .7))); z0, z1 = V(0, 0, b0)[2], V(0, 0, b1)[2]; w = rect(xs[0], z0 + .8, xs[1], z1 - .8); xo = sorted((s * X0 * 16, s * X1 * 16)); F += sheet(rect(xo[0], z0, xo[1], z1), flat(yb * 16), (0, -1, 0), H=[w], mat='low'); bay(F, w, yb * 16, 2.045 * 16); m.mesh('gear_fairing_' + n, F, origin=V(s * 1.4, 1.5, 9))
        F = []; Q = [octo(s * EX, EY, r, z) for r, z in ((.571, 13.05), (.571, 13.12))]                       # торец гондолы под соплом
        ring_(F, Q[0], Q[1], O, 's1'); F.append(f(Q[1], (0, 0, 1), 'iron', tone='s2', bevel=False))
        HP = [(9.5, .05, 2.29, 2.27), (10.4, .34, 2.34, 2.23), (11.4, .47, 2.30, 2.08), (12.3, .53, 2.22, 1.90), (13.05, .53, 2.107, 1.80)]                     # горб гондолы: s, полуширина, верх, низ бортов
        hp = [[V(s * EX + a, y, z) for a, y in ((-w, lo), (-w, min(hi - .02, lo + (hi - lo) * .42) if z < 13 else 1.80), (-w * .41, hi), (w * .41, hi), (w, min(hi - .02, lo + (hi - lo) * .42) if z < 13 else 1.80), (w, lo))] for z, w, hi, lo in HP]; hp[-1][1] = V(s * EX - .527, EY + .2185, 13.05); hp[-1][4] = V(s * EX + .527, EY + .2185, 13.05); hp[-1][2] = V(s * EX - .2185, EY + .527, 13.05); hp[-1][3] = V(s * EX + .2185, EY + .527, 13.05)
        for A, B in zip(hp, hp[1:]):
            for i, q in enumerate(((-1, 0, 0), (-1, 1.3, 0), (0, 1, 0), (1, 1.3, 0), (1, 0, 0))): patch4(F, [A[i], A[i + 1], B[i + 1], B[i]], q, O, edges=[(A[i + 1] if i == 1 else A[i], B[i + 1] if i == 1 else B[i], 'h1')] if i in (1, 3) else [])
        m.mesh('nacelle_' + n, F, origin=V(s * EX, EY, 11.5))
        with m.group('nozzle_' + n, V(s * EX, EY, 13.12)):
            F = []; Q = [octo(s * EX, EY, r, z) for r, z in ((.590, 13.07), (.585, 13.72), (.560, 13.74), (.495, 14.42), (.445, 14.42), (.43, 13.9))]
            def petal(lit): return lambda p: (p.fill('a'), [p.rect(i, 0, 1, p.h, 's2') for i in (0,)], [p.rect(p.w // 2, 0, 1, p.h, 's1')], [p.rect(p.w // 2 + 1, 0, 1, p.h, 'h1')], p.rect(0, 0, p.w, 1, 'h1' if lit else 'a'), p.rect(0, p.h - 1, p.w, 1, 's1'))
            ring_(F, Q[0], Q[1], 'steel', None, petal(1)); ring_(F, Q[1], Q[2], 'steel', 's2', out=(0, 0, 1)); ring_(F, Q[2], Q[3], 'steel', None, petal(0)); ring_(F, Q[3], Q[4], 'steel', 'h2', out=(0, 0, 1)); ring_(F, Q[4], Q[5], 'soot', None, lambda p: (p.fill('a'), p.rect(p.w // 2, 0, 1, p.h, 's2'), p.rect(0, 0, 1, p.h, 'h1')), inward=True)
            C_ = U3(V(s * EX, EY, 13.9)); at_ = lambda r_, a_, d_, h_: tuple(C_ + (r_ * math.cos(a_) - d_ * math.sin(a_), r_ * math.sin(a_) + d_ * math.cos(a_), h_))         # лопатки и втулка турбины: своя форма, без лесенки
            for k in range(8): a_ = math.tau * k / 8; F.append(f([at_(1.4, a_, -.35, .15), at_(6.2, a_, -.75, .15), at_(6.2, a_, .75, .15), at_(1.4, a_, .35, .15)], (0, 0, 1), 'soot', lambda p, k=k: p.fill('h1' if k in (1, 2, 3) else 'a'), bevel=False))
            hub = [at_(1.9, math.tau * (k + .5) / 8, 0, .3) for k in range(8)]; tip = at_(0, 0, 0, 2.4); [F.append(f([hub[k], hub[(k + 1) % 8], tip], tuple((U3(hub[k]) + hub[(k + 1) % 8]) / 2 - C_), 'steel', tone=('a', 'h1', 'h1', 'a', 's1', 's2', 's2', 's1')[k], bevel=False)) for k in range(8)]
            fan = lambda p: (p.fill('d'), [p.px(i, j, 's2') for i in range(p.w) for j in range(p.h) if math.hypot(i + .5 - p.w / 2, j + .5 - p.h / 2) > p.w / 2 - 1.1])
            F.append(f(Q[5], (0, 0, 1), 'soot', fan, bevel=False)); m.mesh('nozzle_' + n, F, origin=V(s * EX, EY, 13.07))
def ring_(F, A, B, mat, tone=None, deco=None, inward=False, out=None):
    c = np.mean(A + B, 0)
    for i in range(len(A)):
        j = (i + 1) % len(A); o = np.mean([A[i], A[j], B[j], B[i]], 0) - c; o[2] = 0; o = -o if inward else o; l = o[1] / max(1e-6, np.linalg.norm(o)); K_ = ('h1', 'h2', 'a', 'b', 's1', 's2'); t = tone and K_[max(0, min(5, K_.index(tone) - (l > .5) + (l < -.5)))]
        F.append(f([A[i], A[j], B[j], B[i]], tuple(o) if out is None else out, mat, (lambda p, d=deco, l=l: (d(p), shade(p, 1.1 if l > .5 else .86 if l < -.5 else 1))) if deco else (lambda p, t=t: p.fill(t)), bevel=False, **(dict(v_axis=(0, 0, 1)) if out is None else {})))

# ---------------------------------------------------------------- фонарь
FR = [(.39, 2.69), (.315, 2.98), (.14, 3.165)]; RE = [(.385, 2.83), (.30, 3.05), (.13, 3.175)]; A0 = V(.20, 2.712, 2.685); B0 = V(.39, 2.53, 2.84)
def canopy(m):
    F = []; mir = lambda q, s: (q[0] * s, q[1], q[2]); f3 = [V(x, y, 3.60) for x, y in FR]; r3 = [V(x, y, 4.94) for x, y in RE]; S_, D_ = 1.0, 1.1       # рама только по борту и дугам, как у настоящего
    gpane(F, [mir(A0, -1), A0, f3[2], mir(f3[2], -1)], (0, 1, -1), (S_, 0, D_, 0), glint=False)
    for s in SX: gpane(F, [mir(A0, s), mir(B0, s), mir(f3[1], s)], (s, .4, -.4), (S_, None, None), glint=False); gpane(F, [mir(B0, s), mir(f3[0], s), mir(f3[1], s)], (s, .4, -.4), (S_, D_, None), glint=False); gpane(F, [mir(A0, s), mir(f3[1], s), mir(f3[2], s)], (s, 1, -.6), (None, D_, 0), glint=False)
    m.mesh('windscreen', F, origin=V(0, 2.8, 3.2))
    with m.group('canopy', HOOD):
        F = []; f4 = [V(x, y, 3.61) for x, y in FR]
        for s in SX: gpane(F, [mir(f4[0], s), mir(r3[0], s), mir(r3[1], s), mir(f4[1], s)], (s, .3, 0), (S_, D_, 0, D_)); gpane(F, [mir(f4[1], s), mir(r3[1], s), mir(r3[2], s), mir(f4[2], s)], (s, 1, 0), (0, D_, 0, D_))
        gpane(F, [mir(f4[2], -1), f4[2], r3[2], mir(r3[2], -1)], (0, 1, 0), (D_, 0, D_, 0), glint=False)
        P = [V(x, y, 4.94) for x, y in RE] + [V(-x, y, 4.94) for x, y in RE[::-1]]; F += [f(P, (0, 0, 1), O, tone='s1', bevel=False), f([(x, y, q - .6) for x, y, q in P], (0, 0, -1), 'trim', lambda p: (p.fill('a'), p.edge()), bevel=False)]
        m.mesh('canopy', F, origin=HOOD)
def planar(a, b, c, d): n = np.cross(U3(b) - a, U3(c) - a); return abs((U3(d) - a) @ n / np.linalg.norm(n)) < .1

def details(m):
    B = Bag(); y0 = 1.735 * 16; z0, z1 = V(0, 0, -1.55)[2], V(0, 0, .2)[2]; B.box((-.45, y0 - .45, V(0, 0, -.75)[2]), (.45, y0 + .45, z1), 'steel', hide='s'); B.box((-.22, y0 - .22, z0), (.22, y0 + .22, V(0, 0, -.75)[2]), 'steel', hide='s')       # ПВД
    x, y, z = V(.17, 2.69, 2.46); B.box((x - 1.1, y - .8, z - .9), (x + 1.1, y + 1.0, z + 2.6), 'blk', dict(u=lambda p: p.edge())); B.box((x - .8, y - .3, z - 1.1), (x + .8, y + .8, z - .9), 'glass', dict(n=pane), hide='s')         # ОЛС справа перед козырьком
    P = [V(-.845, 2.33, 3.95), V(-.845, 2.33, 4.75)]; B.box((P[0][0] - 1.1, P[0][1] - 1.1, P[0][2]), (P[0][0] + 1.6, P[0][1] + .6, P[1][2]), O, bevel=False); B.box((P[0][0] - .6, P[0][1] - .7, P[0][2] - 1.2), (P[0][0] + .6, P[0][1] + .3, P[0][2]), 'steel', dict(n=lambda p: p.fill('d')))         # пушка ГШ-301 в обтекателе
    z = V(0, 0, 5.95)[2]; B.box((-.28, 3.0 * 16, z), (.28, 3.36 * 16, z + 2.6), 'steel', rot=(-32, 0, 0), o=(0, 3.0 * 16, z + 1.3)); z = V(0, 0, 8.6)[2]; B.box((-.8, 2.66 * 16, z), (.8, 2.66 * 16 + 1.5, z + 1.8), 'red', dict.fromkeys('unsew', lambda p: lens(p, 'stop')), hide='d')
    Y = lambda x, s_: np.interp(s_, (5.75, 8.3), (np.interp(x, (.58, .80, 1.20), (2.55, 2.33, 2.15)), np.interp(x, (.60, 1.0, 1.66), (2.41, 2.28, 2.10))))
    def quad(s, xa, xb, sa, sb, mat, deco, h=.012):
        P = [V(s * x_, Y(x_, q) + h, q) for x_, q in ((xa, sa), (xb, sa), (xb, sb), (xa, sb))]
        for t in ([P] if planar(*P) else [P[:3], [P[0], P[2], P[3]]]): B.F.append(f(t, (0, 1, 0), mat, deco, bevel=False))
    for s in SX:
        a, b = sorted((s * .52 * 16, s * .66 * 16)); z = V(0, 0, 2.5)[2]; B.box((a, 31.7, z), (b, 32.0, z + 1.2), 'steel')
        for i in range(5): q = 5.98 + i * .22; quad(s, .82, 1.14, q, q + .19, O, lambda p: p.fill('a')); quad(s, .82, 1.14, q + .14, q + .19, 'low', lambda p: p.fill('d'), .02); quad(s, .82, 1.14, q, q + .04, O, lambda p: p.fill('h1'), .02)      # створки подпитки: светлые, с тенью у задней кромки
        ed = lambda q, t: (lambda e, i_: (e[0] + (i_[0] - e[0]) * t + .012, e[1] + (i_[1] - e[1]) * t + .016))(*[[float(np.interp(q, (3.62, 4.95, 5.75), v)) for v in w] for w in (((.70, 1.02, 1.20), (2.14, 2.16, 2.15)), ((.60, .70, .80), (2.25, 2.32, 2.33)))])
        for a, b in ((4.25, 4.90), (5.0, 5.70)):                                                             # тёмные радиопрозрачные панели на кромке наплыва
            P = [V(s * ed(q, t)[0], ed(q, t)[1], q) for q, t in ((a, 0), (b, 0), (b - .12, .42), (a + .22, .42))]; [B.F.append(f(t, (s, 1, 0), 'radome', lambda p: p.fill('a'), bevel=False)) for t in (P[:3], [P[0], P[2], P[3]])]
        for i in range(3): quad(s, .80 + i * .15, .90 + i * .15, 7.2, 7.36, 'blk', lambda p: p.fill('s2'), .016)                                   # три окошка за створками
    for i in range(4): q = 4.75 + i * .27; e = float(np.interp(q, (4.95, 5.75), (.78, .95))); quad(-1, e, e + .1, max(5.0, q), max(5.0, q) + .17, 'blk', lambda p: p.fill('s2'), .02) if q >= 5.0 else None      # щели у пушки, только слева
    B.put(m, 'nose_detail', (0, 30, -90))
    for n, y0, y1, o in (('brake_up', TY - .012, TY + .022, 1), ('brake_down', TB - .022, TB + .012, -1)):         # тормозные щитки: верхняя и нижняя крышки плоского хвоста
        P = V(0, (y0 + y1) / 2, 13.32); skin_ = lambda p: (p.fill('a'), p.edge(), [p.px(i, j, 's1') for i in range(2, p.w - 1, 5) for j in (2, p.h - 3)])
        with m.group(n, P): B = Bag(); B.box((-4.9, y0 * 16, P[2]), (4.9, y1 * 16, P[2] + 10.4), O if o > 0 else 'low', dict(u=skin_, d=skin_)); B.put(m, n, P)
