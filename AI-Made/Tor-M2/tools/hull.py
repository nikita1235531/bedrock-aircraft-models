"""Корпус: ванна, надгусеничные отсеки, лоб с окнами, моторная палуба, ходовая."""
from geo import *
def nose(y): return -60 - (y - Y0) * (14.8 / 13)            # нижний носовой лист
def hull(m):
    F = []; K = dict(mat=O)
    for s in SX:
        F += sheet([(-60, Y0), (54, Y0), (60, 14), (62, YF), (nose(YF), YF)], side(s * HB), (s, 0, 0), tone='b', seams=[('z', -30), ('z', 14)], bolts=[(-50, 9), (-10, 9), (30, 9)])
        F += sheet([(nose(YF), YF), (ZS, YF), (ZS, 26), (-70, 26), (-76, 24.3), (nose(19.8), 19.8)], side(s * BW), (s, 0, 0), k=.97, seams=[('z', -44), ('z', 14)], bolts=[(-60, 20), (-60, 24), (18, 20)])
        F += sheet([(-70, 26), (ZS, 26), (ZS, YD), (ZG, YD)], side(s * BW), (s, 0, 0), seams=[('z', -44), ('z', 14)], bolts=[(-47, 32.6), (-41, 32.6), (17, 32.6), (23, 32.6), (-62, 32)], nests=[(-58, 27.6, -47, 33)])
        F += sheet(rect(ZS, YF, ZR, YE), side(s * BW), (s, 0, 0), k=.97, seams=[('z', 46)], bolts=[(29, 20), (29, 28), (65, 20), (65, 28)], nests=[(32, 20, 43, 27.6), (50, 20, 62, 27.6)] if s < 0 else [(32, 20, 43, 27.6)])
        F += sheet([(s * HB, nose(YF)), (s * BW, nose(YF)), (s * BW, ZR), (s * HB, ZR)], flat(YF), (0, -1, 0), tone='d')
    F += sheet([(-HB, -60), (HB, -60), (HB, 54), (-HB, 54)], flat(Y0), (0, -1, 0), tone='s1', seams=[('z', -30), ('z', 14), ('x', 0)], nests=[(-8, -26, -2, -18), (2, 20, 8, 30)])
    F += sheet([(-HB, Y0), (HB, Y0), (HB, YF), (-HB, YF)], lambda x, y: (x, y, nose(y)), (0, -1, -1), tone='b', seams=[('y', 12)], bolts=[(-14, 9), (14, 9), (-14, 15), (14, 15)])
    F += sheet([(-BW, YF), (BW, YF), (BW, 19.8), (-BW, 19.8)], lambda x, y: (x, y, nose(y)), (0, -1, -1), tone='b') + sheet([(-BW, 19.8), (BW, 19.8), (BW, 24.3), (-BW, 24.3)], lambda x, y: (x, y, nose(19.8) - (y - 19.8) * (1.2 / 4.5)), (0, 0, -1), seams=[('x', -9), ('x', 9)], bolts=[(-22, 22), (22, 22), (-13, 22), (13, 22)])
    F += sheet([(-BW, -76), (BW, -76), (BW, -70), (-BW, -70)], lambda x, z: (x, 24.3 + (z + 76) * (1.7 / 6), z), (0, 1, -.3), nests=[(-12, -74.6, 12, -71.4)], bolts=[(-20, -73), (20, -73)])
    F += sheet([(LB, 26), (BW, 26), (BW, YD), (LB, YD)], lambda x, y: (x, y, zg(y)), (0, .6, -.8), H=GLS, bolts=[(22, 34.2), (12, 34.2)], seams=[('x', 10)])
    for h in GLS: F += glaze([(x, y, zg(y)) for x, y in h], (0, .615, -.789), d=.4, t=1.2, w=.6, imat='rubber')
    hts = [oct8(5.75, (x, -52)) for x in SEAT]                                                               # палуба с люками экипажа, проём погона не нужен: он закрыт
    F += sheet(rect(-BW, ZG, BW, ZS), flat(YD), (0, 1, 0), H=hts, seams=[('z', -44), ('z', 14)], bolts=[(s * 22.6, z) for s in SX for z in (-46, -36, -26, 17, 23)] + [(22, -60)], nests=[(-23.4, -41, -15, -30), (15, -41, 23.4, -30), (-23, 16.4, -13, 24), (13, 16.4, 23, 24)])
    F += sheet(rect(-BW, YE, BW, YD), wall(ZS), (0, 0, 1), seams=[('x', -9), ('x', 9)], bolts=[(-23, 32.6), (23, 32.6)])
    G = [rect(-23, 29.6, -13.4, 41), rect(-10.6, 29.6, 10.6, 41)]
    F += sheet(rect(-BW, ZS, BW, ZR), flat(YE), (0, 1, 0), H=G, seams=[('z', 44), ('x', 15)], bolts=[(-22.6, 47), (-22.6, 65), (12, 47), (12, 65), (18, 32), (18, 38)], nests=[(-20.6, 48.6, -13.4, 63), (-8.6, 48.6, 9.6, 63)])
    for g in G: F += tunnel([(x, YE, z) for x, z in g], [(x, YE - 1.4, z) for x, z in g], O, ('s1', 's1', 'b')) + [f([(x, YE - 1.4, z) for x, z in g], (0, 1, 0), 'grate', grille, bevel=False)]
    F += sheet(rect(-BW, YF, BW, YE), wall(ZR), (0, 0, 1), seams=[('x', -9), ('x', 9)], bolts=[(-23, 28), (23, 28)], nests=[(-7, 20, 7, 28)]) + sheet(rect(-HB, 14, HB, YF), lambda x, y: (x, y, 60 + (y - 14) * (2 / 3.6)), (0, -.5, 1), tone='b') + sheet([(-HB, Y0), (HB, Y0), (HB, 14), (-HB, 14)], lambda x, y: (x, y, 54 + (y - Y0) * (6 / 7.2)), (0, -.8, .6), tone='b', bolts=[(-13, 10), (13, 10)])
    F += sheet(rect(-HB, 62, HB, ZR), flat(YF), (0, -1, 0), tone='s2')
    m.mesh('hull', F, origin=(0, 20, 0)); details(m); lockers(m)
    for n, x in zip(('driver_hatch', 'commander_hatch'), SEAT): smooth_hatch(m, n, (x, -52), YD, r=5.45, h=.5, bore=5.75)

def details(m):
    B = Bag()                                                                                               # выступ слева с решёткой, фары, козырьки окон
    box(B, (-BW - .25, 26.6, -74), (LB, YD + .15, ZG), O, dict(n=lambda p: (p.fill('a'), p.edge(), ribs(p, 2, 2, p.w - 4, p.h - 4, step=2)), w=lambda p: (p.edge(), corners(p, 1)), u=lambda p: (corners(p, 1), nest(p, 1, 3, p.w - 2, p.h - 5)), e=lambda p: seam(p, y=p.h // 2)), hide='s')
    for x in (14.6, 20.4): box(B, (x - 2.4, 26, -74), (x + 2.4, 31, -69.4), O, dict(u=lambda p: p.edge())); box(B, (x - 1.9, 26.6, -74.3), (x + 1.9, 30.4, -74), 'glass', dict(n=pane), hide='s')
    box(B, (12, 31, -74.8), (23, 31.6, -69), O); box(B, (23.2, 27, -72.4), (24.8, 28.8, -72), 'red', dict(n=lambda p: lens(p, 'turn')), hide='s')
    for h in GLS:                                                                                            # броневые козырьки над стёклами
        x0, x1 = h[0][0] - .8, h[1][0] + .8; B.add(slab([(x0, 34.6, zg(34.6) - .2), (x1, 34.6, zg(34.6) - .2), (x1, 35.6, zg(33) - 2.8), (x0, 35.6, zg(33) - 2.8)], (0, 1, .2), .7, O, lambda p: (p.fill('a'), p.edge())))
        B.tube([(h[0][0] + 1, 27, zg(27) - 1), (h[1][0] - 2, 31.6, zg(31.6) - 1)], .5, 'iron', (0, .615, -.789))
    rope = [(-15, 22.6), (-11, 20.8), (11, 20.8), (15, 22.6)]; Z = lambda y: nose(19.8) - (y - 19.8) * .267 - .5
    B.tube([(x, y, Z(y)) for x, y in rope], .8, 'iron', (0, 0, 1))
    for x in (-15, 15): box(B, (x - 1.3, 21.6, Z(22) - .6), (x + 1.3, 24, Z(22) + .5), 'iron')
    for x in (-8, 8): box(B, (x - 1, 11, nose(12) - 1.8), (x + 1, 13.4, nose(13) + 1), 'iron')
    for x, z, y in ((-20.6, -71.6, YD + .15), (20.4, -71.6, 31.6)): box(B, (x - .9, y, z - .9), (x + .9, y + 1.4, z + .9), 'iron', hide='d'); box(B, (x - .3, y + 1.4, z - .3), (x + .3, 66, z + .3), 'iron', dict.fromkeys('nsew', lambda p: p.rect(0, p.h // 2, p.w, 2, 'h1')), hide='d')
    box(B, (-22, YD, -58.6), (-18, YD + 2.6, -55.4), O, dict(n=lambda p: p.glass(1, 0, 2, 2)), hide='d'); B.put(m, 'front_detail', (0, 28, -70)); B = Bag()
    X0, X1 = 15.6, BW + .0                                                                                   # правый кормовой короб с жалюзи, ящики на корме, фонари
    box(B, (X0, YE, 44.2), (X1, 33.8, 74.6), O, dict(u=lambda p: (nest(p, 1, 3, p.w - 2, 11), corners(p, 1), seam(p, y=p.h // 2 + 2)), e=lambda p: [p.rect(4, y, 10, 1, 'd') for y in (1,)], w=lambda p: p.edge()), hide='d'); box(B, (X0, 19.6, ZR), (X1, YE, 74.6), O, dict(s=lambda p: (p.edge(), ribs(p, 2, 2, p.w - 4, p.h - 4)), e=lambda p: nest(p, 0, 1, p.w, p.h - 2)), hide='nu')
    for x0, x1 in ((-23.6, -13), (-12, -1.6), (-.4, 10)): box(B, (x0, 20, ZR), (x1, 25.4, 70.4), O, dict(s=lambda p: (nest(p, 1, 1, p.w - 2, p.h - 2)), u=lambda p: seam(p, y=2)), hide='n')
    for s, x in ((-1, -22), (1, 12.4)): [box(B, (x + i * 3 - 1.4, 26.6, ZR), (x + i * 3 + 1.4, 29.4, ZR + .5), c, dict(s=lambda p, k=k: lens(p, k)), hide='n') for i, (c, k) in enumerate((('orange', 'turn'), ('red', 'stop'))[::-s])] if s < 0 else None
    box(B, (-3, 26.4, ZR), (4, 29.4, ZR + 1.4), 'iron', dict(s=lambda p: corners(p, 1)), hide='n')
    box(B, (-13, YE, 26.4), (9, YE + 2.6, 28.6), 'iron', dict(u=lambda p: p.edge(), s=lambda p: seam(p, x=p.w // 2)), hide='d'); box(B, (-9, YE, 45.4), (10, YE + .6, 47), O, hide='d')
    lidt = dict(u=lambda p: (p.edge(), corners(p, 1), seam(p, y=p.h // 2)))                                  # низкие крышки на пустых местах
    for x0, z0, x1, z1, y in ((-7, 50, 8, 61.6, YE), (-19.6, 50, -14.4, 61.6, YE), (17.4, 62, 23.8, 72, 33.8), (-23.6, -56, -16.8, -47, YD), (11.4, -57, 22, -47, YD)): box(B, (x0, y, z0), (x1, y + .6, z1), O, lidt, hide='d')
    B.put(m, 'rear_detail', (0, 28, 66)); B = Bag()
    for s in SX:                                                                                             # полка над гусеницей с отбортовкой
        z0, z1 = -68, 64; x0, x1, x2 = s * BW, s * 28.8, s * 30.2; J = [-68, -36, -4, 28, 64]
        for a, b in zip(J, J[1:]):
            B.add([f([(x0, 18.4, a), (x1, 18.4, a), (x1, 18.4, b), (x0, 18.4, b)], (0, 1, 0), O, lambda p: (p.fill('a'), p.edge()), bevel=False), f([(x1, 18.4, a), (x2, 15.6, a), (x2, 15.6, b), (x1, 18.4, b)], (s, .5, 0), O, rail('h1', 'a', 's1'), bevel=False, along=((x1, 18.4, a), (x1, 18.4, b))),
                   f([(x0, 17.8, a), (x1, 17.8, a), (x1, 17.8, b), (x0, 17.8, b)], (0, -1, 0), O, tone='s2', bevel=False), f([(x1, 17.8, a), (x2 - s * .5, 15.6, a), (x2 - s * .5, 15.6, b), (x1, 17.8, b)], (-s, -.5, 0), O, tone='s2', bevel=False), f([(x2, 15.6, a), (x2 - s * .5, 15.6, a), (x2 - s * .5, 15.6, b), (x2, 15.6, b)], (0, -1, 0), O, tone='s2', bevel=False)])
        for z, o in ((z0, -1), (z1, 1)): B.add([f([(x0, 18.4, z), (x1, 18.4, z), (x1, 17.8, z), (x0, 17.8, z)], (0, 0, o), O, tone='a', bevel=False), f([(x1, 18.4, z), (x2, 15.6, z), (x2 - s * .5, 15.6, z), (x1, 17.8, z)], (0, 0, o), O, tone='a', bevel=False)])
        for z in (-38, -16, 6, 28): c = (s * (HB + 3.4), 13.6, z); B.add(cyl((s * HB, 13.6, z), (s * (HB + 7), 13.6, z), 1.5, 1.5, 8, 'x', mat='iron', capA=None))
        for z, y, _ in ROAD: B.box((min(s * (HB - .2), s * (HB + 1.6)), y - 1.4, z - 1.4), (max(s * (HB - .2), s * (HB + 1.6)), y + 1.4, z + 6), 'iron')
        for x0, x1, y, h, q in ((s * BW, s * 27.6, 25.4, 1, 2), (s * 28.9, s * 31.4, 8.4, 1, 0)):                            # ступень на борту и подножка под полкой
            B.box((min(x0, x1), y, -55 - q), (max(x0, x1), y + h, -49 + q), 'iron', dict(u=lambda p: grille(p)))
        for z in (-54.6, -49.8): B.box((min(s * 29.4, s * 30.2), 9.4, z), (max(s * 29.4, s * 30.2), 15.8, z + .7), 'iron', hide='u')
        a, b = sorted((s * 22.6, s * 23.4)); [B.box((a, YD, z), (b, YD + 2.4, z + .8), 'iron', hide='d') for z in (-55.6, -49.2)]; B.box((a, YD + 2.4, -55.6), (b, YD + 3.2, -48.4), 'iron')      # поручень на палубе
    B.put(m, 'fenders', (0, 18, 0))

def lockers(m):
    """Бортовые дверцы: плита на петлях у наружного края, под ней тёмная ниша."""
    for s, n in ((-1, 'l'), (1, 'r')):
        for i, (z0, z1) in enumerate(((-25.4, -10.4), (-9.6, 5.4))):
            hz = z0 if i == 0 else z1; X = s * BW; a = s * (BW + .7); y0, y1 = 20.2, 33.6; B = Bag()
            with m.group(f'locker_{n}{i}', (X, 27, hz)):
                F = sheet(rect(z0, y0, z1, y1), side(a), (s, 0, 0), nests=[(z0 + 2.4, y0 + 2.6, z1 - 2.4, y1 - 2.6)], bolts=[(z0 + 1.6, y0 + 1.6), (z1 - 1.6, y0 + 1.6), (z0 + 1.6, y1 - 1.6), (z1 - 1.6, y1 - 1.6)]) + sheet(rect(z0, y0, z1, y1), side(s * (BW + .1)), (-s, 0, 0), mat='rubber') + band([(a, y, z) for z, y in rect(z0, y0, z1, y1)], [(s * (BW + .1), y, z) for z, y in rect(z0, y0, z1, y1)], O)
                B.add(F); q = 'we'[s < 0]; x0, x1 = sorted((a, s * (BW + 1.2)))
                for y in (22, 30): box(B, (x0, y, hz - .5), (x1, y + 1.8, hz + .5), 'iron', hide=q)
                k = z1 - 2 if i == 0 else z0 + .8; box(B, (x0, 26, k), (x1, 27.6, k + 1.2), 'iron', hide=q); B.put(m, f'locker_{n}{i}', (X, 27, hz))
def running(m):
    T = Track(TXC, front=IDLER, rear=SPROCKET, road=ROAD, width=TW, link=5)
    for s, n in ((-1, 'L'), (1, 'R')):
        with m.group('wheels' + n, (s * TXC, 7, 0)):
            for i, (z, y, r) in enumerate([T.front] + sorted(ROAD) + [T.rear]):
                with m.group(f'wheel{n}{i}', (s * TXC, y, z)): disc_wheel(m, 'wheel', (s * TXC, y, z), r, s, w=7, rim='iron' if i == 8 else 'tyre')
        with m.group('track' + n, (s * TXC, 12, 0)): T.ribbon(m, 'track' + n, s)
    T.link(m); return T
