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
    """Прямая стойка чуть наружу, колесо на короткой оси."""
    H, W, r, w = MAIN; H, W = (s * H[0], H[1], H[2]), (s * W[0], W[1], W[2]); E = (W[0] - s * 3.3, W[1], W[2]); L = lambda t, dz=0: tuple(U3(H) + (U3(E) - H) * t + (0, 0, dz))
    with m.group('gear_' + n, H):
        B = Bag(); pipe(B, L(-.04), L(.58), 1.35, 'leg'); pipe(B, L(.58), L(.97), .95, 'steel'); B.box(tuple(U3(L(.56)) - 1.6), tuple(U3(L(.56)) + 1.6), 'leg'); pipe(B, L(.16, 2.6), L(.54, .8), .5, 'metal', 6); B.tube([L(.64, 1.3), L(.78, 2.6), L(.90, 1.25)], .6, 'leg', (1, 0, 0))
        a = sorted((E[0] - s * .8, W[0] - s * (w / 2 - .5))); B.box((a[0], W[1] - .85, W[2] - 1.05), (a[1], W[1] + .85, W[2] + 1.05), 'leg'); B.put(m, 'gear_leg_' + n, H)
        with m.group('wheel_' + n, W): F = []; wheel(F, W, r, w); m.mesh('wheel_' + n, F, origin=W)
def nose_leg(m):
    """Одно колесо на вилке, стойка уходит вперёд."""
    H, W, r, w = NOSE; L = lambda t, dz=0: tuple(U3(H) + (U3(W) - H) * t + (0, 0, dz)); K = L(.44)
    with m.group('gear_nose', H):
        B = Bag(); pipe(B, L(-.04), K, 1.25, 'leg'); B.box((-3.2, H[1] - .9, H[2] - .9), (3.2, H[1] + .9, H[2] + .9), 'leg'); pipe(B, L(.10, 2.2), L(.38, .8), .5, 'metal', 6)
        y = L(.27)[1]; B.box((-2.5, y - .4, H[2] - 2.2), (2.5, y + .4, H[2] - 1), 'leg')                   # посадочные фары
        for x in (-1.7, 1.7): B.box((x - 1.1, y - 1.1, H[2] - 3.0), (x + 1.1, y + 1.1, H[2] - 2.0), 'leg'); B.box((x - 1, y - 1, H[2] - 3.3), (x + 1, y + 1, H[2] - 3.0), 'glass', dict(n=pane), hide='s')
        B.put(m, 'gear_leg_nose', H)
        B = Bag(); t = W[1] + r + .5; pipe(B, K, (0, t + .8, W[2]), .85, 'steel'); B.box((-1.0, t, W[2] - 1), (2.7, t + 1.2, W[2] + 1), 'leg'); B.box((1.75, W[1] - .8, W[2] - .7), (2.7, t + .1, W[2] + .7), 'leg'); B.box((-.9, W[1] - .5, W[2] - .5), (1.8, W[1] + .5, W[2] + .5), 'steel'); B.put(m, 'gear_fork_nose', K)
        with m.group('wheel_nose', W): F = []; wheel(F, W, r, w); m.mesh('wheel_nose', F, origin=W)
DOORS = {}
def doors(m):
    """Створки по две на нишу. Построены закрытыми вровень с обшивкой и повёрнуты в открытое положение."""
    def pair(tag, x0, x1, y, z0, z1, ang, one=0):
        xm = (x0 + x1) / 2                                                                   # one — одна широкая створка с петлёй у внутреннего борта: колесо выходит наружу
        for k, (h, e, g) in enumerate(((x0, xm, -1), (x1, xm, 1)) if not one else ((x0, x1, -1),) if one > 0 else ((x1, x0, 1),)):
            nm = f'gear_door_{tag}{k + 1}'; P = (h, y, (z0 + z1) / 2); A_ = ang[k] if isinstance(ang, tuple) else ang; DOORS[nm] = g * A_; a = math.radians(g * A_); c_, s_ = math.cos(a), math.sin(a); T = lambda q: (h + (q[0] - h) * c_ - (q[1] - y) * s_, y + (q[0] - h) * s_ + (q[1] - y) * c_, q[2]); F = []; t = .7
            A = [(h, y, z0 + .15), (e + g * .02, y, z0 + .15), (e + g * .02, y, z1 - .15), (h, y, z1 - .15)]; I = [(x, yy + t, z) for x, yy, z in A]; dn, up = T((h, y - 1, 0)), T((h, y + 1, 0)); o = U3(dn) - T((h, y, 0))
            F.append(f([T(q) for q in A], tuple(o), 'low', lambda p: (p.fill('a'), p.edge(), corners(p, 1), [p.px(i, 1, 's1') for i in range(4, p.w - 2, 6)], [p.px(i, p.h - 2, 's1') for i in range(4, p.w - 2, 6)]), bevel=False)); F.append(f([T(q) for q in I], tuple(-o), 'low', lambda p: (p.fill('s1'), p.edge(), [p.rect(0, j, p.w, 1, 's2') for j in range(5, p.h, 8)]), bevel=False)); F += band([T(q) for q in A], [T(q) for q in I], 'low')
            with m.group(nm, P): m.mesh(nm, F, origin=P)
    pair('nose', -.222 * 16, .222 * 16, Yg(1.10), zs(3.98), zs(5.86), 88)
    for s, n in ((-1, 'l'), (1, 'r')):                                                          # створка на скошенном борту, петля сверху
        nm = 'gear_door_' + n; h = SL(1.19, 0, 12.52, s); G = 58; DOORS[nm] = s * G; a = math.radians(s * G); c_, s_ = math.cos(a), math.sin(a); T = lambda q: (h[0] + (q[0] - h[0]) * c_ - (q[1] - h[1]) * s_, h[1] + (q[0] - h[0]) * s_ + (q[1] - h[1]) * c_, q[2]); F = []; z0, z1 = 11.51, 13.54
        A = [T(SL(u, 0, z, s)) for u, z in ((1.185, z0), (.012, z0), (.012, z1), (1.185, z1))]; I = [T(SL(u, .042, z, s)) for u, z in ((1.185, z0), (.012, z0), (.012, z1), (1.185, z1))]; o = U3(T((h[0] + s * .8, h[1] - .6, 0))) - T((h[0], h[1], 0))
        F.append(f(A, tuple(o), 'low', lambda p: (p.fill('a'), p.edge(), corners(p, 1)), bevel=False)); F.append(f(I, tuple(-o), 'low', lambda p: (p.fill('s1'), p.edge(), [p.rect(0, j, p.w, 1, 's2') for j in range(5, p.h, 8)]), bevel=False)); F += band(A, I, 'low')
        with m.group(nm, h): m.mesh(nm, F, origin=h)
BAYS = {}
def bays(m):
    """Створки двух отсеков вооружения под брюхом: в покое закрыты, открываются анимацией."""
    for s, n in ((-1, 'l'), (1, 'r')):
        for k, (h, e, g) in enumerate(((s * .05, s * .44, -s), (s * .87, s * .44, s))):
            h, e = h * 16, e * 16; nm = f'bay_door_{n}{k + 1}'; y = Yg(1.10); z0, z1 = zs(7.67), zs(11.35); P = (h, y, (z0 + z1) / 2); BAYS[nm] = g * 88; t = .55; q = sorted((h + (.05 if e > h else -.05), e - (.05 if e > h else -.05))); F = []
            A = [(q[0], y, z0 + .1), (q[1], y, z0 + .1), (q[1], y, z1 - .1), (q[0], y, z1 - .1)]; I = [(x, y + t, z) for x, _, z in A]
            F.append(f(A, (0, -1, 0), 'low', lambda p: (p.fill('a'), p.edge(), corners(p, 1)), bevel=False)); F.append(f(I, (0, 1, 0), 'low', lambda p: (p.fill('s1'), p.edge(), [p.rect(0, j, p.w, 1, 's2') for j in range(5, p.h, 8)]), bevel=False)); F += band(A, I, 'low')
            with m.group(nm, P): m.mesh(nm, F, origin=P)
def _axis(a, b):
    """Кратчайший поворот от a к b: ось и угол."""
    a, b = U3(a) / np.linalg.norm(a), U3(b) / np.linalg.norm(b); x = np.cross(a, b); n = np.linalg.norm(x); return (x / n if n > 1e-9 else U3((1, 0, 0))), math.atan2(n, a @ b)
def _rod(x, a): K = np.array([[0, -x[2], x[1]], [x[2], 0, -x[0]], [-x[1], x[0], 0]]); return np.eye(3) + math.sin(a) * K + (1 - math.cos(a)) * K @ K
ease = lambda t: t * t * (3 - 2 * t)
def fold(kind, s=1):
    """Носовая уходит вперёд. Основная — назад в нишу скошенного борта: колесо ложится вдоль борта."""
    if kind == 'nose': return lambda t: rotm((90 * ease(t), 0, 0))
    x, a = _target(s); return lambda t: _rod(x, a * ease(t))
def _target(s): H, W = U3(MAIN[0]), U3(MAIN[1]); L = np.linalg.norm(W - H); c = U3(SL(.685, .25, 11.71)); d = c - H; d[2] = math.sqrt(max(0, L * L - d[0] ** 2 - d[1] ** 2)); m = U3((s, 1, 1)); return _axis((W - H) * m, d * m)
def level(s):
    """Колесо доворачивается в плоскость борта."""
    x, a = _target(s); R = _rod(x, a); n = R.T @ U3((s * DV, -DU, 0)); y, b = _axis((s, 0, 0), n); return lambda t: _rod(y, b * ease(t))
