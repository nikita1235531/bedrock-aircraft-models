"""Кабина КамАЗа, отсек расчёта, решётчатый корпус и корма."""
from geo import *
SX = (-1, 1)
DOOR = [(zw(25.5) + 3.6, 25.5), (-60, 25.5), (-60, 45.6), (zw(45.6) + 1.2, 45.6), (zw(C1) + 3.6, C1)]       # проём двери, (z, y)
GLS = ([(-15.6, 37.2), (-.6, 37.2), (-.6, 45.4), (-15.6, 45.4)], [(.6, 37.2), (15.6, 37.2), (15.6, 45.4), (.6, 45.4)])           # лобовые стёкла, (x, y)
WIN = [(zw(37) + 4.6, 37), (-61.4, 37), (-61.4, 44.4), (zw(44.4) + 2.6, 44.4)]                              # окно в двери

WN = (0, .527, -.85)                                                                                        # нормаль лобового стекла
def cab(m):
    with m.group('cab', (0, 24, -60)):
        F = []; w = CX; ARCH = [(-66.5, C0), (-48.5, C0), (-48.5, 22.5), (-52, 24.2), (-63, 24.2)]
        SIDE = [(ZF, C0), (-67, C0), (-64.4, 24.6), (ZB, 24.6), (ZB, C2 - 1.5), (zw(C2 - 1.5), C2 - 1.5), (ZF, C1)]
        lo = [(ZF, C0), (-67, C0), (-65.2, 24), (ZF, 24)]; up = [(ZF, 24), (ZB, 24), (ZB, C2 - 1.5), (zw(C2 - 1.5), C2 - 1.5), (ZF, C1)]
        for s in SX:
            F += sheet(lo, side(s * w), (s, 0, 0), k=.95) + sheet(up, side(s * w), (s, 0, 0), H=[DOOR], seams=[('z', -57.5)], bolts=[(-50, 27), (-50, 44), (-55, 27)])
            F += tunnel([(s * w, y, z) for z, y in DOOR], [(s * (w - 1.4), y, z) for z, y in DOOR], 'rubber', ('s1', 'a', 'b'))
        F += sheet([(-w, C0), (w, C0), (w, C1), (-w, C1)], wall(ZF), (0, 0, -1), H=[[(-11, 22.6), (11, 22.6), (11, 26.8), (-11, 26.8)]], seams=[('y', 28.5)], bolts=[(-16, 34), (16, 34), (-16, 30), (16, 30)], nests=[(-9, 30.4, 9, 34.6)])
        ws = lambda x, y: (x, y, zw(y)); 
        F += sheet([(-w, C1), (w, C1), (w, C2 - 1.5), (-w, C2 - 1.5)], ws, (0, .4, -1), H=GLS)
        for h in GLS: F += glaze([ws(*q) for q in h], WN, d=.35, t=.9, w=.3, imat='rubber')
        y, z0 = C2 - 1.5, zw(C2 - 1.5); r = 2.2                                                              # крыша со скруглением в одну фаску
        F += sheet([(-w + r, z0 + 1.6), (w - r, z0 + 1.6), (w - r, ZB), (-w + r, ZB)], flat(C2), (0, 1, 0), H=[oct8(4.7, (0, -59.5))], seams=[('z', -52)], nests=[(-14, -63.6, -8, -55), (8, -63.6, 14, -55)], bolts=[(-13, -66), (13, -66), (-13, -50), (13, -50)])
        F += [f([(-w, y, z0), (w, y, z0), (w - r, C2, z0 + 1.6), (-w + r, C2, z0 + 1.6)], (0, 1, -1), O, rail('h1', 'a'), bevel=False)]
        for s in SX: F += [f([(s * w, y, z0), (s * w, y, ZB), (s * (w - r), C2, ZB), (s * (w - r), C2, z0 + 1.6)], (s, 1, 0), O, rail('h1', 'a'), bevel=False, along=((s * w, y, z0), (s * w, y, ZB)))]
        F += sheet([(-w, 24), (w, 24), (w, y), (w - r, C2), (-w + r, C2), (-w, y)], wall(ZB), (0, 0, 1), seams=[('x', -8), ('x', 8)], bolts=[(-15, 27), (15, 27), (-15, 43), (15, 43)])
        F += sheet([(-w, ZF), (w, ZF), (w, -67), (-w, -67)], flat(C0), (0, -1, 0), tone='s1') + sheet([(-w, C0 + 2.5), (w, C0 + 2.5), (w, C0), (-w, C0)], lambda x, yy: (x, yy, -65.2 - (24 - yy) * .72), (0, -.5, 1), tone='s1') + sheet([(-w, -65.2), (w, -65.2), (w, ZB), (-w, ZB)], flat(24), (0, -1, 0), tone='s2', seams=[('x', -9), ('x', 9)])
        m.mesh('cab', F, origin=(0, 24, -60))
        B = Bag()                                                                                            # решётка: четыре ламели в проёме, за ними чёрное
        B.add(tunnel([(x, y_, ZF) for x, y_ in rect(-11, 22.6, 11, 26.8)], [(x, y_, ZF + 1.6) for x, y_ in rect(-11, 22.6, 11, 26.8)], O, ('s1', 'h1', 'b'))); B.add([f([(x, y_, ZF + 1.6) for x, y_ in rect(-11, 22.6, 11, 26.8)], (0, 0, -1), 'grate', tone='d', bevel=False)])
        for i in range(3): box(B, (-11, 23.2 + i * 1.3, ZF + .3), (11, 23.8 + i * 1.3, ZF + 1.2), O, dict(n=lambda p: p.fill('a'), u=lambda p: p.fill('h1'), d=lambda p: p.fill('s2')), hide='ews', bevel=False)
        for x in (-3.8, 3.8): box(B, (x - .4, 22.6, ZF + .1), (x + .4, 26.8, ZF + 1.3), O, hide='uds')
        for s in SX:
            box(B, (s * 14.4 - 2.4, 22.2, ZF - .6), (s * 14.4 + 2.4, 27, ZF), O, dict(n=lambda p: nest(p, 0, 0, p.w, p.h)), hide='s'); box(B, (s * 14.4 - 1.9, 22.7, ZF - .9), (s * 14.4 + 1.9, 26.5, ZF - .6), 'glass', dict(n=pane), hide='s')
        for x0, x1, yy in ((-13, -3, 36.6), (2, 12, 36.6)): B.tube([(x0, yy, zw(yy) - .7), (x1, yy + 2.6, zw(yy + 2.6) - .7)], .5, 'iron', WN)      # дворники
        lx = -14.5; box(B, (lx - .4, C2, -68.6), (lx + .4, C2 + 1.2, -67.8), 'iron', hide='du'); box(B, (lx - 1.6, C2 + 1.2, -70), (lx + 1.6, C2 + 4.4, -67.2), O); box(B, (lx - 1.2, C2 + 1.6, -70.3), (lx + 1.2, C2 + 4, -70), 'glass', dict(n=pane), hide='s')      # фара-искатель
        for s in SX: box(B, (s * w + (0 if s > 0 else -.5), 28, -56.4), (s * w + (.5 if s > 0 else 0), 30, -54.4), 'amber', {'ew'[s < 0]: lambda p: lens(p, 'turn')}, hide='we'[s < 0])
        B.put(m, 'cab_detail', (0, 24, -77)); smooth_hatch(m, 'cab_hatch', (0, -59.5), C2, r=5.2, h=1.2)
        B = Bag()                                                                                            # бампер и подножки: лоб, скулы, ступень
        for s in SX:
            box(B, (min(s * 13, s * 18.4), 12.7, -72.4), (max(s * 13, s * 18.4), 15.4, -67.4), O, dict(u=lambda p: grille(p)), hide=''); box(B, (min(s * 14, s * 18), 15.4, -69), (max(s * 14, s * 18), C0, -67.8), O, hide='ud')
        for s in SX:                                                                                         # нижняя подножка на стойках и поручни у двери водителя
            box(B, (min(s * 14, s * 19), 6.6, -72.2), (max(s * 14, s * 19), 7.6, -67.6), 'iron', dict(u=lambda p: grille(p))); [box(B, (min(s * 15, s * 16), 7.6, z), (max(s * 15, s * 16), 12.7, z + .8), 'iron', hide='ud') for z in (-72, -68.6)]
            a, b = sorted((s * (CX + .9), s * (CX + 1.7))); box(B, (a, 28, -58.6), (b, 44, -57.8), 'iron'); [box(B, (min(s * CX, s * (CX + .9)), y, -58.6), (max(s * CX, s * (CX + .9)), y + .8, -57.8), 'iron', hide='ew') for y in (28.6, 42.6)]
        A = [(-18.6, 12.4, -72.5), (-16.4, 12.4, -78.4), (16.4, 12.4, -78.4), (18.6, 12.4, -72.5)]; C = [(x, 20.6, z) for x, _, z in A]
        def bump(p): p.fill('a'); p.rect(0, 0, p.w, 1, 'h1'); p.rect(0, p.h // 2, p.w, 1, 's1'); p.rect(0, p.h // 2 + 1, p.w, 1, 'h1'); p.rect(0, p.h - 1, p.w, 1, 's1')
        B.add(loft(A, C, side=lambda i: dict(mat=O, deco=bump, bevel=False), capA=dict(mat=O, tone='s2', bevel=False), capB=dict(mat=O, deco=lambda p: (p.fill('h1'), p.rect(0, p.h - 2, p.w, 2, 'a')), bevel=False)))
        for s in SX:
            box(B, (s * 12.8 - 1.5, 17, -78.8), (s * 12.8 + 1.5, 19.4, -78.4), 'amber', dict(n=lambda p: lens(p, 'turn')), hide='s'); box(B, (s * 12.6 - 1.5, 13.2, -78.8), (s * 12.6 + 1.5, 15.2, -78.4), 'glass', dict(n=pane), hide='s'); box(B, (s * 8 - .6, 10.6, -79.2), (s * 8 + .6, 12.4, -77.4), 'iron', hide='u')
        box(B, (-7, 13, -78.7), (7, 15, -78.4), 'grate', dict(n=grille), hide='s'); B.put(m, 'bumper', (0, 14, -78))
        for s, n in ((-1, 'l'), (1, 'r')): door(m, s, n)
        B = Bag()                                                                                            # крыло над колесом
        for s in SX:
            Q = [(-68.6, 21), (-64.8, 25.2), (-49.4, 25.2), (-46.4, 22)]
            I = [(-68.2, 20), (-64.4, 24.3), (-49.8, 24.3), (-47, 21.4)]; x0, x1 = s * 17, s * 20
            for i in range(3):
                (a, b), (c, e), (g, h), (j, k_) = Q[i], Q[i + 1], I[i], I[i + 1]; art = lambda p: (p.fill('a'), p.edge())
                B.add([f([(x0, b, a), (x1, b, a), (x1, e, c), (x0, e, c)], (0, 1, 0), O, art, bevel=False), f([(x0, h, g), (x1, h, g), (x1, k_, j), (x0, k_, j)], (0, -1, 0), O, tone='s2', bevel=False),
                       f([(x1, b, a), (x1, e, c), (x1, k_, j), (x1, h, g)], (s, 0, 0), O, rail('h1'), bevel=False), f([(x0, b, a), (x0, e, c), (x0, k_, j), (x0, h, g)], (-s, 0, 0), O, tone='s1', bevel=False)])
            for (z_, y_), (z2, y2), o in ((Q[0], I[0], -1), (Q[3], I[3], 1)): B.add([f([(x0, y_, z_), (x1, y_, z_), (x1, y2, z2), (x0, y2, z2)], (0, -.5, o), O, tone='s1', bevel=False)])
        B.put(m, 'fender', (0, 24, -57))

def door(m, s, n):
    """Дверь: плита, стекло, ручка, зеркало и карта в одной кости, петли у передней кромки."""
    X = CX + .3; T = 1.2; hz = DOOR[0][0]; P = [(z, y) for z, y in grow(DOOR, .15)]
    with m.group('door_' + n, (s * CX, 34, hz)):
        F = sheet(P, side(s * X), (s, 0, 0), H=[WIN], seams=[('y', 35)], nests=[(-70, 27.4, -61.6, 33)]) + sheet(P, side(s * (X - T)), (-s, 0, 0), H=[WIN], mat='rubber', nests=[(-70, 27, -62, 33.6)])
        F += band([(s * X, y, z) for z, y in P], [(s * (X - T), y, z) for z, y in P], O) + glaze([(s * X, y, z) for z, y in WIN], (s, 0, 0), d=.3, t=T, w=.3, imat='rubber', glint=0)
        B = Bag().add(F); a, b = sorted((s * X, s * (X + .5))); box(B, (a, 33.4, -63.4), (b, 34.2, -61), 'iron', hide='we'[s < 0])
        for y in (28.5, 40.5): box(B, (a, y, hz - .2), (b, y + 2, hz + .7), O, hide='we'[s < 0])
        x0, x1 = sorted((s * (X + 2.6), s * (X + 5.2)))
        B.tube([(s * X, 36, -72.6), (s * (X + 3.9), 36, -72.6), (s * (X + 3.9), 45.4, -72.6), (s * X, 45.4, -72.6)], .6, 'iron', (0, 0, 1))
        box(B, (x0, 37.4, -74.2), (x1, 44.4, -72.8), 'tyre', dict(s=lambda p: p.glass(0, 0, p.w, p.h))); B.put(m, 'door_' + n, (s * CX, 34, hz))

def body(m):
    """Отсек расчёта с дверью, решётчатый короб, корма с лестницами."""
    F = []; X = BX
    PR = [(S0, B0), (S2, B0), (S2, B1), (S1, BR), (S0, BR)]
    HD = rect(-29.6, 26.6, -19.4, 45)                                                                        # дверь расчёта
    for s in SX:
        F += sheet(PR, side(s * X), (s, 0, 0), H=[HD], bolts=[(-31.4, 27), (-31.4, 45)], nests=[(-16.6, 34, -8, 41)] if s > 0 else [(-16.6, 28, -8, 32)])
        F += tunnel([(s * X, y, z) for z, y in HD], [(s * (X - 1.4), y, z) for z, y in HD], 'rubber', ('s1', 'a', 'b'))
        GR = [rect(S2 + 1.4, 26.4, 19.6, 40.6), rect(22, 26.4, H1 - 1.2, 40.6)]
        F += sheet(rect(S2, B0, H1, B1), side(s * X), (s, 0, 0), H=GR)
        for z0, y0, z1, y1 in ((S2 + 1.4, 26.4, 19.6, 40.6), (22, 26.4, H1 - 1.2, 40.6)):
            R = rect(z0, y0, z1, y1); F += tunnel([(s * X, y, z) for z, y in R], [(s * (X - 2), y, z) for z, y in R], O, ('s2', 'h1', 'b')) + [f([(s * (X - 2), y, z) for z, y in R], (s, 0, 0), 'grate', grille, bevel=False)]
        F += sheet(rect(H1, B0, H2, B1 + 1), side(s * X), (s, 0, 0), H=[], bolts=[(H1 + 2, 27), (H2 - 3, 27)], art=lambda p: louvre(p))
    F += sheet(rect(-X, B0, X, BR), wall(S0), (0, 0, -1), seams=[('x', 0)], bolts=[(-17, 28), (17, 28), (-17, 44), (17, 44)], nests=[(5, 28, 15, 43)])
    F += sheet(rect(-X, S0, X, S1), flat(BR), (0, 1, 0), seams=[('z', -26)], bolts=[(-17, -30), (17, -30), (-17, -21), (17, -21), (0, -30), (0, -21)], nests=[(-14, -24.6, -4, -19.4), (4, -24.6, 14, -19.4)])
    F += [f([(-X, BR, S1), (X, BR, S1), (X, B1, S2), (-X, B1, S2)], (0, 1, .4), O, lambda p: (p.edge(), seam(p, x=p.w // 2)), bevel=True)]
    ring_ = [(x, z) for x, z in oct8(13.4, (0, TP[2]))]
    F += sheet(rect(-X, S2, X, H1), flat(B1), (0, 1, 0), H=[ring_], seams=[('z', 4), ('z', 43)], bolts=[(sx * 17.6, z) for sx in SX for z in (-3, 8, 20, 33, 45)], nests=[(-18, 36, -13.6, 42), (13.6, 36, 18, 42)])
    F += sheet(rect(-X, H1, X, H2), flat(B1 + 1), (0, 1, 0), seams=[('x', 0), ('z', 59)], bolts=[(sx * a, z) for sx in SX for a in (17, 3) for z in (51, 56, 62, 67)], nests=[(-15, 60.8, -6, 67), (6, 60.8, 15, 67)])
    F += [f([(-X, B1 + 1, H1), (X, B1 + 1, H1), (X, B1, H1), (-X, B1, H1)], (0, 0, -1), O, rail('h1'), bevel=False)]
    F += sheet(rect(-X, B0, X, B1 + 1), wall(H2), (0, 0, 1), seams=[('x', -5), ('x', 5)], nests=[(-3.6, 28, 3.6, 40)], bolts=[(-18, 27), (18, 27), (-18, 41), (18, 41)])
    F += sheet(rect(-X, S0, X, H2), flat(B0), (0, -1, 0), tone='s1', seams=[('z', -6), ('z', 20), ('z', 48), ('x', -9), ('x', 9)])
    m.mesh('body', F, origin=(0, 25, 20))
    B = Bag(); P = oct8(15, (0, TP[2])); U = lambda Q, y: [(a, y, b) for a, b in Q]                            # неподвижный фланец погона с болтами
    B.add(loft(U(P, B1), U(P, B1 + .6), side=dict(mat=O, tone='s1', bevel=False), capB=dict(mat=O, deco=lambda p: (p.fill('a'), p.edge(), [p.px(p.w // 2 + round(14 * math.cos(math.pi * (i + .5) / 8)), p.h // 2 + round(14 * math.sin(math.pi * (i + .5) / 8)), 'd') for i in range(16)])))); B.put(m, 'race', TP)
    B = Bag()                                                                                                # козырёк над запаской, стойки, радиатор
    box(B, (-X + .4, BR - .2, -46.6), (X - .4, BR + .8, S0), O, dict(u=lambda p: (seam(p, x=p.w // 2), corners(p, 2), nest(p, 6, 3, 9, p.h - 6), nest(p, p.w - 15, 3, 9, p.h - 6)), d=lambda p: p.fill('s2')))
    for s in SX: B.tube([(s * 18.4, 40, S0), (s * 18.4, BR - .2, -44)], .9, O, (1, 0, 0))
    box(B, (-19, 25.4, -45), (-9, 44, -34.4), O, dict(w=lambda p: louvre(p, 1), n=lambda p: nest(p, 1, 1, p.w - 2, p.h - 2), u=lambda p: corners(p, 1)))
    B.put(m, 'behind_cab', (0, 40, -40))
    for s, n in ((-1, 'l'), (1, 'r')):                                                                       # двери расчёта, петли сзади у борта
        hz = HD[1][0]
        with m.group('crew_door_' + n, (s * X, 36, hz)):
            G = grow(HD, .2); a = s * (X + .5); F = sheet(G, side(a), (s, 0, 0), nests=[(-28, 29, -21, 42.6)], bolts=[]) + sheet(G, side(s * (X - .9)), (-s, 0, 0), mat='rubber', nests=[(-28, 29, -21, 42)]) + band([(a, y, z) for z, y in G], [(s * (X - .9), y, z) for z, y in G], O); B = Bag().add(F)
            x0, x1 = sorted((a, s * (X + 1.1))); q = 'we'[s < 0]
            for y in (29.4, 40.6): box(B, (x0, y, hz - .6), (x1, y + 2, hz + .6), O, hide=q)
            for y in (30.5, 34.5, 38.5) if s < 0 else (): box(B, (min(a, s * (X + 1.6)), y, -28), (max(a, s * (X + 1.6)), y + .8, -22), 'iron', hide=q)
            box(B, (x0, 35, -28.6), (x1, 36, -26.4), 'iron', hide=q); B.put(m, 'crew_door_' + n, (s * X, 36, hz))
        c = (s * (X + 1.3), 25.6, -24.5)                                                                      # откидная лестница: в походном положении прижата к двери
        with m.group('steps_' + n, c):
            B = Bag(); a, b = sorted((s * (X + 1.1), s * (X + 1.9)))
            for z in (-28.6, -21.2): box(B, (a, 5.4, z), (b, 25.8, z + .8), 'iron')
            for y in (6, 11.4, 16.8, 22.2): x0, x1 = sorted((s * (X + .5), s * (X + 2.5))); box(B, (x0, y, -27.8), (x1, y + .8, -21.2), 'iron', dict(u=lambda p: grille(p)), hide='ns')
            B.put(m, 'steps_' + n, c)
        B = Bag(); a, b = sorted((s * (X + .8), s * (X + 1.6))); box(B, (a, 29, -31.6), (b, 45, -30.8), 'iron'); [box(B, (min(s * X, s * (X + .8)), y, -31.6), (max(s * X, s * (X + .8)), y + .8, -30.8), 'iron', hide='ew') for y in (29.6, 43.6)]; B.put(m, 'crew_rail_' + n, (s * X, 36, -17))
    B = Bag()                                                                                                # лестницы и поручни на корме
    for s in SX:
        for x in (8.5, 15.5):
            P = [(s * x, B1 + 5, H2 - 2), (s * x, B1 + 5, H2 + 1.4), (s * x, 24, H2 + 6.6)]; B.tube(P, .8, O, (1, 0, 0))
        for i in range(5): y = 26 + i * 4; z = H2 + 6.6 - (y - 24) / (B1 + 5 - 24) * 5.2; box(B, (s * 12 - 3.1, y, z - 1.2), (s * 12 + 3.1, y + .7, z + .4), O, hide='ew')
        for y in (29, 40): z = H2 + 6.6 - (y - 24) / (B1 + 5 - 24) * 5.2; [box(B, (s * x - .3, y, H2), (s * x + .3, y + .6, z), O, hide='ns') for x in (8.5, 15.5)]
    box(B, (-1.6, 33, H2), (1.6, 34, H2 + .8), 'iron', hide='n'); B.put(m, 'ladders', (0, 34, H2))
    B = Bag()                                                                                                # стойки решёток, петли и рамы
    for s in SX:
        a, b = sorted((s * (X - .2), s * (X + .8)))
        for z in (S2 + .2, 7, 20.3, 34, H1 - .7): box(B, (a, B0 + .4, z - .6), (b, B1 - .2, z + .6), O, hide='we'[s < 0])
        for y in (29.6, 33.2, 36.8): box(B, (s * (X - .9) - .35, y, S2 + 1.4), (s * (X - .9) + .35, y + .7, H1 - 1.2), O, hide='ns')
    B.put(m, 'side_frames', (0, 34, 20))
def louvre(p, vert=0):
    """Гофра: частые ровные рёбра во весь лист, рамка по краю."""
    a, b = 3, 3; ribs(p, a, b, p.w - 2 * a, p.h - 2 * b, vert=bool(vert), step=3)
