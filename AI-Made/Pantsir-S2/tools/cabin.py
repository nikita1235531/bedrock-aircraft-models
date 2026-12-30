"""Салон кабины: пол, тоннель, панель, руль, два кресла. И числа для мода."""
from geo import *
import hull
from gadgets import *
FL, CU = 25, 28.8                                            # пол и верх подушки
EYE = 43.5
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
    # ---- щиток водителя: спидометр и тахометр по сторонам ступицы, четыре малых прибора, лампы; козырёк ниже кромки стекла
    def cluster(p): base(p); W = p.w; dial(p, W * .29, 8.5, 6.6, .70); dial(p, W * .71, 8.5, 6.6, .55, 3); [dial(p, x, y, 2.9, n, 1) for x, y, n in ((W * .5, 5, .62), (W * .5, 11.6, .8), (4.4, 5, .7), (W - 4.4, 5, .6), (4.4, 11.6, .55), (W - 4.4, 11.6, .75))]; lamps(p, W // 2 - 8, p.h - 3, (GRN, ORG, RED, ORG, GRN, GRN))
    r = dict(rot=(20, 0, 0), o=(-9, 34.6, -69.4)); fine(B, (-14.6, 31.9, -71.2), (-3.4, 36.7, -69.2), 'case', dict(s=cluster), hide='n', **r); B.box((-15.2, 36.4, -74), (-2.8, 37.1, -69.6), 'rubber', dict(u=lambda p: (p.fill('b'), p.edge()), s=lambda p: p.fill('h1')))
    # ---- середина: дефлекторы, радиостанция, ряд клавиш, ручки отопителя
    def stack(p): base(p); [p.rect(x, 2 + 2 * k, 9, 1, INK) for x in (2, p.w - 11) for k in range(3)]; p.rect(2, 9, p.w - 4, 5, '1b1f21'); p.rect(3, 10, 8, 3, '1d4a26'); p.rect(4, 11, 5, 1, '7ee07a'); [p.rect(x, 10, 2, 3, '5b6468') for x in (13, 16, 19)]; keys(p, 2, 15, 5, 1, on=((1, 0), (3, 0)))
    fine(B, (-2.8, 31.0, -70.6), (3.0, 36.2, -68.9), 'case', dict(s=stack), hide='n', rot=(16, 0, 0), o=(0, 33.6, -69))
    # ---- место командира: два ЖК-экрана, клавиатура на полке, ручка управления
    S = [screen(m, B, 'screen_1', 3.6, 9.7, 32.2, 37.0, -68.7, scope), screen(m, B, 'screen_2', 10.1, 16.2, 32.2, 37.0, -68.7, sight)]
    def board(p): base(p); keys(p, 2, 2, (p.w - 3) // 4, (p.h - 3) // 4, on=((1, 0), (6, 1)))
    B.box((4.4, 30.6, -69.6), (15.6, 31.2, -65.4), 'case', dict(s=lambda p: p.fill('h1'))); fine(B, (4.8, 31.2, -68.6), (12.4, 31.6, -65.8), 'case', dict(u=board), hide='d')
    # ---- тоннель: площадка рычага, ниша с трубкой связи, клавиши раздатки и блокировок
    B.box((-3, FL, ZF + 6), (3, 30.6, ZB - 1.4), 'rubber', dict(u=lambda p: (p.edge(), nest(p, 1, 5, p.w - 2, 9))), hide='dns'); fine(B, (-2.4, 30.6, -58.6), (2.4, 31.1, -53.6), 'case', dict(u=lambda p: (base(p), keys(p, 2, 2, 4, 2, on=((0, 0), (2, 1))), p.rect(3, 12, p.w - 6, 5, INK), p.rect(4, 13, p.w - 8, 2, '3b4145'))), hide='d')
    # ---- козырьки от солнца и щиток выключателей над стеклом
    for x0, x1 in ((-14.4, -3.6), (3.6, 14.4)): B.box((x0, 45.7, -69.6), (x1, 47.1, -68.9), 'fabric', dict(s=lambda p: (p.fill('b'), p.edge())))
    fine(B, (-2.8, 45.6, -69.9), (2.8, 47.2, -68.9), 'case', dict(s=lambda p: (base(p), keys(p, 2, 1, 5, 1, h=4, on=((0, 0), (3, 0))))), hide='nu')
    bottle(B, 0, 31.2, -50.6)
    c = (-9, 33.3, -65.2); B.tube([(-9, 32.7, -65.7), (-9, 29.6, -69.4)], .9, 'iron', (1, 0, 0)); B.put(m, 'cabin_front', (0, 30, -68)); [q() for q in S]
    W_ = Bag(); W_.add(steering(c, (0, .78, .63), r=3.7)); put(m, W_, 'steering_wheel', c)
    lever(m, 'gear_lever', 0, 30.6, -65, 5.2); lever(m, 'park_brake', 1.9, 30.6, -61, 2.2, tilt=-20, k=.9, boot=False); lever(m, 'control_grip', 14.2, 31.2, -66.6, 1.7, tilt=6, k=1.3)
    for n, x, wd in (('clutch', -12.4, 1.8), ('brake', -9, 2.2), ('gas', -5.6, 1.5)): pedal(m, 'pedal_' + n, x, FL + .2, -68.4, wd)
    B = Bag()
    for x in (-9, 9):
        B.box((x - 4.6, FL, -58), (x + 4.6, CU - 2.4, -52), 'iron', hide='d'); B.box((x - 5.6, CU - 2.4, -58.4), (x + 5.6, CU, -51.4), 'fabric', {k: fabric(.5) for k in 'unew'})
        r = dict(rot=(-8, 0, 0), o=(x, CU, -52)); B.box((x - 5.6, CU, -52.8), (x + 5.6, CU + 12, -50.4), 'fabric', dict(n=fabric(.33, .66), s=fabric(side=True), u=fabric(), e=fabric(), w=fabric()), **r); B.box((x - 3, CU + 12, -51.8), (x + 3, CU + 15.4, -50.2), 'fabric', dict(n=fabric()), **r)
    B.put(m, 'seats', (0, 30, -55))
def numbers(path):
    b = lambda x, y, z: [round(-x / 16, 4), round(y / 16, 4), round(-z / 16, 4)]
    seats = [dict(name=n, position=b(x, CU, -55), eye=b(x, EYE, -57.4), exit=b(s * 30, 0, -60)) for n, x, s in (('driver', -9, -1), ('commander', 9, 1))]
    import operators
    json.dump(dict(scale='16 units = 1 block', rider_scale=.85, seats=seats + operators.seats(b), screens=[dict(bone=n, center=b(x, y, z), size=[round((4.55) / 16, 4), round((3.25) / 16, 4)], normal=[round(0, 4), round(math.sin(math.radians(12)), 4), round(-math.cos(math.radians(12)), 4)]) for n, x, y, z in [('screen_1', 6.38, 34.88, -68.6), ('screen_2', 12.88, 34.88, -68.6)]], 
        controls=dict(steering_wheel=dict(pivot=b(-9, 33.3, -65.2), tilt=51, turn=400), gear_lever=dict(pivot=b(0, 30.6, -65), swing=10), park_brake=dict(pivot=b(1.9, 30.6, -61), swing=35), control_grip=dict(pivot=b(14.2, 31.2, -66.6), swing=10), pedals=dict(bones=['pedal_clutch', 'pedal_brake', 'pedal_gas'], swing=14)), axles=[dict(position=b(-WX, WR, z), radius=WR / 16, width=WW / 16, steer=i < 2, drive=True) for i, z in enumerate(WZ)],
        turret=dict(bone='turret', pivot=b(*TP)), elevation=[dict(bone='barrel_' + n, pivot=b(s * 10, EP[1], EP[2]), min=0, max=55) for s, n in ((-1, 'l'), (1, 'r'))],
        guns=[dict(bone=f'gun_tube_{n}{i}', muzzle=b(s * x, GY, 6 - 21)) for s, n in ((-1, 'l'), (1, 'r')) for i, x in enumerate((12.3, 14.3))],
        missiles=[dict(bone=f'missile_{n}{k + 1}', muzzle=b(s * x, y, TZ0)) for s, n in ((-1, 'l'), (1, 'r')) for k, (y, x) in enumerate((y, x) for y in TY for x in TX)],
        rotors=[dict(bone='radar', pivot=b(*RP), axis='y')], doors=[dict(bone=n, pivot=b(*p), axis='y', angle=a) for n, p, a in (('door_l', (-CX, 34, zw(25.5) + 3.6), -60), ('door_r', (CX, 34, zw(25.5) + 3.6), 60), ('crew_door_l', (-BX, 36, -18.8), -100), ('crew_door_r', (BX, 36, -18.8), 100))]), open(path, 'w'), ensure_ascii=False, indent=1)
