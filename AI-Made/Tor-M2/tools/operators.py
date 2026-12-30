"""Отсек оператора за отделением управления. По кадрам изнутри: бледные приборные стойки, экраны в тёмной нише,
щиток пуска с лампами шестнадцати ячеек и тремя кнопками, полка с аппаратурой под потолком. Проход из отделения управления справа."""
from geo import *
from gadgets import *
tint('pale', 'aebdb8'); tint('desk', '87938f')
W, Z0, Z1, TOP = 16.4, -41.2, -14.6, YD - 1.0
X, SEATZ = -4.4, -21.6
EYE_ = (X, 30.6, -25.4)
GATE = [(9.4, FL), (15.2, FL), (15.2, 31.4), (9.4, 31.4)]                  # проём из отделения управления
def cells(p):
    """Щиток пуска: шестнадцать ячеек лампами, под ними жёлтая, красная и зелёная кнопки."""
    base(p, 'h2'); w = p.w
    for k in range(16): x, y = 4 + k % 8 * 9, 3 + k // 8 * 5; p.rect(x, y, 2, 2, INK); p.px(x, y, GRN if k % 5 else '7a8683'); p.px(x + 1, y + 2, '5d6966')
    for i, c in enumerate(('e0b53a', 'c8433c', '3fae4a')): p.rect(w - 14 + i * 4, 4, 3, 3, c); p.rect(w - 14 + i * 4, 6, 3, 1, INK)
    p.rect(w - 14, 9, 11, 3, INK); [p.px(w - 13 + i, 10, '7ee07a') for i in range(0, 9, 2)]
def rack(p):
    base(p); [p.rect(2 + i * 9, 2, 7, p.h - 4, '2b3331') for i in range((p.w - 3) // 9)]
    for i in range((p.w - 3) // 9): p.rect(3 + i * 9, 3, 3, 1, ('b8302a', '61a71c', 'd9801f')[i % 3]); p.rect(3 + i * 9, p.h - 4, 5, 1, '6f7b78')
def desk(p):
    base(p, 'h2')
    for j in range(3):
        for i in range(10): p.rect(3 + i * 3, 3 + j * 3, 2, 2, 'd9ded6'); p.rect(3 + i * 3, 4 + j * 3, 2, 1, '7ee07a' if (i * 3 + j) % 5 < 2 else '9aa39c')
def cover(p): p.fill('aeb6b2'); p.rect(1, 1, p.w - 2, p.h - 2, '12201d')
def build(m):
    F = []
    F += sheet(rect(-W, Z0, W, Z1), flat(FL), (0, 1, 0), mat='rubber', nests=[(-10, -31, 1.4, -16), (3, -36, 15, -16)])
    F += sheet(rect(-W, Z0, W, Z1), flat(TOP), (0, -1, 0), mat='pale', seams=[('z', -30), ('x', 4)])
    F += sheet(rect(-W, FL, W, TOP), wall(Z0), (0, 0, 1), H=[GATE], mat='pale') + sheet(rect(-W, FL, W, TOP), wall(Z1), (0, 0, -1), mat='pale', seams=[('x', -6), ('x', 6)], nests=[(-15, 13, -7.4, 29), (7.4, 13, 15, 29)])
    for s in SX: F += sheet(rect(Z0, FL, Z1, TOP), side(s * W), (-s, 0, 0), mat='pale', seams=[('z', -28)], nests=[(-27, 14, -16, 27)])
    F += tunnel([(x, y, -42.4) for x, y in GATE], [(x, y, Z0) for x, y in GATE], 'rubber', ('s1', 'a', 'b'))
    m.mesh('ops_shell', F, origin=(0, FL, -28)); B = Bag()
    # ---- стойка: тумба, стол, ниша с экранами, щиток пуска, полка с аппаратурой
    x0, x1 = -W + .1, 8.4
    box(B, (x0, FL, Z0), (x1, 19.4, Z0 + 5), 'desk', dict(s=lambda p: (p.edge(), seam(p, x=p.w // 3), seam(p, x=2 * p.w // 3), [p.rect(4 + i * 8, 4, 4, 1, '3a4340') for i in range(p.w // 8)])), hide='nwd')
    box(B, (x0, 19.4, Z0), (x1, 20.6, Z0 + 9), 'desk', dict(u=lambda p: p.edge(), s=lambda p: p.fill('h1')), hide='nw')
    fine(B, (X - 4.6, 20.6, Z0 + 4.8), (X + 4.6, 21.0, Z0 + 8.6), 'pale', dict(u=desk), hide='d')
    box(B, (x0, 20.6, Z0), (x1 - .3, TOP, Z0 + 1), 'rubber', hide='nwud'); fine(B, (x0, 28.6, Z0), (x1, 32.0, Z0 + 3.6), 'pale', dict(s=cells), hide='nwu'); fine(B, (x0, 32.0, Z0), (x1, TOP, Z0 + 5.4), 'desk', dict(s=rack), hide='nwu')
    S = []
    for n, a, b in (('screen_op3', -15.8, -9.4), ('screen_op1', -8.8, 0.2), ('screen_op2', 0.8, 7.6)):
        big = n.endswith('1'); y0, y1 = (21.3, 28.4) if big else (22.4, 27.8); z = Z0 + (3.0 if big else 2.6); c = ((a + b) / 2, (y0 + y1) / 2, z); q = dict(rot=(6, 0, 0), o=c)
        fine(B, (a, y0, z - 1.6), (b, y1, z), 'case', dict(s=lambda p: (p.fill('s1'), p.edge(), p.px(p.w - 4, p.h - 2, GRN), p.rect(3, p.h - 2, 2, 1, 'b8302a')), u=lambda p: base(p, 'h1')), hide='n', **q)
        g = Bag(); fine(g, (a + .6, y0 + .8, z + .02), (b - .6, y1 - .5, z + .06), 'case', dict(s=cover), hide='newud', **q); S.append((g, n, c))
    # ---- шкаф у задней стенки, плафон, огнетушитель у прохода
    box(B, (8.6, FL, Z1 - 6), (W - .1, 25, Z1), 'desk', dict(n=lambda p: (nest(p, 1, 1, p.w - 2, p.h - 2), p.rect(3, 4, p.w - 6, 3, '2b3331')), w=lambda p: corners(p, 1)), hide='sed')
    box(B, (X - 1.8, TOP - .6, -27), (X + 1.8, TOP - .05, -23), 'pale', dict(d=lambda p: (p.fill('c0'), p.edge())), hide='u'); bottle(B, 13.6, FL, -34.6)
    B.put(m, 'ops_console', (0, 22, Z0)); [put(m, g, n, c) for g, n, c in S]; B = Bag()
    box(B, (X - 3.4, FL, SEATZ - 3), (X + 3.4, CU - 2.4, SEATZ + 2.6), 'iron', hide='d'); B.box((X - 4.8, CU - 2.4, SEATZ - 5), (X + 4.8, CU, SEATZ + 3), 'fabric', {k: fabric(.5) for k in 'unew'})
    B.box((X - 4.8, CU, SEATZ + 1.2), (X + 4.8, CU + 11, SEATZ + 3.4), 'fabric', dict(n=fabric(.33, .66), s=fabric(side=True), u=fabric(), e=fabric(), w=fabric()), rot=(-6, 0, 0), o=(X, CU, SEATZ + 2)); B.put(m, 'ops_seats', (0, CU, SEATZ))
