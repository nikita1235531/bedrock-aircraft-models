"""Су-34: размеры по чертежу Су-34, вид и окраска по модели Sukhoi Su-34 Fullback. 16 юнитов = 1 метр, нос в -Z, правый борт +X.
Точки записаны в метрах в осях семейства Су-27: x от оси, y от земли Су-27 (Су-34 стоит на LIFT выше), s от носа Су-27, поэтому нос Су-34 начинается с -1.1."""
import numpy as np, math, random
from bbkit import *
from parts import *

SX = (-1, 1); S0 = 10.4
LIFT = .25; Yg = lambda y: (y + LIFT) * 16
V = lambda x, y, s: (x * 16, Yg(y), (s - S0) * 16); W_ = lambda x, y, z: V(x, y - LIFT, z + 9.25)                              # W_ — точка кабины: y от земли, z в блоках
zs = lambda s: (s - S0) * 16
O = 'skin'; tint('skin', '4f9498'); tint('low', '5f9fa1'); tint('white', 'e4e7e8'); tint('radome', '596065'); tint('trim', '5c939b'); tint('dash', '4d666c'); tint('steel', '74787b'); tint('hot', '5d5a56'); tint('bare', '5a5550'); tint('frame', '6b6e69'); tint('cover', '4f9498'); tint('hub', '6d9070'); tint('seat', '46433f'); tint('leg', '9aa5a8'); tint('well', '8b9aa2'); tint('orange', 'c8622a')
material('blk', '434343 353535 353535 2b2b2b 2b2b2b 232323 232323 1c1c1c'); material('pult', '3a3b3d 2e2f31 2a2b2d 1f2022 1f2022 17181a 17181a 0e0f10'); material('soot', '6a6d70 4d5053 44474a 3a3d40 34373a 2a2c2f 222427 141517')
# ---- кабина: глаза, подушка, пол, доска — впереди лётчик, сзади оператор
EY_ = 55.0; EZ = zs(4.53); SEATX = 6.2; FL = 37.3; CREW = [dict(n='pilot', eye=(-SEATX, EY_, EZ)), dict(n='operator', eye=(SEATX, EY_, EZ))]
# ---- шасси
MAIN = (V(2.13, 2.30, 13.10), V(2.13, .18, 13.10), 7.44, 5.2); WHX, WHZ = .27 * 16, .485 * 16; NOSE = (V(0, 1.95, 5.63), V(0, .09, 5.63), 5.4, 3.0)
SEAMS = []
def soft(p, mask, k, w=.6):
    """Тон вполсилы: на светлой обшивке швы тонкие, а не выбитые."""
    I = p.img[..., :3]; I[mask] = (I[mask] * (1 - w) + np.array(hx(p.m[k]) if isinstance(p.m[k], str) else p.m[k]) * w).astype(np.uint8)
U3 = lambda a: np.array(a, float)
def _orth(to3):
    o = U3(to3(0, 0)); a = U3(to3(1, 0)) - o; b = U3(to3(0, 1)) - o; u = a / np.linalg.norm(a); v = b - u * (b @ u); return o, u, v / np.linalg.norm(v)
def sheet(P, to3, out, H=(), mat=O, tone='a', k=1., seams=(), bolts=(), nests=(), art=None, rim=True, hrim=True):
    """Плоский лист любого наклона: у каждого ребра своя кромка в пиксель, у проёма обратная. P и H — контуры в двух координатах,
    to3 — точка модели. seams — ('x'|'y'|'z', координата), bolts — точки (a, b), nests — рамки (a0, b0, a1, b1)."""
    o, u, v = _orth(to3); q2 = lambda p: ((U3(p) - o) @ u, (U3(p) - o) @ v); F = []; E = []
    def edges(R, sg):
        c = np.mean(R, 0); n = len(R)
        for i in range(n):
            a, b = U3(R[i]), U3(R[(i + 1) % n]); d = (b - a) / np.linalg.norm(b - a); m = np.array([d[1], -d[0]]); m = m if m @ ((a + b) / 2 - c) > 0 else -m
            if min(abs(m[0]), abs(m[1])) > .3: continue                                     # косая кромка без лесенки: её даёт форма
            w = (u * m[0] + v * m[1]) * sg; q = w[1] - w[2] * .6 - w[0] * .25; E.append((m, m @ a, sg, 'h1' if q > 0 else 's1', a, b))
    P2 = [q2(to3(*p)) for p in P]; rim and edges(P2, 1)
    for h in H: hrim and edges([q2(to3(*p)) for p in h], -1)
    N2 = [[q2(to3(*c)) for c in ((a0, b0), (a1, b0), (a1, b1), (a0, b1))] for a0, b0, a1, b1 in nests]
    def d(p):
        p.fill(tone); X, Y, Z = where(p); W = np.stack([X - o[0], Y - o[1], Z - o[2]], -1); A, B = W @ u, W @ v; C = dict(x=X, y=Y, z=Z)
        if k != 1: shade(p, k)
        for ax, c in seams: tone_at(p, line_at(C[ax], c), 's1'); tone_at(p, line_at(C[ax], c + (1 if ax != 'y' else -1)), 'h1')
        for R in N2:
            a = [r[0] for r in R]; b = [r[1] for r in R]; a0, a1, b0, b1 = min(a), max(a), min(b), max(b); i = (A > a0) & (A < a1) & (B > b0) & (B < b1); up = v[1] - v[2] * .3 >= 0
            for M_, lit in ((B > b1 - 1.04, not up), (B < b0 + 1.04, up), (A < a0 + 1.04, (u[2] + u[0] * .4) < 0), (A > a1 - 1.04, (u[2] + u[0] * .4) >= 0)): tone_at(p, i & M_, 'h1' if lit else 's1')
        for m, c, sg, t, a, b in sorted(E, key=lambda e: e[3] == 'h1'):
            D = c - (A * m[0] + B * m[1]); D = D if sg > 0 else -D; l = b - a; T = ((A - a[0]) * l[0] + (B - a[1]) * l[1]) / (l @ l); tone_at(p, (D < 1.02) & (D > -.6) & (T > -.02) & (T < 1.02), t)
        for b in bolts: p.px(*at(p, *to3(*b)), 's1')
        if art: art(p)
    for q in (holed(P, *H) if H else [P]): F.append(f([to3(*a) for a in q], out, mat, d, bevel=False))
    return F
side = lambda x: (lambda z, y: (x, y, z))          # лист борта: (z, y)
flat = lambda y: (lambda x, z: (x, y, z))          # крыша или пол: (x, z)
wall = lambda z: (lambda x, y: (x, y, z))          # перед или корма: (x, y)
rect = lambda a, b, c, d: [(a, b), (c, b), (c, d), (a, d)]
def box(B, a, b, mat=O, deco=None, hide='', **kw): return B.box(a, b, mat, deco, hide=hide, **kw)
def grille(p, step=2):
    """Чёрная решётка в ровной рамке: ламель светлая, под ней щель."""
    g = M['grate']; p.panel(0, 0, p.w, p.h, sunk=True)
    for j in range(1, p.h - 1):
        for i in range(1, p.w - 1): p.px(i, j, g['h1' if j % step == 1 else 'd'])
_mesh = Model.mesh
def _finish(p):
    """Грань, что осталась одним цветом: светлая кромка сверху, тёмная снизу, на ступень от своего тона."""
    I = p.img[..., :3]
    if p.w * p.h < 6 or min(p.w, p.h) < 2 or (I != I[0, 0]).any() or getattr(p, 'done', False): return
    c = tuple(int(v) for v in I[0, 0]); R = [p.m[k] for k in TONES]; i = next((j for j, r in enumerate(R) if tuple(r) == c), None)
    if i is None: return
    up = next((r for r in R[i::-1] if tuple(r) != c), c); lo = next((r for r in R[i:] if tuple(r) != c), c); I[0] = up; I[-1] = lo
    if p.w * p.h > 60 and p.w > 6 and p.h > 6: I[p.h // 2] = lo
def mesh(s, name, faces, origin=(0, 0, 0), rot=(0, 0, 0)):
    _mesh(s, name, [q | dict(deco=lambda p, d=q.get('deco'), m=q.get('mat'): (d(p) if d else None, None if m in (O, 'low', 'white') else _finish(p), camo(p, m), [p.img.__setitem__((g, slice(0, 3)), c) for g, c in getattr(p, 'dots', ())])) for q in faces], origin, rot)
Model.mesh = mesh

# ---------------------------------------------------------------- обшивка: грани между сечениями
def _dist(p, a, b):
    X, Y, Z = where(p); P = np.stack([X, Y, Z], -1); a, b = U3(a), U3(b); d = b - a; t = np.clip(((P - a) @ d) / (d @ d), 0, 1); return np.linalg.norm(P - a - t[..., None] * d, axis=-1)
# ---------------------------------------------------------------- раскладка листов обшивки: одна на весь самолёт, поэтому стык граней рисунок не рвёт
ZONE = ['hull']; LAY = {}
class zone:
    """with zone('wing'): своя раскладка для поворотной панели."""
    def __init__(s, n): s.n = n
    def __enter__(s): s.o = ZONE[0]; ZONE[0] = s.n
    def __exit__(s, *a): ZONE[0] = s.o
def layout(key, W, H):
    """Листы разного размера вразбежку: под швом свет, на шве тень, рядом ряд заклёпок, кое-где лючок с цветной меткой."""
    if key in LAY: return LAY[key]
    r = random.Random(key); D = np.ones((W, H)); S = []; dots = []
    def rec(a, b, p, q, d):
        w, h = b - a, q - p
        if (w < 28 and h < 20) or d > 9 or (d > 3 and w < 42 and h < 28 and r.random() < .22):
            D[a:b, p:q] *= r.choice((1, 1, 1, 1.02, .98))
            if w > 12 and h > 9 and r.random() < .34:
                i, j = r.randint(4, 6), r.randint(4, 5); x, y = r.randint(a + 3, max(a + 3, b - i - 2)), r.randint(p + 3, max(p + 3, q - j - 2)); D[x:x + i, y:y + j] = .84; D[x + 1:x + i - 1, y + 1:y + j - 1] = 1
                if r.random() < .10: dots.append((x + 1, y + 1, r.choice(((196, 62, 52), (206, 170, 58)))))
            return
        if w * .8 > h or h < 13: s = round(a + w * r.uniform(.34, .66)); S.append((0, s, p, q, r.random() < .6)); rec(a, s, p, q, d + 1); rec(s, b, p, q, d + 1)
        else: s = round(p + h * r.uniform(.36, .64)); S.append((1, s, a, b, r.random() < .6)); rec(a, b, p, s, d + 1); rec(a, b, s, q, d + 1)
    rec(0, W, 0, H, 0)
    for ax, s, a, b, riv in S:
        T = D if ax == 0 else D.T
        if s + 1 < T.shape[0]: T[s + 1, a:b] = 1.055
        T[s, a:b] = .79
        if riv and s >= 2: T[s - 2, a + 2:b:4] = .87
    LAY[key] = D, dots; return LAY[key]
def plates(p, X, Y, Z):
    n = p.nrm; k = int(np.argmax(np.abs(n) * (1, 1.0, .6)))
    if k == 2: return
    if k == 1: key, a, b, W, H = ZONE[0] + (' top' if n[1] > 0 else ' low'), Z + 230, np.abs(X), 460, 170
    else: key, a, b, W, H = ZONE[0] + ' side', Z + 230, Y, 460, 130
    D, dots = layout(key, W, H); i, j = np.clip(np.floor(a + 1e-3).astype(int), 0, W - 1), np.clip(np.floor(b + 1e-3).astype(int), 0, H - 1); q = PLAIN(X, Y, Z); m = np.where(q, 1, D[i, j]); p.img[..., :3] = np.clip(p.img[..., :3] * m[..., None], 0, 255).astype(np.uint8)
    p.dots = [(((i == x) | (i == x + 1)) & (j == y) & ~q, c) for x, y, c in dots]
def skin(edges=(), seams=None, rows=True, k=1., tone='a', xs=(), ys=()):
    """Лист самолётной обшивки: ровный тон и раскладка листов по координатам."""
    def d(p): p.fill(tone); X, Y, Z = where(p); plates(p, X, Y, Z)
    return d
PLAIN = lambda X, Y, Z: Z < zs(2.12)                                                          # белый обтекатель гладкий
def patch4(F, Q, out, mat=O, edges=(), deco=None, w=.9, **kw):
    """Четырёхугольник обшивки: плоский одним листом, кривой двумя треугольниками. edges — рёбра (a, b, тон): вдоль них своя узкая грань, поэтому на косой кромке нет лесенки."""
    Q = [U3(q) for q in Q]; Q = [q for i, q in enumerate(Q) if np.linalg.norm(q - Q[i - 1]) > .02]
    if len(Q) < 3: return
    d = deco or skin(**kw); out = U3(out)
    def rim(t):                                                                              # кромка-полоска: рисунок листов идёт через неё
        def e(p): p.fill('a'); X, Y, Z = where(p); deco is None and plates(p, X, Y, Z); shade(p, 1.07 if t[0] in 'hc' else .90)
        return e
    def put(T, d_):
        m = np.cross(U3(T[1]) - T[0], U3(T[2]) - T[0]); l = np.linalg.norm(m)
        if l > .05: F.append(f([tuple(q) for q in T], tuple(m if m @ out > 0 else -m), mat, lambda p: (setattr(p, 'poly', [U3(q) for q in T]), d_(p)), bevel=False, grid=True))
    if len(Q) == 4:
        for a, b, t in edges:                                                                # ребро режется вдоль себя на ширину w
            a, b = U3(a), U3(b); e = next((i for i in range(4) if min(np.linalg.norm(Q[i] - a) + np.linalg.norm(Q[(i + 1) % 4] - b), np.linalg.norm(Q[i] - b) + np.linalg.norm(Q[(i + 1) % 4] - a)) < .1), None)
            if e is None: continue
            A, B, C, D = Q[e], Q[(e + 1) % 4], Q[(e + 2) % 4], Q[(e + 3) % 4]; dr = (B - A) / np.linalg.norm(B - A)
            def cutp(p, q): v = q - p; h = np.linalg.norm(v - dr * (v @ dr)); return p + v * (w / h) if h > w * 2.2 else None
            A2, B2 = cutp(A, D), cutp(B, C)
            if A2 is None or B2 is None: continue
            put([A, B, B2, A2], rim(t)) if abs((A2 - A) @ np.cross(B - A, B2 - A)) < .05 else [put(T, rim(t)) for T in ([A, B, B2], [A, B2, A2])]
            Q[e], Q[(e + 1) % 4] = A2, B2
    n = np.cross(Q[1] - Q[0], Q[2] - Q[0]); L = np.linalg.norm(n)
    if len(Q) == 3 or (L > 1e-6 and abs((Q[3] - Q[0]) @ n / L) < .10): T = [Q]
    else: T = [Q[:3], [Q[0], Q[2], Q[3]]] if np.linalg.norm(Q[0] - Q[2]) < np.linalg.norm(Q[1] - Q[3]) else [[Q[0], Q[1], Q[3]], Q[1:]]
    for t in T: put(t, d)
def hull_loft(F, ST, skip=lambda k, i: False, mat=None, closed=True, sides=SX, lit=(), dark=(), **kw):
    """ST — [(s, [(x, y), ...])] правая половина сверху вниз. skip(номер пояса, номер грани) пропускает проём."""
    for k, ((s0, A), (s1, B)) in enumerate(zip(ST, ST[1:])):
        n = len(A); c = np.mean([V(x, y, s0) for x, y in A], 0)
        for i in range(-1, n):
            if i in (-1, n - 1):
                if not closed or skip(k, i): continue
                j = 0 if i < 0 else n - 1; q = [V(-A[j][0], A[j][1], s0), V(A[j][0], A[j][1], s0), V(B[j][0], B[j][1], s1), V(-B[j][0], B[j][1], s1)]; patch4(F, q, (0, 1 if i < 0 else -1, 0), (mat or (lambda y: O if y > -.35 else 'low'))(1 if i < 0 else -1), **kw); continue
            if skip(k, i): continue
            for s in sides:
                a, b, d, e = V(s * A[i][0], A[i][1], s0), V(s * A[i + 1][0], A[i + 1][1], s0), V(s * B[i + 1][0], B[i + 1][1], s1), V(s * B[i][0], B[i][1], s1); m = np.cross(U3(b) - a, U3(d) - a); m = m if m @ (s, 0, 0) > 0 or (abs(m[0]) < 1e-6) else -m
                o = U3((s * (A[i][1] - A[i + 1][1] + B[i][1] - B[i + 1][1]), (A[i + 1][0] - A[i][0]) + (B[i + 1][0] - B[i][0]), 0)); o = o if np.linalg.norm(o) > 1e-6 else U3((s, 0, 0)); ny = o[1] / np.linalg.norm(o)
                patch4(F, [a, b, d, e], o, (mat or (lambda y: O if y > -.35 else 'low'))(ny), edges=[(a, e, 'h1')] if i in lit else [(b, d, 's1')] if i in dark else [], **{'k': .94 if (k + i) % 2 else 1.} | kw)
def tube_loft(F, ST, mat=O, cap0=None, cap1=None, **kw):
    """Замкнутая труба по сечениям ((x, y), ...) на станциях s; крышки — краска или None."""
    R = [[V(x, y, s) for x, y in h] for s, h in ST]
    for A, B in zip(R, R[1:]):
        c = np.mean(A + B, 0); n = len(A)
        for i in range(n):
            j = (i + 1) % n; o = np.mean([A[i], A[j], B[j], B[i]], 0) - c; o[2] = 0; hi = A[i][1] + B[i][1] > A[j][1] + B[j][1]; e0, e1 = ((A[i], B[i]), (A[j], B[j])) if hi else ((A[j], B[j]), (A[i], B[i]))
            patch4(F, [A[i], A[j], B[j], B[i]], o, mat if not callable(mat) else mat(o[1] / max(1e-6, np.linalg.norm(o))), edges=[(*e0, 'h1'), (*e1, 's1')], **kw)
    for R_, m_, z in ((R[0], cap0, -1), (R[-1], cap1, 1)):
        if m_: F.append(f(R_, (0, 0, z), m_, lambda p: (p.fill('a'), p.edge()), bevel=False))
def plate3(Q, out, **kw):
    """sheet по точкам в пространстве: a, b — вправо и вверх по самому листу."""
    Q = [U3(q) for q in Q]; n = np.cross(Q[1] - Q[0], Q[2] - Q[0]); n = n / np.linalg.norm(n); n = n if n @ U3(out) > 0 else -n; u = np.cross((0, 1, 0), n); u = u / np.linalg.norm(u) if np.linalg.norm(u) > .2 else U3((1, 0, 0)); v = np.cross(n, u); o = Q[0]
    to3 = lambda a, b: tuple(o + u * a + v * b); P = [((q - o) @ u, (q - o) @ v) for q in Q]; return P, to3, n, (lambda **k: sheet(P, to3, tuple(n), **k))
def airfoil(F, xs, Z, H, Y, side, top=O, low='low', caps=(True, True), seams=(), xs_=(), ys=(), fmap=None):
    """Плоскость крыла: xs — разрезы по размаху, Z(x) — точки хорды от носка назад, H(x) — полутолщины, Y(x) — высота. В метрах."""
    M_ = fmap or (lambda x, y, s: V(side * x, y, s)); R = [[(M_(x, Y(x) + h, z), M_(x, Y(x) - h, z)) for z, h in zip(Z(x), H(x))] for x in xs]; up = U3(M_(xs[0], Y(xs[0]) + 1, 9)) - M_(xs[0], Y(xs[0]), 9)
    for A, B in zip(R, R[1:]):
        n = len(A)
        for i in range(n - 1):
            for q, o, m, t in ((0, up, top, 1), (1, -up, low, 0)):
                e = []; i == 0 and e.append((A[0][q], B[0][q], 'h1')); i == n - 2 and e.append((A[-1][q], B[-1][q], 's1')); patch4(F, [A[i][q], B[i][q], B[i + 1][q], A[i + 1][q]], o, m, edges=e, seams=seams, xs=xs_, ys=ys, k=1. if i % 2 == 0 else .95)
        for i, o in ((0, (0, 0, -1)), (n - 1, (0, 0, 1))): patch4(F, [A[i][0], B[i][0], B[i][1], A[i][1]], o, top, deco=lambda p, i=i: p.fill('h1' if i == 0 else 's1'))
    for q, c, s_ in ((R[0], caps[0], -1), (R[-1], caps[1], 1)):
        if c:
            d = U3(R[-1][0][0]) - R[0][0][0]; P = [a for a, b in q] + [b for a, b in q[::-1]]
            for i in range(len(q) - 1): patch4(F, [q[i][0], q[i + 1][0], q[i + 1][1], q[i][1]], d * s_, top, deco=lambda p: p.fill('b'))
def gpane(F, Q, out, fr, mat=O, glint=True, t=.6):
    """Стекло фонаря на всю грань. fr — ширина рамы у каждого ребра (0 — стык стёкол без рамы). Рама, кант и блики — узкие плоские грани с двух сторон."""
    Q = [U3(q) for q in Q]; n = np.cross(Q[1] - Q[0], Q[2] - Q[0]); n /= np.linalg.norm(n); n = n if n @ U3(out) > 0 else -n; u = Q[1] - Q[0]; u /= np.linalg.norm(u); v = np.cross(n, u); o = Q[0]; N = len(Q); P = [np.array([(q - o) @ u, (q - o) @ v]) for q in Q]; c = np.mean(P, 0); T = lambda p, h: tuple(o + u * p[0] + v * p[1] + n * h)
    def inset(W):
        L = []
        for i in range(N): d = P[(i + 1) % N] - P[i]; d = d / np.linalg.norm(d); m = np.array([-d[1], d[0]]); m = m if m @ (c - P[i]) > 0 else -m; L.append((P[i] + m * W[i], d))
        R = []
        for i in range(N): (a, d), (b, e) = L[i - 1], L[i]; R.append(a + d * np.linalg.solve(np.stack([d, -e], 1), b - a)[0])
        return R
    fr = [w if w is not None else -1 for w in fr]; W = [max(0, w) for w in fr]; A, B = inset(W), inset([w + .55 if w > 0 else .3 if w == 0 else 0 for w in fr]); I_ = inset([-.22 if w > 0 else 0 for w in fr])      # None — ребро без канта: середина одного стекла
    for i in range(N):
        j = (i + 1) % N; e = np.mean([Q[i], Q[j]], 0) - np.mean(Q, 0); hi = e[1] > .2 * np.linalg.norm(e)
        if fr[i] < 0: continue
        if fr[i]: F.append(f([T(P[i], 0), T(P[j], 0), T(A[j], 0), T(A[i], 0)], tuple(n), 'frame', lambda p, hi=hi: p.fill('h1' if hi else 'a'), bevel=False)); F.append(f([T(I_[i], -t), T(I_[j], -t), T(A[j], -t), T(A[i], -t)], tuple(-n), 'trim', lambda p, hi=hi: p.fill('a' if hi else 's1'), bevel=False)); F.append(f([T(A[i], 0), T(A[j], 0), T(A[j], -t), T(A[i], -t)], tuple(u * (c - (A[i] + A[j]) / 2)[0] + v * (c - (A[i] + A[j]) / 2)[1]), 'trim', tone='s2', bevel=False))
        for s, h in ((-1, -.16),): F.append(f([T(A[i], h), T(A[j], h), T(B[j], h), T(B[i], h)], tuple(n * s), 'glass', lambda p, hi=hi: p.fill('h2' if hi else 'b'), bevel=False))
    def tint_(p):                                                                            # лист стекла виден только снаружи: лётчику обзор не закрывает
        p.fill('55626a'); p.img[..., 3] = 96
    F.append(f([T(q, -.15) for q in B], tuple(n), 'glass', tint_, bevel=False))
    if glint:                                                                                # два косых блика у верхнего переднего угла
        up = np.array([u @ (0, 1, 0), v @ (0, 1, 0)]); up = up / np.linalg.norm(up) if np.linalg.norm(up) > .15 else np.array([u @ (0, 0, -1), v @ (0, 0, -1)]); r = np.array([up[1], -up[0]]); hx = [(p - c) @ r for p in B]; hy = [(p - c) @ up for p in B]; y0, y1 = min(hy) * .55, max(hy) * .75; W = (max(hx) - min(hx)) * .5
        for x0, w in ((-W * .45, 1.1), (-W * .45 + 2, .5)):
            G = lambda x0, w, y0: [c + r * (x0 + a) + up * y for a, y in ((0, y0), (w, y0), (w + (y1 - y0) * .5, y1), ((y1 - y0) * .5, y1))]
            F.append(f([T(g, -.08) for g in G(x0, w, y0)], tuple(n), 'glass', tone='h1', bevel=False)); k = np.sign(r @ (u[2], v[2])) or 1; F.append(f([T(g, -.16) for g in G(k * W * .72 + x0 * .3, w * .35, y1 * .1)], tuple(-n), 'glass', tone='h1', bevel=False))      # изнутри блик тонкий и сзади, обзору не мешает

def noise(u, v, k): return np.sin(1.15 * u + 1.25 * np.sin(.95 * v + k) + k) + np.sin(1.1 * v + 1.2 * np.sin(1.25 * u + 2 * k) + 1.9 * k) + .22 * np.sin(4.1 * u + 2.7 * v + k)
def camo(p, mat):
    """Бирюзовый верх с тёмными и светлыми пятнами, белый нос, бурое поле перед стеклом, белые верхушки килей. Всё по координатам модели."""
    if mat not in (O, 'low'): return
    X, Y, Z = where(p); x, y, s = X / 16, Y / 16 - LIFT, Z / 16 + S0; A = np.abs(x); n = getattr(p, 'nrm', (0, 1, 0)); I = p.img[..., :3]
    def to(m, t, to_=None): I[m] = np.clip(I[m] * (np.array(M[t]['a'] if to_ is None else to_, float) / np.array(M[mat]['a'], float)), 0, 255).astype(np.uint8)
    mul = lambda m, k: I.__setitem__(m, np.clip(I[m] * k, 0, 255).astype(np.uint8)); w = s < 2.12; fin = abs(n[0]) > .8 and np.median(A) > 1.7 and np.median(y) > 2.7 and np.median(s) > 13
    if mat == 'low':
        c = ~w; u, v = x * 1.3, s * 1.2; d = c & (noise(u, v, 2.2) > .95); to(d, None, (118, 172, 168))
        if abs(n[0]) > .8 and 1.5 < np.median(A) < 1.7: e = s - (8.22 + (2.24 - y) * 1.42); m = (e > .16) & (e < .34) & (y > 1.4) & (y < 2.0); I[m] = (204, 168, 58); I[m & (np.mod(np.floor(Y), 4) < 2)] = (52, 50, 48)
    else:
        u, v = (y * 1.5 + x * .9, s * 1.35) if fin or abs(n[0]) > .6 else (x * 1.4 + y * .8, s * 1.35); tip = fin & (y > 5.64); le = fin & (y > 2.9) & (y < 4.1) & (s < 14.55 + (y - 2.9) * .85); brown = (s >= 2.12) & (s < 4.05) & (y > 2.20 + (s - 2.12) * .125) & (np.median(s) < 4.4)
        c = ~(tip | le | w | brown); d = c & (noise(u, v, .6) > .62); e = c & ~d & (noise(u, v, 3.4) > 1.0); d = np.where(fin & (y > 2.7), c & (noise(u, v, .6) < 1.1), d); e = e & ~d
        to(d, None, (54, 120, 126)); to(e, None, (122, 180, 174)); to(tip | le, None, (134, 136, 132)); to(brown, None, (80, 78, 72))
        if not fin and n[1] > .5:
            m = (A < .13) & (s > 6.6) & (s < 6.86); I[m] = (150, 154, 150); g = (74, 77, 75); I[(x > 1.02) & (x < 1.42) & (s > 5.75) & (s < 6.55) & (x < 1.10 + (s - 5.75) * .5)] = g                  # бронелист у пушки и решётки за ним
            for q in range(5): I[(x > 1.14) & (x < 1.32) & (s > 6.65 + q * .24) & (s < 6.81 + q * .24)] = g
            I[(x > 1.0) & (x < 1.36) & (s > 7.9) & (s < 8.1)] = g; I[(x > 1.0) & (x < 1.14) & (s > 8.18) & (s < 8.4)] = g
            for a, b0 in ((.62, 7.2), (-.62, 7.2), (.62, 7.7)): m = (np.abs(x - a) < .12) & (s > b0) & (s < b0 + .34); mul(m & (np.mod(np.floor(Z), 2) == 0), .55)
            for a0, b0 in ((1.25, 10.9), (.95, 12.6), (1.5, 13.9), (3.0, 13.1), (4.6, 14.6), (2.6, 12.0)): I[(A > a0) & (A < a0 + .19) & (np.floor(Z) == math.floor(zs(b0)))] = (190, 74, 62)
            m = (A > 1.0) & (A < 1.7) & (s > 11.4) & (s < 12.3); e = m & ~((A > 1.07) & (A < 1.63) & (s > 11.47) & (s < 12.23)); I[e & (np.mod(np.floor(X) + np.floor(Z), 4) < 2)] = (176, 66, 58)
        elif not fin and abs(n[0]) > .5:
            for b0, c0 in ((4.6, 2.45), (5.6, 2.5), (6.6, 2.55), (7.6, 2.5)): I[(s > b0) & (s < b0 + .19) & (np.floor(Y) == math.floor(Yg(c0)))] = (196, 162, 60)
    m = (s > 3.10) & (s < 3.42) & (y > 2.10) & (y < 2.36) & (A > .8); I[m] = (158, 162, 158)                                                          # панель на борту носа
    if w.any(): to(w, None, (160, 164, 161))
