"""Башня: борта, блок из шестнадцати ракет под створками, РЛС наведения, обзорная РЛС."""
from geo import *
def turret(m):
    with m.group('turret', TP):
        B = Bag(); U = lambda Q, y: [(a, y, b) for a, b in Q]; Q = oct8(14, (0, TP[2]))
        B.add(loft(U(Q, YD + .05), U(Q, TB), side=dict(mat=O, deco=lambda p: (p.fill('b'), p.rect(0, 0, p.w, 1, 'h1')), bevel=False))); B.put(m, 'turret_ring', TP); F = []
        Z0, Z1, W, WT = -19, 38, 26, 18; Z2 = 33.6                                                         # борт, наклонный лист, крыша
        for s in SX:
            F += sheet(rect(Z0, TB, Z1, T1), side(s * W), (s, 0, 0), seams=[('z', 0), ('z', 19)], bolts=[(-16, 39), (-16, 44), (35, 39), (35, 44)], nests=[(4, 38.6, 15, 44.4)] if s > 0 else [(22, 38.6, 33, 44.4)])
            P = [(-16, T1), (Z2, T1), (Z2, T2), (-16, T2)]; F += sheet(P, lambda z, y, s=s: (s * (W - .8 - (y - T1) * (W - .8 - WT) / (T2 - T1)), y, z), (s, .9, 0), seams=[('z', -3), ('z', 9), ('z', 21)], bolts=[(-14, 48.4), (-1, 48.4), (11, 48.4), (23, 48.4), (31.6, 48.4)])
            F += [f([(s * (W - .8), T1, -16), (s * (W - .8), T1, Z2), (s * W, T1, Z2), (s * W, T1, -16)], (0, 1, 0), O, tone='h1', bevel=False), f([(s * W, T1, Z0), (s * W, T1, -16), (s * 13, T1, -16), (s * 13, T1, Z0)], (0, 1, 0), O, lambda p: (p.fill('a'), p.edge()), bevel=False), f([(s * W, T1, Z2), (s * W, T1, Z1), (s * 8, T1, Z1), (s * 8, T1, Z2)], (0, 1, 0), O, lambda p: (p.fill('a'), p.edge()), bevel=False)]
            for z, o in ((-16, -1), (Z2, 1)): F += sheet([(s * (W - .8), T1), (s * WT, T2), (s * 13.9 * (z < 0), T2), (s * 13.9 * (z < 0), T1)], wall(z), (0, 0, o), tone='b')
        for s in SX: F += sheet(rect(s * 13.9, -16, s * WT, CZ1 + .9), flat(T2), (0, 1, 0), bolts=[(s * 16, z) for z in (-13, -4, 5)])
        F += sheet(rect(-WT, CZ1 + .9, WT, Z2), flat(T2), (0, 1, 0), bolts=[(s * 16, z) for s in SX for z in (16, 24, 31)], nests=[(-12, 15.4, -1, 22.6), (1, 15.4, 12, 22.6)])
        F += sheet(rect(-W, TB, W, T1), wall(Z0), (0, 0, -1), seams=[('x', -20), ('x', 20)]) + sheet(rect(-W, TB, W, T1), wall(Z1), (0, 0, 1), seams=[('x', -10), ('x', 10)], bolts=[(-23, 39), (23, 39), (-23, 44), (23, 44)], nests=[(-8, 38, 8, 45), (-20, 38.4, -12.6, 44.6), (12.6, 38.4, 20, 44.6)])
        F += sheet(rect(-W, Z0, W, Z1), flat(TB), (0, -1, 0), tone='s1', H=[oct8(12, (0, TP[2]))], seams=[('x', 0)]); m.mesh('turret_shell', F, origin=TP)
        cells(m); fire_radar(m); radar(m); B = Bag()
        for s in SX:                                                                                         # щёки, на которых качается РЛС наведения
            A = [(-32, 37.4), (Z0, 37.4), (Z0, 52), (-25, 53), (-32, 47)]; x0, x1 = sorted((s * 15.4, s * 18.4))
            for q, g in ((x0, -1), (x1, 1)): B.add(sheet(A, side(q), (g, 0, 0), bolts=[(-22, 40), (-29, 40)], nests=[(-26, 41, -20.6, 49)] if g == s else []))
            B.add(band([(x1, y, z) for z, y in A], [(x0, y, z) for z, y in A], O))
        box(B, (18.4, 41, -33), (25, 47.6, -23), O, dict(n=lambda p: (p.fill('a'), p.edge()), e=lambda p: corners(p, 1), u=lambda p: nest(p, 1, 1, p.w - 2, p.h - 2))); box(B, (19, 41.8, -33.3), (21.6, 45, -33), 'glass', dict(n=pane), hide='s'); box(B, (22, 41.8, -33.3), (24.4, 45, -33), 'glass', dict(n=pane), hide='s'); box(B, (18.4, 47.6, -34), (25, 48.2, -26), O)      # оптика справа
        box(B, (-24.6, 37.6, -28), (-18.4, 45, Z0), O, dict(w=lambda p: nest(p, 1, 1, p.w - 2, p.h - 2), n=lambda p: corners(p, 1)), hide='s')
        box(B, (-9, 47, Z2), (9, 55.6, 38.4), O, dict(s=lambda p: (nest(p, 1, 1, 7, p.h - 2), nest(p, p.w - 8, 1, 7, p.h - 2)), u=lambda p: corners(p, 1)), hide='n')
        for x in (-17, 12): box(B, (x, 47, Z2), (x + 5, 52, 37), O, dict(s=lambda p: grille(p)), hide='n')
        box(B, (-14, 49, 38.4), (14, 50, 39.6), 'iron', hide='n'); B.put(m, 'turret_detail', TP)

def cells(m):
    """Блок ракет: рама, две створки на наружных петлях, под ними шестнадцать контейнеров."""
    F = []; Y = T3; IN = [rect(-CW + 1, CZ0 + 1.6, -.7, CZ1 - 1.6), rect(.7, CZ0 + 1.6, CW - 1, CZ1 - 1.6)]; dz = 50.6
    F += sheet(rect(-CW - 1.4, CZ0 - 1, CW + 1.4, CZ1 + 1), flat(Y), (0, 1, 0), H=IN)
    for s in SX: F += sheet(rect(CZ0 - 1, T1, CZ1 + 1, Y), side(s * (CW + 1.4)), (s, 0, 0), bolts=[(-16, 55.4), (-4, 55.4), (9, 55.4)])
    F += sheet(rect(-CW - 1.4, T1, CW + 1.4, Y), wall(CZ0 - 1), (0, 0, -1), nests=[(-10, 48, -1, 54), (1, 48, 10, 54)]) + sheet(rect(-CW - 1.4, T2, CW + 1.4, Y), wall(CZ1 + 1), (0, 0, 1))
    for q in IN: F += tunnel([(x, Y, z) for x, z in q], [(x, dz, z) for x, z in q], 'rubber', ('s1', 's2', 'b')) + [f([(x, dz, z) for x, z in q], (0, 1, 0), 'rubber', tone='s2', bevel=False)]
    m.mesh('cell_frame', F, origin=(0, Y, -3.5)); k = 0
    for s in SX:
        for x in (4, 8.5):
            for z in (-13.6, -7, -.4, 6.2):
                k += 1; c = (s * x, 54.8, z)
                with m.group(f'missile_{k}', c):
                    B = Bag(); r = 2
                    def cap(p): p.fill('a'); p.edge(); p.rect(1, 1, p.w - 2, p.h - 2, 'b'); p.px(1, 1, 'h1'); p.px(p.w - 2, p.h - 2, 's2')
                    box(B, (c[0] - r, dz + .1, z - 2.4), (c[0] + r, 54.8, z + 2.4), 'green', dict(u=cap) | {q: rail('h1', 'a', 's1', 's2') for q in 'nsew'}, hide='d', bevel=False); B.put(m, f'missile_{k}', c)
    for s, n in ((-1, 'l'), (1, 'r')):
        H = (s * (CW + 1.5), Y + .3, -3.5); x0, x1 = sorted((s * .15, s * (CW - .4)))
        with m.group('cell_door_' + n, H):
            B = Bag(); box(B, (x0, Y + .1, CZ0 + 1), (x1, Y + 1, CZ1 - 1), O, dict(u=lambda p: (p.edge(), nest(p, 2, 3, p.w - 4, 11), nest(p, 2, p.h - 14, p.w - 4, 11)), d=lambda p: (p.edge(), seam(p, y=p.h // 2))))
            for z in (-15, -4.4, 6): a, b = sorted((s * (CW - 2), s * (CW + 1.9))); box(B, (a, Y + 1, z), (b, Y + 1.7, z + 2.4), 'iron')
            B.put(m, 'cell_door_' + n, H)

def fire_radar(m):
    """РЛС наведения: плоское полотно спереди, гранёный короб за ним, два колпака по углам."""
    with m.group('fire_radar', FP):
        a = math.radians(4); L = 14.2; F = []; zf = lambda y: -37.6 + (y - 37) * math.tan(a); A = [(-L, 37.2), (L, 37.2), (L, 63.6), (-L, 63.6)]; P = lambda q, d: [(x, y, zf(y) + d) for x, y in q]
        def face(p):                                                                                          # полотно одним листом: рамка, светлый верх, тёмный низ
            n = p.h; [p.rect(0, y, p.w, 1, ('h2', 'a', 'a', 'a', 'b', 's1')[min(5, y * 6 // n)]) for y in range(n)]; p.edge(); nest(p, 3, 3, p.w - 6, p.h - 6)
        F += [f(P(A, -1.6), (0, .05, -1), 'dome', face, bevel=False)] + band(P(A, -1.6), P(A, 0), 'dome') + band(P(grow(A, .5), 0), P(grow(A, .5), 2.6), O) + [f(P(grow(A, .5), 0), (0, 0, -1), O, tone='s1', bevel=False)]
        C = [(-L - .5, 36.7, zf(36.7) + 2.6), (L + .5, 36.7, zf(36.7) + 2.6), (L + .5, 64.1, zf(64.1) + 2.6), (-L - .5, 64.1, zf(64.1) + 2.6)]; D = [(-L - .5, 41, -26), (L + .5, 41, -26), (L + .5, 63, -27.4), (-L - .5, 63, -27.4)]
        art = lambda p: (p.fill('a'), p.edge(), corners(p, 2))
        F += [f([C[0], C[1], D[1], D[0]], (0, -1, .3), O, lambda p: (p.fill('s1'), p.edge()), bevel=False), f([C[3], C[2], D[2], D[3]], (0, 1, 0), O, lambda p: (p.fill('a'), p.edge(), [p.px(x, p.h // 2, 's1') for x in range(3, p.w - 2, 5)]), bevel=False), f(D, (0, 0, 1), O, lambda p: (p.fill('b'), p.edge(), nest(p, 4, 3, p.w - 8, p.h - 8)), bevel=False)]
        for i, s in ((1, 1), (0, -1)): j = 2 if i == 1 else 3; F.append(f([C[i], D[i], D[j], C[j]], (s, 0, 0), O, art, bevel=False))
        m.mesh('fire_radar', F, origin=FP); B = Bag()
        for s in SX:
            x = s * 17.6; box(B, (x - 2.9, 55, -36), (x + 2.9, 59.6, -30), O, dict(n=lambda p: corners(p, 1))); B.add(cyl((x, 61, -32.6), (x, 61, -37), 2.8, 2.8, 8, 'z', mat='green')); B.add(cyl((x, 61, -37), (x, 61, -38.4), 2.8, 1.8, 8, 'z', mat='green', capA=None)); B.box((min(s * 14.8, s * 16.2), 43.4, -27.6), (max(s * 14.8, s * 16.2), 46.6, -24.4), 'iron')
        B.put(m, 'fire_radar_domes', FP)

def radar(m):
    """Обзорная РЛС: колонна, вилка из двух стоек, зеркало и гребёнка запросчика. radar крутится, radar_fold складывается вперёд."""
    x, y, z = RP
    with m.group('radar', RP):
        B = Bag(); box(B, (-5.4, T2, z - 4.4), (5.4, y - .1, z + 4.4), O, dict(u=lambda p: p.edge(), s=lambda p: corners(p, 1)), hide='d'); B.add(column((0, z), 3.4, y + .8, y + 5, 'iron')); box(B, (-4.6, y + 5, z - 3), (4.6, y + 8.2, z + 3), O, dict(s=lambda p: nest(p, 1, 0, p.w - 2, p.h), u=lambda p: corners(p, 1))); H = (0, y + 6.6, z); B.put(m, 'radar_mast', RP)
        with m.group('radar_fold', H):
            r = dict(rot=(10, 0, 0), o=H); B = Bag(); b, t = y + 12.4, y + 26; L = 17.8; D0, D1 = z - .8, z + 1
            for s in SX:
                B.box((min(s * 4.8, s * 8), y + 5.6, z - 1), (max(s * 4.8, s * 8), y + 7.6, z + 1), 'iron', **r); B.box((s * 7.2 - .9, y + 7.6, D1 + .05), (s * 7.2 + .9, y + 28, D1 + 1.8), 'iron', **r)
                B.box((min(s * 6.3, s * 8.1), y + 5.6, z - .9), (max(s * 6.3, s * 8.1), y + 7.5, D1 + 1.8), 'iron', hide='d', **r)
            def mirror_(p): p.fill('a'); p.edge(); seam(p, x=p.w // 3); seam(p, x=2 * p.w // 3)
            def back(p): p.fill('b'); p.edge(); [p.rect(0, j, p.w, 1, k) for j, k in ((3, 's2'), (4, 'h1'), (p.h - 5, 's2'), (p.h - 4, 'h1'))]
            B.box((-L, b, D0), (L, t, D1), 'green', dict(n=mirror_, s=back), **r); B.put(m, 'radar_mirror', H); B = Bag()
            def comb(p): p.fill('d'); [p.rect(i, 0, 1, p.h, 'h1') for i in range(0, p.w, 2)]; p.rect(0, 0, p.w, 1, 'h2'); p.rect(0, p.h - 1, p.w, 1, 'a')
            B.box((-9, t + 1.4, z - 5), (9, t + 6.6, z - 3.6), 'iron', dict(n=comb, s=comb), **r)
            for s in SX: B.box((min(s * 9, s * 11.6), t + 1.4, z - 4.4), (max(s * 9, s * 11.6), t + 6.6, z + 2.6), 'iron', dict(e=comb, w=comb, n=comb, s=comb), **r)
            B.box((-6.2, t + 1.5, z - 3.6), (6.2, t + 2.5, D1 + 1.5), 'iron', **r); B.put(m, 'iff_comb', H)
