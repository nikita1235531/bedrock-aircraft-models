"""Кабина F-16C: пульты, кресло ACES II и боковая ручка по объёмному скану настоящей кабины, доска по описанию DCS F-16C. Прицел, под ним пульт ввода, два экрана, посередине столбик приборов."""
from instruments import *
IN = [(2.55, [(.17, 2.36), (.34, 2.10), (.33, None)]), (2.85, [(.31, 2.365), (.41, 2.10), (.39, None)]), (3.30, [(.40, 2.37), (.50, 2.10), (.46, None)]), (3.90, [(.43, 2.44), (.55, 2.12), (.47, None)]), (4.65, [(.43, 2.54), (.62, 2.15), (.48, None)]), (5.68, [(.29, 2.69), (.50, 2.38), (.48, None)])]
CU = EY_ - 12.2; PZ = EZ - 10.9; y0 = EY_ - 13.6; W = 7.5; tz = lambda y: PZ - (y - y0) * .12; DECK = FL
SCR = dict(mfd_left=(-4.35, 4.4, 1.5, 1.5), mfd_right=(4.35, 4.4, 1.5, 1.5), ded=(4.3, 7.15, 1.5, .6)); at_screen = lambda k: (SCR[k][0], y0 + SCR[k][1], tz(y0 + SCR[k][1]) + .8)
def cockpit(m):
    F = []; up = lambda q, i: Yg(q[1]) + (.4 if i == 0 else 0); sill = lambda q: float(np.interp(q, (2.5, 2.85, 3.3, 3.9, 4.65, 5.35, 5.7), (.20, .34, .43, .46, .46, .40, .33)))
    for k, ((s0, A), (s1, B)) in enumerate(zip(IN, IN[1:])):
        lo = FL; P = lambda q, i, s, z: (s * q[0] * 16, lo if q[1] is None else up(q, i), zs(z))
        for i in range(2):
            for s in SX: patch4(F, [P(A[i], i, s, s0), P(A[i + 1], i + 1, s, s0), P(B[i + 1], i + 1, s, s1), P(B[i], i, s, s1)], (-s, .2, 0), 'trim', deco=lambda p, i=i: (p.fill('ab'[i]), p.edge(), [tone_at(p, line_at(where(p)[2], z), 's1') for z in (-78, -64)]))
        for s in SX: patch4(F, [(s * A[0][0] * 16, up(A[0], 0), zs(s0)), (s * B[0][0] * 16, up(B[0], 0), zs(s1)), (s * sill(s1) * 16, Yg(B[0][1]) + .2, zs(s1)), (s * sill(s0) * 16, Yg(A[0][1]) + .2, zs(s0))], (0, 1, 0), 'trim', deco=lambda p: p.fill('h1'))
        F.append(f([(-A[2][0] * 16, lo, zs(s0)), (A[2][0] * 16, lo, zs(s0)), (B[2][0] * 16, lo, zs(s1)), (-B[2][0] * 16, lo, zs(s1))], (0, 1, 0), 'rubber', lambda p: (p.fill('b'), [p.rect(0, j, p.w, 1, 's2') for j in range(2, p.h, 3)]), bevel=False))
    patch4(F, [V(-.19, 2.355, 2.49), V(.19, 2.355, 2.49), (.17 * 16, Yg(2.36) + .4, zs(2.56)), (-.17 * 16, Yg(2.36) + .4, zs(2.56))], (0, 1, 0), 'glare', deco=lambda p: p.fill('a'))
    for (s, h), o, lo in ((IN[0], 1, FL), (IN[-1], -1, DECK)): q = [(h[0][0] * 16, up(h[0], 0)), (h[1][0] * 16, Yg(h[1][1])), (h[2][0] * 16, lo)]; F.append(f([(-a, b, zs(s)) for a, b in q] + [(a, b, zs(s)) for a, b in q[::-1]], (0, 0, o), 'trim', lambda p: p.fill('s1'), bevel=False))
    x = .30 * 16; B = Bag().add(F); B.box((-x, DECK, zs(4.72)), (x, Yg(2.52), zs(5.67)), 'trim', dict(u=lambda p: (p.fill('b'), p.edge(), seam(p, x=p.w // 2)), n=lambda p: (p.fill('b'), p.edge())), hide='d'); B.put(m, 'cabin_shell', V(0, 2.2, 4)); board(m); consoles(m); seat(m); controls(m)
def paint_board(p):
    p.fill('a'); p.edge(); k = p.frame[3][0]; at2 = lambda x, y: at(p, x, y0 + y, tz(y0 + y))
    def box(xa, ya, xb, yb, c, hi=None): i, j = at2(xa, yb); a, b = at2(xb, ya); p.rect(i, j, a - i, b - j, c); hi and p.rect(i, j, a - i, 1, hi); return i, j, a, b
    box(-2.3, .1, 2.3, 5.9, 'b', 'h1')
    for x, y, r, q, n in ((-1.12, 4.95, .92, 'plain', .62), (1.12, 4.95, .92, 'plain', .1), (0, 2.95, 1.02, 'adi', 0), (0, .95, .88, 'hsi', 0), (6.55, 5.9, .5, 'plain', .2), (6.6, 4.6, .5, 'plain', .35), (6.65, 3.3, .5, 'plain', .7), (6.6, 2.0, .5, 'plain', .5)): i, j = at2(x, y); dial(p, i, j, r * k, q, n)
    i, j = at2(-4.3, 7.15); dial(p, i, j, .72 * k, 'x', .3); [p.px(int(i + a), int(j + b), GRN) for a, b in ((-2, -1), (1, 2), (2, -2))]                                                     # индикатор облучения
    for x in np.arange(-6.6, -5.9, .5):
        for y in (2.2, 3.2, 4.2, 5.2): i, j = at2(x, y); p.rect(i, j, 2, 2, {(-6.6, 5.2): 'b0452c', (-6.6, 2.2): 'd0a63a'}.get((round(float(x), 1), y), '6b7276'))
    for x in np.arange(-5.4, -3.1, .55): i, j = at2(x, 1.6); p.rect(i, j, 2, 1, WHITE if int(x * 5) % 3 else ORG); i, j = at2(-x, 1.6); p.rect(i, j, 2, 1, WHITE if int(x * 5) % 3 else ORG)
def planar_(Q): n = np.cross(U3(Q[1]) - Q[0], U3(Q[2]) - Q[0]); return abs((U3(Q[3]) - Q[0]) @ n / np.linalg.norm(n)) < .05
def art_(k):
    def d(p):
        w, h = p.w, p.h; p.fill('10201a' if k == 'ded' else '0f1916'); c = w // 2
        if k == 'ded': [p.px(i, j, GRN) for j in range(1, h - 1, 2) for i in range(1, w - 1) if (i * 7 + j * 3) % 5 < 3]
        elif k == 'mfd_left': [p.px(c + a, int(h * .75) - b, '3f9c5a') for a, b in ((-5, 7), (5, 7), (-4, 5), (4, 5), (-3, 3), (3, 3), (-2, 1), (2, 1))]; p.rect(1, 3, w - 2, 1, '2f6a42'); p.px(c - 2, 6, WHITE); p.px(c + 3, 5, 'c0452c'); p.rect(2, h - 2, w - 4, 1, GREY)
        else: p.rect(c, 2, 1, h - 5, WHITE); p.rect(c - 4, 7, 9, 1, WHITE); p.rect(c - 1, h - 4, 3, 1, WHITE); p.px(c - 3, 9, GRN); p.px(c + 3, 9, GRN); p.rect(2, h - 2, w - 4, 1, GREY)
    return d
def board(m):
    B = Bag(); P = [(-W + .4, 0), (W - .4, 0), (W, 3.6), (W - 1.2, 8.0), (-W + 1.2, 8.0), (-W, 3.6)]; pt = lambda x, y, d=0: (x, y0 + y, tz(y0 + y) + d); B.F.append(f([pt(x, y) for x, y in P], (0, .12, 1), 'dash', paint_board, bevel=False, res=7, own=True)); bk = [pt(x, y, -1.2) for x, y in P]; B.add([f(bk, (0, 0, -1), 'trim', lambda p: (p.fill('a'), p.edge()), bevel=False)]); B.add(band([pt(x, y) for x, y in P], bk, 'dash'))
    z1 = tz(y0 + 8.2) + .9; C = [(-W + 1.0, 7.8), (-W + 1.7, 8.7), (-3.0, 9.2), (3.0, 9.2), (W - 1.7, 8.7), (W - 1.0, 7.8)]; ze = zs(2.60); G = [(x * .40, y0 + min(y, 9.0) - .9, ze) for x, y in C]                                                             # козырёк до стекла и до бортов
    B.add([f([(x, y0 + y - (.45 if y > 8.5 else 0), z1 - .8) for x, y in C], (0, 0, 1), 'pult', lambda p: (p.fill('a'), p.edge()), bevel=False)])
    for i in range(5):
        (xa, ya), (xb, yb) = C[i], C[i + 1]; B.add([f([(xa, y0 + ya, z1), (xb, y0 + yb, z1), (xb, y0 + yb - .8, z1), (xa, y0 + ya - .8, z1)], (0, 0, 1), 'blk', lambda p: p.fill('a'), bevel=False), f([(xa, y0 + ya - .8, z1), (xb, y0 + yb - .8, z1), (xb, y0 + yb - .8, z1 - .8), (xa, y0 + ya - .8, z1 - .8)], (0, -1, 0), 'blk', tone='s1', bevel=False)])
        Q = [(xa, y0 + ya, z1), (xb, y0 + yb, z1), G[i + 1], G[i]]; B.add([f(t, (xa + xb, 8, 0), 'glare', lambda p: p.fill('a'), bevel=False) for t in ([Q] if planar_(Q) else [Q[:3], [Q[0], Q[2], Q[3]]])])
    for s in SX:
        Q = [(s * (W - 1.0), y0 + 7.8, z1), (s * 7.6, y0 + 6.2, z1), (s * 3.9, y0 + 5.6, ze), (G[-1][0] * s, G[-1][1], ze)]; B.add([f(t, (0, 1, 0), 'glare', lambda p: p.fill('a'), bevel=False) for t in (Q[:3], [Q[0], Q[2], Q[3]])])
        B.add([f([(s * x, y0 + y, z1 - .05) for x, y in ((6.2, 6.0), (6.2, 7.9), (W - 1.0, 7.8), (7.6, 6.2), (7.9, 5.2), (7.9, 3.4), (7.1, 3.4))], (0, 0, 1), 'dash', tone='s1', bevel=False)]) if 0 else None
    bez = lambda p: (p.fill('26292c'), p.edge(), [p.px(i, j, '7d858a') for i in range(1, p.w - 1, 2) for j in (0, p.h - 1)])
    for k, (x, y, a, b) in SCR.items(): a, b, z = a + .35, b + .35, tz(y0 + y) + .7; B.box((x - a, y0 + y - b, z - 1.5), (x + a, y0 + y + b, z), 'pult', hide='s'); B.F.append(f([(x - a, y0 + y - b, z), (x + a, y0 + y - b, z), (x + a, y0 + y + b, z), (x - a, y0 + y + b, z)], (0, 0, 1), 'pult', bez, bevel=False, res=5, own=True))
    zi = tz(y0 + 7) + 1.1; B.box((-2.35, y0 + 6.15, zi - 1.5), (2.35, y0 + 8.25, zi), 'pult', hide='s')                        # пульт ввода под прицелом
    def icp(p): p.fill('a'); p.edge(); w, h = p.w, p.h; [p.rect(3 + 4 * i, 2 + 3 * k, 3, 2, 'c9cfd0' if (i, k) != (0, 0) else 'd0a63a') for i in range((w - 4) // 4) for k in range((h - 2) // 3)]
    B.F.append(f([(-2.35, y0 + 6.15, zi), (2.35, y0 + 6.15, zi), (2.35, y0 + 8.25, zi), (-2.35, y0 + 8.25, zi)], (0, 0, 1), 'pult', icp, bevel=False, res=6, own=True))
    yh = y0 + 9.0; B.box((-1.9, y0 + 8.2, PZ - 1.4), (1.9, yh + .4, z1 + .3), 'pult', dict(s=lambda p: (p.fill('a'), p.edge())))                                                                                              # прицел на стекле
    for g in SX: B.box((g * 2.0 - .14, yh, PZ - .5), (g * 2.0 + .14, yh + 5.2, PZ - .2), 'pult')
    B.box((-2.14, yh + 5.1, PZ - .5), (2.14, yh + 5.35, PZ - .2), 'pult'); B.put(m, 'instrument_board', (0, y0 + 4, PZ))
    for k, (x, y, a, b) in SCR.items():
        c = at_screen(k)
        with m.group('screen_' + k, c): m.mesh('screen_' + k, [f([(x - a, c[1] - b, c[2]), (x + a, c[1] - b, c[2]), (x + a, c[1] + b, c[2]), (x - a, c[1] + b, c[2])], (0, 0, 1), 'pult', art_(k), bevel=False, res=5, own=True)], origin=c)
def consoles(m):
    B = Bag(); X = 7.7; q0, q1 = PZ + 1.4, zs(4.70); y = CU + 1.2
    def side(p):
        p.fill('a'); p.edge(); w = p.w
        for q, j in enumerate(range(2, p.h - 7, 8)): p.rect(1, j, w - 2, 7, '1d2022'); dial(p, w * .3, j + 3.5, 2.2, 'x', q * .17) if q % 3 == 1 else [p.px(2 + i * 2, j + v, WHITE if (i + v + q) % 4 else ORG) for i in range((w - 3) // 2) for v in (2, 4)]
    for s in SX: a, b = sorted((s * 5.15, s * X)); B.F.append(f([(a, y, q0), (b, y, q0), (b, y, q1), (a, y, q1)], (0, 1, 0), 'dash', side, bevel=False, res=5, own=True)); B.box((min(s * 5.15, s * (X - .4)), FL, q0), (max(s * 5.15, s * (X - .4)), y - .02, q1), 'trim', {k: (lambda p: (p.fill('b'), p.edge())) for k in 'ewns'}, hide='ud')
    B.put(m, 'consoles', (0, y, EZ))
def seat(m):
    B = Bag(); x = 4.9; z = EZ + 1; T = lambda *k: fabric(*k); zb = zs(4.70)                                       # ACES II: тёмный мех, серые ремни, жёлтое кольцо
    B.box((-4.3, FL, z - 4), (4.3, CU - 1.6, min(z + 2.2, zb)), 'iron', dict(n=lambda p: seam(p, y=2)), hide='d'); B.box((-x + .5, CU - 1.6, z - 4.6), (x - .5, CU, z + 4), 'seat', {k: T(.5) for k in 'une'})
    for s in SX: a, b = sorted((s * (x - .5), s * x)); B.box((a, CU - 1.4, z - 4.4), (b, CU + 1.3, z + 4), 'iron', dict(u=lambda p: p.fill('h1'))); B.box((s * 3.3 - .4, CU + .2, z + 5.6), (s * 3.3 + .4, CU + 11.4, z + 6.4), 'iron', hide='d')
    r = dict(rot=(-9, 0, 0), o=(0, CU, z + 4)); B.box((-x + .55, CU, z + 2.8), (x - .55, CU + 10.4, z + 4.8), 'seat', dict(n=T(.33, .66), s=T(), u=T(), e=T(), w=T()), **r); [B.box((s * 2.1 - .5, CU + 2.6, z + 2.4), (s * 2.1 + .5, CU + 9.8, z + 2.95), 'leg', dict(n=lambda p: (p.fill('8b9196'), p.edge())), **r) for s in SX]
    B.box((-2.9, CU + 10.2, z + 4.0), (2.9, CU + 12.9, z + 6.7), 'blk', dict(n=lambda p: (p.fill('a'), p.edge(), p.rect(1, p.h // 2, p.w - 2, 1, 's2')), u=lambda p: p.edge()))
    yel = lambda p: [p.px(i, j, 'd6b03a' if (i + j) % 4 < 2 else '1b1c1d') for i in range(p.w) for j in range(p.h)]; B.box((-1.0, CU + .8, z - 5.3), (1.0, CU + 1.5, z - 4.7), 'iron', dict.fromkeys('nsu', yel)); [B.box((g * .85 - .2, CU - .5, z - 5.25), (g * .85 + .2, CU + .85, z - 4.75), 'iron', dict.fromkeys('ns', yel)) for g in SX]; B.put(m, 'seat', (0, CU, z))
def controls(m):
    y = CU + 1.2; Bt = Bag(); xs_ = 6.5; zc = EZ - 3.2; c_ = (xs_, y + .5, zc); Bt.box((xs_ - 1.0, y, zc - 1.4), (xs_ + 1.0, y + .5, zc + 1.4), 'rubber', dict(u=lambda p: p.edge()), hide='d'); Bt.box((xs_ - 1.1, y, zc + 2.4), (xs_ + 1.1, y + .9, zc + 6.6), 'blk', dict(u=T_), hide='d')                     # боковая ручка и подлокотник
    with m.group('stick', c_): B = Bag(); r = dict(rot=(-12, 0, 0), o=c_); small(B, (xs_ - .45, y + .5, zc - .45), (xs_ + .45, y + 3.0, zc + .45), 'tyre', 'grip', **r); small(B, (xs_ - .75, y + 2.9, zc - .9), (xs_ + .75, y + 4.0, zc + .6), 'pult', 'head', **r); small(B, (xs_ - .2, y + 1.9, zc - .95), (xs_ + .2, y + 2.6, zc - .4), 'red', 'rod', **r); B.put(m, 'stick', c_)
    xt = -6.5; zt = EZ - 2.6; Bt.box((xt - .8, y, zt - 3), (xt + .8, y + .45, zt + 3), 'pult', dict(u=lambda p: p.rect(p.w // 2, 1, 1, p.h - 2, 'd')), hide='d'); Bt.put(m, 'control_boots', (0, y, zc)); c_ = (xt, y + .3, zt)
    with m.group('throttle', c_): B = Bag(); small(B, (xt - .3, y + .3, zt - .4), (xt + .3, y + 2.2, zt + .4), 'metal', 'rod', hide='d'); small(B, (xt - 1.1, y + 2.1, zt - 1.1), (xt + 1.1, y + 3.4, zt + 1.1), 'tyre', 'grip'); small(B, (xt + 1.05, y + 2.4, zt - .5), (xt + 1.25, y + 3.0, zt + .1), 'red', 'rod'); B.put(m, 'throttle', c_)
    c_ = (-6.3, y0 + 1.0, tz(y0 + 1.6) + .2)
    with m.group('gear_lever', c_): B = Bag(); small(B, (c_[0] - .15, c_[1] - .15, c_[2] - .5), (c_[0] + .15, c_[1] + .15, c_[2] + .9), 'metal', 'rod'); small(B, (c_[0] - .4, c_[1] - .4, c_[2] + .9), (c_[0] + .4, c_[1] + .4, c_[2] + 1.6), 'white', 'grip'); B.put(m, 'gear_lever', c_)
    for g, k in ((-1, 'L'), (1, 'R')):
        c_ = (g * 3.6, FL + .7, PZ - 2.2)
        with m.group(f'pedal_{k}', c_): B = Bag(); r = dict(rot=(-28, 0, 0), o=c_); B.box((c_[0] - 1.2, c_[1], c_[2] - .3), (c_[0] + 1.2, c_[1] + 2.4, c_[2] + .3), 'metal', dict(s=lambda p: (p.fill('h1'), p.rect(1, 1, max(1, p.w - 2), max(1, p.h - 2), '1e1f21'))), **r); B.box((c_[0] - .4, FL, c_[2] - .4), (c_[0] + .4, c_[1] + .4, c_[2] + .4), 'iron', hide='d'); B.put(m, f'pedal_{k}', c_)
T_ = lambda p: (p.fill('b'), p.edge())
