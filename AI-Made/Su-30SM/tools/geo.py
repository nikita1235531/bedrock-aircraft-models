"""Су-30СМ: размеры по чертежам семейства Су-27, вид и окраска по модели Russian Su-30SM. 16 юнитов = 1 метр, нос в -Z, правый борт +X.
Точки записаны в метрах: x от оси, y от земли, s от кончика носа."""
import numpy as np, math, random
from bbkit import *
from parts import *

SX = (-1, 1); S0 = 10.4
V = lambda x, y, s: (x * 16, y * 16, (s - S0) * 16)
zs = lambda s: (s - S0) * 16
O = 'skin'; tint('skin', '434549'); tint('low', '74a8d4'); tint('white', 'e4e7e8'); tint('radome', '596065'); tint('trim', '6d95ad'); tint('dash', '86afc6'); tint('steel', '74787b'); tint('hot', '6e7073'); tint('bare', '6e7073'); tint('frame', '2a2c30'); tint('cover', '3a3b3e'); tint('hub', '2f6148'); tint('seat', '5f6b3d')
material('blk', '434343 353535 353535 2b2b2b 2b2b2b 232323 232323 1c1c1c'); material('pult', '3a3b3d 2e2f31 2a2b2d 1f2022 1f2022 17181a 17181a 0e0f10'); material('soot', '6a6d70 4d5053 44474a 3a3d40 34373a 2a2c2f 222427 141517')
# ---- кабина: глаза, подушка, пол, доска — впереди лётчик, сзади оператор
CREW = [dict(n='front', eye=(0, 58.4, zs(4.95)), fl=39.4), dict(n='rear', eye=(0, 60.6, zs(6.36)), fl=44.3)]
HOOD = V(0, 4.23, 7.36)        # ось выше и дальше стыка: открываясь, фонарь приподнимается
# ---- шасси
MAIN = (V(2.15, 2.30, 13.1), V(2.26, .475, 13.1), 7.6, 5.2); NOSE = (V(0, 2.34, 7.56), V(0, .34, 7.56), 5.4, 3.0)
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
# ---------------------------------------------------------------- раскладка обшивки: швы, лючки и ряды заклёпок стоят там же, где у настоящей машины (по трёхпроекционному чертежу)
# ('S', станция, от, до[, 1]) — поперечный шов; ('L', x или y, от s, до s[, 1]) — продольный; ('R', s0, v0, s1, v1) — лючок; 1 — рядом видимый ряд заклёпок. Метры.
PANELS = {
 'top': [('S', 2.2, 0, 0.6), ('S', 5.1, 0.3, 0.95), ('L', 0.56, 5.1, 11.5), ('S', 8.38, 0, 1.5, 1), ('L', 1.08, 8.4, 10.4), ('R', 10.42, 1.02, 11.5, 1.98), ('S', 11.5, 0, 2.4), ('L', 2.4, 11.2, 13.7), ('S', 12.55, 0.4, 2.4), ('S', 13.68, 0.3, 2.4), ('L', 1.8, 13.7, 17.4), ('L', 0.6, 13.7, 17.5), ('S', 15.0, 0.6, 1.8, 1), ('S', 16.35, 0.6, 1.8), ('S', 17.2, 0.6, 1.8), ('R', 11.88, 0.45, 12.15, 1.9), ('R', 12.88, 0.45, 13.2, 1.5), ('R', 14.15, 1.05, 14.38, 1.32), ('R', 15.75, 1.2, 16.0, 1.5), ('R', 16.5, 0.75, 16.75, 1.05), ('R', 16.5, 1.3, 16.75, 1.6), ('L', 5.68, 13.7, 15.9), ('R', 13.2, 6.2, 13.6, 6.5), ('R', 14.3, 4.3, 14.6, 4.6), ('R', 12.0, 3.4, 12.3, 3.7)], 
 'side': [('S', 2.65, 1.8, 3.1), ('S', 5.1, 2.0, 3.4), ('L', 2.75, 6.3, 8.4), ('S', 8.42, 2.0, 3.4, 1), ('L', 2.08, 3.6, 8.2), ('S', 9.75, 1.2, 2.0), ('S', 11.3, 1.2, 2.0), ('S', 14.0, 1.3, 2.7), ('L', 2.1, 8.6, 14.0), ('S', 16.4, 1.4, 2.7), ('S', 17.1, 1.4, 2.6), ('R', 14.05, 2.18, 14.32, 2.4), ('R', 14.9, 2.18, 15.08, 2.4), ('R', 15.3, 2.18, 15.52, 2.4), ('L', 2.92, 14.9, 16.5), ('L', 5.3, 16.3, 17.5), ('L', 4.8, 17.0, 17.5), ('R', 15.05, 3.2, 15.35, 3.7), ('R', 16.3, 3.45, 16.55, 3.75)], 
 'low': [('S', 2.65, 0, 0.7), ('S', 5.1, 0, 0.9), ('S', 8.42, 0, 1.6), ('L', 0.56, 5.1, 8.4), ('S', 9.75, 0.6, 1.8), ('S', 11.3, 0.6, 1.8), ('S', 14.0, 0, 2.3), ('S', 16.4, 0.6, 1.8), ('L', 0.62, 9.8, 17.2), ('L', 1.78, 9.8, 17.2), ('L', 2.4, 11.2, 13.7), ('L', 5.68, 13.7, 15.9)]}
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
PLAIN = lambda X, Y, Z: Z < zs(2.53)                                                          # белый обтекатель гладкий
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

BLOBS = [(.3, 5.2, .9, 1.0, 20), (-1.2, 8.3, .7, 1.5, 15), (1.6, 10.6, 1.2, .8, -30), (-2.9, 12.2, 1.3, .9, 25), (.2, 13.2, .6, 1.7, 0), (4.3, 14.2, .9, .8, -20), (-5.2, 14.6, 1.0, .7, 10), (-1.6, 16.2, .6, 1.0, 0), (3.0, 17.6, .7, .8, 30), (1.3, 7.2, .5, .7, 0)]
def camo(p, mat):
    """Тёмный верх, белый нос и верхушки килей, голубой низ с пятнами, светлые отсеки двигателей. Всё по координатам модели."""
    if mat not in (O, 'low'): return
    X, Y, Z = where(p); x, y, s = X / 16, Y / 16, Z / 16 + S0; A = np.abs(x); n = getattr(p, 'nrm', (0, 1, 0)); I = p.img[..., :3]
    def to(m, t): I[m] = np.clip(I[m] * (np.array(M[t]['a'], float) / np.array(M[mat]['a'], float)), 0, 255).astype(np.uint8)
    mul = lambda m, k: I.__setitem__(m, np.clip(I[m] * k, 0, 255).astype(np.uint8)); w = s < 2.53
    if mat == 'low':
        g = np.zeros(x.shape, bool); q = np.sin(x * 1.9 + s * 1.25) * .26 + np.sin(s * 1.7 - x * 2.6) * .20
        for a, b, u, v, t in BLOBS: c_, s_ = math.cos(math.radians(t)), math.sin(math.radians(t)); dx, dy = x - a, s - b; g |= ((dx * c_ + dy * s_) / u) ** 2 + ((dy * c_ - dx * s_) / v) ** 2 < 1 + q * 1.7
        g &= ~((A > .5) & (A < 1.84) & (y < 2.3) & (s > 15.0) & (s < 17.2))                                       # на металл отсеков пятна не заходят
        I[g] = np.clip(I[g] * .25 + np.array((164, 188, 202)) * .75 * (I[g].mean(-1, keepdims=True) / np.mean(M['low']['a'])), 0, 255).astype(np.uint8)
        m = (A > .5) & (A < 1.84) & (y < 2.3) & (s > 15.0) & (s < 17.2); to(m, 'bare')                                # отсеки двигателей снизу
        if abs(n[0]) > .8 and 1.5 < np.median(A) < 1.7: e = s - (8.22 + (2.24 - y) * 1.42); m = (e > .16) & (e < .34) & (y > 1.4) & (y < 2.0); I[m] = (204, 168, 58); I[m & (np.mod(np.floor(Y), 4) < 2)] = (52, 50, 48)          # жёлто-чёрная полоса у заборника
    else:
        if abs(n[0]) > .8 and np.median(A) > 1.7 and np.median(y) > 2.7: to(y > 5.64, 'white')                                                     # киль
        else:
            to((x > .62) & (s > 5.25) & (s < 7.15) & (y > 2.4) & (y < 2.86) & (x > .66 + (s - 5.25) * .10), 'white')                    # белый лист у пушки справа
            if n[1] > .5:
                m = (A < .15) & (s > 11.2) & (s < 11.85); to(m, 'white'); m = (A < .085) & (s > 8.05) & (s < 8.25); to(m, 'white')
                for a, b0 in ((.30, 8.45), (-.30, 8.45), (.12, 8.75)): m = (np.abs(x - a) < .085) & (s > b0) & (s < b0 + .34); to(m, 'white'); mul(m & (np.mod(np.floor(Z), 2) == 0), .62)
                m = (A > 1.0) & (A < 1.7) & (s > 11.4) & (s < 12.3); e = m & ~((A > 1.07) & (A < 1.63) & (s > 11.47) & (s < 12.23)); I[e & (np.mod(np.floor(X) + np.floor(Z), 4) < 2)] = (150, 58, 52)                 # красная рамка люка
            elif abs(n[0]) > .5:
                pass
    if w.any(): to(w, 'white')
