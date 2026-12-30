"""Отделение управления: пол, стенки, два кресла, приборы, рычаги. И числа для мода."""
from geo import *
from gadgets import *
import operators
def build(m):
    F = []; w, zb, y1 = 16.4, -42.4, YD - .9; zi = lambda y: zg(y) + 2.2; zf = -69.6; ht = [oct8(5.75, (x, -52)) for x in SEAT]
    F += sheet(rect(-w, zf + 5, w, zb), flat(FL), (0, 1, 0), mat='rubber', nests=[(-15, -60, -5, -46), (-2, -60, 8, -46)]) + sheet(rect(-w, FL, w, y1), wall(zb), (0, 0, -1), H=[operators.GATE], mat='tan', seams=[('y', 24), ('x', -4)], bolts=[(-14, 32), (14, 32)])
    F += sheet([(-w, zi(y1)), (w, zi(y1)), (w, zb), (-w, zb)], flat(y1), (0, -1, 0), H=ht, mat='tan', seams=[('z', -58)])
    for o8 in ht: F += tunnel([(a, YD - .85, b) for a, b in o8], [(a, y1, b) for a, b in o8], 'rubber')
    yb = 25.2                                                                                                # излом передней стенки
    for s in SX: F += sheet([(zf + 5, FL), (zb, FL), (zb, yb), (zi(yb), yb)], side(s * w), (-s, 0, 0), mat='tan', seams=[('y', 15), ('z', -50)], nests=[(-60, 16.5, -52, 23.5)] if s < 0 else []) + sheet([(zi(yb), yb), (zb, yb), (zb, y1), (zi(y1), y1)], side(s * w), (-s, 0, 0), mat='tan', seams=[('z', -50)], bolts=[(-45, 32), (-48, 27), (-54, 32)])
    F += sheet([(-w, yb), (w, yb), (w, y1), (-w, y1)], lambda x, y: (x, y, zi(y)), (0, -.6, .8), H=[grow([(x, y - .95) for x, y in q], .05) for q in GLS], mat='rubber')
    F += sheet([(-w, FL), (w, FL), (w, yb), (-w, yb)], lambda x, y: (x, y, zf + 5 + (y - FL) * ((zi(yb) - zf - 5) / (yb - FL))), (0, 0, 1), mat='rubber')
    m.mesh('cabin_shell', F, origin=(0, FL, -55)); B = Bag()
    # ---- щиток механика-водителя: два больших прибора, четыре малых, лампы, ряд тумблеров
    def cluster(p): base(p); W = p.w; dial(p, W * .24, 9, 6.6, .66); dial(p, W * .76, 9, 6.6, .52, 3); [dial(p, W * .5 + dx, y, 2.9, n, 1) for dx, y, n in ((-3.6, 4.4, .62), (3.6, 4.4, .8), (-3.6, 11.4, .7), (3.6, 11.4, .58))]; lamps(p, 3, p.h - 6, (GRN, GRN, ORG, RED)); [(p.rect(x, p.h - 6, 2, 4, INK), p.rect(x, p.h - 6, 2, 2, 'b9c0bf')) for x in range(W // 2 + 2, W - 4, 4)]
    fine(B, (-15.4, 19.8, -68), (-4.6, 25.4, -64.4), 'case', dict(s=cluster, u=lambda p: base(p, 'h1')), hide='n', rot=(14, 0, 0), o=(-10, 22, -64.6))
    # ---- место командира: экран обзора и экран прицела, под ними пульт с клавишами и ручка
    S = [screen(m, B, 'screen_1', -3.2, 3.2, 20.4, 25.4, -64.2, scope, 10), screen(m, B, 'screen_2', 3.6, 10.0, 20.4, 25.4, -64.2, sight, 10)]
    fine(B, (-3.2, 19.2, -66), (10, 19.9, -61.4), 'case', dict(u=lambda p: (base(p), keys(p, 2, 2, 9, 3, on=((0, 0), (4, 1), (7, 0))), lamps(p, p.w - 13, 3, (GRN, ORG, RED))), s=lambda p: p.fill('h1')))
    B.box((-2.4, FL, -64.5), (9.2, 19.2, -63), 'case', dict(s=lambda p: (p.edge(), nest(p, 1, 1, p.w - 2, p.h - 2))), hide='d')
    # ---- справа стойка: радиостанция и аппаратура связи, на задней стенке огнетушитель
    B.box((11, FL, -63), (16.2, 21, -55.6), 'case', dict(w=lambda p: nest(p, 1, 1, p.w - 2, p.h - 2), u=lambda p: corners(p, 1), n=lambda p: corners(p, 1)), hide='des')
    def radio(p): base(p); p.rect(2, 2, 14, 5, '1d4a26'); p.rect(3, 4, 9, 1, '7ee07a'); [dial(p, p.w - 5 - 8 * k, 5, 3, .8) for k in range(2)]; keys(p, 2, 9, (p.w - 3) // 4, max(1, (p.h - 10) // 4), on=((2, 0),))
    fine(B, (11.6, 21, -62.4), (16, 24.6, -56.4), 'case', dict(w=radio, u=lambda p: base(p, 'h1')), hide='de'); bottle(B, -3.5, FL, -44.4)
    # ---- левый борт: щиток выключателей, жгут к нему, светильник под потолком
    def panel(p): base(p); keys(p, 2, 2, (p.w - 3) // 4, 2, on=((0, 0), (3, 1))); [(p.rect(x, p.h - 6, 2, 4, INK), p.rect(x, p.h - 6, 2, 2, 'b9c0bf')) for x in range(3, p.w - 3, 4)]
    fine(B, (-16.4, 24.2, -58), (-15.4, 28.4, -51.4), 'case', dict(e=panel, u=lambda p: base(p, 'h1')), hide='w'); B.tube([(-15.9, 24.2, -52.4), (-15.9, 15, -52.4), (-15.9, 15, -44)], .7, 'rubber', (1, 0, 0))
    fine(B, (-6, y1 - .9, -47), (-1, y1, -45), 'case', dict(d=lambda p: (p.fill('b'), p.edge(), p.rect(2, 2, p.w - 4, p.h - 4, 'd8d3b4'))), hide='u')
    B.put(m, 'controls', (0, 18, -64)); [q() for q in S]
    lever(m, 'steer_l', -13.2, FL, -61, 9.4, tilt=8, w=.8, k=1.6); lever(m, 'steer_r', -6.8, FL, -61, 9.4, tilt=8, w=.8, k=1.6); lever(m, 'gear_lever', -4.4, FL, -57, 6.6, tilt=6, w=.6, k=1.3); lever(m, 'control_grip', 8.6, 19.9, -62.4, 1.6, tilt=4, k=1.2)
    for n, x, wd in (('brake', -11, 2.4), ('gas', -8.4, 1.6)): pedal(m, 'pedal_' + n, x, FL + .2, -63.4, wd)
    B = Bag()
    for x in SEAT:
        B.box((x - 3.4, FL, -54), (x + 3.4, CU - 2.4, -48), 'iron', hide='d'); B.box((x - 5, CU - 2.4, -54.4), (x + 5, CU, -47.6), 'fabric', {k: fabric(.5) for k in 'unew'}); B.box((x - 5, CU, -49.4), (x + 5, CU + 12, -47), 'fabric', dict(n=fabric(.33, .66), s=fabric(side=True), u=fabric(), e=fabric(), w=fabric()), rot=(-6, 0, 0), o=(x, CU, -48))
    B.put(m, 'seats', (0, CU, -51))
def numbers(path, T):
    b = lambda x, y, z: [round(-x / 16, 4), round(y / 16, 4), round(-z / 16, 4)]
    seats = [dict(name=n, position=b(x, CU, -51), eye=b(x, EYE, -54), exit=b(s * 40, 0, -52)) for n, x, s in (('driver', SEAT[0], -1), ('commander', SEAT[1], 1))] + [dict(name='operator', position=b(operators.X, CU, operators.SEATZ), eye=b(*operators.EYE_), exit=b(40, 0, -52))]
    json.dump(dict(scale='16 units = 1 block', rider_scale=.85, seats=seats, screens=[dict(bone=n, center=b(x, y, z), size=[round((4.85) / 16, 4), round((3.45) / 16, 4)], normal=[round(0, 4), round(math.sin(math.radians(10)), 4), round(-math.cos(math.radians(10)), 4)]) for n, x, y, z in [('screen_1', -0.28, 23.18, -64.1), ('screen_2', 6.52, 23.18, -64.1)]], 
        controls=dict(steer_levers=dict(bones=['steer_l', 'steer_r'], swing=18), gear_lever=dict(pivot=b(-4.4, FL, -57), swing=14), control_grip=dict(pivot=b(8.6, 19.9, -62.4), swing=10), pedals=dict(bones=['pedal_brake', 'pedal_gas'], swing=14)), turret=dict(bone='turret', pivot=b(*TP)), rotors=[dict(bone='radar', pivot=b(*RP), axis='y')], missiles=[dict(bone=f'missile_{k + 1}', muzzle=b(s * x, T3, z), up=True) for k, (s, x, z) in enumerate((s, x, z) for s in SX for x in (4, 8.5) for z in (-13.6, -7, -.4, 6.2))],
        doors=[dict(bone='cell_door_' + n, pivot=b(s * (CW + 1.5), T3 + .3, -3.5), axis='z', angle=-s * 92) for s, n in ((-1, 'l'), (1, 'r'))] + [dict(bone=n, pivot=b(x, YD + .7, -47.2), axis='x', angle=95) for n, x in zip(('driver_hatch', 'commander_hatch'), SEAT)], **T.pjm()), open(path, 'w'), ensure_ascii=False, indent=1)
import json
