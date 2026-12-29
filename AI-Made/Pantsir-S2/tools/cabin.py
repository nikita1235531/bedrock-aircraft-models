"""Салон кабины: пол, тоннель, панель, руль, два кресла. И числа для мода."""
from geo import *
import hull
FL, CU = 25, 30.4                                            # пол и верх подушки
EYE = CU + 14
def build(m):
    F = []; w = CX - 1.4; y1 = C2 - 1.6
    F += sheet(rect(-w, ZF + 1.8, w, ZB + .9), flat(FL), (0, 1, 0), mat='rubber', nests=[(-15, -70, -4, -60), (4, -70, 15, -60)])
    top = y1 + .4; zi = lambda y: zw(y) + 1.4                                                               # изнанка лба и лобового стекла
    F += sheet(rect(-w, FL, w, top), wall(ZB - .9), (0, 0, -1), mat='tan', seams=[('y', 40), ('x', 0)], bolts=[(-13, 44), (13, 44)], nests=[(-14, 27, -3, 38), (3, 27, 14, 38)])
    F += sheet([(-w, zi(top)), (w, zi(top)), (w, ZB - .9), (-w, ZB - .9)], flat(top), (0, -1, 0), H=[oct8(4.7, (0, -59.5))], mat='tan', seams=[('z', -53)])
    U = lambda q: [(a, top, b) for a, b in q]; o8 = oct8(4.7, (0, -59.5)); F += tunnel([(a, C2 - .85, b) for a, b in o8], U(o8), 'rubber')
    for s in (-1, 1): F += sheet([(zi(C1) - .0, FL), (ZB - .9, FL), (ZB - .9, top), (zi(top), top), (zi(C1), C1)], side(s * w), (-s, 0, 0), H=[hull.DOOR], mat='tan', bolts=[(-56, 44), (-51, 44)])
    F += sheet(rect(-w, FL, w, C1), wall(zi(C1)), (0, 0, 1), mat='rubber') + sheet([(-w, C1), (w, C1), (w, top), (-w, top)], lambda x, y: (x, y, zi(y)), (0, -.5, 1), H=[grow([(x, y - .6) for x, y in q], .15) for q in hull.GLS], mat='rubber')
    F += sheet(rect(-w, FL, w, C1), wall(zi(C1) - .08), (0, 0, -1), mat='rubber') + sheet(rect(-w, FL, w, top), wall(ZB - .82), (0, 0, 1), mat='rubber')          # наружная сторона стенок, чтобы кабину не было видно насквозь
    m.mesh('cabin_shell', F, origin=(0, FL, -60)); B = Bag()
    D = [(ZF + 1.6, 25), (ZF + 5.4, 25), (ZF + 7.4, 31), (ZF + 7.4, 35.4), (ZF + 5, 36.6), (ZF + 1.6, 36.6)]
    B.add([f([(-w, y, z) for z, y in D], (-1, 0, 0), 'rubber')] + [f([(w, y, z) for z, y in D], (1, 0, 0), 'rubber')])
    for (z0, y0), (z1, y1_), t in zip(D[1:], D[2:], ('b', 'a', 'h2', 'a')): B.add([f([(-w, y0, z0), (w, y0, z0), (w, y1_, z1), (-w, y1_, z1)], (0, z0 - z1, y1_ - y0), 'rubber', lambda p, t=t: (p.fill(t), p.edge()), bevel=False)])
    def gauges(p):
        p.fill('b'); p.edge(); [p.glass(x, 1, 2, 2) for x in range(2, p.w - 3, 4)] if p.h > 3 else None
    B.box((-14, 31.4, ZF + 7.4), (-4, 35.2, ZF + 7.9), 'case', dict(s=gauges), hide='n'); B.box((3, 31.4, ZF + 7.4), (13, 35.2, ZF + 7.9), 'case', dict(s=lambda p: (p.fill('b'), p.edge(), p.glass(1, 1, 4, 2), p.px(7, 1, '61a71c'), p.px(7, 2, 'd9801f'))), hide='n')
    B.box((-3, FL, ZF + 6), (3, 30.6, ZB - 1.4), 'rubber', dict(u=lambda p: (p.edge(), nest(p, 1, 5, p.w - 2, 9))), hide='dns'); B.box((-.4, 30.6, -65), (.4, 35, -64.2), 'iron', hide='d'); B.box((-.9, 35, -65.5), (.9, 36.4, -63.7), 'tyre')
    c = (-9, 35.4, -66.6); B.add(steering(c, (0, .5, .87), r=3.6)); B.tube([(-9, 34.9, -67.4), (-9, 32, -70)], .9, 'iron', (1, 0, 0)); B.put(m, 'cabin_front', (0, 30, -68)); B = Bag()
    for x in (-9, 9):
        B.box((x - 4.6, FL, -58), (x + 4.6, CU - 3, -52), 'iron', hide='d'); B.box((x - 5.6, CU - 3, -59.4), (x + 5.6, CU, -51.4), 'fabric', {k: fabric(.5) for k in 'unew'})
        r = dict(rot=(-8, 0, 0), o=(x, CU, -52)); B.box((x - 5.6, CU, -52.8), (x + 5.6, CU + 12, -50.4), 'fabric', dict(n=fabric(.33, .66), s=fabric(side=True), u=fabric(), e=fabric(), w=fabric()), **r); B.box((x - 3, CU + 12, -52.6), (x + 3, CU + 15.4, -50.8), 'fabric', dict(n=fabric()), **r)
    B.put(m, 'seats', (0, 30, -55))
def numbers(path):
    b = lambda x, y, z: [round(-x / 16, 4), round(y / 16, 4), round(-z / 16, 4)]
    seats = [dict(name=n, position=b(x, CU, -55), eye=b(x, EYE, -57.4), exit=b(s * 30, 0, -60)) for n, x, s in (('driver', -9, -1), ('commander', 9, 1))]
    json.dump(dict(scale='16 units = 1 block', rider_scale=.85, seats=seats, axles=[dict(position=b(-WX, WR, z), radius=WR / 16, width=WW / 16, steer=i < 2, drive=True) for i, z in enumerate(WZ)],
        turret=dict(bone='turret', pivot=b(*TP)), elevation=[dict(bone='barrel_' + n, pivot=b(s * 10, EP[1], EP[2]), min=0, max=55) for s, n in ((-1, 'l'), (1, 'r'))],
        guns=[dict(bone=f'gun_tube_{n}{i}', muzzle=b(s * x, GY, 6 - 21)) for s, n in ((-1, 'l'), (1, 'r')) for i, x in enumerate((12.3, 14.3))],
        missiles=[dict(bone=f'missile_{n}{k + 1}', muzzle=b(s * x, y, TZ0)) for s, n in ((-1, 'l'), (1, 'r')) for k, (y, x) in enumerate((y, x) for y in TY for x in TX)],
        rotors=[dict(bone='radar', pivot=b(*RP), axis='y')], doors=[dict(bone=n, pivot=b(*p), axis='y', angle=a) for n, p, a in (('door_l', (-CX, 34, zw(25.5) + 3.6), -60), ('door_r', (CX, 34, zw(25.5) + 3.6), 60))]), open(path, 'w'), ensure_ascii=False, indent=1)
