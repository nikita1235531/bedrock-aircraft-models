"""Кабина Су-33 по схеме приборной доски из руководства DCS: Su-33. Приборы стоят на своих местах, ручки и педали живые, экран под картинку."""
from instruments import *
IN = [(3.40, [(.375, 2.97), (.47, 2.80), (.55, 2.62), (.55, 2.40)]), (4.40, [(.475, 3.205), (.565, 2.93), (.64, 2.66), (.64, 2.40)]), (5.25, [(.425, 3.305), (.565, 3.01), (.66, 2.70), (.66, 2.40)]), (6.05, [(.395, 3.285), (.57, 3.01), (.68, 2.80), (.68, 2.70)])]
EY_, EZ = EYE[1], EYE[2]; CU = EY_ - 12.2; PZ = EZ - 10.9; y0 = EY_ - 13.6; W = 6.7; tz = lambda y: PZ - (y - y0) * .12
QX = lambda q: (q - 978) / 64.8; QY = lambda r: y0 + (895 - r) / 52                                              # точка фото доски -> место на модели
HDD = (4.6, y0 + 6.0, tz(y0 + 6) + .85)
DIALS = [(620, 697, 47, 'plain', .0), (726, 693, 47, 'plain', .27), (867, 700, 64, 'adi', 0), (975, 690, 38, 'vvi', 0), (1071, 703, 48, 'plain', .75), (635, 790, 43, 'plain', .8), (735, 785, 46, 'plain', .5), (870, 826, 62, 'hsi', 0), (1051, 787, 34, 'plain', .85), (1128, 787, 34, 'plain', .85), (655, 872, 33, 'clock', .2)]
def cockpit(m):
    F = []; up = lambda q, i: q[1] + (.03 if i == 0 else 0); sill = lambda q: float(np.interp(q, (3.34, 4.40, 5.25, 6.07), (.425, .515, .465, .435)))
    for (s0, A), (s1, B) in zip(IN, IN[1:]):
        for i in range(3):
            for s in SX: patch4(F, [V(s * A[i][0], up(A[i], i), s0), V(s * A[i + 1][0], A[i + 1][1], s0), V(s * B[i + 1][0], B[i + 1][1], s1), V(s * B[i][0], up(B[i], i), s1)], (-s, .2, 0), 'trim', deco=lambda p, i=i: (p.fill(('a', 'b', 's1')[i]), p.edge(), [tone_at(p, line_at(where(p)[2], z), 's1') for z in (-104, -92, -80)]))
        for s in SX: patch4(F, [V(s * A[0][0], A[0][1] + .03, s0), V(s * B[0][0], B[0][1] + .03, s1), V(s * sill(s1), B[0][1] + .012, s1), V(s * sill(s0), A[0][1] + .012, s0)], (0, 1, 0), 'trim', deco=lambda p: p.fill('h1'))
    fl = lambda s0, s1, y: F.append(f([(-10.2, y, zs(s0)), (10.2, y, zs(s0)), (10.2, y, zs(s1)), (-10.2, y, zs(s1))], (0, 1, 0), 'rubber', lambda p: (p.fill('b'), [p.rect(0, j, p.w, 1, 's2') for j in range(2, p.h, 3)]), bevel=False)); fl(3.40, 5.17, FL); fl(5.17, 6.05, FL2)
    F.append(f([(-10.2, FL, zs(5.17)), (10.2, FL, zs(5.17)), (10.2, FL2, zs(5.17)), (-10.2, FL2, zs(5.17))], (0, 0, -1), 'trim', lambda p: p.fill('s1'), bevel=False))
    for (s, h), o in ((IN[0], 1), (IN[-1], -1)): [F.append(f([V(-a[0], a[1], s), V(a[0], a[1], s), V(b[0], b[1], s), V(-b[0], b[1], s)], (0, 0, o), 'trim', lambda p: p.fill('s1'), bevel=False)) for a, b in zip(h, h[1:])]
    m.mesh('cabin_shell', F, origin=V(0, 3, 4.8)); board(m); consoles(m); seat(m); controls(m)
def paint_board(p):
    p.fill('a'); p.edge(); k = p.frame[3][0]; at2 = lambda q, r: at(p, QX(q), QY(r), tz(QY(r)))
    def box(q0, r0, q1, r1, c, hi=None): i, j = at2(q0, r0); a, b = at2(q1, r1); p.rect(i, j, max(1, a - i), max(1, b - j), c); hi and p.rect(i, j, max(1, a - i), 1, hi); return i, j, a, b
    box(540, 470, 806, 642, '191b1d', '2f3336')                                                                    # пульт вооружения слева сверху
    for q, r, c in ((700, 500, WHITE), (575, 610, WHITE), (600, 625, WHITE), (628, 625, WHITE), (650, 585, GREY), (740, 625, WHITE), (720, 570, WHITE)): p.px(*at2(q, r), c)
    for q, r in ((692, 568), (775, 624)): i, j = at2(q, r); p.rect(i - 1, j - 1, 3, 2, RED); p.px(i, j - 1, WHITE)
    i, j, a, b = box(885, 592, 1068, 652, '17191b', '2f3336'); [p.px(x, (j + b) // 2, 'd6c23a') for x in range(i + 2, a - 1, 2)]; [p.px(x, j + 2, WHITE) for x in range((i + a) // 2 - 3, (i + a) // 2 + 4)]          # табло "Экран" с силуэтом
    box(832, 598, 860, 648, '5a2a28', RED); box(588, 648, 672, 660, RED)
    for q0, r0, n, h, w_, st, c in ((1098, 597, 2, 3, 36, 20, '6e4a48'), (1018, 830, 3, 3, 32, 18, '6f7a6c'), (1332, 732, 2, 3, 34, 20, '6f7a6c'), (704, 836, 2, 1, 34, 18, '6f7a6c')):
        for x in range(n):
            for y in range(h): i, j = at2(q0 + x * w_, r0 + y * st); p.rect(i, j, max(2, int(w_ * k / 64.8) - 1), max(1, int(st * k / 52) - 1), c)
    for q, r, R, kind, nd in DIALS: i, j = at2(q, r); dial(p, i + .5, j + .5, R * k / 64.8, kind, nd)
    i, j, a, b = box(552, 842, 612, 904, '15171a', '2f3336'); [p.px(x, j + 3, WHITE) for x in range(i + 1, a - 1)]; p.px((i + a) // 2, j + 2, WHITE); p.px((i + a) // 2, j + 5, GRN)                                     # указатель механизации
    i, j, a, b = box(942, 756, 1002, 820, '15171a', '2f3336'); [p.rect((i + a) // 2 - 1, y, 2, 1, WHITE) for y in range(j + 1, b - 1, 2)]
    i, j, a, b = box(1186, 726, 1240, 870, '15171a', '2f3336'); [p.px(i + 1, y, WHITE) for y in range(j + 4, b - 1, 2)]; [p.px(a - 2, y, ORG) for y in range(j + 4, b - 2, 3)]; p.rect(i + 1, j + 1, 3, 2, WHITE)       # топливомер
    i, j, a, b = box(1250, 724, 1324, 860, '141618', '2f3336'); p.rect(i + 1, (j + b) // 2 - 1, max(2, a - i - 2), 3, '4b5a4a'); i, j, a, b = box(1318, 792, 1400, 888, '141618', '2f3336'); x, y = (i + a) // 2, (j + b) // 2; p.rect(x, y - 2, 1, 5, RED); p.rect(x - 2, y, 5, 1, RED); [p.px(i + 1 + t * 2, j + 1, ORG) for t in range(max(0, (a - i - 2) // 2))]          # Берёза
    p.px(*at2(1137, 868), 'd6c23a'); p.px(*at2(952, 850), WHITE); p.px(*at2(965, 878), 'd6c23a'); p.px(*at2(1003, 862), ORG)
def planar_(Q): n = np.cross(U3(Q[1]) - Q[0], U3(Q[2]) - Q[0]); return abs((U3(Q[3]) - Q[0]) @ n / np.linalg.norm(n)) < .05
def board(m):
    B = Bag(); P = [(-W + .4, 0), (W - .4, 0), (W, 3.5), (W - .7, 8.2), (-W + .7, 8.2), (-W, 3.5)]; pt = lambda x, y, d=0: (x, y0 + y, tz(y0 + y) + d); B.F.append(f([pt(x, y) for x, y in P], (0, .12, 1), 'dash', paint_board, bevel=False, res=7, own=True)); bk = [pt(x, y, -1.2) for x, y in P]; B.add([f(bk, (0, 0, -1), 'trim', lambda p: (p.fill('a'), p.edge()), bevel=False)]); B.add(band([pt(x, y) for x, y in P], bk, 'dash'))
    z1 = tz(y0 + 8.2) + .9; C = [(-W + .7, 8.2), (-W + 1.1, 9.3), (-2.6, 10.2), (2.6, 10.2), (W - 1.1, 9.3), (W - .7, 8.2)]; B.add([f([(x, y0 + y, z1 - .8) for x, y in C], (0, 0, 1), 'pult', lambda p: (p.fill('a'), p.edge()), bevel=False)]); ze = zs(3.45); k_ = .60
    for (xa, ya), (xb, yb) in zip(C, C[1:]):
        B.add([f([(xa, y0 + ya, z1), (xb, y0 + yb, z1), (xb, y0 + yb, z1 - .8), (xa, y0 + ya, z1 - .8)], (0, -1, 0), 'blk', tone='s1', bevel=False)]); Q = [(xa, y0 + ya, z1), (xb, y0 + yb, z1), (xb * k_, y0 + min(yb, 8.8) - 4.6, ze), (xa * k_, y0 + min(ya, 8.8) - 4.6, ze)]
        B.add([f(t, (xa + xb, 6, 0), 'blk', lambda p: p.fill('a'), bevel=False) for t in ([Q] if planar_(Q) else [Q[:3], [Q[0], Q[2], Q[3]]])])
    yh = y0 + 9.2; c = (.0, yh, PZ)                                                                                # ИЛС: блок с валиком, пульт, стекло
    def hud(p): p.fill('a'); p.edge(); dial(p, p.w * .22, p.h * .62, 1.9, 'x', .1); p.px(p.w // 2, int(p.h * .62), GREY); dial(p, p.w * .78, p.h * .62, 1.9, 'x', .35); p.rect(1, 1, p.w - 2, 1, 'h1')
    B.box((-2.7, y0 + 6.3, PZ - 1.6), (2.7, yh, z1 + .5), 'pult', hide='s'); B.F.append(f([(-2.7, y0 + 6.3, z1 + .5), (2.7, y0 + 6.3, z1 + .5), (2.7, yh, z1 + .5), (-2.7, yh, z1 + .5)], (0, 0, 1), 'pult', hud, bevel=False, res=5, own=True)); B.box((-1.9, yh, PZ - 1.4), (1.9, yh + 1.5, PZ + 1.2), 'pult', dict(s=lambda p: (p.fill('a'), p.rect(0, 0, p.w, 1, 'c0')), u=lambda p: p.edge()), hide='d')
    for g in SX: B.box((g * 2.1 - .2, yh, PZ - .6), (g * 2.1 + .2, yh + 4.0, PZ - .2), 'pult')
    B.box((-2.3, yh + 3.9, PZ - .6), (2.3, yh + 4.3, PZ - .2), 'pult'); g0 = y0 + 9.35; B.box((2.95, g0, PZ - .2), (4.75, g0 + 1.9, PZ + .7), 'pult', hide='s'); B.F.append(f([(2.95, g0, PZ + .7), (4.75, g0, PZ + .7), (4.75, g0 + 1.9, PZ + .7), (2.95, g0 + 1.9, PZ + .7)], (0, 0, 1), 'pult', lambda p: (p.fill('a'), dial(p, p.w / 2, p.h / 2, p.w * .46, 'plain', .6)), bevel=False, res=5, own=True))          # второй топливомер
    hx, hy, hz = HDD; B.box((hx - 1.4, hy - 1.7, hz - 1.6), (hx + 1.4, hy + 1.7, hz - .1), 'pult', dict(s=lambda p: (p.fill('a'), p.edge()))); B.box((hx - 1.5, hy + 1.7, hz - 1.6), (hx + 1.5, hy + 1.95, hz + 1.2), 'pult'); B.put(m, 'instrument_board', (0, y0 + 4, PZ))
    with m.group('screen_hdd', HDD): m.mesh('screen_hdd', [f([(hx - 1.15, hy - 1.25, hz), (hx + 1.15, hy - 1.25, hz), (hx + 1.15, hy + 1.05, hz), (hx - 1.15, hy + 1.05, hz)], (0, 0, 1), 'pult', lambda p: (p.fill('1b2136'), [p.px(i, j, '2c3552') for i in range(p.w) for j in range(p.h) if 3 < i + j < 7], [p.px(2 + i, p.h - 3 - i // 3, GRN) for i in range(p.w - 4)]), bevel=False, res=5, own=True)], origin=HDD)
def consoles(m):
    B = Bag(); X = 8.0; q0, q1 = PZ + 1.4, EZ + 8.5; y = CU + 1.7
    def side(art):
        def d(p):
            p.fill('a'); p.edge(); w = p.w; js = list(range(2, p.h - 7, 9))
            for q, j in enumerate(js):
                p.rect(1, j, w - 2, 8, '17191b'); t = art[q % len(art)]
                if t == 'k': dial(p, w * .5, j + 4, 2.6, 'x', q * .17); p.px(2, j + 2, ORG); p.px(w - 3, j + 2, WHITE)
                if t == 'n': [p.rect(2 + i * 2, j + 1 + v * 3, 1, 2, GREY if (i + v) % 3 else WHITE) for i in range((w - 3) // 2) for v in (0, 1)]
                if t == 's': [(p.px(2 + i * 2, j + v, ORG), p.px(2 + i * 2, j + v + 1, WHITE)) for i in range((w - 3) // 2) for v in (1, 4)]
        return d
    for s, art in ((-1, 'ksksn'), (1, 'nnsks')):
        a, b = sorted((s * 5.6, s * X)); B.F.append(f([(a, y, q0), (b, y, q0), (b, y, q1), (a, y, q1)], (0, 1, 0), 'dash', side(art), bevel=False, res=5, own=True)); B.box((min(s * 5.6, s * (X - .5)), FL, q0), (max(s * 5.6, s * (X - .5)), y - .02, q1), 'trim', {k: (lambda p: (p.fill('b'), p.edge())) for k in 'ewns'}, hide='ud')
        c = (s * 5.3, y + .2, q0 + 2.2); B.box((c[0] - .25, c[1] - 1.6, c[2] - .3), (c[0] + .25, c[1] + 2.0, c[2] + .3), 'red', dict.fromkeys('nsewu', lambda p: p.edge()), rot=(14, 0, 0), o=c)                                       # красные аварийные ручки
    def ped(p): p.fill('a'); p.edge(); [(p.rect(x, 3, 1, 3, WHITE), p.px(x, 6, '15171a')) for x in range(3, p.w - 2, 4)]; p.rect(2, int(p.h * .45), p.w - 4, 1, '3e7296'); [p.rect(2 + i * (p.w // 3), int(p.h * .66), max(2, p.w // 3 - 2), 2, c) for i, c in enumerate((GRN, GRN, GRN))]
    yb = y0 - 4.2; B.F.append(f([(-1.7, yb, PZ + 1.1), (1.7, yb, PZ + 1.1), (1.7, y0, PZ + .15), (-1.7, y0, PZ + .15)], (0, .2, 1), 'dash', ped, bevel=False, res=6, own=True)); [B.F.append(f([(s * 1.7, yb, PZ + 1.1), (s * 1.7, y0, PZ + .15), (s * 1.7, y0, PZ - 1.5), (s * 1.7, yb, PZ - 1.5)], (s, 0, 0), 'dash', tone='s1', bevel=False)) for s in SX]; B.put(m, 'consoles', (0, y, EZ))
def seat(m):
    B = Bag(); x = 4.9; z = EZ + 1; T = lambda *k: fabric(*k)                                                      # К-36
    B.box((-4.4, FL, z - 4), (4.4, CU - 1.6, z + .8), 'iron', dict(n=lambda p: seam(p, y=2)), hide='du'); B.box((-x + .5, CU - 1.6, z - 4.6), (x - .5, CU, z + 4), 'seat', {k: T(.5) for k in 'une'})
    for s in SX: a, b = sorted((s * (x - .5), s * x)); B.box((a, CU - 1.5, z - 4.4), (b, CU + 1.3, z + 4), 'iron', dict(u=lambda p: p.fill('h1'))); B.box((s * 3.4 - .5, CU - .9, z + 5.4), (s * 3.4 + .5, CU + 12, z + 6.3), 'dash', hide='d')
    B.box((-x + .55, CU, z + 3.4), (x - .55, CU + 10.8, z + 5.4), 'seat', dict(n=T(.33, .66), s=T(), u=T(), e=T(), w=T()), rot=(-4, 0, 0), o=(0, CU, z + 4)); B.box((-2.8, CU + 10.6, z + 3.4), (2.8, CU + 13.4, z + 6.2), 'blk', dict(n=lambda p: (p.fill('a'), p.edge(), p.rect(1, p.h // 2, p.w - 2, 1, 's2')), u=lambda p: p.edge()))
    for s in SX: B.box((s * 1.1 - 1.0, CU + .9, z - 5.3), (s * 1.1 + 1.0, CU + 1.5, z - 4.7), 'red', dict(u=lambda p: p.fill('h1'), s=lambda p: p.fill('h1'))); [B.box((s * 1.1 + g - .22, CU - .5, z - 5.25), (s * 1.1 + g + .22, CU + .95, z - 4.75), 'red') for g in (-.8, .8)]
    B.put(m, 'seat', (0, CU, z))
def controls(m):
    Bt = Bag(); zc = EZ - 7.2; h0 = y0 - 4.0; c_ = (0, h0, zc); y = CU + 1.7; X = 8.0
    Bt.box((-1.3, FL, zc - 1.4), (1.3, h0 - .4, zc + 1.4), 'rubber', dict(u=lambda p: p.edge()), hide='d'); Bt.box((-.8, h0 - .4, zc - .8), (.8, h0 + .2, zc + .8), 'rubber', hide='d')
    with m.group('stick', c_): B = Bag(); yy = h0 + 4.2; small(B, (-.35, h0, zc - .35), (.35, yy, zc + .35), 'rubber', 'grip', hide='d'); r = dict(rot=(-10, 0, 0), o=(0, yy, zc)); small(B, (-.55, yy - .2, zc - .55), (.55, yy + 2.2, zc + .55), 'dash', 'rod', **r); small(B, (-1.0, yy + 2.1, zc - 1), (1.0, yy + 3.2, zc + .7), 'dash', 'rod', **r); small(B, (-.7, yy + 2.5, zc + .65), (-.2, yy + 3.0, zc + .9), 'red', 'rod', **r); small(B, (-.2, yy + 1.2, zc - 1.1), (.2, yy + 1.9, zc - .5), 'red', 'rod', **r); B.put(m, 'stick', c_)
    xt = -(5.6 + X) / 2; zt = EZ + 1.5; Bt.box((xt - .75, y, zt - 2.8), (xt + .75, y + .5, zt + 2.8), 'pult', dict(u=lambda p: p.rect(p.w // 2, 1, 1, p.h - 2, 'd')), hide='d'); Bt.put(m, 'control_boots', (0, FL, zc)); c_ = (xt, y + .3, zt)
    with m.group('throttle', c_): B = Bag(); [small(B, (xt + g - .2, y + .3, zt - .3), (xt + g + .2, y + 2.4, zt + .3), 'metal', 'rod', hide='d') for g in (-.4, .4)]; small(B, (xt - .8, y + 2.3, zt - .9), (xt + .8, y + 3.3, zt + .9), 'tyre', 'grip'); small(B, (xt + .75, y + 2.6, zt - .5), (xt + .95, y + 3.1, zt), 'red', 'rod'); B.put(m, 'throttle', c_)
    c_ = (-6.35, y0 + .7, tz(y0) + .2)
    with m.group('gear_lever', c_): B = Bag(); small(B, (c_[0] - .15, c_[1] - .15, c_[2] - .6), (c_[0] + .15, c_[1] + .15, c_[2] + 1.0), 'metal', 'rod'); small(B, (c_[0] - .4, c_[1] - .4, c_[2] + 1.0), (c_[0] + .4, c_[1] + .4, c_[2] + 1.7), 'white', 'grip'); B.put(m, 'gear_lever', c_)
    for g, k in ((-1, 'L'), (1, 'R')):
        c_ = (g * 3.6, FL + .7, PZ)
        with m.group(f'pedal_{k}', c_): B = Bag(); r = dict(rot=(-28, 0, 0), o=c_); B.box((c_[0] - 1.2, c_[1], c_[2] - .3), (c_[0] + 1.2, c_[1] + 3, c_[2] + .3), 'metal', dict(s=lambda p: (p.fill('h1'), p.rect(1, 1, max(1, p.w - 2), max(1, p.h - 2), '1e1f21'))), **r); B.box((c_[0] - .4, FL, c_[2] - .4), (c_[0] + .4, c_[1] + .4, c_[2] + .4), 'iron', hide='d'); B.put(m, f'pedal_{k}', c_)
