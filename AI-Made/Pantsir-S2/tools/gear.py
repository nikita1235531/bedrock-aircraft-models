"""Рама, мосты, колёса, баки, аутригеры, фонари."""
from geo import *
T7 = 'c0 h1 h2 a s1 s2 d'.split()
def wheel(m, name, c, s, rot=(0, 0, 0)):
    """Колесо грузовика: три ряда шашек со сдвигом, плечо, боковина, чаша диска, ступица; изнанка с тормозным барабаном."""
    x, y, z = c; K = 1 / math.cos(math.pi / 8); R = lambda r, d: ring((x + s * d, y, z), r * K, 8, 'x', .5); w = WW / 2; F = []
    def lv(i): a = 2 * math.pi * (i + 1) / 8; l = math.cos(a); return 1 if l > .5 else 0 if l > -.3 else -1
    def belt(A, B, deco, mat='tyre', out=None, ax=0):
        for i in range(8):
            j = (i + 1) % 8; o = np.mean([A[i], A[j]], 0) - U3((A[0][0], y, z)); F.append(f([A[i], A[j], B[j], B[i]], tuple(o) if out is None else (out, 0, 0), mat, (lambda p, l=lv(i): deco(p, l)), bevel=False, **(dict(v_axis=tuple(np.cross((1, 0, 0), o))) if ax else dict(along=(A[i], A[j])))))
    q = lambda k, l: T7[max(0, min(6, k - l))]
    def tread(p, l):
        for b in range(p.h):
            for a in range(p.w): row = a * 3 // p.w; g = (b + (row % 2) * 2) % 4 == 3; p.px(a, b, 'd' if g or (a * 3 % p.w < 3 and row and p.w > 5) else q(3 + (b + (row % 2) * 2) % 4 // 2, l))
    def tone(k, e=0): return lambda p, l: [p.px(a, b, q(k + (1 if e and (a % 3 == 2) else 0), l)) for a in range(p.w) for b in range(p.h)]
    def wall(p, l): [p.px(a, b, q((2, 3, 4, 4)[min(3, b)], l)) for a in range(p.w) for b in range(p.h)]
    belt(R(WR, -w + 1), R(WR, w - 1), tread, ax=1)
    for d in (1, -1):
        belt(R(WR, d * (w - 1)), R(WR - .8, d * w), tone(4, 1)); belt(R(WR - .8, d * w), R(5.8, d * w), wall, out=d * s)
    belt(R(5.8, w), R(5.2, w - .3), tone(1), 'disc', out=s); belt(R(5.2, w - .3), R(4.4, w - 2.2), tone(5), 'disc', out=s)
    def dish(p):
        p.fill('a'); u, v = p.w / 2, p.h / 2
        for b in range(p.h):
            for a in range(p.w):
                dx, dy = a + .5 - u, b + .5 - v; r = math.hypot(dx, dy); r > u - 1 and p.px(a, b, 's1' if dx + dy < 0 else 'h1')
        for i in range(8): p.px(int(u + 3 * math.cos(math.pi * i / 4 + .39)), int(v + 3 * math.sin(math.pi * i / 4 + .39)), 'd')
    F.append(f(R(4.4, w - 2.2), (s, 0, 0), 'disc', dish, bevel=False)); belt(R(2, w - 2.2), R(1.7, w - .2), lambda p, l: p.fill(q(3, l)), 'disc')
    F.append(f(R(1.7, w - .2), (s, 0, 0), 'disc', lambda p: (p.fill('a'), p.rect(0, 0, p.w, 1, 'h1'), p.px(p.w // 2, p.h // 2, 'd')), bevel=False))
    belt(R(5.8, -w), R(4.8, -w + 1.2), tone(5), 'disc', out=-s); F.append(f(R(4.8, -w + 1.2), (-s, 0, 0), 'iron', lambda p: (p.fill('b'), p.edge()), bevel=False)); belt(R(3, -w + 1.2), R(3, -w - .6), tone(4), 'iron'); F.append(f(R(3, -w - .6), (-s, 0, 0), 'iron', lambda p: (p.fill('a'), p.edge()), bevel=False))
    m.mesh(name, F, origin=tuple(c), rot=rot)

def chassis(m):
    B = Bag()
    for s in (-1, 1): box(B, (s * 6.5 - 1.5, 17.4, -73), (s * 6.5 + 1.5, 23, 71), 'iron', {k: (lambda p: (p.rect(0, 1, p.w, 1, 'h1'), [p.px(x, 3, 'd') for x in range(5, p.w - 3, 9)])) for k in 'ew'})
    for z in (-68, -42, -10, 10, 40, 62): box(B, (-5, 18.4, z), (5, 21.8, z + 2.4), 'iron', hide='ew')
    for s in (-1, 1):
        for z in (-30, -8, 12, 34, 60): box(B, (s * 13 - 5, 23, z), (s * 13 + 5, 25, z + 2), 'iron', hide='u')
    B.put(m, 'frame', (0, 20, 0)); B = Bag()
    for z in WZ:
        box(B, (-12.6, 8.6, z - 1.4), (12.6, 11.4, z + 1.4), 'iron', hide='ew'); box(B, (-3, 6.6, z - 3), (3, 13.4, z + 3), 'iron', dict(d=lambda p: corners(p, 1)))
        for s in (-1, 1): box(B, (s * 9.6 - 1.2, 13.2, z - 7), (s * 9.6 + 1.2, 14.6, z + 7), 'heavy'); box(B, (s * 9.6 - 1, 11.4, z - 1.6), (s * 9.6 + 1, 13.2, z + 1.6), 'iron', hide='ud'); [box(B, (s * 9.6 - .8, 14.6, z + q - .8), (s * 9.6 + .8, 17.4, z + q + .8), 'iron', hide='ud') for q in (-5.8, 5.8)]
    box(B, (-1.2, 12, -54), (1.2, 14, 49), 'heavy', hide='ns'); B.put(m, 'axles', (0, 10, 0)); B = Bag()
    P = [(9, 11.6), (18, 11.6), (19, 13), (19, 20.4), (18, 21.8), (9, 21.8)]                                 # топливный бак справа, ящик АКБ слева
    tank = lambda p: (p.fill('a'), p.edge(), [p.rect(x, 0, 2, p.h, 's1') for x in (p.w // 4, 3 * p.w // 4 - 2)] if p.w > 12 else None)
    B.add(loft([(x, y, -8) for x, y in P], [(x, y, 13) for x, y in P], side=lambda i: dict(mat=O, deco=tank), capA=dict(mat=O, deco=corners), capB=dict(mat=O, deco=corners)))
    box(B, (-19, 12, -8), (-9, 22, 4), O, dict(w=lambda p: (nest(p, 1, 1, p.w - 2, p.h - 2)), u=lambda p: corners(p, 1))); box(B, (-18.4, 13, 5.6), (-9, 21.4, 14), 'iron', dict(w=lambda p: ribs(p, 1, 1, p.w - 2, p.h - 2)))
    for s in (-1, 1):                                                                                        # грязевые щитки и крылья задней тележки
        for z in (18.6, 64): box(B, (s * 16.4 - 3.6, 8.4 if z > 60 else 11, z), (s * 16.4 + 3.6, 24.9, z + .7), 'tyre', {k: (lambda p: seam(p, y=3)) for k in 'ns'})
        box(B, (s * 16.4 - 3.6, 23.2, 19.3), (s * 16.4 + 3.6, 24, 64), 'tyre', hide='ns')
        box(B, (s * 16.4 - 3.4, 9, -14.6), (s * 16.4 + 3.4, 24.9, -14), 'tyre', {k: (lambda p: seam(p, y=3)) for k in 'ns'})
    B.put(m, 'tanks', (0, 17, 0)); B = Bag()                                                                 # задний бампер и фонари
    box(B, (-19, 14, 69), (19, 18, 72), 'iron', dict(s=lambda p: (p.rect(0, 1, p.w, 1, 'h1'), [p.px(x, 2, 'd') for x in (12, 18, 20, 26)])))
    for s in (-1, 1):
        for i, (k, w_) in enumerate((('turn', 3), ('stop', 3), ('white', 2))): x = s * (17 - i * 3.6); box(B, (x - w_ / 2, 14.6, 72), (x + w_ / 2, 17.4, 72.4), {'turn': 'amber', 'stop': 'red', 'white': 'metal'}[k], dict(s=lambda p, k=k: lens(p, k)), hide='n')
        box(B, (s * 12 - 4, 9, 70.6), (s * 12 + 4, 14, 71.2), 'tyre', hide='u')
    box(B, (-1.6, 14.4, 72), (1.6, 17.6, 75), 'iron', dict(s=lambda p: p.px(1, 1, 'd'))); B.put(m, 'tail', (0, 16, 71))
    for n, s, z in (('jack_fl', -1, -11.6), ('jack_fr', 1, -11.6), ('jack_rl', -1, 67), ('jack_rr', 1, 67)):  # аутригеры, каждый своей костью
        x = s * 20.2; B = Bag(); box(B, (x - 2, 12, z - 2), (x + 2, 24.6, z + 2), O, dict.fromkeys('nsew', lambda p: (seam(p, y=3), p.rivet((1, 6), (p.w - 2, 6))))); box(B, (min(s * 8, x - s * 2), 18, z - 1.6), (max(s * 8, x - s * 2), 21.6, z + 1.6), 'iron', hide='ew'); B.put(m, n + '_case', (x, 18, z))
        with m.group(n, (x, 12, z)): B = Bag(); box(B, (x - 1.2, 7.2, z - 1.2), (x + 1.2, 12, z + 1.2), 'metal', hide='u'); box(B, (x - 3, 6, z - 3), (x + 3, 7.2, z + 3), 'iron', dict(u=lambda p: corners(p, 1))); B.put(m, n, (x, 12, z))
    B = Bag(); wheel(m, 'spare_wheel', (9.6, 35.4, -39.6), 1, rot=(0, 90, 0))                                 # запаска поперёк за кабиной, на кронштейне
    box(B, (7.6, 25, -36.4), (11.6, 46.6, -34.6), 'iron', hide='s'); box(B, (0, 24, -44), (19, 25.2, -34), 'iron'); B.put(m, 'spare_rack', (9.6, 35, -36))
def wheels(m):
    for s, n in ((-1, 'L'), (1, 'R')):
        with m.group('wheels' + n, (s * WX, WR, 0)):
            for i, z in enumerate(WZ):
                with m.group(f'wheel{n}{i}', (s * WX, WR, z)): wheel(m, f'wheel{n}{i}', (s * WX, WR, z), s)
