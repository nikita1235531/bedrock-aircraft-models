"""Кабина Rafale C по описанию из лётного обзора Flightglobal: широкий прицел, сразу под ним центральный экран, по бокам два сенсорных, боковая ручка справа, рычаг тяги слева."""
from instruments import *
END = 4.57                                                                                                     # дальше под полом ниша носовой стойки и каналы, пол поднимается
IN = [(2.45, [(.385, 2.325), (.44, 2.10), (.44, None)]), (3.62, [(.585, 2.34), (.60, 2.10), (.58, None)]), (END, [(.60, 2.35), (.65, 2.12), (.60, None)]), (5.765, [(.55, 2.395), (.60, 2.12), (.60, None)])]
CU = EY_ - 12.2; PZ = EZ - 10.9; y0 = EY_ - 13.6; W = 7.6; tz = lambda y: PZ - (y - y0) * .12; DECK = FL2 = (2.03 + LIFT) * 16
SCR = dict(hld=(0, 5.55, 1.75, 1.6), left=(-5.15, 4.7, 1.45, 1.45), right=(5.15, 4.7, 1.45, 1.45)); at_screen = lambda k: (SCR[k][0], y0 + SCR[k][1], tz(y0 + SCR[k][1]) + .8)
def cockpit(m):
    F = []; up = lambda q, i: Yg(q[1]) + (.4 if i == 0 else 0); sill = lambda q: float(np.interp(q, (2.40, 3.62, 4.10, 4.80, 5.75), (.435, .635, .655, .65, .60)))
    for k, ((s0, A), (s1, B)) in enumerate(zip(IN, IN[1:])):
        lo = FL if k < 2 else DECK; P = lambda q, i, s, z: (s * q[0] * 16, lo if q[1] is None else up(q, i), zs(z))
        for i in range(2):
            for s in SX: patch4(F, [P(A[i], i, s, s0), P(A[i + 1], i + 1, s, s0), P(B[i + 1], i + 1, s, s1), P(B[i], i, s, s1)], (-s, .2, 0), 'trim', deco=lambda p, i=i: (p.fill('ab'[i]), p.edge(), [tone_at(p, line_at(where(p)[2], z), 's1') for z in (-78, -64)]))
        for s in SX: patch4(F, [(s * A[0][0] * 16, up(A[0], 0), zs(s0)), (s * B[0][0] * 16, up(B[0], 0), zs(s1)), (s * sill(s1) * 16, Yg(B[0][1]) + .2, zs(s1)), (s * sill(s0) * 16, Yg(A[0][1]) + .2, zs(s0))], (0, 1, 0), 'trim', deco=lambda p: p.fill('h1'))
        F.append(f([(-A[2][0] * 16, lo, zs(s0)), (A[2][0] * 16, lo, zs(s0)), (B[2][0] * 16, lo, zs(s1)), (-B[2][0] * 16, lo, zs(s1))], (0, 1, 0), 'rubber', lambda p: (p.fill('b'), [p.rect(0, j, p.w, 1, 's2') for j in range(2, p.h, 3)]), bevel=False))
    patch4(F, [V(-.40, 2.318, 2.30), V(.40, 2.318, 2.30), (.435 * 16, Yg(2.325) + .4, zs(2.47)), (-.435 * 16, Yg(2.325) + .4, zs(2.47))], (0, 1, 0), 'glare', deco=lambda p: p.fill('a'))
    x = IN[2][1][2][0] * 16; F.append(f([(-x, FL, zs(END)), (x, FL, zs(END)), (x, DECK, zs(END)), (-x, DECK, zs(END))], (0, 0, -1), 'trim', lambda p: p.fill('s1'), bevel=False))
    for (s, h), o, lo in ((IN[0], 1, FL), (IN[-1], -1, DECK)): q = [(h[0][0] * 16, up(h[0], 0)), (h[1][0] * 16, Yg(h[1][1])), (h[2][0] * 16, lo)]; F.append(f([(-a, b, zs(s)) for a, b in q] + [(a, b, zs(s)) for a, b in q[::-1]], (0, 0, o), 'trim', lambda p: p.fill('s1'), bevel=False))
    x = .50 * 16; B = Bag().add(F); B.box((-x, DECK, zs(5.05)), (x, Yg(2.42), zs(5.755)), 'trim', dict(u=lambda p: (p.fill('b'), p.edge(), seam(p, x=p.w // 2)), n=lambda p: (p.fill('b'), p.edge())), hide='d'); B.put(m, 'cabin_shell', V(0, 2.2, 4)); board(m); consoles(m); seat(m); controls(m)
def paint_board(p):
    p.fill('a'); p.edge(); k = p.frame[3][0]; at2 = lambda x, y: at(p, x, y0 + y, tz(y0 + y))
    def box(xa, ya, xb, yb, c, hi=None): i, j = at2(xa, yb); a, b = at2(xb, ya); p.rect(i, j, a - i, b - j, c); hi and p.rect(i, j, a - i, 1, hi); return i, j, a, b
    box(-3.1, .9, 3.1, 3.2, 'b', 'h1'); i, j = at2(-1.9, 2.05); dial(p, i, j, 1.0 * k, 'adi'); i, j, a, b = box(-.5, 1.2, 1.4, 2.9, '101416', '5a6064'); [p.px(x, y, GRN) for x in range(i + 1, a - 1, 2) for y in (j + 2, j + 5, j + 8) if y < b - 1]                          # резервный горизонт и табло
    for x in (1.9, 2.3, 2.7):
        for y in (1.4, 2.0, 2.6): i, j = at2(x, y); p.rect(i, j, 2, 2, {(1.9, 2.6): 'b0452c', (2.7, 1.4): 'd0a63a'}.get((x, y), '6b7276'))
    for s in SX:
        for x in np.arange(3.7, 6.7, .55): i, j = at2(s * x, 2.3); p.rect(i, j, 2, 1, WHITE if int(x * 5) % 3 else ORG); i, j = at2(s * x, 7.2); p.px(i, j, GREY)
    i, j, a, b = box(-7.0, .7, -4.2, 1.8, 'b', 'h1'); p.rect(i + 2, (j + b) // 2 - 1, 5, 3, 'd0a63a'); [p.px(i + 3 + t * 2, (j + b) // 2, '15171a') for t in range(2)]; [p.rect(i + 10 + t * 3, (j + b) // 2 - 1, 2, 2, GRN) for t in range(3) if i + 11 + t * 3 < a]; box(4.2, .7, 7.0, 1.8, 'b', 'h1')
def planar_(Q): n = np.cross(U3(Q[1]) - Q[0], U3(Q[2]) - Q[0]); return abs((U3(Q[3]) - Q[0]) @ n / np.linalg.norm(n)) < .05
def art_(k):
    def d(p):
        w, h = p.w, p.h; p.fill('0f1a24' if k == 'hld' else '12181c'); c = w // 2
        if k == 'hld': [p.px(int(c + r * math.cos(a)), int(h * .72 + r * math.sin(a)), '3f7f9c') for r in (4, 7) for a in np.arange(math.pi, math.tau, .16) if 0 <= int(h * .72 + r * math.sin(a)) < h and 0 <= int(c + r * math.cos(a)) < w]; p.rect(c, int(h * .72) - 1, 1, 3, WHITE); p.px(c - 4, 4, 'c0452c'); p.px(c + 3, 6, 'c0452c'); p.px(c + 5, h - 5, GRN); p.rect(1, h - 2, w - 2, 1, '2f5a3a')
        elif k == 'left': p.rect(2, 2, 2, h - 5, GRN); p.rect(5, 5, 2, h - 8, GRN); p.rect(8, 3, 2, h - 6, 'd0a63a'); p.rect(1, h - 2, w - 2, 1, GREY)
        else: p.rect(c, 2, 1, h - 5, WHITE); p.rect(c - 4, 6, 9, 1, WHITE); p.rect(c - 1, h - 4, 3, 1, WHITE); p.px(c - 3, 8, GRN); p.px(c + 3, 8, GRN); p.rect(1, h - 2, w - 2, 1, GREY)
    return d
def board(m):
    B = Bag(); P = [(-W + .4, 0), (W - .4, 0), (W, 3.5), (W - .9, 8.0), (-W + .9, 8.0), (-W, 3.5)]; pt = lambda x, y, d=0: (x, y0 + y, tz(y0 + y) + d); B.F.append(f([pt(x, y) for x, y in P], (0, .12, 1), 'dash', paint_board, bevel=False, res=7, own=True)); bk = [pt(x, y, -1.2) for x, y in P]; B.add([f(bk, (0, 0, -1), 'trim', lambda p: (p.fill('a'), p.edge()), bevel=False)]); B.add(band([pt(x, y) for x, y in P], bk, 'dash'))
    z1 = tz(y0 + 8.2) + .9; C = [(-W + .1, 7.9), (-W + 1.1, 9.0), (-3.2, 9.6), (3.2, 9.6), (W - 1.1, 9.0), (W - .1, 7.9)]; ze = zs(2.52); G = [(x * .78, y0 + min(y, 9.2) - 4.6 + (.9 if abs(x) < 4 else 0), ze) for x, y in C]                                                             # козырёк до стекла и до бортов
    B.add([f([(x, y0 + y - (.45 if y > 8.5 else 0), z1 - .8) for x, y in C], (0, 0, 1), 'pult', lambda p: (p.fill('a'), p.edge()), bevel=False)])
    for i in range(5):
        (xa, ya), (xb, yb) = C[i], C[i + 1]; B.add([f([(xa, y0 + ya, z1), (xb, y0 + yb, z1), (xb, y0 + yb - .8, z1), (xa, y0 + ya - .8, z1)], (0, 0, 1), 'blk', lambda p: p.fill('a'), bevel=False), f([(xa, y0 + ya - .8, z1), (xb, y0 + yb - .8, z1), (xb, y0 + yb - .8, z1 - .8), (xa, y0 + ya - .8, z1 - .8)], (0, -1, 0), 'blk', tone='s1', bevel=False)])
        Q = [(xa, y0 + ya, z1), (xb, y0 + yb, z1), G[i + 1], G[i]]; B.add([f(t, (xa + xb, 8, 0), 'glare', lambda p: p.fill('a'), bevel=False) for t in ([Q] if planar_(Q) else [Q[:3], [Q[0], Q[2], Q[3]]])])
    for s in SX:
        Q = [(s * (W - .1), y0 + 7.9, z1), (s * 9.0, y0 + 6.6, z1), (s * 6.2, y0 + 3.6, ze), (G[-1][0] * s, G[-1][1], ze)]; B.add([f(t, (0, 1, 0), 'glare', lambda p: p.fill('a'), bevel=False) for t in (Q[:3], [Q[0], Q[2], Q[3]])])
        B.add([f([(s * x, y0 + y, z1 - .05) for x, y in q], (0, 0, 1), 'dash', tone='s1', bevel=False) for q in (((6.55, 6.4), (6.55, 8.0), (7.5, 7.9), (9.0, 6.6), (9.0, 6.4)), ((7.0, 3.2), (7.0, 6.4), (9.0, 6.4), (9.0, 3.2)))])
    bez = lambda p: (p.fill('26292c'), p.edge(), [p.px(i, j, '7d858a') for i in range(1, p.w - 1, 2) for j in (0, p.h - 1)])
    for k, (x, y, a, b) in SCR.items(): a, b, z = a + .35, b + .35, tz(y0 + y) + .7; B.box((x - a, y0 + y - b, z - 1.5), (x + a, y0 + y + b, z), 'pult', hide='s'); B.F.append(f([(x - a, y0 + y - b, z), (x + a, y0 + y - b, z), (x + a, y0 + y + b, z), (x - a, y0 + y + b, z)], (0, 0, 1), 'pult', bez, bevel=False, res=5, own=True))
    yh = y0 + 9.3; B.box((-2.6, y0 + 7.7, PZ - 1.4), (2.6, yh, z1 + .4), 'pult', dict(s=lambda p: (p.fill('a'), p.edge())))                                                                                              # широкий прицел
    for g in SX: B.box((g * 2.75 - .15, yh - .4, PZ - .5), (g * 2.75 + .15, yh + 4.3, PZ - .2), 'pult')
    B.box((-2.9, yh + 4.2, PZ - .5), (2.9, yh + 4.5, PZ - .2), 'pult'); B.put(m, 'instrument_board', (0, y0 + 4, PZ))
    for k, (x, y, a, b) in SCR.items():
        c = at_screen(k)
        with m.group('screen_' + k, c): m.mesh('screen_' + k, [f([(x - a, c[1] - b, c[2]), (x + a, c[1] - b, c[2]), (x + a, c[1] + b, c[2]), (x - a, c[1] + b, c[2])], (0, 0, 1), 'pult', art_(k), bevel=False, res=5, own=True)], origin=c)
def consoles(m):
    B = Bag(); X = 9.2; q0, q1 = PZ + 1.4, zs(4.55); y = CU + 1.7
    def side(p):
        p.fill('a'); p.edge(); w = p.w
        for q, j in enumerate(range(2, p.h - 7, 8)): p.rect(1, j, w - 2, 7, '1d2022'); dial(p, w * .3, j + 3.5, 2.2, 'x', q * .17) if q % 3 == 1 else [p.px(2 + i * 2, j + v, WHITE if (i + v + q) % 4 else ORG) for i in range((w - 3) // 2) for v in (2, 4)]
    for s in SX: a, b = sorted((s * 5.3, s * X)); B.F.append(f([(a, y, q0), (b, y, q0), (b, y, q1), (a, y, q1)], (0, 1, 0), 'dash', side, bevel=False, res=5, own=True)); B.box((min(s * 5.3, s * (X - .4)), FL, q0), (max(s * 5.3, s * (X - .4)), y - .02, q1), 'trim', {k: (lambda p: (p.fill('b'), p.edge())) for k in 'ewns'}, hide='ud')
    def ped(p): p.fill('a'); p.edge(); [p.rect(3 + 3 * i, 3 + 4 * j, 2, 2, '6b7276' if (i + j) % 3 else 'd0a63a') for i in range((p.w - 4) // 3) for j in range((p.h - 4) // 4)]
    yb = FL + 1; B.F.append(f([(-1.5, yb, PZ + 1.0), (1.5, yb, PZ + 1.0), (1.5, y0, PZ + .15), (-1.5, y0, PZ + .15)], (0, .2, 1), 'dash', ped, bevel=False, res=6, own=True)); [B.F.append(f([(s * 1.5, yb, PZ + 1.0), (s * 1.5, y0, PZ + .15), (s * 1.5, y0, PZ - 1.5), (s * 1.5, yb, PZ - 1.5)], (s, 0, 0), 'dash', tone='s1', bevel=False)) for s in SX]; B.put(m, 'consoles', (0, y, EZ))
def seat(m):
    B = Bag(); x = 4.9; z = EZ + 1; T = lambda *k: fabric(*k); zb = zs(4.55)                                       # Martin-Baker Mk16, спинка откинута
    B.box((-4.3, FL, z - 4), (4.3, CU - 1.6, min(z + 2.2, zb)), 'iron', dict(n=lambda p: seam(p, y=2)), hide='d'); B.box((-x + .5, CU - 1.6, z - 4.6), (x - .5, CU, z + 4), 'seat', {k: T(.5) for k in 'une'})
    for s in SX: a, b = sorted((s * (x - .5), s * x)); B.box((a, CU - 1.4, z - 4.4), (b, CU + 1.3, z + 4), 'iron', dict(u=lambda p: p.fill('h1'))); B.box((s * 3.3 - .4, CU + .2, z + 5.6), (s * 3.3 + .4, CU + 11.4, z + 6.4), 'iron', hide='d')
    r = dict(rot=(-9, 0, 0), o=(0, CU, z + 4)); B.box((-x + .55, CU, z + 2.8), (x - .55, CU + 10.4, z + 4.8), 'seat', dict(n=T(.33, .66), s=T(), u=T(), e=T(), w=T()), **r); [B.box((s * 2.1 - .5, CU + 2.6, z + 2.4), (s * 2.1 + .5, CU + 9.8, z + 2.95), 'leg', dict(n=lambda p: (p.fill('8d8a7c'), p.edge())), **r) for s in SX]
    B.box((-2.9, CU + 10.2, z + 4.0), (2.9, CU + 12.9, z + 6.7), 'blk', dict(n=lambda p: (p.fill('a'), p.edge(), p.rect(1, p.h // 2, p.w - 2, 1, 's2')), u=lambda p: p.edge()))
    yel = lambda p: [p.px(i, j, 'd6b03a' if (i + j) % 4 < 2 else '1b1c1d') for i in range(p.w) for j in range(p.h)]; B.box((-1.0, CU + .8, z - 5.3), (1.0, CU + 1.5, z - 4.7), 'iron', dict.fromkeys('nsu', yel)); [B.box((g * .85 - .2, CU - .5, z - 5.25), (g * .85 + .2, CU + .85, z - 4.75), 'iron', dict.fromkeys('ns', yel)) for g in SX]; B.put(m, 'seat', (0, CU, z))
def controls(m):
    y = CU + 1.7; Bt = Bag(); xs_ = 7.2; zc = EZ - 3.2; c_ = (xs_, y + .5, zc); Bt.box((xs_ - 1.2, y, zc - 1.4), (xs_ + 1.2, y + .5, zc + 1.4), 'rubber', dict(u=lambda p: p.edge()), hide='d'); Bt.box((xs_ - 1.3, y, zc + 2.4), (xs_ + 1.3, y + .9, zc + 6.6), 'blk', dict(u=T_), hide='d')                     # боковая ручка и подлокотник
    with m.group('stick', c_): B = Bag(); r = dict(rot=(-12, 0, 0), o=c_); small(B, (xs_ - .45, y + .5, zc - .45), (xs_ + .45, y + 3.0, zc + .45), 'tyre', 'grip', **r); small(B, (xs_ - .75, y + 2.9, zc - .9), (xs_ + .75, y + 4.0, zc + .6), 'pult', 'head', **r); small(B, (xs_ - .2, y + 1.9, zc - .95), (xs_ + .2, y + 2.6, zc - .4), 'red', 'rod', **r); B.put(m, 'stick', c_)
    xt = -7.2; zt = EZ - 2.6; Bt.box((xt - .8, y, zt - 3), (xt + .8, y + .45, zt + 3), 'pult', dict(u=lambda p: p.rect(p.w // 2, 1, 1, p.h - 2, 'd')), hide='d'); Bt.put(m, 'control_boots', (0, y, zc)); c_ = (xt, y + .3, zt)
    with m.group('throttle', c_): B = Bag(); small(B, (xt - .3, y + .3, zt - .4), (xt + .3, y + 2.2, zt + .4), 'metal', 'rod', hide='d'); small(B, (xt - 1.1, y + 2.1, zt - 1.1), (xt + 1.1, y + 3.4, zt + 1.1), 'tyre', 'grip'); small(B, (xt + 1.05, y + 2.4, zt - .5), (xt + 1.25, y + 3.0, zt + .1), 'red', 'rod'); B.put(m, 'throttle', c_)
    c_ = (-6.9, y0 + 1.6, tz(y0 + 1.6) + .2)
    with m.group('gear_lever', c_): B = Bag(); small(B, (c_[0] - .15, c_[1] - .15, c_[2] - .5), (c_[0] + .15, c_[1] + .15, c_[2] + .9), 'metal', 'rod'); small(B, (c_[0] - .4, c_[1] - .4, c_[2] + .9), (c_[0] + .4, c_[1] + .4, c_[2] + 1.6), 'white', 'grip'); B.put(m, 'gear_lever', c_)
    for g, k in ((-1, 'L'), (1, 'R')):
        c_ = (g * 3.3, FL + .7, PZ)
        with m.group(f'pedal_{k}', c_): B = Bag(); r = dict(rot=(-28, 0, 0), o=c_); B.box((c_[0] - 1.2, c_[1], c_[2] - .3), (c_[0] + 1.2, c_[1] + 2.4, c_[2] + .3), 'metal', dict(s=lambda p: (p.fill('h1'), p.rect(1, 1, max(1, p.w - 2), max(1, p.h - 2), '1e1f21'))), **r); B.box((c_[0] - .4, FL, c_[2] - .4), (c_[0] + .4, c_[1] + .4, c_[2] + .4), 'iron', hide='d'); B.put(m, f'pedal_{k}', c_)
T_ = lambda p: (p.fill('b'), p.edge())
