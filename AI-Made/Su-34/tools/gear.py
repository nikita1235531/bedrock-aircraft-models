"""Убираемое шасси: стойки, колёса, створки ниш и ход уборки."""
from geo import *
T7 = 'c0 h1 h2 a s1 s2 d'.split()
def wheel(F, c, r, w, disc='hub'):
    """Восьмигранное колесо: две дорожки, боковина, чаша диска с болтами с обеих сторон."""
    x, y, z = c; K = 1 / math.cos(math.pi / 8); R = lambda q, d: ring((x + d, y, z), q * K, 8, 'x', .5); h = w / 2; q_ = lambda k, l: T7[max(0, min(6, k - l))]
    for i in range(8):
        j = (i + 1) % 8; l = math.cos(math.tau * (i + 1) / 8); l = 1 if l > .5 else 0 if l > -.3 else -1; A, B = R(r, -h + .5), R(r, h - .5); o = np.mean([A[i], A[j]], 0) - U3((A[0][0], y, z))
        F.append(f([A[i], A[j], B[j], B[i]], tuple(o), 'tyre', lambda p, l=l: [p.px(a, b, 'd' if a == p.w // 2 and p.w > 3 else q_(3 + (b % 3 == 2), l)) for a in range(p.w) for b in range(p.h)], bevel=False, v_axis=tuple(np.cross((1, 0, 0), o))))
        for s in SX:
            G = [R(r, s * (h - .5)), R(r - .6, s * h), R(r * .60, s * h), R(r * .50, s * (h - .9))]
            for a, (P, Q) in enumerate(zip(G, G[1:])): F.append(f([P[i], P[j], Q[j], Q[i]], (tuple(o) if a == 0 else (s, 0, 0)), 'tyre' if a < 2 else disc, lambda p, a=a, l=l: p.fill(q_((4, 3, 1)[a], l)) if a != 1 else [p.px(u, v, q_((2, 3, 4)[min(2, v)], l)) for u in range(p.w) for v in range(p.h)], bevel=False, along=(P[i], P[j])))
    for s in SX:
        def dish(p): p.fill('a'); u, v = p.w / 2, p.h / 2; [p.px(a, b, 's1' if a + b < p.w else 'h1') for a in range(p.w) for b in range(p.h) if math.hypot(a + .5 - u, b + .5 - v) > u - 1]; [p.px(int(u + (u - 2) * math.cos(math.tau * k / 6)), int(v + (v - 2) * math.sin(math.tau * k / 6)), 'd') for k in range(6)]; p.rect(int(u) - 1, int(v) - 1, 2, 2, 'h1')
        F.append(f(R(r * .50, s * (h - .9)), (s, 0, 0), disc, dish, bevel=False))
def pipe(B, a, b, r, mat, n=8): B.add(rod(a, b, r, r, n, mat))
def main_leg(m, s, n):
    """Стойка с тележкой: два колеса друг за другом снаружи балки."""
    H, W, r, w = MAIN; H, W = (s * H[0], H[1], H[2]), (s * W[0], W[1], W[2]); L = lambda t, dz=0: tuple(U3(H) + (U3(W) - H) * t + (0, 0, dz))
    with m.group('gear_' + n, H):
        B = Bag(); pipe(B, L(-.05), L(.55), 1.3, 'leg'); pipe(B, L(.55), L(.97), .9, 'steel'); B.box(tuple(U3(L(.55)) - 1.7), tuple(U3(L(.55)) + 1.7), 'leg'); B.box((H[0] - 2.6, H[1] - .9, H[2] - 1), (H[0] + 2.6, H[1] + .9, H[2] + 1), 'leg')
        pipe(B, L(.16, 5.4), L(.50, .9), .55, 'metal', 6); B.tube([L(.62, 1.3), L(.74, 2.4), L(.88, 1.0)], .65, 'leg', (1, 0, 0)); B.put(m, 'gear_leg_' + n, H)
        with m.group('bogie_' + n, W):
            B = Bag(); B.box((W[0] - .9, W[1] - 1, W[2] - WHZ - .9), (W[0] + .9, W[1] + 1, W[2] + WHZ + .9), 'leg'); x1 = W[0] + s * (WHX - 1.6); [B.box((min(W[0], x1), W[1] - .7, W[2] + q * WHZ - .7), (max(W[0], x1), W[1] + .7, W[2] + q * WHZ + .7), 'steel') for q in SX]; B.put(m, 'gear_bogie_' + n, W)
            for q, k in ((-1, ''), (1, '_rear')):
                c = (W[0] + s * WHX, W[1], W[2] + q * WHZ)
                with m.group(f'wheel{k}_{n}', c): F = []; wheel(F, c, r, w); m.mesh(f'wheel{k}_{n}', F, origin=c)
def nose_leg(m):
    H, W, r, w = NOSE; L = lambda t, dz=0: tuple(U3(H) + (U3(W) - H) * t + (0, 0, dz))
    with m.group('gear_nose', H):
        B = Bag(); pipe(B, L(-.05), L(.56), 1.3, 'leg'); pipe(B, L(.56), L(.96), .85, 'steel'); B.box(tuple(U3(L(.56)) - 1.7), tuple(U3(L(.56)) + 1.7), 'leg'); B.box((-3.4, H[1] - .9, H[2] - 1), (3.4, H[1] + .9, H[2] + 1), 'leg'); pipe(B, L(.08, -4.6), L(.36, -1), .55, 'metal', 6); B.tube([L(.60, 1.4), L(.76, 3), L(.92, 1.2)], .7, 'leg', (1, 0, 0)); B.box((-2.9, W[1] - .7, W[2] - .7), (2.9, W[1] + .7, W[2] + .7), 'leg')
        y = L(.40)[1]; B.box((-2.9, y - .4, H[2] - 2.6), (2.9, y + .4, H[2] - 1), 'leg')                    # фары на своём кронштейне
        for x in (-2, 2): B.box((x - 1.2, y - 1.2, H[2] - 3.4), (x + 1.2, y + 1.2, H[2] - 2.2), 'leg'); B.box((x - 1, y - 1, H[2] - 3.7), (x + 1, y + 1, H[2] - 3.4), 'glass', dict(n=pane), hide='s')
        B.put(m, 'gear_leg_nose', H); c = W
        with m.group('wheel_nose', c): F = []; [wheel(F, (x * 2, W[1], W[2]), r, w - .4) for x in SX]; m.mesh('wheel_nose', F, origin=c)
DOORS = {}
def doors(m):
    """Створки по две на нишу. Построены закрытыми вровень с обшивкой и повёрнуты в открытое положение."""
    def pair(tag, x0, x1, y, z0, z1, ang, one=0):
        xm = (x0 + x1) / 2                                                                   # one — одна широкая створка с петлёй у внутреннего борта: колесо выходит наружу
        for k, (h, e, g) in enumerate(((x0, xm, -1), (x1, xm, 1)) if not one else ((x0, x1, -1),) if one > 0 else ((x1, x0, 1),)):
            nm = f'gear_door_{tag}{k + 1}'; P = (h, y, (z0 + z1) / 2); DOORS[nm] = g * ang; a = math.radians(g * ang); c_, s_ = math.cos(a), math.sin(a); T = lambda q: (h + (q[0] - h) * c_ - (q[1] - y) * s_, y + (q[0] - h) * s_ + (q[1] - y) * c_, q[2]); F = []; t = .7
            A = [(h, y, z0 + .15), (e + g * .02, y, z0 + .15), (e + g * .02, y, z1 - .15), (h, y, z1 - .15)]; I = [(x, yy + t, z) for x, yy, z in A]; dn, up = T((h, y - 1, 0)), T((h, y + 1, 0)); o = U3(dn) - T((h, y, 0))
            F.append(f([T(q) for q in A], tuple(o), 'low', lambda p: (p.fill('a'), p.edge(), corners(p, 1), [p.px(i, 1, 's1') for i in range(4, p.w - 2, 6)], [p.px(i, p.h - 2, 's1') for i in range(4, p.w - 2, 6)]), bevel=False)); F.append(f([T(q) for q in I], tuple(-o), 'low', lambda p: (p.fill('s1'), p.edge(), [p.rect(0, j, p.w, 1, 's2') for j in range(5, p.h, 8)]), bevel=False)); F += band([T(q) for q in A], [T(q) for q in I], 'low')
            with m.group(nm, P): m.mesh(nm, F, origin=P)
    pair('nose', -.345 * 16, .345 * 16, Yg(1.51), zs(5.43), zs(7.85), 88)
    for s, n in ((-1, 'l'), (1, 'r')): a, b = sorted((s * 1.622 * 16, s * 2.645 * 16)); pair(n, a, b, Yg(1.74), zs(9.99), zs(13.34), 90, s)
def fold(kind, s=1):
    """Носовая стойка уходит назад, основные вперёд."""
    def R(t): k = t * t * (3 - 2 * t); return rotm(((-90 if kind == 'nose' else 90) * k, 0, 0))
    return R
def bogie(s):
    """Тележка остаётся вдоль самолёта и ложится набок: колёса в нише лежат плашмя друг за другом."""
    def R(t): q = min(1, t / .6); q = q * q * (3 - 2 * q); return fold('main')(t).T @ rotm((0, 0, -s * 90 * q))
    return R
def ladder(m):
    """Лесенка экипажа в нише носовой стойки, как у настоящего: убрана под потолок ниши."""
    P = V(0, 2.40, 7.74)
    with m.group('ladder', P):
        B = Bag(); x, y, z = P; L = 1.75 * 16
        for q in SX: B.box((q * 2.7 - .35, y - .35, z - L), (q * 2.7 + .35, y + .35, z), 'orange')
        for i in range(5): B.box((-2.4, y - .25, z - L + 1.6 + i * 5.6), (2.4, y + .25, z - L + 2.8 + i * 5.6), 'orange')
        B.put(m, 'ladder', P)
        c = (x, y - .7, z)
        with m.group('ladder_low', c):                                                        # выдвижная нижняя секция
            B = Bag(); [B.box((q * 2.0 - .3, c[1] - .25, z - L), (q * 2.0 + .3, c[1] + .25, z - 4), 'orange') for q in SX]
            for i in range(4): B.box((-1.7, c[1] - .2, z - L + 1.6 + i * 5.6), (1.7, c[1] + .2, z - L + 2.8 + i * 5.6), 'orange')
            B.put(m, 'ladder_low', c)
