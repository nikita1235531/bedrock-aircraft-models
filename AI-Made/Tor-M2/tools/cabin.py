"""Отделение управления: пол, стенки, два кресла, приборы, рычаги. И числа для мода."""
from geo import *
def build(m):
    F = []; w, zb, y1 = 16.4, -42.4, YD - .9; zi = lambda y: zg(y) + 2.2; zf = -69.6; ht = [oct8(4.1, (x, -52)) for x in SEAT]
    F += sheet(rect(-w, zf + 5, w, zb), flat(FL), (0, 1, 0), mat='rubber', nests=[(-15, -60, -5, -46), (-2, -60, 8, -46)]) + sheet(rect(-w, FL, w, y1), wall(zb), (0, 0, -1), mat='tan', seams=[('y', 24), ('x', -4)], bolts=[(-14, 32), (14, 32)], nests=[(9, 14, 15, 30)])
    F += sheet([(-w, zi(y1)), (w, zi(y1)), (w, zb), (-w, zb)], flat(y1), (0, -1, 0), H=ht, mat='tan', seams=[('z', -58)])
    for o8 in ht: F += tunnel([(a, YD - .85, b) for a, b in o8], [(a, y1, b) for a, b in o8], 'rubber')
    yb = 25.2                                                                                                # излом передней стенки
    for s in SX: F += sheet([(zf + 5, FL), (zb, FL), (zb, yb), (zi(yb), yb)], side(s * w), (-s, 0, 0), mat='tan') + sheet([(zi(yb), yb), (zb, yb), (zb, y1), (zi(y1), y1)], side(s * w), (-s, 0, 0), mat='tan', bolts=[(-46, 32), (-54, 32)])
    F += sheet([(-w, yb), (w, yb), (w, y1), (-w, y1)], lambda x, y: (x, y, zi(y)), (0, -.6, .8), H=[grow([(x, y - .95) for x, y in q], .05) for q in GLS], mat='rubber')
    F += sheet([(-w, FL), (w, FL), (w, yb), (-w, yb)], lambda x, y: (x, y, zf + 5 + (y - FL) * ((zi(yb) - zf - 5) / (yb - FL))), (0, 0, 1), mat='rubber')
    m.mesh('cabin_shell', F, origin=(0, FL, -55)); B = Bag()
    def gauges(p): p.fill('b'); p.edge(); [p.glass(x, 1, 2, 2) for x in range(2, p.w - 3, 4)]; [p.px(x, p.h - 2, c) for x, c in ((2, '61a71c'), (5, 'd9801f'), (8, 'c9342b')) if p.w > 9 and p.h > 5]
    B.box((-15.4, 20, -68.6), (-4.6, 25.6, -64.6), 'case', dict(s=gauges, u=lambda p: p.edge()), hide='n'); B.box((-2.4, 19, -68.6), (8.4, 25.6, -64), 'case', dict(s=lambda p: (p.fill('b'), p.edge(), p.glass(2, 1, 5, 4), p.px(9, 2, '61a71c'), p.px(9, 4, 'd9801f')), u=lambda p: p.edge()), hide='n')
    for x in (-13, -7): B.box((x - .5, FL, -61.4), (x + .5, 20.6, -60.4), 'iron', hide='d'); B.box((x - .7, 20.6, -61.6), (x + .7, 23, -60.2), 'tyre')      # рычаги поворота
    B.box((9.6, FL, -58), (16, 22, -45), 'case', dict(w=lambda p: (nest(p, 1, 1, p.w - 2, p.h - 2)), u=lambda p: corners(p, 1), n=lambda p: corners(p, 1)), hide='des'); B.put(m, 'controls', (0, 18, -64)); B = Bag()
    for x in SEAT:
        B.box((x - 3.4, FL, -54), (x + 3.4, CU - 2.4, -48), 'iron', hide='d'); B.box((x - 5, CU - 2.4, -55.6), (x + 5, CU, -47.6), 'fabric', {k: fabric(.5) for k in 'unew'}); B.box((x - 5, CU, -49.4), (x + 5, CU + 12, -47), 'fabric', dict(n=fabric(.33, .66), s=fabric(side=True), u=fabric(), e=fabric(), w=fabric()), rot=(-6, 0, 0), o=(x, CU, -48))
    B.put(m, 'seats', (0, CU, -51))
def numbers(path, T):
    b = lambda x, y, z: [round(-x / 16, 4), round(y / 16, 4), round(-z / 16, 4)]
    seats = [dict(name=n, position=b(x, CU, -51), eye=b(x, EYE, -54), exit=b(s * 40, 0, -52)) for n, x, s in (('driver', SEAT[0], -1), ('commander', SEAT[1], 1))]
    json.dump(dict(scale='16 units = 1 block', rider_scale=.85, seats=seats, turret=dict(bone='turret', pivot=b(*TP)), rotors=[dict(bone='radar', pivot=b(*RP), axis='y')], missiles=[dict(bone=f'missile_{k + 1}', muzzle=b(s * x, T3, z), up=True) for k, (s, x, z) in enumerate((s, x, z) for s in SX for x in (4, 8.5) for z in (-13.6, -7, -.4, 6.2))],
        doors=[dict(bone='cell_door_' + n, pivot=b(s * (CW + 1.5), T3 + .3, -3.5), axis='z', angle=-s * 92) for s, n in ((-1, 'l'), (1, 'r'))] + [dict(bone=n, pivot=b(x, YD + .7, -47.2), axis='x', angle=95) for n, x in zip(('driver_hatch', 'commander_hatch'), SEAT)], **T.pjm()), open(path, 'w'), ensure_ascii=False, indent=1)
import json
