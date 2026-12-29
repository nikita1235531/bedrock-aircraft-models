"""МиГ-29 (9-12): размеры с трёхпроекционного чертежа и общие функции. 16 юнитов = 1 метр, нос в -Z, правый борт +X.
Точки фюзеляжа записаны в метрах: x от оси, y от земли, s от кончика носа."""
import numpy as np, math, random
from bbkit import *
from parts import *

SX = (-1, 1); S0 = 8.22
V = lambda x, y, s: (x * 16, y * 16, (s - S0) * 16)
O = 'skin'; tint('skin', 'c0c4c1'); tint('low', 'a0a2a1'); tint('camo', '93b2a4'); tint('radome', '535d5f'); tint('trim', '3c4043'); tint('dash', '56636b'); tint('white', 'c9cdc8'); tint('amber', 'd9801f'); tint('hot', '56595c'); tint('steel', '74787b'); tint('frame', '8f9a95')
material('blk', '434343 353535 353535 2b2b2b 2b2b2b 232323 232323 1c1c1c'); material('pult', '3a3b3d 2e2f31 2a2b2d 1f2022 1f2022 17181a 17181a 0e0f10'); material('soot', '6a6d70 4d5053 44474a 3a3d40 34373a 2a2c2f 222427 141517')
# ---- кабина
EYE = V(0, 2.94, 4.18); CU = EYE[1] - 12.2; FL = 28.2; PZ = V(0, 0, 3.50)[2]       # глаза, подушка, пол, доска
HOOD = V(0, 3.17, 4.95)                                                            # петля фонаря
# ---- шасси: цапфа, ось колеса, радиус, ширина
MAIN = (V(1.39, 1.58, 9.9), V(1.54, .42, 9.9), 6.7, 4.4); NOSE = (V(0, 2.04, 6.1), V(0, .30, 6.1), 4.8, 2.8)
SEAMS = [V(0, 0, s)[2] for s in (2.14, 3.3, 5.2, 6.7, 8.8, 10.1, 11.7, 12.75)]
# лючки с вида сверху, метры (x0, s0, x1, s1): рамка в пиксель, болты по углам
COVERS = [(.66, 7.25, 1.28, 8.0), (.62, 9.05, .98, 9.85), (1.16, 9.05, 1.52, 9.7), (.60, 10.45, .98, 11.35), (1.16, 10.4, 1.5, 11.2), (.62, 12.0, 1.3, 12.45), (-1, 9.2, .26, 9.85), (-1, 6.95, .22, 7.6), (-1, 10.4, .2, 11.0), (-1, 11.8, .19, 12.3), (1.76, 8.95, 2.02, 9.65), (1.02, 8.14, 1.5, 8.56),
          (2.30, 9.4, 2.86, 10.3), (2.3, 10.65, 2.86, 10.95), (3.36, 10.15, 3.92, 10.85), (3.4, 11.12, 3.92, 11.42), (4.36, 11.1, 4.72, 11.5), (5.0, 11.62, 5.3, 12.0), (2.0, 13.85, 2.5, 14.45), (2.85, 14.75, 3.2, 15.35), (1.95, 11.3, 2.4, 11.62), (2.95, 11.62, 3.35, 11.88), (3.75, 11.85, 4.05, 12.05), (4.35, 11.98, 4.65, 12.18), (2.0, 14.72, 2.5, 15.1)]
def soft(p, mask, k, w=.6):
    """Тон вполсилы: на светлой обшивке швы тонкие, а не выбитые."""
    I = p.img[..., :3]; I[mask] = (I[mask] * (1 - w) + np.array(hx(p.m[k]) if isinstance(p.m[k], str) else p.m[k]) * w).astype(np.uint8)
BLOBS = [(-.8, 8.5, .85, 1.9, -14), (1.35, 7.3, .75, 1.1, 25), (1.15, 10.4, .5, 1.6, 0), (-2.5, 9.8, 1.0, .95, 35), (-3.6, 11.4, 1.5, .62, 14), (2.7, 9.8, .6, 1.7, -30), (3.7, 11.4, .8, .75, -20), (.05, 12.6, .40, 1.5, 0),
         (-1.0, 11.2, .5, 1.1, 10), (1.0, 12.9, .3, .6, 0), (-2.5, 14.4, .55, .75, 25), (3.0, 15.1, .75, .5, -25)]          # пятна сверху: x, s, полуоси, поворот
def camo(p, mat):
    """Двухцветная окраска по координатам модели, поэтому пятно переходит с листа на лист без разрыва."""
    if mat not in (O, 'low'): return
    X, Y, Z = where(p); x, y, s = X / 16, Y / 16, Z / 16 + S0; n = getattr(p, 'nrm', (0, 1, 0)); I = p.img[..., :3]
    def to(mask, m): I[mask] = np.clip(I[mask] * (np.array(M[m]['a'], float) / np.array(M[mat]['a'], float)), 0, 255).astype(np.uint8)
    w = np.sin(x * 1.9 + s * 1.25) * .26 + np.sin(s * 1.7 - x * 2.6) * .20; edge = np.interp(s, (2.05, 3.62, 4.95, 5.75, 8.3), (.49, .70, 1.02, 1.20, 1.66)); g = np.zeros(x.shape, bool)
    fin = abs(n[0]) > .8 and np.median(s) > 10.6 and np.median(y) > 2.12
    if fin: g = (s - 12.0) * .5 + (y - 2.2) * .75 + w > .32
    elif n[1] > -.3 and mat == O:
        g = (s > 2.42) & (s < 6.6 + np.sin(x * 2.2) * .7) & (y > 1.99 + w * .15)
        for a, b, u, v, t in BLOBS: c_, s_ = math.cos(math.radians(t)), math.sin(math.radians(t)); dx, dy = x - a, s - b; g |= (((dx * c_ + dy * s_) / u) ** 2 + ((dy * c_ - dx * s_) / v) ** 2 < 1 + w * 1.7) & (y > np.where(np.abs(x) < 1.64, 1.95, 1.925 - (np.abs(x) - 1.64) * .077)) & (s > 6)
    to(g, 'camo')
def covers(p, X, Z):
    A = np.abs(X)
    for a, b, c, d in COVERS:
        a, c = a * 16, c * 16; b, d = V(0, 0, b)[2], V(0, 0, d)[2]; i = (A > a) & (A < c) & (Z > b) & (Z < d)
        if not i.any(): continue
        tone_at(p, (A > max(0, a) - 1.3) & (A < c + 1.3) & (Z > b - 1.3) & (Z < d + 1.3), 'a')           # заклёпки под лючком и вплотную к нему убираются
        soft(p, i & ((A > c - 1.02) | (Z > d - 1.02) | (A < a + 1.02) & (a > 0) | (Z < b + 1.02)), 's1', .55)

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
# ---------------------------------------------------------------- раскладка обшивки: швы, лючки и ряды заклёпок стоят там же, где у настоящей машины (по трёхпроекционному чертежу)
# ('S', станция, от, до[, 1]) — поперечный шов; ('L', x или y, от s, до s[, 1]) — продольный; ('R', s0, v0, s1, v1) — лючок; 1 — рядом видимый ряд заклёпок. Метры.
PANELS = {
 'top': [('S', 2.3, 0, 0.52), ('S', 5.85, 0, 1.1), ('S', 8.1, 0, 1.62), ('S', 9.1, 0, 1.62, 1), ('L', 0.42, 8.1, 13.0), ('S', 9.86, 0.42, 1.62, 1), ('S', 10.45, 0, 1.62, 1), ('L', 1.2, 10.5, 13.1), ('S', 11.78, 0.35, 1.62), ('S', 13.12, 0.35, 1.35), ('R', 11.48, 0.35, 11.74, 0.72), ('R', 12.2, 1.0, 12.46, 1.28), ('R', 12.2, 0.35, 12.46, 0.68), ('L', 1.62, 8.2, 14.0), ('L', 3.48, 9.5, 12.0), ('L', 4.7, 10.6, 12.3), ('R', 10.75, 2.3, 11.05, 2.5), ('R', 11.4, 4.9, 11.7, 5.1)], 
 'side': [('S', 2.0, 1.5, 2.5), ('S', 3.32, 1.5, 2.5), ('S', 4.6, 1.55, 2.7), ('S', 5.78, 1.55, 2.9), ('L', 2.15, 2.0, 4.6), ('R', 2.14, 2.02, 2.38, 2.26), ('R', 2.55, 2.0, 2.82, 2.3), ('S', 7.0, 1.0, 1.85), ('L', 1.32, 7.0, 10.2), ('S', 10.22, 1.0, 1.85), ('S', 12.8, 1.1, 1.85), ('R', 12.05, 1.2, 12.28, 1.48), ('L', 2.76, 12.2, 13.6), ('L', 4.3, 13.6, 14.5)], 
 'low': [('S', 2.3, 0, 0.5), ('S', 3.32, 0, 0.5), ('S', 5.78, 0, 0.9), ('S', 8.1, 0, 1.6), ('S', 10.45, 0, 1.6), ('S', 12.8, 0.35, 1.35), ('L', 0.42, 8.1, 13.0), ('L', 1.3, 8.1, 13.0), ('L', 3.48, 9.5, 12.0), ('L', 4.7, 10.6, 12.3)]}
LAY = {}
def layout(key):
    if key in LAY: return LAY[key]
    D = np.ones((620, 190)); I = lambda s: int(math.floor((s - S0) * 16 + 260 + 1e-3)); J = lambda v: int(math.floor(v * 16 + 1e-3))
    for q in PANELS[key]:
        k, a, b, c = q[:4]; riv = len(q) == 5 and k != 'R'
        if k == 'S': i, u, v = I(a), J(b), J(c); D[i, u:v] = np.minimum(D[i, u:v], .83); riv and D[i - 2, u + 1:v:3].__imul__(.90)
        elif k == 'L': j, u, v = J(a), I(b), I(c); D[u:v, j] = np.minimum(D[u:v, j], .83); riv and D[u + 1:v:3, j + 2].__imul__(.90)
        else: u, v, w, z = I(a), J(b), I(c), J(q[4]); w, z = max(w, u + 3), max(z, v + 3); E = D[u:w + 1, v:z + 1]; E[0] = E[-1] = np.minimum(E[0], .87); E[:, 0] = E[:, -1] = np.minimum(E[:, 0], .87)
    LAY[key] = D; return D
def plates(p, X, Y, Z):
    n = p.nrm; k = int(np.argmax(np.abs(n) * (1, 1.0, .6)))
    if k == 2: return
    D = layout('side' if k == 0 else 'top' if n[1] > 0 else 'low'); i, j = np.clip(np.floor(Z + 260 + 1e-3).astype(int), 0, 619), np.clip(np.floor((Y if k == 0 else np.abs(X)) + 1e-3).astype(int), 0, 189)
    m = np.where(PLAIN(X, Y, Z), 1, D[i, j]); p.img[..., :3] = np.clip(p.img[..., :3] * m[..., None], 0, 255).astype(np.uint8)
ZONE = ['hull']
class zone:
    """with zone('wing'): своя раскладка для поворотной панели."""
    def __init__(s, n): s.n = n
    def __enter__(s): s.o = ZONE[0]; ZONE[0] = s.n
    def __exit__(s, *a): ZONE[0] = s.o
def skin(edges=(), seams=None, rows=True, k=1., tone='a', xs=(), ys=()):
    """Лист самолётной обшивки: ровный тон и раскладка листов по координатам."""
    def d(p): p.fill(tone); X, Y, Z = where(p); plates(p, X, Y, Z)
    return d
PLAIN = lambda X, Y, Z: Z < V(0, 0, 2.05)[2]                                                    # обтекатель гладкий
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
    fr = [w if w is not None else -1 for w in fr]; W = [max(0, w) for w in fr]; A, B = inset(W), inset([w + .55 if w > 0 else 0. if w == 0 else 0 for w in fr]); I_ = inset([-.22 if w > 0 else 0 for w in fr])      # None — ребро без канта: середина одного стекла
    for i in range(N):
        j = (i + 1) % N; e = np.mean([Q[i], Q[j]], 0) - np.mean(Q, 0); hi = e[1] > .2 * np.linalg.norm(e)
        if fr[i] < 0: continue
        if fr[i]: F.append(f([T(P[i], 0), T(P[j], 0), T(A[j], 0), T(A[i], 0)], tuple(n), 'frame', lambda p, hi=hi: p.fill('h1' if hi else 'a'), bevel=False)); F.append(f([T(I_[i], -t), T(I_[j], -t), T(A[j], -t), T(A[i], -t)], tuple(-n), 'trim', lambda p, hi=hi: p.fill('a' if hi else 's1'), bevel=False)); F.append(f([T(A[i], 0), T(A[j], 0), T(A[j], -t), T(A[i], -t)], tuple(u * (c - (A[i] + A[j]) / 2)[0] + v * (c - (A[i] + A[j]) / 2)[1]), 'trim', tone='s2', bevel=False))
        if not fr[i]: continue
        for s, h in (): F.append(f([T(A[i], h), T(A[j], h), T(B[j], h), T(B[i], h)], tuple(n * s), 'glass', lambda p, hi=hi: p.fill('h2' if hi else 'b'), bevel=False))
    def tint_(p):                                                                            # лист стекла виден только снаружи: лётчику обзор не закрывает
        p.fill('2c2d28'); p.img[..., 3] = 132
    F.append(f([T(q, -.15) for q in B], tuple(n), 'glass', tint_, bevel=False))
    if glint:                                                                                # два косых блика у верхнего переднего угла
        up = np.array([u @ (0, 1, 0), v @ (0, 1, 0)]); up = up / np.linalg.norm(up) if np.linalg.norm(up) > .15 else np.array([u @ (0, 0, -1), v @ (0, 0, -1)]); r = np.array([up[1], -up[0]]); hx = [(p - c) @ r for p in B]; hy = [(p - c) @ up for p in B]; y0, y1 = min(hy) * .55, max(hy) * .75; W = (max(hx) - min(hx)) * .5
        for x0, w in ((-W * .45, 1.1), (-W * .45 + 2, .5)):
            G = lambda x0, w, y0: [c + r * (x0 + a) + up * y for a, y in ((0, y0), (w, y0), (w + (y1 - y0) * .5, y1), ((y1 - y0) * .5, y1))]
            F.append(f([T(g, -.08) for g in G(x0, w, y0)], tuple(n), 'glass', tone='h1', bevel=False)); k = np.sign(r @ (u[2], v[2])) or 1; F.append(f([T(g, -.16) for g in G(k * W * .72 + x0 * .3, w * .35, y1 * .1)], tuple(-n), 'glass', tone='h1', bevel=False))      # изнутри блик тонкий и сзади, обзору не мешает

