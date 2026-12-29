"""Кабина на двоих: слева лётчик с прицелом, справа штурман с двумя экранами. Расположение снято с кабины референса."""
from instruments import *
IN = [(-7.375, [(.70, 3.095), (.79, 2.85), (.79, 2.50), (.77, FL / 16)]), (-7.15, [(.815, 3.11), (.845, 2.83), (.835, 2.50), (.81, FL / 16)]), (-5.29, [(.815, 3.11), (.845, 2.83), (.835, 2.50), (.81, FL / 16)])]
R_ = 5.6                                                                                    # пикселей на юнит доски
tz = lambda y: PZ - (y - 42) * .12
def board(side_):
    """Половина доски. Координаты приборов: x от середины своего места, y от низа доски."""
    c0 = side_ * EX_
    def d(p):
        p.fill('a'); p.edge(); at2 = lambda x, y: at(p, c0 + x, 42 + y, tz(42 + y)); k = p.frame[3][0]
        def D(x, y, r, kind='plain', nd=0.): i, j = at2(x, y); dial(p, i + .5, j + .5, r * k, kind, nd)
        def R(x0, y0, x1, y1, c, art=None): i, j = at2(x0, y1); a, b = at2(x1, y0); p.rect(i, j, a - i, b - j, c); art and art(i, j, a - i, b - j)
        leds = lambda *C: (lambda i, j, w, h: [p.rect(i + 1 + u * 2, j + 1 + v * 2, 1, 1, C[(u + v) % len(C)]) for u in range((w - 1) // 2) for v in range((h - 1) // 2)])
        lamps = lambda i, j, w, h: [p.rect(i + 1 + u * 3, j + 1 + v * 2, 2, 1, '7f8a8c' if (u * 3 + v) % 5 else ORG) for u in range((w - 1) // 3) for v in range((h - 1) // 2)]
        bars = lambda *C: (lambda i, j, w, h: [p.rect(i + 1 + u * 2, j + 1 + (u * 2) % 3, 1, h - 2 - (u * 2) % 3, C[u % len(C)]) for u in range((w - 1) // 2)])
        if side_ < 0:
            D(-4.95, 6.6, .85, 'plain', .1); D(-4.95, 4.4, .95, 'plain', .75); D(-4.9, 2.1, .9, 'plain', .3); D(-2.75, 5.0, 1.15, 'adi'); D(-2.75, 2.2, 1.15, 'hsi'); R(-1.35, 3.1, 2.1, 4.9, '17191b', leds(WHITE, ORG, GREY)); D(-.6, 1.6, .85, 'vvi'); D(1.3, 1.6, .75, 'clock', .1)
            R(2.4, 3.2, 3.5, 5.6, '131416', bars(ORG, WHITE)); D(4.4, 7.0, .75, 'plain', .6); D(4.5, 5.0, .9, 'clock', .2); R(3.5, 7.0 - .4, 3.7, 7.4, RED); D(4.0, 2.9, .6, 'plain', .8); D(5.3, 2.9, .6, 'plain', .7); R(2.5, 1.0, 3.3, 1.8, RED); R(3.5, 1.0, 4.3, 1.8, RED); [p.px(*at2(x, .7), WHITE) for x in (4.7, 5.2, 5.7)]; R(5.2, 6.3, 6.3, 7.7, '131416', lamps)
        else:
            R(-6.3, 6.3, -3.2, 7.7, '131416', lamps); R(-6.2, 4.6, -3.4, 5.8, '17191b', leds(ORG, ORG, WHITE)); D(-5.2, 2.9, 1.05, 'hsi'); D(-3.6, 3.0, .6, 'plain', .4); R(-6.2, .7, -3.2, 1.5, '17191b', leds(WHITE, GREY)); D(3.6, 6.6, .55, 'x', .2); R(3.0, 3.9, 5.6, 5.7, '17191b', leds(ORG, GREY, GREY)); D(3.7, 2.4, .8, 'plain', .9); D(5.2, 2.4, .6, 'plain', .2); R(3.0, .6, 5.6, 1.4, '17191b', leds(WHITE, ORG)); [p.px(*at2(x, 7.2), WHITE) for x in (4.3, 4.8, 5.3)]
    return d
def cockpit(m):
    F = []
    for (s0, A), (s1, B) in zip(IN, IN[1:]):                                                # борта изнутри, пол
        for i in range(3):
            for s in SX: patch4(F, [V(s * A[i][0], A[i][1], s0), V(s * A[i + 1][0], A[i + 1][1], s0), V(s * B[i + 1][0], B[i + 1][1], s1), V(s * B[i][0], B[i][1], s1)], (-s, 0, 0), 'trim', deco=lambda p, i=i: (p.fill(('a', 'b', 's1')[i]), p.edge(), [tone_at(p, line_at(where(p)[2], z), 's1') for z in (-104, -96, -89)]))
        patch4(F, [V(-A[3][0], A[3][1], s0), V(A[3][0], A[3][1], s0), V(B[3][0], B[3][1], s1), V(-B[3][0], B[3][1], s1)], (0, 1, 0), 'rubber', deco=lambda p: (p.fill('b'), [p.rect(0, j, p.w, 1, 's2') for j in range(2, p.h, 3)]))
    for (s, h), o in ((IN[0], 1), (IN[-1], -1)): [F.append(f([V(-a[0], a[1], s), V(a[0], a[1], s), V(b[0], b[1], s), V(-b[0], b[1], s)], (0, 0, o), 'trim', lambda p: p.fill('s1'), bevel=False)) for a, b in zip(h, h[1:])]
    m.mesh('cabin_shell', F, origin=(0, 44, -98)); B = Bag(); blk = lambda p: (p.fill('a'), p.edge())
    for s in SX:                                                                            # доска двумя половинами
        P = [(0, 42), (s * 12.6, 42), (s * 12.7, 45), (s * 11.6, 49.8), (0, 49.8)]; B.F.append(f([(x, y, tz(y)) for x, y in P], (0, .12, 1), 'dash', board(s), bevel=False, res=R_, own=True))
    P = [(-12.6, 42), (12.6, 42), (12.7, 45), (11.6, 49.8), (-11.6, 49.8), (-12.7, 45)]; bk = [(x, y, tz(y) - 1.2) for x, y in P]; B.add([f(bk, (0, 0, -1), 'trim', blk, bevel=False)]); B.add(band([(x, y, tz(y)) for x, y in P], bk, 'dash'))
    C = [(-11.3, 49.7), (-10.5, 50.9), (-7, 52.0), (7, 52.0), (10.5, 50.9), (11.3, 49.7)]; z1, z0 = tz(49.8) + .9, tz(49.8) - 8.5                                                   # козырёк
    B.add([f([(x, y, z1 - .8) for x, y in C], (0, 0, 1), 'pult', blk, bevel=False)])
    shelf = lambda P, o=(0, 1, 0): B.add([f(t, o, 'blk', lambda p: p.fill('a'), bevel=False) for t in ([P] if len(P) == 3 or planar_(P) else [[P[0], P[1], P[2]], [P[0], P[2], P[3]]])])
    for (x0, y0), (x1, y1) in zip(C, C[1:]): B.add([f([(x0, y0, z1), (x1, y1, z1), (x1, y1, z1 - .8), (x0, y0, z1 - .8)], (0, -1, 0), 'blk', tone='s1', bevel=False)])
    fy = 50.0; shelf([(-7, 52, z1), (7, 52, z1), (4.7, fy, -121.2), (-4.7, fy, -121.2)])          # полка идёт до рамы козырька, щели под стеклом нет
    for s in SX: shelf([(s * 7, 52, z1), (s * 10.5, 50.9, z1), (s * 11.0, fy, -112.2), (s * 4.7, fy, -121.2)]); shelf([(s * 10.5, 50.9, z1), (s * 12.7, 49.95, z1), (s * 11.0, fy, -112.2)]); shelf([(s * 10.5, 50.9, z1), (s * 11.3, 49.7, z1), (s * 12.9, 49.6, z1), (s * 12.7, 49.95, z1)], (0, .3, 1)); shelf([(s * 11.0, fy, -112.2), (s * 12.7, 49.95, z1), (s * 13.05, 49.0, z1), (s * 11.6, 49.0, -113)], (s, 0, -.4))
    shelf([(-4.7, fy, -121.2), (4.7, fy, -121.2), (5.2, 49.2, -122), (-5.2, 49.2, -122)], (0, .4, -1)); [shelf([(s * 4.7, fy, -121.2), (s * 11.0, fy, -112.2), (s * 11.6, 49.0, -113), (s * 5.2, 49.2, -122)], (s, .3, -1)) for s in SX]
    X = -EX_; z = tz(48)                                                                    # прицел ППВ у лётчика: пульт, валик, рама стекла
    def ppv(p): p.fill('17191b'); p.rect(0, 0, p.w, 1, '3a3d40'); w, h = p.w, p.h; [p.px(int(w * x), int(h * y), WHITE) for x, y in ((.2, .3), (.55, .3), (.8, .3), (.55, .7), (.8, .7))]; dial(p, w * .22, h * .62, 1.8, 'x', .1); p.px(int(w * .4), int(h * .5), RED)
    B.box((X - 1.9, 47.6, z - 1), (X + 1.9, 49.7, z + .8), 'pult', hide='s'); B.F.append(f([(X - 1.9, 47.6, z + .8), (X + 1.9, 47.6, z + .8), (X + 1.9, 49.7, z + .8), (X - 1.9, 49.7, z + .8)], (0, 0, 1), 'pult', ppv, bevel=False, res=5, own=True)); B.box((X - 1.7, 49.7, z - 2), (X + 1.7, 51.6, z + .2), 'pult', dict(s=lambda p: (p.fill('a'), p.rect(1, 1, p.w - 2, 1, 'h1'))), hide='d')
    for g in SX: B.box((X + g * 1.8 - .2, 51.6, z - 3.6), (X + g * 1.8 + .2, 56.4, z - 3.2), 'pult')
    B.box((X - 2, 56.2, z - 3.6), (X + 2, 56.6, z - 3.2), 'pult'); B.put(m, 'instrument_board', (0, 46, PZ)); X = EX_                                                                         # два экрана штурмана под козырьками
    B = Bag(); fr = dict(rot=(0, 0, 0)); B.box((X - 2.75, 42.6, z - .6), (X + 2.35, 49.45, z + .5), 'dash', dict(s=lambda p: p.edge())); B.box((X - 2.85, 49.45, z - .7), (X + 2.45, 49.9, z + 2.4), 'dash'); B.box((X - 2.6, 45.95, z + .5), (X + 2.2, 46.25, z + 1.2), 'pult'); [B.box((X + g - .1, 46.3, z + .5), (X + g + .1, 49.45, z + 2.0), 'dash') for g in (-2.7, 2.3)]; B.put(m, 'screen_frame', (X, 46, z))
    for nm, y0, y1 in (('screen_tv', 46.5, 49.2), ('screen_radar', 43.1, 45.8)):
        c = (X - .2, (y0 + y1) / 2, z + .6)
        with m.group(nm, c): m.mesh(nm, [f([(X - 2.4, y0, z + .6), (X + 2.0, y0, z + .6), (X + 2.0, y1, z + .6), (X - 2.4, y1, z + .6)], (0, 0, 1), 'pult', lambda p: (p.fill('18202a'), [p.px(i, j, '2b3846') for i in range(p.w) for j in range(p.h) if 3 < i + j < 7]), bevel=False, res=5, own=True)], origin=c)
    consoles(m); [seat(m, s * EX_, n) for s, n in ((-1, 'l'), (1, 'r'))]; controls(m)
def planar_(Q): n = np.cross(U3(Q[1]) - Q[0], U3(Q[2]) - Q[0]); return abs((U3(Q[3]) - Q[0]) @ n / np.linalg.norm(n)) < .05
def consoles(m):
    B = Bag(); z0, z1 = PZ + 1.2, -86.; y = CU + 1.6
    def strip(seed):
        def d(p):
            p.fill('a'); p.edge(); w = p.w
            for q, j in enumerate(range(2, p.h - 6, 8)): p.rect(1, j, w - 2, 7, '17191b'); dial(p, w * .5, j + 3.5, 2.3, 'x', q * .13) if (q + seed) % 3 == 0 and w > 6 else [p.px(2 + i * 2, j + v, WHITE if (i + q + v) % 4 else ORG) for i in range((w - 3) // 2) for v in (2, 4)]
        return d
    for a, b, sd in ((-13.2, -11.6, 0), (11.6, 13.2, 1), (-1.25, 1.25, 2)):
        B.F.append(f([(a, y, z0), (b, y, z0), (b, y, z1), (a, y, z1)], (0, 1, 0), 'dash', strip(sd), bevel=False, res=5, own=True)); B.box((a, FL, z0), (b, y - .02, z1), 'trim', {k: (lambda p: (p.fill('b'), p.edge())) for k in 'ewns'}, hide='ud')
    def side_(p): p.fill('b'); p.edge(); [lamp(p, 2 + i * 4, 2 + j * 3, 3, 2, (ORG, WHITE, '8b9297')[(i + j) % 3]) for i in range((p.w - 3) // 4) for j in range((p.h - 3) // 3)]
    for s in SX: B.F.append(f([(s * 13.2, y + .8, z0 + 2), (s * 13.2, y + .8, z0 + 13), (s * 13.05, y + 3.8, z0 + 13), (s * 13.05, y + 3.8, z0 + 2)], (-s, 0, 0), 'dash', side_, bevel=False, res=4, own=True))
    B.put(m, 'consoles', (0, y, -96))
def seat(m, X, n):
    B = Bag(); x = 4.9; z = EYE[2] + 1; T = lambda *k: fabric(*k); bx = lambda a, b, *k, **q: B.box((X + a[0], *a[1:]), (X + b[0], *b[1:]), *k, **q)                                                              # К-36 с двойной красной ручкой
    bx((-4.4, FL + .4, z - 4), (4.4, CU - 1.6, z + 4), 'iron', dict(n=lambda p: seam(p, y=2)), hide='d'); bx((-x + .5, CU - 1.6, z - 4.6), (x - .5, CU, z + 4), 'fabric', {k: T(.5) for k in 'une'})
    for s in SX: a, b = sorted((s * (x - .5), s * x)); bx((a, CU - 2.4, z - 4.4), (b, CU + 1.2, z + 4), 'iron', dict(u=lambda p: p.fill('h1'))); bx((s * 3.4 - .5, CU - 1, z + 5.4), (s * 3.4 + .5, CU + 12.4, z + 6.4), 'metal', hide='d')
    bx((-x + .55, CU, z + 3.4), (x - .55, CU + 11.4, z + 5.4), 'fabric', dict(n=T(.33, .66), s=T(), u=T(), e=T(), w=T()), rot=(-4, 0, 0), o=(X, CU, z + 4)); bx((-2.7, CU + 11.2, z + 3.4), (2.7, CU + 13.7, z + 6.2), 'blk', dict(n=lambda p: (p.fill('a'), p.edge(), p.rect(1, p.h // 2, p.w - 2, 1, 's2')), u=lambda p: p.edge()))
    for s in SX: bx((s * 1.1 - 1.0, CU + .9, z - 5.3), (s * 1.1 + 1.0, CU + 1.5, z - 4.7), 'red', dict(u=lambda p: p.fill('h1'), s=lambda p: p.fill('h1'))); [bx((s * 1.1 + g - .22, CU - .5, z - 5.25), (s * 1.1 + g + .22, CU + .95, z - 4.75), 'red') for g in (-.8, .8)]
    B.put(m, 'seat_' + n, (X, CU, z))
def controls(m):
    Bt = Bag()
    for s, n in ((-1, 'l'), (1, 'r')):
        X = s * EX_; z = EYE[2] - 8.2; c = (X, FL + 2, z); Bt.box((X - 1.4, FL, z - 1.5), (X + 1.4, FL + 1.5, z + 1.5), 'rubber', dict(u=lambda p: p.edge()), hide='d'); Bt.box((X - .9, FL + 1.5, z - .9), (X + .9, FL + 2.2, z + .9), 'rubber', hide='d')
        with m.group('stick_' + n, c): B = Bag(); y = FL + 7.2; small(B, (X - .3, FL + 2, z - .3), (X + .3, y, z + .3), 'metal', 'rod', hide='d'); r = dict(rot=(-10, 0, 0), o=(X, y, z)); small(B, (X - .5, y - .2, z - .5), (X + .5, y + 2.3, z + .5), 'tyre', 'grip', **r); small(B, (X - .75, y + 2.2, z - 1), (X + .75, y + 3.2, z + .6), 'pult', 'head', **r); small(B, (X - .2, y + 1.3, z - 1.1), (X + .2, y + 2, z - .5), 'red', 'rod', **r); B.put(m, 'stick_' + n, c)
        for g, k in ((-1, 'L'), (1, 'R')):
            c = (X + g * 2.6, FL + .9, PZ + 2.4)
            with m.group(f'pedal_{n}{k}', c): B = Bag(); r = dict(rot=(-28, 0, 0), o=c); B.box((c[0] - 1.1, c[1], c[2] - .3), (c[0] + 1.1, c[1] + 2.7, c[2] + .3), 'metal', dict(s=lambda p: (p.fill('h1'), p.rect(1, 1, max(1, p.w - 2), p.h - 2, '1e1f21'))), **r); B.box((c[0] - .4, FL, c[2] - .4), (c[0] + .4, c[1] + .4, c[2] + .4), 'iron', hide='d'); B.put(m, f'pedal_{n}{k}', c)
    y = CU + 1.6; Bt.box((-13.0, y, -95), (-11.8, y + .5, -89.6), 'pult', dict(u=lambda p: p.rect(p.w // 2, 1, 1, p.h - 2, 'd')), hide='d'); Bt.put(m, 'control_boots', (0, FL, -100)); c = (-12.4, y + .3, -92.4)
    with m.group('throttle', c): B = Bag(); [small(B, (x - .2, y + .3, -92.7), (x + .2, y + 2.4, -92.1), 'metal', 'rod', hide='d') for x in (-12.75, -12.05)]; small(B, (-13.0, y + 2.3, -93.2), (-11.6, y + 3.3, -91.6), 'tyre', 'grip'); small(B, (-11.65, y + 2.6, -92.8), (-11.45, y + 3.1, -92.2), 'red', 'rod'); B.put(m, 'throttle', c)
    c = (-1.0, 45.4, PZ + .4)
    with m.group('gear_lever', c): B = Bag(); small(B, (-1.15, 45.2, PZ - .4), (-.85, 45.5, PZ + 1.6), 'metal', 'rod'); small(B, (-1.4, 44.9, PZ + 1.6), (-.6, 45.8, PZ + 2.3), 'white', 'grip'); B.put(m, 'gear_lever', c)
