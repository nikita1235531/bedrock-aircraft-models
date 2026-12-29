"""Кабина МиГ-29 по фото доски: приборы стоят на своих местах, ручки, РУД и педали живые, экран под картинку."""
from geo import *
IN = [(2.86, [(.35, 2.52), (.40, 2.42), (.46, 2.18), (.47, 2.02), (.42, 1.765)]), (3.62, [(.35, 2.67), (.45, 2.46), (.53, 2.25), (.54, 2.08), (.46, 1.765)]), (4.92, [(.35, 2.80), (.50, 2.55), (.60, 2.32), (.60, 2.10), (.46, 1.765)])]
WHITE, GREY, ORG, RED, GRN, SKY, EARTH = 'dfe3e0', '7d8688', 'e08a2a', 'c0302a', '55c24a', '6d818f', '5a4636'
def dial(p, x, y, r, kind='plain', needle=.12):
    """Круглый прибор в мелких пикселях: ободок, чёрное поле, риски, стрелка."""
    for j in range(int(y - r) - 1, int(y + r) + 2):
        for i in range(int(x - r) - 1, int(x + r) + 2):
            dx, dy = i + .5 - x, j + .5 - y; d = math.hypot(dx, dy)
            if d > r: continue
            c = '2f3336' if d > r - .95 and dx + dy < 0 else '0c0d0e' if d > r - .95 else '15171a'
            if kind == 'adi' and d <= r - .95: c = SKY if dy < -.4 else EARTH if dy > .4 else WHITE
            p.px(i, j, c)
    if kind in ('plain', 'clock', 'hsi', 'vvi') and r > 2.4:
        for k in range(12 if r > 4 else 8): a = math.tau * k / (12 if r > 4 else 8); p.px(int(x + (r - 1.6) * math.cos(a)), int(y + (r - 1.6) * math.sin(a)), GREY)
    a = math.tau * needle - math.pi / 2; n = max(1, int(r - 1.6))
    if kind == 'adi': [p.px(int(x + k), int(y), ORG) for k in (-3, -2, 1, 2)]; p.px(int(x), int(y) + 1, ORG)
    elif kind == 'vvi': [p.px(int(x + k), int(y), ORG) for k in range(-n + 1, n)]; [p.px(int(x), int(y + k), ORG) for k in range(-n + 1, n)]
    elif kind == 'hsi': [p.px(int(x), int(y + k), WHITE) for k in range(-n + 1, n)]; [p.px(int(x + k), int(y) + 1, WHITE) for k in (-2, -1, 1, 2)]; p.px(int(x - r + 1), int(y), ORG); p.px(int(x + r - 1), int(y), ORG)
    else: [p.px(int(x + math.cos(a) * k), int(y + math.sin(a) * k), WHITE) for k in range(n + 1)]
def lamp(p, x, y, w, h, c): p.rect(x, y, w, h, '0e0f10'); p.rect(x, y, w - 1, h - 1, c)
# фото доски: точка фото -> место на модели
PX = lambda q: (q - 795) * .01475; PY = lambda q: 41.4 - (q - 520) * .0178
DIALS = [(405, 665, 74, 'plain', .0), (430, 798, 70, 'plain', .02), (613, 640, 84, 'adi', 0), (631, 826, 96, 'hsi', 0), (806, 640, 68, 'vvi', 0), (808, 790, 64, 'plain', .10), (815, 918, 66, 'clock', .03), (1000, 662, 64, 'plain', .0), (1139, 655, 64, 'plain', .75), (1041, 778, 48, 'plain', .8), (1146, 778, 46, 'plain', .8), (1356, 885, 0, 'plain', 0)]
def board(p):
    p.fill('a'); p.edge()
    def at2(q, r): i, j = at(p, PX(q), PY(r), PZ + (PY(r) - 33.4) * -.14); return i, j
    k = p.frame[3][0] * .01475
    i, j = at2(905, 545); i1, j1 = at2(930, 770); p.rect(i, j, max(2, i1 - i), j1 - j, WHITE); p.rect(i, (j + j1) // 2 - 1, 2, 2, ORG); p.px(i, j + 2, '2b2d2f'); p.px(i, j1 - 2, '2b2d2f')      # белая осевая с тумблерами
    for q, r, R, kind, nd in DIALS:
        if R: i, j = at2(q, r); dial(p, i + .5, j + .5, R * k, kind, nd)
    for q0, r0, q1, r1 in ((725, 520, 850, 565), (400, 875, 505, 945)): i, j = at2(q0, r0); a, b = at2(q1, r1); p.rect(i, j, a - i, b - j, '131416'); p.rect(i + 1, j + 1, max(1, a - i - 2), 1, GREY)
    i, j = at2(1215, 625); a, b = at2(1290, 820); p.rect(i, j, a - i, b - j, '0e0f10'); [p.px((i + a) // 2 + t % 2 - 1, y, WHITE) for t, y in enumerate(range(j + 2, b - 1, 2))]                    # топливомер
    for q0, C in ((935, (ORG, '35a7cf', '35a7cf', 'd6c23a')), (1040, (RED, 'd6c23a', RED, 'd6c23a')), (1195, (GREY, WHITE, GREY, WHITE))):
        i, j = at2(q0, 840); a, b = at2(q0 + 88, 915); p.rect(i, j, a - i, b - j, '0c0d0e'); [p.rect(i + 1 + t, j + 1, 1, max(1, b - j - 2), c) for t, c in enumerate(C) if i + 1 + t < a - 1]
    for q, r in ((330, 560), (520, 560), (700, 930), (1180, 560), (1270, 940), (890, 940)): p.px(*at2(q, r), 'h1')
    for q in (640, 700, 760): p.px(*at2(q, 940), WHITE)
def cockpit(m):
    F = []
    for (s0, A), (s1, B) in zip(IN, IN[1:]):                                                                 # обшивка бортов изнутри и полоса под фонарём
        for i in range(4):
            for s in SX: patch4(F, [V(s * A[i][0], A[i][1], s0), V(s * A[i + 1][0], A[i + 1][1], s0), V(s * B[i + 1][0], B[i + 1][1], s1), V(s * B[i][0], B[i][1], s1)], (-s, .3 if i == 3 else 0, 0), 'trim', deco=lambda p, i=i: (p.fill(('a', 'b', 'b', 's1')[i]), p.edge(), [tone_at(p, line_at(where(p)[2], z), 's1') for z in (-78, -68, -58)]))
        for s in SX: a, b = V(s * A[0][0], A[0][1], s0), V(s * B[0][0], B[0][1], s1); c, d = V(s * .392, A[0][1] + .015, s0), V(s * .388, B[0][1] + .025, s1); patch4(F, [a, b, d, c], (0, 1, 0), 'trim', deco=lambda p: p.fill('h1'))
        patch4(F, [V(-A[4][0], A[4][1], s0), V(A[4][0], A[4][1], s0), V(B[4][0], B[4][1], s1), V(-B[4][0], B[4][1], s1)], (0, 1, 0), 'rubber', deco=lambda p: (p.fill('b'), [p.rect(0, j, p.w, 1, 's2') for j in range(2, p.h, 3)]))
    for (s, A), o in ((IN[0], 1), (IN[-1], -1)): h = A; [F.append(f([V(-a[0], a[1], s), V(a[0], a[1], s), V(b[0], b[1], s), V(-b[0], b[1], s)], (0, 0, o), 'trim', lambda p: p.fill('s1'), bevel=False)) for a, b in zip(h, h[1:])]
    m.mesh('cabin_shell', F, origin=V(0, 2, 4)); F = []; tz = lambda y: PZ - (y - 33.4) * .14
    P = [(-7.0, 33.4), (7.0, 33.4), (7.1, 36.5), (5.5, 41.5), (-5.5, 41.5), (-7.1, 36.5)]; F.append(f([(x, y, tz(y)) for x, y in P], (0, .14, 1), 'dash', board, bevel=False, res=7, own=True)); B = Bag().add(F); bk = [(x, y, tz(y) - 1.2) for x, y in P]; B.add([f(bk, (0, 0, -1), 'trim', lambda p: (p.fill('a'), p.edge()), bevel=False)]); B.add(band([(x, y, tz(y)) for x, y in P], bk, 'dash'))
    C = [(-5.4, 41.5), (5.4, 41.5), (5.0, 43.4), (2.4, 44.2), (-2.4, 44.2), (-5.0, 43.4)]; z1 = PZ + .4; z0 = PZ - 8; blk = lambda p: (p.fill('a'), p.edge())      # козырёк доски
    B.add([f([(x, y, z1 - 1) for x, y in C], (0, 0, 1), 'pult', blk, bevel=False)]); T = C[1:] + C[:1]
    for (x0, y0), (x1, y1) in zip(C[1:], C[2:] + C[:1]): B.add([f([(x0, y0, z1 - 1), (x1, y1, z1 - 1), (x1 * .8, y1 - 1.8, z0), (x0 * .8, y0 - 1.8, z0)], (x0 + x1, 3, 0), 'blk', lambda p: (p.fill('a'), p.rect(0, 0, p.w, 1, 'h1')), bevel=False)] if y1 > 41.6 or y0 > 41.6 else [])
    def psr(p): p.fill('a'); p.edge(); w, h = p.w, p.h; p.rect(1, h - 6, 3, 4, ORG); p.px(2, h - 5, WHITE); [dial(p, x, y, 1.8, 'x', a) for x, y, a in ((w * .42, h * .62, .1), (w * .72, h * .30, .3), (w * .74, h * .72, .6))]; [p.px(int(w * x), int(h * y), WHITE) for x, y in ((.55, .25), (.55, .8), (.30, .85))]
    B.F.append(f([(-5.3, 41.6, z1), (-2.7, 41.6, z1), (-2.7, 43.9, z1), (-4.9, 43.2, z1)], (0, 0, 1), 'pult', psr, bevel=False, res=5, own=True)); B.add(band([(-5.3, 41.6, z1), (-2.7, 41.6, z1), (-2.7, 43.9, z1), (-4.9, 43.2, z1)], [(-5.3, 41.6, z1 - 1), (-2.7, 41.6, z1 - 1), (-2.7, 43.9, z1 - 1), (-4.9, 43.2, z1 - 1)], 'pult'))
    B.box((-2.5, 41.8, PZ - 1), (2.5, 44, PZ + 1), 'case', dict(u=lambda p: p.edge()), hide='s')              # пульт ИЛС: синий щиток, чёрный валик, стекло
    def hud(p): p.fill('35506e'); p.rect(0, 0, p.w, 1, '56779a'); p.rect(0, p.h - 1, p.w, 1, '20344a'); dial(p, p.w * .25, p.h * .5, 2.2, 'x', .1); p.px(p.w // 2, p.h // 2, RED); p.rect(int(p.w * .68), p.h // 2 - 1, 5, 2, '1a1b1d')
    B.F.append(f([(-2.5, 41.8, PZ + 1), (2.5, 41.8, PZ + 1), (2.5, 44, PZ + 1), (-2.5, 44, PZ + 1)], (0, 0, 1), 'case', hud, bevel=False, res=5, own=True))
    B.box((-2.2, 44, PZ - 1.4), (2.2, 45.5, PZ + .6), 'pult', dict(s=lambda p: (p.fill('a'), p.rect(0, 0, p.w, 1, 'h1')), u=lambda p: p.edge()), hide='d')
    for x in SX: B.box((x * 2.3 - .2, 44, PZ - 3.2), (x * 2.3 + .2, 49.6, PZ - 2.8), 'pult')
    B.box((-2.5, 49.4, PZ - 3.2), (2.5, 49.8, PZ - 2.8), 'pult'); B.put(m, 'instrument_board', (0, 38, PZ))
    c = (4.05, 42.75, PZ + .45); B = Bag(); B.box((2.75, 41.55, PZ - 1), (5.35, 43.95, PZ + .35), 'pult', hide=''); B.box((2.7, 43.95, PZ - 1), (5.4, 44.2, PZ + 1.6), 'pult'); B.put(m, 'screen_frame', c)
    with m.group('screen_hdd', c): m.mesh('screen_hdd', [f([(2.95, 41.8, PZ + .42), (5.15, 41.8, PZ + .42), (5.15, 43.7, PZ + .42), (2.95, 43.7, PZ + .42)], (0, 0, 1), 'pult', lambda p: (p.fill('18202a'), [p.px(i, j, '2b3846') for i in range(p.w) for j in range(p.h) if 3 < i + j < 7]), bevel=False, res=5, own=True)], origin=c)
    B = Bag()                                                                                                # тумба под доской
    def ped(p): p.fill('a'); p.edge(); dial(p, p.w * .28, p.h * .24, 2.6, 'plain', .1); dial(p, p.w * .74, p.h * .22, 3.4, 'plain', .0); [p.px(int(p.w * .74 + 3.4 * math.cos(a)), int(p.h * .22 + 3.4 * math.sin(a)), RED) for a in np.arange(0, 6.3, .5)]; dial(p, p.w * .5, p.h * .5, 2.8, 'x', .2); p.rect(3, p.h - 7, p.w - 6, 5, '15171a'); [p.rect(4 + i * 3, p.h - 6, 2, 2, c) for i, c in enumerate((WHITE, WHITE, GRN))]; p.rect(int(p.w * .5), int(p.h * .3), 1, 3, RED)
    B.F.append(f([(-2, 28.8, PZ + 1.6), (2, 28.8, PZ + 1.6), (2, 33.4, PZ + .3), (-2, 33.4, PZ + .3)], (0, .2, 1), 'dash', ped, bevel=False, res=5, own=True))
    for x in SX: B.F.append(f([(x * 2, 28.8, PZ + 1.6), (x * 2, 33.4, PZ + .3), (x * 2, 33.4, PZ - 3), (x * 2, 28.8, PZ - 3)], (x, 0, 0), 'dash', tone='s1', bevel=False))
    consoles(B); B.put(m, 'consoles', (0, 33, -66)); seat(m); controls(m)
def consoles(B):
    z0, z1, y = PZ + 1.4, -56.6, 36.4
    def left(p):
        p.fill('a'); p.edge(); w = p.w
        for j, k in ((4, 'x'), (12, 'b'), (20, 's'), (60, 's'), (68, 'b'), (76, 'x')):
            if j + 6 > p.h: continue
            p.rect(1, j, w - 2, 7, '17191b'); [p.px(2 + i * 2, j + 2, WHITE) for i in range((w - 3) // 2)] if k == 's' else dial(p, w * .5, j + 3.5, 2.4, 'x', j * .07) if k == 'x' else [p.rect(2 + i * 3, j + 2, 2, 2, c) for i, c in enumerate((ORG, GREY))]
    def right(p):
        p.fill('a'); p.edge(); w = p.w
        for j in range(3, p.h - 6, 8): p.rect(1, j, w - 2, 7, '17191b'); [p.px(2 + i * 2, j + 2, WHITE if (i + j) % 3 else ORG) for i in range((w - 3) // 2)]; [p.px(2 + i * 2, j + 4, GREY) for i in range((w - 3) // 2)]
    for s, art in ((-1, left), (1, right)):
        a, b = sorted((s * 5.5, s * 8.0)); B.F.append(f([(a, y, z0), (b, y, z0), (b, y, z1), (a, y, z1)], (0, 1, 0), 'dash', art, bevel=False, res=4, own=True)); B.box((min(s * 5.5, s * 7.4), 28.6, z0), (max(s * 5.5, s * 7.4), y - .02, z1), 'trim', {k: (lambda p: (p.fill('b'), p.edge(), seam(p, x=p.w // 2))) for k in 'ew'}, hide='ud')
    def lamps(p):                                                                                            # табло справа и щиток системы слева, наклонены к лётчику
        p.fill('b'); p.edge()
        for j in range(2, p.h - 3, 3):
            for i in range(2, p.w - 4, 5): lamp(p, i, j, 4, 2, '8b9297' if (i + j) % 7 else 'b4bbbf')
    def nav(p): p.fill('b'); p.edge(); dial(p, 5, 4, 2.6, 'x', .1); [lamp(p, 10 + i * 4, 2 + j * 3, 3, 2, ORG if j else WHITE) for i in range(3) for j in range(2) if 14 + i * 4 < p.w]; p.rect(2, p.h - 4, p.w - 5, 2, '17191b')
    for s, art in ((1, lamps), (-1, nav)):
        P = [(s * 8.1, 36.6, z0 + .2), (s * 8.1, 36.6, z0 + 7.4), (s * 6.7, 40.4, z0 + 7.0), (s * 6.7, 40.2, z0 + .2)]; o = (-s, .35, .15); q = np.cross(U3(P[1]) - P[0], U3(P[3]) - P[0]); d = (U3(P[2]) - P[0]) @ q / (q @ q); P[2] = tuple(U3(P[2]) - q * d); B.F.append(f(P, o, 'dash', art, bevel=False, res=4, own=True))
def seat(m):
    B = Bag(); x = 5.1; z = EYE[2] + 1; T = lambda *k: fabric(*k)                                            # К-36: чаша, спинка, подголовник, направляющие
    B.box((-4.6, FL + .4, z - 4), (4.6, CU - 1.6, z + 4), 'iron', dict(n=lambda p: seam(p, y=2)), hide='d'); B.box((-x + .5, CU - 1.6, z - 4.6), (x - .5, CU, z + 4), 'fabric', {k: T(.5) for k in 'une'})
    for s in SX: B.box((min(s * (x - .5), s * x), CU - 2.4, z - 4.4), (max(s * (x - .5), s * x), CU + 1.6, z + 4), 'iron', dict(u=lambda p: p.fill('h1'))); B.box((s * 3.4 - .5, CU - 1, z + 5.4), (s * 3.4 + .5, CU + 15, z + 6.6), 'metal', hide='d')
    B.box((-x + .25, CU, z + 3.4), (x - .25, CU + 11.6, z + 5.4), 'fabric', dict(n=T(.33, .66), s=T(), u=T(), e=T(), w=T()), rot=(-5, 0, 0), o=(0, CU, z + 4)); B.box((-3.4, CU + 11.4, z + 3.2), (3.4, CU + 15.4, z + 6.4), 'blk', dict(n=lambda p: (p.fill('a'), p.edge(), p.rect(1, p.h // 2, p.w - 2, 1, 's2')), u=lambda p: p.edge()))
    for s in SX: B.box((s * 4.3 - .5, CU + 8.6, z + 2.8), (s * 4.3 + .5, CU + 12.4, z + 3.8), 'fabric', dict(n=T()))
    for s in SX: B.box((s * 1.2 - .35, CU - .4, z - 5.2), (s * 1.2 + .35, CU + 1.4, z - 4.4), 'red', dict.fromkeys('nsewu', lambda p: p.edge()))                     # ручки катапульты
    B.box((-1.55, CU + 1.1, z - 5.2), (1.55, CU + 1.7, z - 4.4), 'red', dict(u=lambda p: p.fill('h1'))); B.put(m, 'seat', (0, CU, z))
def art(kind):
    def d(p):
        W, H = p.w, p.h
        for j in range(H):
            for i in range(W):
                t = i / max(1, W - 1); c = 'c0' if t < .2 else 'h1' if t < .4 else 'a' if t < .7 else 's1'
                if kind == 'grip' and j % 3 == 2: c = {'c0': 'a', 'h1': 'b', 'a': 's1', 's1': 'd'}[c]
                if kind == 'rod' and j % 6 == 5: c = 's1'
                p.px(i, j, c)
        if kind == 'head': p.fill('a'); p.edge(); p.rect(1, 1, 1, 1, RED); p.px(W - 2, 1, GREY)
    return d
def small(B, a, b, mat, kind, **k):
    """Коробочка ручки в мелких пикселях."""
    n = len(B.F); B.box(a, b, mat, dict.fromkeys('nsew', art(kind)), **k); [q.update(res=5) for q in B.F[n:]]
def controls(m):
    c = (0, 30.2, -70.4)                                                                                     # ручка управления, манжета неподвижна
    B = Bag(); B.box((-1.6, FL, -72), (1.6, 29.6, -68.8), 'rubber', dict(u=lambda p: (p.edge(), nest(p, 1, 1, p.w - 2, p.h - 2))), hide='d'); B.box((-1, 29.6, -71.4), (1, 30.4, -69.4), 'rubber', hide='d'); B.box((-7.3, 36.4, -66.2), (-5.7, 37, -61), 'pult', dict(u=lambda p: p.rect(p.w // 2, 1, 1, p.h - 2, 'd')), hide='d'); B.put(m, 'control_boots', c)
    with m.group('stick', c): B = Bag(); small(B, (-.3, 30.2, -70.7), (.3, 35.4, -70.1), 'metal', 'rod', hide='d'); r = dict(rot=(-10, 0, 0), o=(0, 35.4, -70.4)); small(B, (-.5, 35.2, -70.9), (.5, 37.8, -69.9), 'tyre', 'grip', **r); small(B, (-.75, 37.7, -71.4), (.75, 38.8, -69.8), 'pult', 'head', **r); small(B, (-.2, 36.8, -71.5), (.2, 37.5, -70.9), 'red', 'rod', **r); B.put(m, 'stick', c)
    c = (-6.5, 36.7, -63.6)                                                                                    # РУД: два рычага, рукоять сверху
    with m.group('throttle', c): B = Bag(); [small(B, (x - .2, 36.7, -63.9), (x + .2, 39, -63.3), 'metal', 'rod', hide='d') for x in (-7, -6)]; small(B, (-7.4, 38.9, -64.5), (-5.6, 40, -62.7), 'tyre', 'grip'); small(B, (-5.65, 39.2, -64.1), (-5.45, 39.7, -63.6), 'red', 'rod'); B.put(m, 'throttle', c)
    c = (-5.2, 37.8, PZ + 1.2)                                                                               # кран шасси слева на доске
    with m.group('gear_lever', c): B = Bag(); small(B, (-5.35, 37.6, PZ + .1), (-5.05, 37.9, PZ + 1.7), 'metal', 'rod'); small(B, (-5.6, 37.3, PZ + 1.7), (-4.8, 38.2, PZ + 2.4), 'white', 'grip'); B.put(m, 'gear_lever', c)
    for s, n in ((-1, 'L'), (1, 'R')):
        c = (s * 3.7, 28.9, -75.6)
        with m.group('pedal_' + n, c): B = Bag(); r = dict(rot=(-28, 0, 0), o=c); B.box((c[0] - 1.2, 28.9, -75.9), (c[0] + 1.2, 31.9, -75.3), 'metal', dict(s=lambda p: (p.fill('h1'), p.rect(1, 1, max(1, p.w - 2), p.h - 2, '1e1f21'))), **r); B.box((c[0] - .4, FL, -76), (c[0] + .4, 29.3, -75.2), 'iron', hide='d'); B.put(m, 'pedal_' + n, c)
