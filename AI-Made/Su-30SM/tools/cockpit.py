"""Две кабины друг за другом. Расположение снято с кабины референса: три экрана в ряд, под ними стрелочные приборы, голубые борта, зелёные кресла."""
from instruments import *
IN = [(3.36, [(.38, 2.97), (.47, 2.80), (.55, 2.62), (.55, 2.40)]), (4.29, [(.435, 3.185), (.545, 2.93), (.62, 2.66), (.62, 2.40)]), (5.10, [(.45, 3.385), (.565, 3.05), (.66, 2.72), (.66, 2.40)]), (5.70, [(.465, 3.505), (.585, 3.15), (.68, 2.80), (.68, 2.70)]), (6.90, [(.435, 3.525), (.60, 3.15), (.70, 2.80), (.70, 2.70)])]
def cockpit(m):
    F = []; up = lambda q, i: q[1] + (.03 if i == 0 else 0)
    for (s0, A), (s1, B) in zip(IN, IN[1:]):
        for i in range(3):
            for s in SX: patch4(F, [V(s * A[i][0], up(A[i], i), s0), V(s * A[i + 1][0], A[i + 1][1], s0), V(s * B[i + 1][0], B[i + 1][1], s1), V(s * B[i][0], up(B[i], i), s1)], (-s, .2, 0), 'trim', deco=lambda p, i=i: (p.fill(('a', 'b', 's1')[i]), p.edge(), [tone_at(p, line_at(where(p)[2], z), 's1') for z in (-104, -92, -80, -68)]))
        for s in SX: o0, o1 = [float(np.interp(q, (3.32, 4.29, 5.10, 5.70, 6.90), (.425, .475, .49, .505, .475))) for q in (s0, s1)]; patch4(F, [V(s * A[0][0], A[0][1] + .03, s0), V(s * B[0][0], B[0][1] + .03, s1), V(s * o1, B[0][1] + .012, s1), V(s * o0, A[0][1] + .012, s0)], (0, 1, 0), 'cover', deco=lambda p: p.fill('a'))
    fl = lambda s0, s1, y: F.append(f([(-10.6, y, zs(s0)), (10.6, y, zs(s0)), (10.6, y, zs(s1)), (-10.6, y, zs(s1))], (0, 1, 0), 'rubber', lambda p: (p.fill('b'), [p.rect(0, j, p.w, 1, 's2') for j in range(2, p.h, 3)]), bevel=False)); a, b = CREW[0]['fl'], CREW[1]['fl']; fl(3.36, 5.08, a); fl(5.08, 6.90, b)
    F.append(f([(-10.6, a, zs(5.08)), (10.6, a, zs(5.08)), (10.6, b, zs(5.08)), (-10.6, b, zs(5.08))], (0, 0, -1), 'trim', lambda p: p.fill('s1'), bevel=False))
    for (s, h), o in ((IN[0], 1), (IN[-1], -1)): [F.append(f([V(-a[0], a[1], s), V(a[0], a[1], s), V(b[0], b[1], s), V(-b[0], b[1], s)], (0, 0, o), 'trim', lambda p: p.fill('s1'), bevel=False)) for a, b in zip(h, h[1:])]
    m.mesh('cabin_shell', F, origin=V(0, 3, 5.2)); [station(m, c) for c in CREW]
def planar_(Q): n = np.cross(U3(Q[1]) - Q[0], U3(Q[2]) - Q[0]); return abs((U3(Q[3]) - Q[0]) @ n / np.linalg.norm(n)) < .05
def station(m, c):
    """Одно рабочее место: доска с экранами, козырёк, пульты, кресло, ручки."""
    nm, EY_, EZ, FL = c['n'], c['eye'][1], c['eye'][2], c['fl']; CU = EY_ - 12.2; PZ = EZ - 10.9; y0 = EY_ - 13.6; W = 6.7 if nm == 'front' else 7.2; tz = lambda y: PZ - (y - y0) * .12; B = Bag(); rear = nm == 'rear'
    def board(p):
        p.fill('a'); p.edge(); k = p.frame[3][0]; at2 = lambda x, y: at(p, x, y0 + y, tz(y0 + y))
        def D(x, y, r, kind='plain', nd=0.): i, j = at2(x, y); dial(p, i + .5, j + .5, r * k, kind, nd)
        D(-5.3, 2.0, .72, 'plain', .1); D(-3.7, 2.0, .72, 'plain', .7); D(-1.9, 2.0, .98, 'adi'); D(3.4, 2.0, .8, 'clock', .15); D(5.2, 2.0, .75, 'plain', .85); i, j = at2(.4, 2.6); p.rect(i, j, int(1.2 * k), int(.9 * k), '15171a'); p.rect(i + 1, j + 1, int(1.2 * k) - 2, 1, GRN); [p.px(*at2(x, .8), c_) for x, c_ in ((-5.2, WHITE), (-4.6, WHITE), (-4.0, RED), (3.0, WHITE), (3.6, ORG), (4.2, WHITE))]
    P = [(-W + .4, 0), (W - .4, 0), (W, 3.5), (W - .7, 8.2), (-W + .7, 8.2), (-W, 3.5)]; B.F.append(f([(x, y0 + y, tz(y0 + y)) for x, y in P], (0, .12, 1), 'dash', board, bevel=False, res=7, own=True)); bk = [(x, y0 + y, tz(y0 + y) - 1.2) for x, y in P]; B.add([f(bk, (0, 0, -1), 'trim', lambda p: (p.fill('a'), p.edge()), bevel=False)]); B.add(band([(x, y0 + y, tz(y0 + y)) for x, y in P], bk, 'dash'))
    yc, z1 = y0 + 5.75, tz(y0 + 8.2) + .9; C = [(-W + .7, 8.2), (-W + 1.1, 9.4), (-2.6, 10.5), (2.6, 10.5), (W - 1.1, 9.4), (W - .7, 8.2)]; sh = lambda P, o=(0, 1, 0): B.add([f(t, o, 'blk', lambda p: p.fill('a'), bevel=False) for t in ([P] if len(P) == 3 or planar_(P) else [P[:3], [P[0], P[2], P[3]]])])
    B.add([f([(x, y0 + y, z1 - .8) for x, y in C], (0, 0, 1), 'pult', lambda p: (p.fill('a'), p.edge()), bevel=False)])
    for (xa, ya), (xb, yb) in zip(C, C[1:]):
        B.add([f([(xa, y0 + ya, z1), (xb, y0 + yb, z1), (xb, y0 + yb, z1 - .8), (xa, y0 + ya, z1 - .8)], (0, -1, 0), 'blk', tone='s1', bevel=False)])
        if not rear: ze, k_ = zs(3.42), .60; sh([(xa, y0 + ya, z1), (xb, y0 + yb, z1), (xb * k_, y0 + min(yb, 9.0) - 4.4, ze), (xa * k_, y0 + min(ya, 9.0) - 4.4, ze)], (xa + xb, 6, 0))                                       # козырёк передней доски уходит под стекло
        else: ze = z1 - 4.2; sh([(xa, y0 + ya, z1), (xb, y0 + yb, z1), (xb * .96, y0 + yb - .3, ze), (xa * .96, y0 + ya - .3, ze)], (xa + xb, 6, 0))
    if rear: B.add([f([(x * .96, y0 + y - .3, z1 - 4.2) for x, y in C], (0, 0, -1), 'blk', lambda p: p.fill('s1'), bevel=False)])
    zf = tz(yc) + .75
    for x in (-4.15, 0, 4.15): B.box((x - 1.95, yc - 1.75, zf - 1.6), (x + 1.95, yc + 1.75, zf), 'pult', dict(s=lambda p: (p.fill('a'), p.edge(), [p.px(i, j, '5a5e62') for i in range(1, p.w - 1, 2) for j in (0, p.h - 1)])))
    if not rear:                                                                            # ИЛС
        yh = y0 + 9.4; B.box((-2.1, y0 + 8.0, PZ - 1.4), (2.1, yh + 1.7, z1 + .2), 'pult', dict(s=lambda p: (p.fill('a'), p.edge()), u=lambda p: p.edge()), hide='d')
        for g in SX: B.box((g * 2.1 - .2, yh + 1.7, PZ - .2), (g * 2.1 + .2, yh + 4.0, PZ + .2), 'pult')
        B.box((-2.3, yh + 3.9, PZ - .2), (2.3, yh + 4.3, PZ + .2), 'pult')
    B.put(m, 'instrument_board_' + nm, (0, y0 + 4, PZ))
    for x, k in ((-4.15, 'l'), (0, 'c'), (4.15, 'r')):
        c_ = (x, yc, zf + .1)
        with m.group(f'screen_{nm}_{k}', c_): m.mesh(f'screen_{nm}_{k}', [f([(x - 1.6, yc - 1.4, zf + .1), (x + 1.6, yc - 1.4, zf + .1), (x + 1.6, yc + 1.4, zf + .1), (x - 1.6, yc + 1.4, zf + .1)], (0, 0, 1), 'pult', lambda p: (p.fill('18231f'), [p.px(i, j, '2b3c36') for i in range(p.w) for j in range(p.h) if 3 < i + j < 7]), bevel=False, res=5, own=True)], origin=c_)
    B = Bag(); X = 7.7 if not rear else 8.4; q0, q1 = PZ + 1.4, min(EZ + 8.5, zs(6.88)); y = CU + 1.7                                                                                                                       # боковые пульты и тумба с компасом
    def strip(seed):
        def d(p):
            p.fill('a'); p.edge(); w = p.w
            for q, j in enumerate(range(2, p.h - 6, 8)): p.rect(1, j, w - 2, 7, '17191b'); dial(p, w * .5, j + 3.5, 2.3, 'x', q * .13) if (q + seed) % 3 == 0 and w > 6 else [p.px(2 + i * 2, j + v, RED if (i + q * 3 + v) % 11 == 0 else WHITE if (i + q + v) % 4 else ORG) for i in range((w - 3) // 2) for v in (2, 4)]
        return d
    for s in SX: a, b = sorted((s * 5.6, s * X)); B.F.append(f([(a, y, q0), (b, y, q0), (b, y, q1), (a, y, q1)], (0, 1, 0), 'dash', strip(s + 1), bevel=False, res=5, own=True)); B.box((min(s * 5.6, s * (X - .5)), FL, q0), (max(s * 5.6, s * (X - .5)), y - .02, q1), 'trim', {k: (lambda p: (p.fill('b'), p.edge())) for k in 'ewns'}, hide='ud')
    def ped(p): p.fill('a'); p.edge(); dial(p, p.w / 2, p.h * .30, min(p.w * .36, p.h * .26), 'hsi'); p.rect(2, int(p.h * .68), p.w - 4, 3, '15171a'); [p.px(3 + i * 2, int(p.h * .68) + 1, c__) for i, c__ in enumerate((WHITE, ORG, WHITE, GRN)) if 3 + i * 2 < p.w - 2]
    yb = max(FL + .2, y0 - 4.2); B.F.append(f([(-1.7, yb, PZ + 1.1), (1.7, yb, PZ + 1.1), (1.7, y0, PZ + .15), (-1.7, y0, PZ + .15)], (0, .2, 1), 'dash', ped, bevel=False, res=6, own=True)); [B.F.append(f([(s * 1.7, yb, PZ + 1.1), (s * 1.7, y0, PZ + .15), (s * 1.7, y0, PZ - 1.5), (s * 1.7, yb, PZ - 1.5)], (s, 0, 0), 'dash', tone='s1', bevel=False)) for s in SX]; B.put(m, 'consoles_' + nm, (0, y, EZ))
    B = Bag(); x = 4.9; z = EZ + 1; T = lambda *k: fabric(*k); lo = 3.2 if rear else 2.4                                                                                                                                # К-36
    B.box((-4.4, FL + .3 if rear else 44.6, z - 4), (4.4, CU - 1.6, z + lo), 'iron', hide='d') if CU - 1.6 > (FL + .3 if rear else 44.6) + .3 else None; not rear and B.box((-4.4, FL, z - 4), (4.4, 44.6, z + .8), 'iron', dict(n=lambda p: seam(p, y=2)), hide='du'); B.box((-x + .5, CU - 1.6, z - 4.6), (x - .5, CU, z + 4), 'seat', {k: T(.5) for k in 'une'})
    for s in SX: a, b = sorted((s * (x - .5), s * x)); B.box((a, CU - 1.5, z - 4.4), (b, CU + 1.3, z + 4), 'iron', dict(u=lambda p: p.fill('h1'))); B.box((s * 3.4 - .5, CU - .9, z + 5.4), (s * 3.4 + .5, CU + 13, z + 6.3), 'dash', hide='d')
    B.box((-x + .55, CU, z + 3.4), (x - .55, CU + 11.4, z + 5.4), 'seat', dict(n=T(.33, .66), s=T(), u=T(), e=T(), w=T()), rot=(-4, 0, 0), o=(0, CU, z + 4)); B.box((-2.8, CU + 11.2, z + 3.4), (2.8, CU + 14.2, z + 6.2), 'blk', dict(n=lambda p: (p.fill('a'), p.edge(), p.rect(1, p.h // 2, p.w - 2, 1, 's2')), u=lambda p: p.edge()))
    for s in SX: B.box((s * 1.1 - 1.0, CU + .9, z - 5.3), (s * 1.1 + 1.0, CU + 1.5, z - 4.7), 'red', dict(u=lambda p: p.fill('h1'), s=lambda p: p.fill('h1'))); [B.box((s * 1.1 + g - .22, CU - .5, z - 5.25), (s * 1.1 + g + .22, CU + .95, z - 4.75), 'red') for g in (-.8, .8)]
    B.put(m, 'seat_' + nm, (0, CU, z)); Bt = Bag(); zc = EZ - 7.2; h0 = max(FL + 1.6, y0 - 4.0); c_ = (0, h0, zc)                                                                                                            # ручка, РУД, педали
    Bt.box((-1.3, FL, zc - 1.4), (1.3, h0 - .4, zc + 1.4), 'rubber', dict(u=lambda p: p.edge()), hide='d'); Bt.box((-.8, h0 - .4, zc - .8), (.8, h0 + .2, zc + .8), 'rubber', hide='d')
    with m.group('stick_' + nm, c_): B = Bag(); yy = h0 + 4.6; small(B, (-.3, h0, zc - .3), (.3, yy, zc + .3), 'dash', 'rod', hide='d'); r = dict(rot=(-10, 0, 0), o=(0, yy, zc)); small(B, (-.5, yy - .2, zc - .5), (.5, yy + 2.2, zc + .5), 'tyre', 'grip', **r); small(B, (-.75, yy + 2.1, zc - 1), (.75, yy + 3.1, zc + .6), 'pult', 'head', **r); small(B, (-.2, yy + 1.2, zc - 1.1), (.2, yy + 1.9, zc - .5), 'red', 'rod', **r); B.put(m, 'stick_' + nm, c_)
    xt = -(5.6 + X) / 2; zt = EZ + 1.5; Bt.box((xt - .75, y, zt - 2.8), (xt + .75, y + .5, zt + 2.8), 'pult', dict(u=lambda p: p.rect(p.w // 2, 1, 1, p.h - 2, 'd')), hide='d'); Bt.put(m, 'control_boots_' + nm, (0, FL, zc)); c_ = (xt, y + .3, zt)
    with m.group('throttle_' + nm, c_): B = Bag(); [small(B, (xt + g - .2, y + .3, zt - .3), (xt + g + .2, y + 2.4, zt + .3), 'metal', 'rod', hide='d') for g in (-.4, .4)]; small(B, (xt - .8, y + 2.3, zt - .9), (xt + .8, y + 3.3, zt + .9), 'tyre', 'grip'); small(B, (xt + .75, y + 2.6, zt - .5), (xt + .95, y + 3.1, zt), 'red', 'rod'); B.put(m, 'throttle_' + nm, c_)
    for g, k in ((-1, 'L'), (1, 'R')):
        c_ = (g * 3.6, FL + .7, PZ + (0 if not rear else 1.2))
        with m.group(f'pedal_{nm}_{k}', c_): B = Bag(); r = dict(rot=(-28, 0, 0), o=c_); h = 3 if not rear else 1.9; B.box((c_[0] - 1.2, c_[1], c_[2] - .3), (c_[0] + 1.2, c_[1] + h, c_[2] + .3), 'metal', dict(s=lambda p: (p.fill('h1'), p.rect(1, 1, max(1, p.w - 2), max(1, p.h - 2), '1e1f21'))), **r); B.box((c_[0] - .4, FL, c_[2] - .4), (c_[0] + .4, c_[1] + .4, c_[2] + .4), 'iron', hide='d'); B.put(m, f'pedal_{nm}_{k}', c_)
