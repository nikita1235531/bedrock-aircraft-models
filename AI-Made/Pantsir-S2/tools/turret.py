"""Башня: корпус, РЛС сопровождения, оптика, обзорная РЛС, пушки 2А38М и двенадцать ракет."""
from geo import *
SX = (-1, 1)
def turret(m):
    with m.group('turret', TP):
        B = Bag(); U = lambda Q, y: [(a, y, b) for a, b in Q]; Q = oct8(13, (0, TP[2]))                       # венец: гладкий восьмигранник в цвет брони
        B.add(loft(U(Q, B1 + .6), U(Q, 44.6), side=dict(mat=O, deco=lambda p: (p.fill('b'), p.rect(0, 0, p.w, 1, 'h1'), p.rect(0, p.h - 1, p.w, 1, 's1')), bevel=False), capB=dict(mat=O, deco=lambda p: (p.fill('a'), p.edge())))); B.put(m, 'turret_ring', TP)
        F = []; Z0, Z1, W, T, Y0, Y1, Y2 = 8, 42, 10, 7.4, 44.6, 56.6, 60                                     # корпус: борт, скос, крыша
        for s in SX:
            F += sheet([(Z0, Y0), (Z1, Y0), (Z1, Y1), (Z0, Y1)], side(s * W), (s, 0, 0), seams=[('z', 26)], bolts=[(11, 47), (39, 47), (39, 54), (11, 54)], nests=[(28.4, 47, 37, 54)])
            F += [f([(s * W, Y1, Z0), (s * W, Y1, Z1), (s * T, Y2, Z1), (s * T, Y2, Z0)], (s, 1, 0), O, rail('h1', 'a', 'a', 's1'), bevel=False, along=((s * W, Y1, Z0), (s * W, Y1, Z1)))]
        F += sheet(rect(-T, Z0, T, Z1), flat(Y2), (0, 1, 0), seams=[('z', 23.4)], bolts=[(-6, 9.6), (6, 9.6), (-6, 40), (6, 40)], nests=[(-6, 26, -.6, 38), (.6, 26, 6, 38)])
        F += sheet([(-W, Y0), (W, Y0), (W, Y1), (T, Y2), (-T, Y2), (-W, Y1)], wall(Z1), (0, 0, 1), seams=[('x', 0)], bolts=[(-8, 47), (8, 47)], nests=[(-7.6, 49, -1.6, 57), (1.6, 49, 7.6, 57)]) + sheet([(-W, Y0), (W, Y0), (W, Y1), (T, Y2), (-T, Y2), (-W, Y1)], wall(Z0), (0, 0, -1), tone='s1')
        F += sheet(rect(-W, Z0, W, Z1), flat(Y0), (0, -1, 0), tone='s1', H=[oct8(9.4, (0, TP[2]))], seams=[('x', 0)])
        m.mesh('turret_shell', F, origin=TP)
        tracker(m); optic(m); radar(m)
        B = Bag()                                                                                            # вилка и приводы за башней, мачта под РЛС, антенны
        for s in SX:
            A = [(42, 48), (52, 48), (59, 47), (61, 48.4), (61, 55), (54, 59.4), (42, 59.4)]
            for q, g in ((s * 6.6, s), (s * 5, -s)): B.add(sheet(A, side(q), (g, 0, 0), bolts=[(45, 50), (52, 53), (58, 50)], tone='a' if g == s else 'b'))
            B.add(band([(s * 6.6, y, z) for z, y in A], [(s * 5, y, z) for z, y in A], O))
            box(B, (s * 6 - .9, Y2, 30.4), (s * 6 + .9, Y2 + 1.6, 32.2), 'iron', hide='d'); c = (s * 6, Y2 + 1.6, 31.3); q = 'whip_' + ('l' if s < 0 else 'r')      # штырь в своей кости: качается вместе с машиной
            with m.group(q, c): w = Bag(); box(w, (s * 6 - .3, Y2 + 1.6, 31), (s * 6 + .3, 91, 31.6), 'iron', dict.fromkeys('nsew', lambda p: p.rect(0, p.h // 2, p.w, 2, 'h1')), hide='d'); w.put(m, q, c)
        box(B, (-5, 50, 50), (5, 52.4, 53), 'iron', hide='ew'); box(B, (-5, 46.4, 42), (5, 56, 48.4), O, dict(s=lambda p: grille(p), u=lambda p: corners(p, 1)), hide='n'); B.put(m, 'turret_rear', TP)
        for s, n in ((-1, 'l'), (1, 'r')): weapons(m, s, n)

def tracker(m):
    """РЛС сопровождения: гранёный короб на лбу башни и наклонный жёлтый обтекатель."""
    with m.group('fire_radar', (0, 52, 8)):
        c, a = U3((0, 53.8, -8.4)), math.radians(20); N = U3((0, math.sin(a), -math.cos(a))); V = U3((0, math.cos(a), math.sin(a))); F = []
        P = lambda r, d: [tuple(c + N * d + U3((1, 0, 0)) * x * r + V * y * r) for x, y in oct8(1)]
        R0 = [(-9.4, 45.2, 8), (9.4, 45.2, 8), (9.4, 58.6, 8), (-9.4, 58.6, 8)]; k = 8.6; R1 = [tuple(c + V * b * k + U3((1, 0, 0)) * x * k) for x, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
        art = lambda p: (p.fill('a'), p.edge())
        for i in range(4):
            j = (i + 1) % 4; q = [R0[i], R0[j], R1[j], R1[i]]; o = np.mean(q, 0) - U3((0, 52, 0))
            for t in ([q[0], q[1], q[2]], [q[0], q[2], q[3]]) if i in (1, 3) and abs(np.linalg.det(np.array([U3(q[1]) - q[0], U3(q[2]) - q[0], U3(q[3]) - q[0]]))) > .5 else [q]: F.append(f(t, (o[0], o[1] if i in (0, 2) else 0, 0), O, (lambda p: (p.fill('a'), p.edge(), grille_top(p))) if i == 2 else art, bevel=False))
        F.append(f(R1, tuple(N), O, lambda p: (p.fill('b'), p.edge(), corners(p, 1)), bevel=False))
        T = lambda i: ('h1', 'h1', 'a', 's1', 's2', 's1', 'a', 'h1')[(i + 4) % 8]
        F += loft(P(7.6, 0), P(7.6, 1.2), side=lambda i: dict(mat=O, tone='s1', bevel=False)) + loft(P(7.6, 1.2), P(7, 1.8), side=lambda i: dict(mat='dome', bevel=False, tone='s1'))
        F.append(f(P(7, 1.8), tuple(N), 'dome', lambda p: dome(p), bevel=False)); m.mesh('fire_radar', F, origin=(0, 52, 8))
        B = Bag(); q = c + V * 7.2 + U3((7.4, 0, 0)); B.add(tile(q - U3((1.4, 0, 0)) - V * 1.4, (1, 0, 0), tuple(V), tuple(N), 2.6, 2.6, 1.2, 'dome', dome)); B.put(m, 'fire_radar_small', tuple(q))
def grille_top(p):
    if p.w > 10 and p.h > 8: [p.rect(4, y, p.w - 8, 1, 'd' if (y % 2) else 'h1') for y in range(3, p.h - 3)]
def dome(p):
    """Обтекатель поясами: светлый верх, тёмный низ, без колец."""
    n = p.h; [p.rect(0, y, p.w, 1, ('h1', 'h2', 'a', 'a', 'a', 'b', 's1')[min(6, y * 7 // n)]) for y in range(n)]
def optic(m):
    """Оптико-электронная станция: барабан и две головы на вилке."""
    x, y, z = OP
    with m.group('optic', OP):
        B = Bag(); U = lambda r, h: [(a, h, b) for a, b in oct8(r, (x, z))]
        B.add(loft(U(4, y + .05), U(4, y + 1.6), side=lambda i: dict(mat=O, deco=lambda p: (p.fill('b'), p.rect(0, 0, p.w, 1, 'h1')), bevel=False), capB=dict(mat=O, deco=lambda p: (p.fill('a'), p.edge())))); box(B, (-1.4, y + 1.6, z - 1.6), (1.4, y + 6.4, z + 2), O, dict(u=lambda p: p.edge()), hide='d'); B.put(m, 'optic_base', OP)
        with m.group('optic_head', (0, y + 4.4, z)):
            B = Bag()
            for s, w in ((-1, 3.8), (1, 3)):
                a, b = sorted((s * 1.5, s * (1.5 + w))); box(B, (a, y + 2, z - 3), (b, y + 6.8, z + 3.4), O, dict(s=lambda p: corners(p, 1), u=lambda p: seam(p, y=p.h // 2))); box(B, (a + .5, y + 2.8, z - 3.3), (b - .5, y + 5.8, z - 3), 'glass', dict(n=pane), hide='s'); box(B, (a, y + 6.8, z - 4), (b, y + 7.2, z + 1), O)
            B.put(m, 'optic_head', (0, y + 4.4, z))
def radar(m):
    """Обзорная РЛС: мачта, наклонная антенна с двух сторон, полоса опознавания. radar крутится, radar_fold складывается назад."""
    x, y, z = RP
    with m.group('radar', RP):
        B = Bag(); B.add(column((0, z), 3, y - .05 + 1, y + 6, O)); box(B, (-4, y - 3, z - 3.4), (4, y + .1, z + 4), O, dict(s=lambda p: corners(p, 1))); box(B, (-6, y + 4.4, z - 1.6), (6, y + 6.6, z + 1.6), 'iron', {k: (lambda p: [p.px(i, 1, 'd') for i in range(1, p.w, 3)]) for k in 'ns'}); B.put(m, 'radar_mast', RP); H = (0, y + 6.7, z + 3.7)
        with m.group('radar_fold', H):
            r = dict(rot=(14, 0, 0), o=H); L, D0, D1 = 13.4, z - 3.6, z + 3.4; b, t = y + 6.8, y + 21.4; B = Bag()
            face = lambda p: (p.fill('a'), p.edge(), corners(p, 2), seam(p, y=p.h - 4))
            def back(p):
                p.fill('b'); p.edge(); [p.panel(i, 2, 4, p.h - 4, sunk=True) for i in (3, 9, p.w - 13, p.w - 7)]; p.rect(p.w // 2 - 1, 1, 2, p.h - 2, 's2'); p.rect(p.w // 2 - 2, 1, 1, p.h - 2, 'h1')
            B.box((-L, b, D0), (L, t, D1), O, dict(n=face, s=back, u=lambda p: corners(p, 1)), **r)
            for s in SX: B.box((s * 9 - 1, b - .6, D1), (s * 9 + 1, t - 1, D1 + 1.6), O, hide='n', **r)
            B.box((-L + 1.4, b - 1, D1 - .8), (L - 1.4, b, D1 + .8), 'iron', **r); B.put(m, 'radar_panel', H); B = Bag()
            B.box((-12, t + 1, D1 - 1.2), (12, t + 5.6, D1 + .4), O, dict(n=lambda p: (p.fill('a'), p.edge(), [seam(p, x=i) for i in (6, 11, 16)]), s=lambda p: corners(p, 1)), **r)
            for s in SX: B.box((s * 8 - .4, t, D1 - .8), (s * 8 + .4, t + 1, D1), 'iron', hide='ud', **r)
            B.put(m, 'iff_strip', H)
def weapons(m, s, n):
    """Блок с одного борта: пушка и шесть труб качаются вместе вокруг EP."""
    x0, x1 = sorted((s * 10, s * 16)); box_ = lambda B, a, b, *k, **q: box(B, (min(s * a[0], s * b[0]), a[1], a[2]), (max(s * a[0], s * b[0]), b[1], b[2]), *k, **q); IN, OUT = ('w', 'e') if s > 0 else ('e', 'w')
    with m.group('barrel_' + n, (s * 10, EP[1], EP[2])):
        B = Bag(); box_(B, (10.2, 50.4, 14), (11.4, 56.2, 40), O, hide=IN); box_(B, (11.4, 50.8, 6), (15.2, 56, 30), O, {OUT: lambda p: (seam(p, x=p.w // 3), seam(p, x=2 * p.w // 3)), 'u': lambda p: (corners(p, 1), seam(p, y=p.h // 2)), 'n': lambda p: p.fill('s1')}); box_(B, (12, 48.4, 12), (14.6, 50.8, 24), 'iron', hide='u'); B.put(m, 'gun_body', EP)
        for i, x in enumerate((12.3, 14.3)):
            c = (s * x, GY, 6); B = Bag(); jacket(B, c, 0, 5, .9, collar=0, holes=False, mats=(O,)); B.put(m, f'gun_jacket{i}', c)
            with m.group(f'gun_tube_{n}{i}', c): B = Bag(); barrel(B, c, 5, 21, .5, root=(4, .7), tip=(3, .8)); B.put(m, f'gun_barrel{i}', c)
        B = Bag(); cx = (TX[0] + TX[1]) / 2                                                                  # короба-ложементы и бронелист снаружи
        for z in (12, 34): box_(B, (15.2, 47.2, z), (24, 60.4, z + 3), O, {k: (lambda p: corners(p, 1)) for k in 'ns'})
        box_(B, (24, 47.4, 9), (24.8, 56, 38), O, {OUT: lambda p: (nest(p, 3, 2, p.w - 6, p.h - 4), corners(p, 1))}, hide=IN); box_(B, (17, 50.4, 43.2), (22.6, 58.4, 49), O, dict(s=lambda p: (nest(p, 1, 1, p.w - 2, p.h - 2), p.px(p.w // 2, p.h // 2, 'd')), u=lambda p: corners(p, 1))); box_(B, (12.4, 51, 36), (17, 54, 46), 'iron'); B.put(m, 'cradle', EP)
        k = 0
        for y in TY:
            for x in TX:
                k += 1; c = (s * x, y, TZ1)
                with m.group(f'missile_{n}{k}', c):
                    B = Bag(); r = TR; T = dict(u=rail('h1', 'h2', 'a'), d=rail('b', 's1', 'd'), e=rail('h1', 'a', 'a', 's1'), w=rail('h1', 'a', 'a', 's1'))
                    bands = lambda t: (lambda p: (t(p), [tone_at(p, line_at(where(p)[2], z_), q) for z_, q in ((-5, 's1'), (-6, 'h1'), (25, 's1'))]))
                    box(B, (s * x - r, y - r, TZ0), (s * x + r, y + r, TZ1), O, {q: bands(t) for q, t in T.items()} | dict(n=lambda p: (p.fill('a'), p.edge(), p.rect(1, 1, p.w - 2, p.h - 2, 'b'), p.px(1, 1, 'h1')), s=lambda p: (p.fill('s1'), p.edge(), p.px(1, 2, 'd'), p.px(2, 1, 'd'))), bevel=False)
                    B.put(m, f'missile_{n}{k}', c)
