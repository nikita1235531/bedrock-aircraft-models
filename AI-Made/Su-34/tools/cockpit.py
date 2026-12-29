"""Кабина Су-34 по фото серийной машины: лётчик слева, штурман справа, пять экранов, стрелочная группа и тумба посередине."""
from instruments import *
CU = EY_ - 12.2; PZ = EZ - 10.6; y0 = EY_ - 13.4; tz = lambda y: PZ - (y - y0) * .12; BTN, YEL = 'b59a63', 'd0a63a'
MFD = [(-8.7, 3.2), (-3.55, 3.2), (1.9, 4.5), (5.25, 4.5), (8.6, 4.5)]; at_screen = lambda x, y: (x, y0 + y, tz(y0 + y) + .8)
WALL = [(-6.55, .575, 2.785), (-5.42, .715, 2.885), (-4.87, .75, 2.955), (-3.99, .805, 3.095)]
def cockpit(m):
    F = []; y1 = Yg(0) - LIFT * 16; sill = lambda z: float(np.interp(z, (-6.54, -5.41, -4.87, -3.94), (.60, .755, .79, .85)))
    for (a, xa, ya), (b, xb, yb) in zip(WALL, WALL[1:]):
        for s in SX:
            patch4(F, [(s * xa * 16, FL, zs(a + 9.25)), (s * xb * 16, FL, zs(b + 9.25)), (s * xb * 16, yb * 16, zs(b + 9.25)), (s * xa * 16, ya * 16, zs(a + 9.25))], (-s, 0, 0), 'trim', deco=lambda p: (p.fill('a'), p.edge(), tone_at(p, where(p)[1] < 43, 's1'), [tone_at(p, line_at(where(p)[2], z), 'b') for z in (-94, -82)]))
            patch4(F, [(s * xa * 16, ya * 16, zs(a + 9.25)), (s * xb * 16, yb * 16, zs(b + 9.25)), (s * sill(b) * 16, yb * 16 - .25, zs(b + 9.25)), (s * sill(a) * 16, ya * 16 - .25, zs(a + 9.25))], (0, 1, 0), 'trim', deco=lambda p: p.fill('h1'))
        F.append(f([(-xa * 16, FL, zs(a + 9.25)), (xa * 16, FL, zs(a + 9.25)), (xb * 16, FL, zs(b + 9.25)), (-xb * 16, FL, zs(b + 9.25))], (0, 1, 0), 'rubber', lambda p: (p.fill('b'), [p.rect(0, j, p.w, 1, 's2') for j in range(2, p.h, 3)]), bevel=False))
    zr = zs(-3.99 + 9.25); R = [(.805, FL / 16), (.805, 3.095), (.62, 3.70), (.24, 4.0)]
    def back(p):                                                                                                   # задняя стенка: проход к лежаку между кресел, зелёная обивка
        p.fill('a'); p.edge(); X, Y, _ = where(p); I = (np.abs(X) < 3.2) & (Y < 58); tone_at(p, I, 'd'); tone_at(p, (np.abs(np.abs(X) - 3.6) < .5) & (Y < 58.6), 'h1'); g = (np.abs(X) > 5) & (Y < 57) & (Y > 40); p.img[g, :3] = (74, 92, 58); p.img[g & (np.mod(np.floor(Y), 5) == 0), :3] = (58, 74, 46); p.img[g & (np.mod(np.floor(np.abs(X)), 4) == 0), :3] = (62, 79, 49)
    F.append(f([(x * 16, y * 16, zr) for x, y in R] + [(-x * 16, y * 16, zr) for x, y in R[::-1]], (0, 0, -1), 'trim', back, bevel=False)); a, xa, ya = WALL[0]; F.append(f([(-xa * 16, FL, zs(a + 9.25)), (xa * 16, FL, zs(a + 9.25)), (xa * 16, ya * 16, zs(a + 9.25)), (-xa * 16, ya * 16, zs(a + 9.25))], (0, 0, 1), 'trim', lambda p: p.fill('s1'), bevel=False)); m.mesh('cabin_shell', F, origin=V(0, 2.5, 4.4))
    board(m); pedestal(m); [(place(m, c['eye'][0], c['n'])) for c in CREW]
def paint_board(p):
    p.fill('a'); p.edge(); k = p.frame[3][0]; at2 = lambda x, y: at(p, x, y0 + y, tz(y0 + y))
    def box(xa, ya, xb, yb, c, hi='h1'): i, j = at2(xa, yb); a, b = at2(xb, ya); p.rect(i, j, a - i, b - j, c); p.rect(i, j, a - i, 1, hi); return i, j, a, b
    D = lambda x, y, r, kind='plain', nd=0.: (lambda q: dial(p, q[0] + .5, q[1] + .5, r * k, kind, nd))(at2(x, y))
    box(-1.75, 1.3, .1, 8.0, 'b'); box(-5.1, 5.1, .1, 8.0, 'b'); D(-1.1, 6.55, 1.05, 'adi'); D(-.8, 3.6, .85, 'hsi'); D(-3.1, 7.2, .6, 'plain', .1); D(-3.1, 5.8, .6, 'plain', .75); D(-4.4, 6.5, .6, 'plain', .6); D(-8.75, 5.75, .55, 'plain', .2)
    i, j, a, b = box(-6.85, 2.2, -5.4, 4.8, '15171a'); [p.rect(i + 1, y, a - i - 2, 1, YEL if (y - j) % 6 else 'b0452c') for y in range(j + 2, b - 1, 2)]                                                                                       # табло между экранами
    for x in np.arange(-10, 10.1, .55): i, j = at2(x, .85); p.px(i, j, WHITE if int(x * 4) % 3 else ORG); p.px(i, j + 1, GREY)
    for x in np.arange(2, 10, .7): p.px(*at2(x, 1.9), WHITE if int(x * 3) % 4 else RED); p.px(*at2(x, 7.0), GREY)
    for xa in (.5, 1.9): i, j, a, b = box(xa, .5, xa + 1.1, 1.5, '6a2420', RED)
    D(3.6, 1.5, .4, 'x', .2); D(6.4, 1.5, .4, 'x', .6); D(-6.4, 1.2, .4, 'x', .3)
def planar_(Q): n = np.cross(U3(Q[1]) - Q[0], U3(Q[2]) - Q[0]); return abs((U3(Q[3]) - Q[0]) @ n / np.linalg.norm(n)) < .05
def art_(i):
    def d(p):
        w, h = p.w, p.h; p.fill('121a1c'); c = w // 2
        if i in (0, 3): p.rect(c - 3, 2, 7, 4, '5f9ec4'); p.rect(c - 3, 6, 7, 3, 'b0603a'); p.rect(c - 2, 6, 5, 1, WHITE); [p.px(2 + (j % 3), h - 3 + j // 3 - 1, WHITE) for j in range(4)]; [p.px(w - 4 + (j % 2), h - 4 + j // 2, WHITE) for j in range(4)]
        elif i == 2: [p.px(int(c + 4.4 * math.cos(a)), int(h / 2 + 4.4 * math.sin(a)), GRN) for a in np.arange(0, 6.3, .28)]; p.rect(c, h // 2 - 2, 1, 4, GRN); p.px(c + 1, h // 2 + 1, '5f9ec4')
        else: p.rect(c - 2, 2, 1, h - 5, WHITE); p.rect(c + 1, 2, 1, h - 5, WHITE); [p.rect(c - 2, y, 4, 1, WHITE) for y in range(3, h - 3, 3)]; p.rect(2, h - 3, 3, 1, GRN); p.rect(w - 4, 3, 2, 5, GRN)
    return d
def board(m):
    B = Bag(); P = [(-10.7, 0), (10.7, 0), (10.9, 3.5), (9.45, 8.2), (-9.45, 8.2), (-10.9, 3.5)]; pt = lambda x, y, d=0: (x, y0 + y, tz(y0 + y) + d); B.F.append(f([pt(x, y) for x, y in P], (0, .12, 1), 'dash', paint_board, bevel=False, res=7, own=True)); bk = [pt(x, y, -1.2) for x, y in P]; B.add([f(bk, (0, 0, -1), 'trim', lambda p: (p.fill('a'), p.edge()), bevel=False)]); B.add(band([pt(x, y) for x, y in P], bk, 'dash'))
    z1 = tz(y0 + 8.2) + .9; C = [(-10.2, 8.2), (-9.3, 9.2), (-4, 10.0), (4, 10.0), (9.3, 9.2), (10.2, 8.2)]; B.add([f([(x, y0 + y - (.45 if y > 8.5 else 0), z1 - .8) for x, y in C], (0, 0, 1), 'pult', lambda p: (p.fill('a'), p.edge()), bevel=False)]); ze = zs(-6.44 + 9.25); G = [(x * .86, y0 + y - 5.4, ze) for x, y in C]
    for i in range(5):
        (xa, ya), (xb, yb) = C[i], C[i + 1]; B.add([f([(xa, y0 + ya, z1), (xb, y0 + yb, z1), (xb, y0 + yb - .9, z1), (xa, y0 + ya - .9, z1)], (0, 0, 1), 'blk', lambda p: p.fill('a'), bevel=False)]); B.add([f([(xa, y0 + ya, z1), (xb, y0 + yb, z1), (xb, y0 + yb, z1 - .8), (xa, y0 + ya, z1 - .8)], (0, -1, 0), 'coam', tone='s1', bevel=False)]); Q = [(xa, y0 + ya, z1), (xb, y0 + yb, z1), G[i + 1], G[i]]; B.add([f(t, (xa + xb, 8, 0), 'coam', lambda p: p.fill('a'), bevel=False) for t in ([Q] if planar_(Q) else [Q[:3], [Q[0], Q[2], Q[3]]])])
    for s in SX: Q = [(s * 10.2, y0 + 8.2, z1), (s * 11.35, y0 + 7.0, z1), (s * 9.15, y0 + 2.6, ze), (s * 8.772, y0 + 2.8, ze)]; zq = z1 - .05; B.add([f([(s * x, y0 + y, zq) for x, y in q], (0, 0, 1), 'dash', tone='s1', bevel=False) for q in (((9.2, 6.25), (9.2, 8.35), (10.2, 8.2), (11.35, 7.0), (11.35, 6.25)), ((10.3, 3.6), (10.3, 6.25), (11.35, 6.25), (11.35, 3.6)))]); B.add([f(t, (0, 1, 0), 'coam', lambda p: p.fill('a'), bevel=False) for t in (Q[:3], [Q[0], Q[2], Q[3]])])                          # полка до самых стен: пол в щели не виден
    def bez(p): p.fill('6f6a5d'); p.edge(); [p.px(i, j, BTN if (i + j) % 2 else 'd8c79a') for i in range(1, p.w - 1) for j in (0, p.h - 1)]; [p.px(i, j, BTN if (i + j) % 2 else 'd8c79a') for j in range(1, p.h - 1) for i in (0, p.w - 1)]
    for x, y in MFD: z = tz(y0 + y) + .7; B.box((x - 1.6, y0 + y - 1.6, z - 1.5), (x + 1.6, y0 + y + 1.6, z), 'pult', hide='s'); B.F.append(f([(x - 1.6, y0 + y - 1.6, z), (x + 1.6, y0 + y - 1.6, z), (x + 1.6, y0 + y + 1.6, z), (x - 1.6, y0 + y + 1.6, z)], (0, 0, 1), 'pult', bez, bevel=False, res=5, own=True))
    X = -SEATX; yh = y0 + 9.0                                                                                     # ИЛС только у лётчика
    B.box((X - 2.3, y0 + 7.0, PZ - 1.6), (X + 2.3, yh, z1 + .5), 'pult', dict(s=lambda p: (p.fill('a'), p.edge()))); B.box((X - 1.7, yh, PZ - 1.4), (X + 1.7, yh + 1.4, PZ + 1.0), 'pult', dict(s=lambda p: (p.fill('a'), p.rect(0, 0, p.w, 1, 'c0')), u=lambda p: p.edge()), hide='d')
    for g in SX: B.box((X + g * 1.9 - .2, yh, PZ - .6), (X + g * 1.9 + .2, yh + 3.8, PZ - .2), 'pult')
    B.box((X - 2.1, yh + 3.7, PZ - .6), (X + 2.1, yh + 4.1, PZ - .2), 'pult')
    zc = zs(-5.62 + 9.25); yc = 3.36 * 16; B.box((-1.0, yc - 1.0, zc - .5), (1.0, yc + 1.2, zc + .5), 'dash', hide='s'); B.F.append(f([(-1.0, yc - 1.0, zc + .5), (1.0, yc - 1.0, zc + .5), (1.0, yc + 1.2, zc + .5), (-1.0, yc + 1.2, zc + .5)], (0, 0, 1), 'dash', lambda p: (p.fill('a'), dial(p, p.w / 2, p.h / 2, p.w * .42, 'x', .1)), bevel=False, res=6, own=True)); B.put(m, 'instrument_board', (0, y0 + 4, PZ))
    for i, (x, y) in enumerate(MFD):
        c = at_screen(x, y)
        with m.group(f'screen_{i + 1}', c): m.mesh(f'screen_{i + 1}', [f([(x - 1.25, c[1] - 1.25, c[2]), (x + 1.25, c[1] - 1.25, c[2]), (x + 1.25, c[1] + 1.25, c[2]), (x - 1.25, c[1] + 1.25, c[2])], (0, 0, 1), 'pult', art_(i), bevel=False, res=5, own=True)], origin=c)
def pedestal(m):
    B = Bag(); za, zb, zc = PZ + .3, EZ - 4.5, EZ + 4; ya, yb = y0 + .2, CU - 1.6
    def top(p):
        p.fill('a'); p.edge(); w = p.w
        for q, j in enumerate(range(2, p.h - 5, 7)):
            t = 'dskrk'[q % 5]; p.rect(1, j, w - 2, 6, '1b1e20')
            if t == 'd': dial(p, w * .5, j + 3, 2.3, 'x', .2); p.px(2, j + 2, RED); p.px(w - 3, j + 2, ORG)
            elif t == 's': [(p.px(2 + i * 2, j + v, WHITE if (i + v) % 3 else ORG)) for i in range((w - 3) // 2) for v in (1, 4)]
            elif t == 'r': [p.rect(2 + i * 3, j + 1, 2, 3, RED) for i in range((w - 3) // 3)]
            else: [p.px(2 + i * 2, j + v, YEL) for i in range((w - 3) // 2) for v in (1, 3)]
    B.F.append(f([(-1.6, ya, za), (1.6, ya, za), (1.6, yb, zb), (-1.6, yb, zb)], (0, 1, .4), 'dash', top, bevel=False, res=5, own=True)); B.F.append(f([(-1.6, yb, zb), (1.6, yb, zb), (1.6, yb, zc), (-1.6, yb, zc)], (0, 1, 0), 'dash', top, bevel=False, res=5, own=True)); [B.F.append(f([(s * 1.6, FL, za), (s * 1.6, ya, za), (s * 1.6, yb, zb), (s * 1.6, yb, zc), (s * 1.6, FL, zc)], (s, 0, 0), 'trim', lambda p: (p.fill('b'), p.edge()), bevel=False)) for s in SX]; B.F.append(f([(-1.6, FL, zc), (1.6, FL, zc), (1.6, yb, zc), (-1.6, yb, zc)], (0, 0, 1), 'trim', lambda p: (p.fill('b'), p.edge()), bevel=False))
    y = CU + 1.5; q0, q1 = PZ + 1.4, EZ + 6                                                                       # узкие бортовые пульты
    def side(p): p.fill('a'); p.edge(); [(p.rect(1, j, p.w - 2, 5, '1b1e20'), [p.px(i, j + 2, WHITE if (i + j) % 3 else ORG) for i in range(2, p.w - 2, 2)]) for j in range(2, p.h - 5, 6)]
    for s in SX: a, b = sorted((s * 10.7, s * 11.9)); B.F.append(f([(a, y, q0), (b, y, q0), (b, y, q1), (a, y, q1)], (0, 1, 0), 'dash', side, bevel=False, res=6, own=True)); B.F.append(f([(s * 10.7, FL, q0), (s * 10.7, FL, q1), (s * 10.7, y, q1), (s * 10.7, y, q0)], (-s, 0, 0), 'trim', lambda p: (p.fill('b'), p.edge()), bevel=False)); B.box((s * 10.5 - .25, y - .6, q0 + 1.4), (s * 10.5 + .25, y + 2.4, q0 + 2.0), 'red', dict.fromkeys('nsewu', lambda p: p.edge()), rot=(14, 0, 0), o=(s * 10.5, y, q0 + 1.7))
    B.put(m, 'consoles', (0, y, EZ))
def place(m, X, nm):
    """Кресло, ручка, педали одного человека; РУД только у лётчика."""
    B = Bag(); x = 4.3; z = EZ + 1; T = lambda *k: fabric(*k); bx = lambda a, b, *k, **kw: B.box((X + a[0], *a[1:]), (X + b[0], *b[1:]), *k, **kw)
    bx((-3.8, FL, z - 4), (3.8, CU - 1.6, z + 3.4), 'iron', dict(n=lambda p: seam(p, y=2)), hide='d'); bx((-x + .5, CU - 1.6, z - 4.6), (x - .5, CU, z + 4), 'seat', {k: T(.5) for k in 'une'})
    for s in SX: a, b = sorted((s * (x - .5), s * x)); bx((a, CU - 1.5, z - 4.4), (b, CU + 1.3, z + 4), 'iron', dict(u=lambda p: p.fill('h1'))); bx((s * 2.9 - .4, CU - .9, z + 5.4), (s * 2.9 + .4, CU + 12, z + 6.2), 'dash', hide='d'); bx((s * 1.9 - .5, CU + 3, z + 2.95), (s * 1.9 + .5, CU + 10, z + 3.5), 'cloth' if 'cloth' in M else 'white', dict(n=lambda p: (p.fill('9a9482'), p.edge())), rot=(-4, 0, 0), o=(X, CU, z + 4))
    B.box((X - x + .55, CU, z + 3.4), (X + x - .55, CU + 10.8, z + 5.4), 'seat', dict(n=T(.33, .66), s=T(), u=T(), e=T(), w=T()), rot=(-4, 0, 0), o=(X, CU, z + 4)); bx((-2.5, CU + 10.6, z + 3.4), (2.5, CU + 13.4, z + 6.0), 'blk', dict(n=lambda p: (p.fill('a'), p.edge(), p.rect(1, p.h // 2, p.w - 2, 1, 's2')), u=lambda p: p.edge()))
    for s in SX: bx((s * 1.1 - 1.0, CU + .9, z - 5.3), (s * 1.1 + 1.0, CU + 1.5, z - 4.7), 'red', dict(u=lambda p: p.fill('h1'), s=lambda p: p.fill('h1'))); [bx((s * 1.1 + g - .22, CU - .5, z - 5.25), (s * 1.1 + g + .22, CU + .95, z - 4.75), 'red') for g in (-.8, .8)]
    B.put(m, 'seat_' + nm, (X, CU, z)); Bt = Bag(); zc = EZ - 6.8; h0 = FL + 1.7; c_ = (X, h0, zc); Bt.box((X - 1.2, FL, zc - 1.3), (X + 1.2, h0 - .4, zc + 1.3), 'rubber', dict(u=lambda p: p.edge()), hide='d'); Bt.box((X - .7, h0 - .4, zc - .7), (X + .7, h0 + .2, zc + .7), 'rubber', hide='d')
    with m.group('stick_' + nm, c_): B = Bag(); yy = CU - .6; small(B, (X - .35, h0, zc - .35), (X + .35, yy, zc + .35), 'rubber', 'grip', hide='d'); r = dict(rot=(-10, 0, 0), o=(X, yy, zc)); small(B, (X - .5, yy - .2, zc - .5), (X + .5, yy + 1.8, zc + .5), 'dash', 'rod', **r); small(B, (X - .9, yy + 1.7, zc - .9), (X + .9, yy + 2.7, zc + .6), 'dash', 'rod', **r); small(B, (X - .65, yy + 2.0, zc + .55), (X - .15, yy + 2.5, zc + .8), 'red', 'rod', **r); B.put(m, 'stick_' + nm, c_)
    if X < 0:
        y = CU + 1.5; c_ = (X - 5.1, y + .1, EZ - 2.4)
        with m.group('throttle', c_): B = Bag(); [small(B, (c_[0] + g - .15, y, c_[2] - .3), (c_[0] + g + .15, y + 1.8, c_[2] + .3), 'metal', 'rod', hide='d') for g in (-.3, .3)]; small(B, (c_[0] - .6, y + 1.7, c_[2] - .9), (c_[0] + .6, y + 2.6, c_[2] + .9), 'tyre', 'grip'); small(B, (c_[0] + .55, y + 2.0, c_[2] - .4), (c_[0] + .75, y + 2.4, c_[2] + .1), 'red', 'rod'); B.put(m, 'throttle', c_)
    Bt.put(m, 'control_boots_' + nm, (X, FL, zc))
    for g, k in ((-1, 'L'), (1, 'R')):
        c_ = (X + g * 2.6, FL + .6, PZ + 1.0)
        with m.group(f'pedal_{nm}_{k}', c_): B = Bag(); r = dict(rot=(-28, 0, 0), o=c_); B.box((c_[0] - 1.1, c_[1], c_[2] - .3), (c_[0] + 1.1, c_[1] + 2.4, c_[2] + .3), 'metal', dict(s=lambda p: (p.fill('h1'), p.rect(1, 1, max(1, p.w - 2), max(1, p.h - 2), '1e1f21'))), **r); B.box((c_[0] - .4, FL, c_[2] - .4), (c_[0] + .4, c_[1] + .4, c_[2] + .4), 'iron', hide='d'); B.put(m, f'pedal_{nm}_{k}', c_)
