"""Отсек расчёта за кабиной: три места в ряд лицом к пульту. Устройство по кадрам изнутри: светлые стены, экраны в тёмных рамках,
наклонный стол с подсвеченными клавишами и шаром, столбики крупных кнопок между местами, короб с дефлекторами под потолком."""
from geo import *
import hull
SX = (-1, 1)
from gadgets import *
tint('pale', 'b9c0ba'); tint('desk', '8f9791')
FL, CU, W, TOP = 25.6, 30.2, 18.6, 46.0                      # пол, верх подушки, полуширина, потолок
Z0, Z1 = S0 + 1.2, -8.4                                      # передняя стена с пультом, задняя стена
EYE, SEAT = (CU + 12.6, -15.6), -13.4
AT = (-12.2, 0, 12.2)
DOORS = rect(-29.6, 26.6, -19.4, 45)
def knob(p, x, y, r):
    for j in range(p.h):
        for i in range(p.w):
            d = math.hypot(i + .5 - x, j + .5 - y)
            if d <= r: p.px(i, j, INK if d > r - 1.1 else '3a4044' if (i + j) < x + y else '23272a')
def console(p):
    """Стол одного места: ряды клавиш с зелёным светом, справа шар на пластине."""
    base(p, 'h2'); w, h = p.w, p.h
    for j in range(4):
        for i in range(7):
            x, y = 3 + i * 3, 4 + j * 3 + (j > 1); p.rect(x, y, 2, 2, 'd9ded6'); p.rect(x, y + 1, 2, 1, '7ee07a' if (i * 5 + j * 3) % 7 < 4 else '9aa39c')
    p.rect(3, 4, 2, 1, 'e0b53a'); p.rect(w - 14, 3, 11, h - 7, '6f766f'); p.rect(w - 14, 3, 11, 1, '59605a'); knob(p, w - 8, h / 2 - .5, 3.6)
def column_(p):
    """Столбик крупных кнопок: белые, снизу красная кнопка пуска и лампы."""
    base(p, 'h2'); w = p.w
    for k in range(4): p.rect(1, 2 + k * 4, w - 2, 3, 'e4e8e1'); p.rect(1, 4 + k * 4, w - 2, 1, 'aeb5ad')
    p.rect(1, 18, w - 2, 3, 'c8433c'); p.rect(1, 20, w - 2, 1, '8d2b27'); p.rect(1, 23, w - 2, 5, INK); [p.px(i, j, '7ee07a') for i in range(2, w - 2, 2) for j in (24, 26)]
def vent(p):
    base(p, 'h2'); n = max(1, p.w // 24)
    for k in range(n): x = (k + .5) * p.w / n; knob(p, x, p.h / 2, 2.6); p.rect(int(x) - 2, p.h // 2, 4, 1, '6f787b')
def standby(kind):
    def d(p):
        p.fill('aeb6b2'); w, h = p.w, p.h; p.rect(1, 1, w - 2, 2, '7f8a88'); p.rect(1, h - 3, w - 2, 2, '8b9592'); r = h / 2 - 4.5; x, y = (w * .40, h / 2) if kind == 0 else (w / 2, h / 2)
        if kind == 0:
            for j in range(h):
                for i in range(w):
                    q = math.hypot(i + .5 - x, j + .5 - y)
                    if q <= r: p.px(i, j, '2f7d3a' if abs(q - r * .5) < .5 or q > r - .9 else '10191a')
        else: p.rect(2, 4, w - 4, h - 8, '16211f' if kind == 1 else '1a2326')
    return d
def build(m):
    F = []; roof = [(Z0, TOP), (S1 + .6, TOP), (Z1, TOP - 4.0)]; prof = [(Z0, FL), (Z1, FL), (Z1, TOP - 4.0), (S1 + .6, TOP), (Z0, TOP)]
    F += sheet(rect(-W, Z0, W, Z1), flat(FL), (0, 1, 0), mat='rubber', nests=[(-17, -22, -7.6, -10), (-4.8, -22, 4.8, -10), (7.6, -22, 17, -10)])
    F += sheet(rect(-W, FL, W, TOP), wall(Z0), (0, 0, 1), mat='pale') + sheet(rect(-W, FL, W, TOP - 4.0), wall(Z1), (0, 0, -1), mat='pale', seams=[('x', -6.2), ('x', 6.2)], nests=[(-17, 27.6, -8, 40), (8, 27.6, 17, 40)])
    F += sheet(rect(-W, Z0, W, S1 + .6), flat(TOP), (0, -1, 0), mat='pale', seams=[('x', -6.2), ('x', 6.2)])
    F += [f([(-W, TOP, S1 + .6), (W, TOP, S1 + .6), (W, TOP - 4.0, Z1), (-W, TOP - 4.0, Z1)], (0, -1, -.4), 'pale', lambda p: (p.edge(), seam(p, x=p.w // 3), seam(p, x=2 * p.w // 3)), bevel=True)]
    for s in SX: F += sheet(prof, side(s * W), (-s, 0, 0), H=[DOORS], mat='pale', bolts=[(-17, 28), (-17, 40), (-10, 28)])
    m.mesh('ops_shell', F, origin=(0, FL, -20)); B = Bag()
    # ---- пульт: тумба, наклонный стол, стенка с экранами
    P = [(Z0, 30.5), (Z0 + 8.6, 34.2), (Z0 + 8.6, 35.0), (Z0 + 3.2, 36.4), (Z0 + 2.2, TOP - 2.2), (Z0, TOP - 2.2)]
    B.add([f([(-W, y, z) for z, y in P], (-1, 0, 0), 'pale'), f([(W, y, z) for z, y in P], (1, 0, 0), 'pale')])
    for (z0, y0), (z1, y1), mat in zip(P, P[1:], ('desk', 'desk', 'pale', 'pale')): B.add([f([(-W, y0, z0), (W, y0, z0), (W, y1, z1), (-W, y1, z1)], (0, z0 - z1, y1 - y0) if y1 != y0 else (0, 1, 0), mat, lambda p: p.edge(), bevel=False)])
    for x in (-6.1, 6.1): box(B, (x - .7, FL, Z0), (x + .7, 31.6, Z0 + 5), 'desk')
    slope = -math.degrees(math.atan2(36.4 - 35.0, 5.4))
    S = []
    for k, x in enumerate(AT):
        r = dict(rot=(-slope, 0, 0), o=(x, 35.0, Z0 + 8.6)); fine(B, (x - 4.9, 34.7, Z0 + 3.5), (x + 4.9, 35.12, Z0 + 8.3), 'pale', dict(u=console), hide='d', **r)
        z = Z0 + 4.0; c = (x, 40.2, z); q = dict(rot=(8, 0, 0), o=c)
        fine(B, (x - 4.9, 36.6, z - 1.6), (x + 4.9, 43.7, z), 'case', dict(s=lambda p: (p.fill('b'), p.edge(), p.rect(4, p.h - 3, 2, 2, 'cfd6d2'), p.rect(8, p.h - 3, 2, 2, 'cfd6d2'), p.px(p.w - 4, p.h - 2, GRN)), u=lambda p: base(p, 'h1')), **q)
        g = Bag(); fine(g, (x - 4.2, 37.5, z + .02), (x + 4.2, 43.2, z + .06), 'case', dict(s=standby(k)), hide='newud', **q); S.append((g, f'screen_op{k + 1}', c))
    for x in (-6.1, 6.1): fine(B, (x - .95, 36.6, Z0 + 1.6), (x + .95, 43.7, Z0 + 3.2), 'pale', dict(s=column_), hide='n', rot=(5, 0, 0), o=(x, 40, Z0 + 2))
    # ---- короб воздуховода с дефлекторами, плафоны, трубка связи и щиток на торце, огнетушитель
    fine(B, (-W + .2, TOP - 2.3, Z0), (W - .2, TOP - .1, Z0 + 4.4), 'pale', dict(s=vent), res=3, hide='nu')
    for x in AT: box(B, (x - 1.6, TOP - .5, -19.6), (x + 1.6, TOP - .05, -16.4 - 1.4), 'pale', dict(d=lambda p: (p.fill('c0'), p.edge())), hide='u')
    for s in (-1, 1): fine(B, (s * 16.9 - 1.3, 37.4, Z0 + 1.4), (s * 16.9 + 1.3, 42.6, Z0 + 2.8), 'desk', dict(s=lambda p: (base(p), p.rect(1, 2, p.w - 2, 6, '1d3a26'), p.rect(2, 3, p.w - 5, 1, '7ee07a'), p.rect(2, 5, p.w - 6, 1, '7ee07a'), [p.rect(1 + 3 * i, 10 + 3 * j, 2, 2, 'd9ded6') for i in range((p.w - 1) // 3) for j in range(3)])), hide='n')
    bottle(B, -16.6, FL, Z1 - 2.2); B.put(m, 'ops_console', (0, 35, Z0)); [put(m, g, n, c) for g, n, c in S]; B = Bag()
    for x in AT:
        box(B, (x - 3.4, FL, SEAT - 3), (x + 3.4, CU - 2.6, SEAT + 2.6), 'iron', hide='d'); B.box((x - 4.7, CU - 2.6, SEAT - 5), (x + 4.7, CU, SEAT + 3), 'fabric', {k: fabric(.5) for k in 'unew'})
        r = dict(rot=(-6, 0, 0), o=(x, CU, SEAT + 2)); B.box((x - 4.7, CU, SEAT + 1.2), (x + 4.7, CU + 9.6, SEAT + 3.2), 'fabric', dict(n=fabric(.33, .66), s=fabric(side=True), u=fabric(), e=fabric(), w=fabric()), **r)
    B.put(m, 'ops_seats', (0, 30, SEAT))
def seats(b):
    return [dict(name=n, position=b(x, CU, SEAT), eye=b(x, *EYE), exit=b((-1 if x < 0 else 1) * 34, 0, -24.5)) for n, x in zip(('operator_1', 'operator_2', 'operator_3'), AT)]
