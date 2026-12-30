"""Готовые детали техники поверх bbkit: рисунок листов, люки, триплексы, катки, гусеница под PJM-Vehicles."""
import json, math, random
import numpy as np
from bbkit import M, Paint, f, frustum, loft, ring, rotm

# ---------------------------------------------------------------- рисунок на гранях (передаётся в deco)
def riv(p, *xy):
    """Заклёпка: тёмный пиксель и блик под ним."""
    for x, y in xy: p.px(x, y, 's2'); p.px(x, y + 1, 'h1')

def corners(p, d=2):
    p.rivet((d, d), (p.w - 1 - d, d), (d, p.h - 1 - d), (p.w - 1 - d, p.h - 1 - d))

def lid(p):
    corners(p); p.chip((0, 0), (p.w - 1, 0), (0, p.h - 1))

def seam(p, x=None, y=None, a=1, b=None):
    """Шов листа: тень и свет парой пикселей. x — вертикальный, y — горизонтальный, a..b — от и до."""
    if x is not None: n = (p.h - 1 if b is None else b) - a; p.rect(x, a, 1, n, 's1'); p.rect(x + 1, a, 1, n, 'h1')
    if y is not None: n = (p.w - 1 if b is None else b) - a; p.rect(a, y, n, 1, 's1'); p.rect(a, y + 1, n, 1, 'h1')

def bolts(p, x0, y0, x1=None, y1=None, step=8, gap=3):
    """Ряд парных заклёпок вдоль линии, как на бортах Ajax. Без x1 и y1 — одна пара по горизонтали."""
    if x1 is None: riv(p, (x0, y0), (x0 + gap, y0)); return
    y1 = y0 if y1 is None else y1; n = max(abs(x1 - x0), abs(y1 - y0)); hor = abs(x1 - x0) >= abs(y1 - y0); k = max(1, round((n - gap) / step))
    for i in range(k + 1):
        t = i * (n - gap) / k
        for d in (0, gap): riv(p, (round(x0 + t + d), y0) if hor else (x0, round(y0 + t + d)))

def nest(p, x, y, w, h, n=1):
    """Рамка на листе: канавка, при n=2 ещё поднятая площадка внутри. Больше одной рамки на деталь — уже кружево."""
    for i in range(n):
        if w < 3 or h < 3: break
        p.panel(x, y, w, h, sunk=i % 2 == 0); x += 1; y += 1; w -= 2; h -= 2

def ribs(p, x, y, w, h, vert=False, step=3):
    """Выштампованные рёбра: свет, лист, тень. vert — рёбра стоят вертикально."""
    for i in range(0, (w if vert else h) - 1, step):
        if vert: p.rect(x + i, y, 1, h, 'h1'); p.rect(x + i + 1, y, 1, h, 's1')
        else: p.rect(x, y + i, w, 1, 'h1'); p.rect(x, y + i + 1, w, 1, 's1')

def shade(p, k, test=None):
    """Тон листа: умножить цвет на k там, где test(x, y) истинно. .93–.96 — соседний лист, .8 — тень под нависающей деталью."""
    for y in range(p.h):
        for x in range(p.w):
            if test is None or test(x, y): p.img[y, x, :3] = np.clip(np.round(p.img[y, x, :3] * k), 0, 255)

def grate(p, x, y, w, h):
    """Решётка двигателя: утопленная рамка и тёмные щели через строку."""
    g = M['grate']; p.panel(x, y, w, h, 'grate', sunk=True)
    for j in range(1, h - 1):
        for i in range(1, w - 1): p.px(x + i, y + j, g['h1' if (i + j) % 7 == 0 else 'h2'] if j % 2 == 0 else g['d'])

def pane(p):
    """Стекло на всю грань."""
    p.glass(0, 0, p.w, p.h)

def tones(p, X, K):
    """Соседние листы на одной плоскости чуть разного тона: X — границы в пикселях, K — множитель каждого листа."""
    d = X[0] <= X[-1]; X, K = (X, K) if d else (X[::-1], K[::-1])
    for i, k in enumerate(K):
        lo, hi = (0 if i == 0 else X[i - 1]), (p.w if i == len(K) - 1 else X[i]); shade(p, k, lambda x, y: lo <= x < hi)

def at(p, x, y, z):
    """Пиксель грани меша под точкой модели — чтобы ставить швы и заклёпки по координатам, а не на глаз."""
    return tuple(int(math.floor(q)) for q in p.at(x, y, z))

# Рассеиватели фонарей: тон идёт наискосок от светлого угла к тёмному, 5-6 ступеней на 2-4 пикселя.
LENS = dict(stop='e24b42 c9342b a22822 861413 710908 5f0304', turn='f99857 fa7a22 ed731b d96717 bb5812 853f16', white='fefefe e1e1e1 c7ccd0 b0b7bd 9ca3ab 828693')
def lens(p, kind, x=0, y=0, w=None, h=None):
    """Секция фонаря: stop — стоп-сигнал и габарит, turn — поворотник, white — задний ход. Каждой секции свой вызов."""
    w, h = w or p.w, h or p.h; T = LENS[kind].split()
    for j in range(h):
        for i in range(w): p.px(x + i, y + j, T[round((i + j) / max(1, w + h - 2) * (len(T) - 1))])

# ---------------------------------------------------------------- окна
def _in(P, x, y, d=0):
    """Точка внутри выпуклого контура не ближе d к краю."""
    n = len(P); a = sum(P[i][0] * P[(i + 1) % n][1] - P[(i + 1) % n][0] * P[i][1] for i in range(n)); s = 1 if a > 0 else -1
    return all(((x1 - x0) * (y - y0) - (y1 - y0) * (x - x0)) * s / math.hypot(x1 - x0, y1 - y0) >= d for (x0, y0), (x1, y1) in zip(P, P[1:] + P[:1]))
def cut(p, pts, d=1):
    """Сквозной проём по точкам модели (выпуклый контур); d — сколько пикселей оставить у края."""
    P = [p.at(*q)[:2] for q in pts]
    for y in range(p.h):
        for x in range(p.w):
            if _in(P, x + .5, y + .5, d): p.hole(x, y)
def window(p, pts):
    """Сквозное окно: голубая рамка в 1 пиксель, снаружи тёмный кант, в углу пара бликов. Рисует одну сторону: с изнанки, откуда смотрят люди, — ещё один window, а не голый cut."""
    P = [p.at(*q)[:2] for q in pts]; g = M['glass']; cx, cy = np.mean(P, 0); core = []
    for y in range(p.h):
        for x in range(p.w):
            u, v = x + .5, y + .5
            if not _in(P, u, v):
                if _in(P, u, v, -1): p.px(x, y, 's2')
            elif _in(P, u, v, 1): p.hole(x, y); core.append((x, y))
            else: p.px(x, y, g['h2'] if (x - cx) + (y - cy) * 1.4 < 0 else g['b'])
    if core:
        x0, y0 = min(core, key=lambda q: q[0] + q[1] * 1.01)
        for a, b, c in ((1, 2, 'h1'), (2, 1, 'h1')):
            if (x0 + a, y0 + b) in core: p.img[y0 + b, x0 + a, 3] = 255; p.px(x0 + a, y0 + b, g[c])

# ---------------------------------------------------------------- салон: панели, ткань, полосы
TONES = 'c0 h1 h2 a b s1 s2 d'.split()
WALL, DARK, LIGHT = ('h2', 'a', 'b', 's1'), ('a', 'b', 's1', 's2'), ('h1', 'h2', 'a', 'b')     # стена; потолок и низ; полка
def _noise(R, w, h, C):
    N = [[R.uniform(-1, 1) for _ in range(w // C + 3)] for _ in range(h // C + 3)]
    def n(x, y): u, v = x / C, y / C; a, b = int(u), int(v); u -= a; v -= b; return (N[b][a] * (1 - u) + N[b][a + 1] * u) * (1 - v) + (N[b + 1][a] * (1 - u) + N[b + 1][a + 1] * u) * v
    return n
def patch(p, x=0, y=0, w=None, h=None, T=WALL, mat=None, edge=True, bolts=0, even=True):
    """Панель как образец палитры: светлый угол, свет сверху и слева, тень справа и снизу, внутри тона T ровными ступенями сверху вниз. even=False — рваная граница, только для ткани и мятого металла. bolts — отступ четырёх болтов."""
    w, h = w or p.w, h or p.h; m = M[mat] if mat else p.m; n = _noise(random.Random(w * 31 + h * 7), w, h, 7)
    for j in range(h):
        for i in range(w):
            q = T[int(len(T) * j / h)] if even else T[int(min(len(T) - 1, max(0, round((.4 * i / w + .6 * j / h) * (len(T) - 1) + n(i, j) * .8))))]
            if edge and (j == 0 or i == 0): q = 'c0' if i == j else 'h1' if i + j < (w + h) * .4 else 'h2'
            elif edge and (j == h - 1 or i == w - 1): q = 'd' if i == w - 1 and j == h - 1 else 's2'
            p.px(x + i, y + j, m[q])
    if bolts: [p.px(x + i, y + j, m['d']) for i in (bolts, w - 1 - bolts) for j in (bolts, h - 1 - bolts)]
def fabric(*seams, side=False):
    """Рисунок ткани для краски fabric: рваные пятна от светлого угла к тёмному через все 8 тонов. seams — доли высоты, где полотнище сшито; side — бок подушки, темнее."""
    def d(p):
        n = _noise(random.Random(p.w * 31 + p.h * 7 + len(seams)), p.w, p.h, 3); C = [0] + [round(p.h * k) for k in seams] + [p.h]
        for y0, y1 in zip(C, C[1:]):
            for y in range(y0, y1):
                for x in range(p.w):
                    k = 1.5 + 2.4 * x / max(1, p.w - 1) + 1.6 * (y - y0) / max(1, y1 - y0 - 1) + n(x, y) * 1.4 + side - 1.1 * (y == y0 or x == 0) + (y == y1 - 1 or x == p.w - 1); p.px(x, y, TONES[int(min(7, max(0, round(k))))])
    return d
def strip(tone):
    """Короткая узкая полоса (уплотнитель, откос, труба): к дальнему концу на ступень темнее. Для кромок длиннее 12 пикселей — rail."""
    low = TONES[min(7, TONES.index(tone) + 1)]
    def d(p):
        L = max(p.w, p.h)
        for y in range(p.h):
            for x in range(p.w): p.px(x, y, tone if (x if p.w >= p.h else y) < L * .55 else low)
    return d
def rail(*tones, joints=(), axis=0):
    """Длинная кромка или скос: тона идут рядами поперёк, по длине тон один, поэтому соседние куски сходятся без ступеньки. joints — координаты швов по оси axis, общие с соседним листом. Давать вместе с along= вдоль ребра."""
    def d(p):
        for y in range(p.h): p.rect(0, y, p.w, 1, tones[min(len(tones) - 1, y * len(tones) // p.h)])
        for j in joints: W = where(p)[axis]; tone_at(p, line_at(W, j), 's2'); tone_at(p, line_at(W, j + 1), 'h2')
    return d
def kick(p, n=3):
    """Тёмная накладка по низу стенки, куда бьют ботинками."""
    m = M['rubber']; p.rect(0, p.h - n, p.w, n, m['a']); p.rect(0, p.h - n, p.w, 1, m['h1']); p.rect(0, p.h - 1, p.w, 1, m['s2'])

# ---------------------------------------------------------------- мелочь одним мешем
class Bag:
    """Несколько коробок, труб и мешей одним элементом: деталей много, в счёт идёт один."""
    def __init__(s): s.F = []
    def box(s, a, b, mat, deco=None, hide='', rot=None, o=None, tone=None, bevel=True):
        """Коробка от a до b; deco, hide — по буквам граней n s e w u d; rot вокруг точки o."""
        (x0, y0, z0), (x1, y1, z1) = a, b; Q = rotm(rot) if rot else np.eye(3); c = np.array(o if o is not None else np.mean([a, b], 0), float); T = lambda q: tuple(Q @ (np.array(q, float) - c) + c); deco = deco or {}
        for k, n, v, P in (('n', (0, 0, -1), (0, -1, 0), [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)]), ('s', (0, 0, 1), (0, -1, 0), [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]),
                           ('e', (1, 0, 0), (0, -1, 0), [(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)]), ('w', (-1, 0, 0), (0, -1, 0), [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)]),
                           ('u', (0, 1, 0), (0, 0, 1), [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)]), ('d', (0, -1, 0), (0, 0, 1), [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)])):
            if k not in hide: s.F.append(f([T(q) for q in P], tuple(Q @ np.array(n, float)), mat, deco.get(k), v_axis=tuple(Q @ np.array(v, float)), tone=tone, bevel=bevel))
        return s
    def tube(s, P, w, mat, n, deco=None, caps=True):
        """Квадратная труба толщиной w по ломаной P, лежащей в плоскости с нормалью n: поручни, тросы, рычаги."""
        P = [np.array(q, float) for q in P]; n = np.array(n, float); n /= np.linalg.norm(n); R = []; L = len(P) - 1
        for i, q in enumerate(P):
            d = [(b - a) / np.linalg.norm(b - a) for a, b in ((P[j], P[j + 1]) for j in (i - 1, i) if 0 <= j < L)]; t = sum(d); t /= np.linalg.norm(t); v = np.cross(n, t); k = 1 / max(.5, t @ d[0])
            R.append([tuple(q + n * a * w / 2 + v * b * k * w / 2) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))])
        for i, (A, B) in enumerate(zip(R, R[1:])):
            c = (P[i] + P[i + 1]) / 2
            for j in range(4):
                Q = [A[j], A[(j + 1) % 4], B[(j + 1) % 4], B[j]]; u = np.mean(Q, 0) - c; k = 'h1' if u[1] > w * .3 else 's1' if u[1] < -w * .3 else 'a'; s.F.append(f(Q, tuple(u), mat, deco or strip(k), tone=k, bevel=False, along=(A[j], B[j])))
        if caps: s.F += [f(R[0], tuple(P[0] - P[1]), mat, tone='s1', bevel=False), f(R[-1], tuple(P[-1] - P[-2]), mat, tone='s1', bevel=False)]
        return s
    def add(s, F): s.F += F; return s                 # готовые грани: loft, cyl, frustum
    def put(s, m, name, origin): m.mesh(name, s.F, origin=origin)

# ---------------------------------------------------------------- тон по координатам: ровные границы вместо лесенок
def where(p):
    """Координаты модели в центре каждого пикселя грани: три массива X, Y, Z."""
    u, v, mn, sc, n, off, K, O_ = p.frame; x, y = np.meshgrid(np.arange(p.w) + .5, np.arange(p.h) + .5); P = (u * (mn[0] + x[..., None] / sc[0]) + v * (mn[1] + y[..., None] / sc[1]) + n * off - O_) / K; return P[..., 0], P[..., 1], P[..., 2]
def tone_at(p, mask, k, mat=None):
    """Залить оттенком k пиксели маски: tone_at(p, Y < 30, 's1')."""
    p.img[..., :3][mask] = (M[mat] if mat else p.m)[k]
def line_at(C, c, sym=False):
    """Маска линии в один пиксель там, где координата C проходит через c; sym — по обе стороны от нуля."""
    d = max(abs(C[0, -1] - C[0, 0]) / max(1, C.shape[1] - 1), abs(C[-1, 0] - C[0, 0]) / max(1, C.shape[0] - 1), 1e-6); A = abs(C) if sym else C; return (A <= c + d / 2) & (A > c - d / 2)

# ---------------------------------------------------------------- листы с проёмами и линиями тона, всё режется геометрией
def grow(P, k):
    """Выпуклый плоский контур, раздвинутый на k (отрицательное — сжатый)."""
    P = [np.array(q, float) for q in P]; n = len(P); a = sum(P[i][0] * P[(i + 1) % n][1] - P[(i + 1) % n][0] * P[i][1] for i in range(n)); s = 1 if a > 0 else -1; E = []
    for i in range(n): e = P[(i + 1) % n] - P[i]; m = np.array([e[1], -e[0]]) * s / np.linalg.norm(e); E.append((m, m @ P[i] + k))
    return [tuple(float(v) for v in np.linalg.solve(np.array([E[i - 1][0], E[i][0]]), [E[i - 1][1], E[i][1]])) for i in range(n)]
def _clip(P, n, c):
    R = []
    for i in range(len(P)):
        a, b = np.array(P[i], float), np.array(P[(i + 1) % len(P)], float); da, db = n @ a - c, n @ b - c
        if da <= 1e-9: R.append(a)
        if (da < -1e-9 and db > 1e-9) or (da > 1e-9 and db < -1e-9): R.append(a + (b - a) * da / (da - db))
    return R
def _area(P): return abs(sum(P[i][0] * P[(i + 1) % len(P)][1] - P[(i + 1) % len(P)][0] * P[i][1] for i in range(len(P)))) / 2 if P else 0
def holed(P, *H, cuts=(), ax=1):
    """Выпуклый лист P без выпуклых проёмов H, разбитый на выпуклые куски; всё в двух координатах плоскости. cuts — линии по координате ax, где лист режется заранее. Проём выходит точным: ни щелей, ни пиксельной лесенки."""
    R = [P]; e = np.eye(2)[ax]
    for c in cuts: R = [q for Q in R for q in (_clip(Q, e, c), _clip(Q, -e, -c)) if _area(q) > .02]
    for h in H:
        N = []; s = 1 if sum(h[i][0] * h[(i + 1) % len(h)][1] - h[(i + 1) % len(h)][0] * h[i][1] for i in range(len(h))) > 0 else -1; E = []
        for i in range(len(h)): a, b = np.array(h[i], float), np.array(h[(i + 1) % len(h)], float); d = b - a; n = np.array([d[1], -d[0]]) * s / np.linalg.norm(d); E.append((n, n @ a))
        E.sort(key=lambda q: -abs(q[0][ax]))
        for Q in R:
            for n, c in E:
                o = _clip(Q, -n, -c)
                if _area(o) > .02: N.append(o)
                Q = _clip(Q, n, c) if Q else []
                if not Q: break
        R = N
    return [[tuple(float(v) for v in a) for a in q] for q in R]
def stepped(P, to3, out, STEP, *H, mat='olive', ax=1, k=1., bolts=()):
    """Большой лист с кромками и швами, ровными при любом наклоне. Возвращает грани для mesh.
    P — выпуклый контур в двух координатах, to3(a, b) — точка модели, STEP — [(граница по оси ax, тон), ...] по возрастанию; тон — имя из палитры: 'a' лист, 'h1' светлая кромка, 's1' шов. Множитель тоже можно, но полосы промежуточных оттенков на броне хозяин забраковал. H — проёмы, bolts — точки (a, b)."""
    c = [q[ax] for q in P]; F = []
    for q in holed(P, *H, cuts=[b for b, _ in STEP if min(c) + .05 < b < max(c) - .05], ax=ax):
        z = (min(a[ax] for a in q) + max(a[ax] for a in q)) / 2; t = next((t for b, t in STEP if z < b), STEP[-1][1]); t = t if isinstance(t, str) else t * k; B = [to3(*b) for b in bolts if _in(q, *b)]
        def d(p, t=t, B=B):
            p.fill(t if isinstance(t, str) else 'a'); isinstance(t, str) or shade(p, t); [p.px(*at(p, *b), 's1' if isinstance(t, str) or t >= .97 else 'd') for b in B]
        F.append(f([to3(*a) for a in q], out, mat, d, bevel=False))
    return F
def tunnel(A, B, mat, tones=('s1', 'h1', 'a')):
    """Откос проёма или стенки кармана между контурами A и B, лицом внутрь; tones — верхняя, нижняя и боковые стенки."""
    c = np.mean(list(A) + list(B), 0); F = []; n = len(A)
    for i in range(n):
        j = (i + 1) % n; q = [A[i], A[j], B[j], B[i]]; o = c - np.mean(q, 0); w = abs(o[0]) + abs(o[2]) * .6; t = tones[0] if o[1] < -w else tones[1] if o[1] > w else tones[2]
        F.append(f(q, tuple(o), mat, strip(t), tone=t, bevel=False, along=(A[i], A[j])))
    return F
def band(A, B, mat, tone=None):
    """Наружный кант между контурами A и B: торцы плиты."""
    c = np.mean(list(A) + list(B), 0); F = []; n = len(A)
    for i in range(n):
        j = (i + 1) % n; k = np.cross(np.array(A[j], float) - A[i], np.array(B[i], float) - A[i]); k = k if k @ (np.mean([A[i], A[j], B[j], B[i]], 0) - c) > 0 else -k; k = k / np.linalg.norm(k)
        t = tone or ('h1' if k[1] > .5 else 's2' if k[1] < -.5 else 's1'); F.append(f([A[i], A[j], B[j], B[i]], tuple(k), mat, strip(t), tone=t, bevel=False, along=(A[i], A[j])))
    return F
def glaze(P, N, d=.55, t=1, w=1.2, mat='olive', glint=True, both=True, imat=None):
    """Бронестекло в проёме P листа с нормалью N: рамка поверх листа, голубой кант в пиксель, пара бликов, откос на толщину листа t. d — высота рамки, w — ширина.
    both — то же с изнанки: свой кант, свои блики и рамка на внутренней стенке. Игра рисует грань только с лица, и без этого изнутри стекла нет, а вокруг проёма щель. both=False — лишь там, где изнутри не смотрят. imat — краска внутренней рамы, если салон другого цвета."""
    P = [np.array(q, float) for q in P]; N = np.array(N, float); N /= np.linalg.norm(N); u = P[1] - P[0]; u /= np.linalg.norm(u); v = np.cross(N, u); q2 = [((q - P[0]) @ u, (q - P[0]) @ v) for q in P]; F = []; n = len(P)
    G = lambda k, h: [tuple(P[0] + u * a + v * b + N * h) for a, b in grow(q2, k)]; c = np.mean(P, 0); z = -t - .16 * both
    A, B, C, D, E, H, K = G(w + .25, 0), G(w, d), G(0, d), G(-1, d - .25), G(0, d - .5), G(0, z), G(w + .2, z); F += band(A, B, mat)
    for i in range(n):
        j = (i + 1) % n; o = (np.array(C[i]) + C[j]) / 2 - c; lit = o[1] > .3 * abs(o[2]) + .3 * abs(o[0]); q = lambda a, b, s, m, k: F.append(f([a[i], a[j], b[j], b[i]], tuple(N * s), m, strip(k), bevel=False, along=(a[i], a[j])))
        q(B, C, 1, mat, 'h1' if lit else 'a'); q(C, D, 1, 'glass', 'h2' if lit else 'b')
        if both: q(E, D, -1, 'glass', 'h2' if lit else 'b'); q(H, K, -1, imat or mat, 'a' if lit else 's1')
    if glint is not False:                       # пара бликов в верхнем углу; glint=0 — вплотную к канту: у двери обводка мода иначе рисует вокруг каждого блика свой контур
        k = max(range(n), key=lambda i: D[i][1] * 2 - abs(D[i][0]) * .1 - D[i][2] * .1); q = np.array(D[k]); e = c - q; r = np.cross(N, (0, 1, 0) if abs(N[1]) < .95 else (0, 0, -1)); r /= np.linalg.norm(r); r = r if r @ e > 0 else -r; g = np.cross(N, r); g = g if g @ e > 0 else -g
        for a, b in ((1, 2), (2, 1)) if glint else ((0, 1), (1, 0), (0, 0)):
            for s in (1, -1)[:1 + both]: F.append(f([tuple(q + r * x + g * y + N * (s - 1) * .03) for x, y in ((a, b), (a + 1, b), (a + 1, b + 1), (a, b + 1))], tuple(N * s), 'glass', tone='h1', bevel=False))
    if both: F += band(K, G(w + .2, -t), imat or mat, tone='s2')      # торец внутренней рамы: она приподнята над обшивкой, иначе мерцает
    return F + tunnel(G(0, d), H, 'tyre')

# ---------------------------------------------------------------- стволы: только квадратные бруски, расписанные по пикселям
def _run(n, k):
    """Тона вдоль бруска: у стыка тень, дальше блик и полосы через 2-3 пикселя, у переднего края снова темнее."""
    Q = [3] if n == 1 else [2, 4] if n == 2 else [6, 4] + [(2, 1, 3, 4, 3)[i % 5] for i in range(n - 3)] + [5]; return ''.join(str(min(7, max(0, q + k))) for q in Q[:n])
def bar(B, c, d0, d1, r, side=None, up=None, low=None, front=None, mats=('iron',), holes=False, hide='s'):
    """Квадратный брусок ствола: c — цапфа, d0..d1 — расстояние вперёд от неё (ствол смотрит в -Z), r — полуширина. mats — краски вдоль бруска по порядку.
    Роспись — строки цифр от короба к дулу, 0 — блик, 7 — чёрный: side — борта сверху вниз, up и low — слева направо, front — торец. Без них тона расставит _run. holes — отверстия кожуха на бортах в два ряда со сдвигом."""
    x, y, z = c; n, w = max(1, round(d1 - d0)), max(1, round(2 * r)); row = lambda k, s: tuple(_run(n, k + (round(s * i / (w - 1)) if w > 1 else 0)) for i in range(w))
    side, up, low = side or row(0, 2), up or row(-2, 1), low or row(2, 1); m = lambda q: M[mats[min(len(mats) - 1, int(q * len(mats)))]]
    if holes and w > 1: side = tuple(''.join('7' if i in (0, w - 1) and 0 < a < n - 1 and a % 2 == (0 if i == 0 else 1) else v for a, v in enumerate(s)) for i, s in enumerate(side))
    def face(R, q, l):                            # q — доля поперёк, l — доля вдоль строки
        def d(p):
            W = where(p); u, v = (np.clip(k(W), 0, .999) for k in (q, l)); L = np.clip((z - W[2] - d0) / (d1 - d0), 0, .999)
            for j in range(p.h):
                for i in range(p.w): s = R[int(u[j, i] * len(R))]; p.img[j, i, :3] = m(L[j, i])[TONES[int(s[int(v[j, i] * len(s))])]]
        return d
    along, high, wide = lambda W: (z - W[2] - d0) / (d1 - d0), lambda W: (y + r - W[1]) / (2 * r), lambda W: (W[0] - x + r) / (2 * r)
    D = dict(e=face(side, high, along), w=face(side, high, along), u=face(up, wide, along), d=face(low, wide, along))
    if front: D['n'] = face(front, high, wide)
    return B.box((x - r, y - r, z - d1), (x + r, y + r, z - d0), mats[0], D, hide=hide, bevel=False, tone='b')
def jacket(B, c, d0, d1, r=1, collar=1.3, holes=True, mats=('iron',)):
    """Кожух от d0 до d1 и муфта в пиксель перед ним. Неподвижная часть: лежит в barrel, а не в gun_tube."""
    bar(B, c, d0, d1, r, mats=mats, holes=holes, hide='s')
    if collar: bar(B, c, d1, d1 + 1, collar, ('1', '3', '6'), ('1', '0', '2'), ('6', '7', '7'), ('124', '355', '567'), mats=mats[-1:], hide='')      # шире кожуха: зад виден стрелку
    return B
def barrel(B, c, d0, L, r=.5, root=(3, .8), tip=(2, .85), hole=.42, mat='iron', hot='heavy'):
    """Ствол от d0 до дула L: корень root=(длина, полуширина), тонкая часть r, к дулу металл теплее (hot), дульник tip с квадратным каналом. Откатная часть: класть в gun_tube."""
    x, y, z = c; a, b = d0 + root[0], L - tip[0]; bar(B, c, d0, a, root[1], mats=(mat,), front=('13', '46')); bar(B, c, a, b, r, mats=(mat, hot), hide='ns'); bar(B, c, b, L, tip[1], mats=(hot,), hide='n')
    q = lambda k, d: [(x - k, y - k, z - d), (x + k, y - k, z - d), (x + k, y + k, z - d), (x - k, y + k, z - d)]; A, C = q(tip[1], L), q(hole, L)
    B.add([f([A[i], A[(i + 1) % 4], C[(i + 1) % 4], C[i]], (0, 0, -1), hot, tone=('s1', 'a', 'c0', 'h2')[i], bevel=False) for i in range(4)]).add(tunnel(C, q(hole, L - 1), hot, ('d', 's2', 'd')))
    return B.add([f(q(hole, L - 1), (0, 0, -1), hot, tone='d', bevel=False)])

# ---------------------------------------------------------------- мелкие детали корпуса
def hatch(m, name, x0, z0, x1, z1, y, h=.7, mat='olive', cut=2.4, hinge=None):
    """Низкая крышка люка со скошенными углами. hinge=(x,y,z) — своя кость для анимации открывания."""
    def deco(p): # два длинных ребра, без рамок и заклёпок: на мелкой крышке они сливаются в узор
        w, n = p.w, p.h
        if w >= 9 and n >= 13:
            for x in (w // 2 - 3, w // 2 + 2): p.rect(x, 3, 1, n - 6, 'h1'); p.rect(x + 1, 3, 1, n - 6, 's1')
        else: seam(p, y=n // 2, a=2, b=w - 2)
    def put(): m.mesh(name, frustum(x0, z0, x1, z1, y, y + h, .5, mat=mat, deco=deco, cut=min(cut, (x1 - x0) / 3, (z1 - z0) / 3)), origin=((x0 + x1) / 2, y, (z0 + z1) / 2))
    if hinge:
        with m.group(name, hinge): put()
    else: put()

def triplex(m, name, pos, look, w=5, h=2.3, depth=3, mat='olive'):
    """Смотровой прибор клином. pos — низ стекла посередине, look — куда смотрит: 0 вперёд, 90 вправо, 180 назад, -90 влево."""
    a = math.radians(look); D = np.array([math.sin(a), 0, -math.cos(a)]); L = np.array([math.cos(a), 0, math.sin(a)]); o = np.array(pos, float)
    P = lambda d, y, l: tuple(o - D * d + L * l * w / 2 + np.array([0, y, 0]))
    a0, a1, b0, b1, c0, c1, d0, d1 = (P(d, y, l) for d, y in ((0, 0), (h * .22, h), (depth, 0), (depth * .4, h)) for l in (-1, 1))
    K = dict(mat=mat, bevel=False)
    m.mesh(name, [f([a0, a1, b1, b0], tuple(D), deco=lambda p: p.glass(1, 0, p.w - 2, max(1, p.h - 1)), **K), f([b0, b1, d1, d0], (0, 1, 0), tone='h1', **K),
        f([d0, d1, c1, c0], tuple(np.array([0, 1, 0]) - D), tone='a', **K), f([a0, b0, d0, c0], tuple(-L), tone='s1', **K), f([a1, b1, d1, c1], tuple(L), tone='h2', **K)], origin=tuple(pos))

# ---------------------------------------------------------------- катки и колёса
_DISC = {10: ('...hhhh...', '..hsasah..', '.hachhhas.', 'hshssaasas', 'hahshaasss', 'hshaadhsak', 'hahaahhssk', '.sassssdk.', '..sasask..', '...sskk...'),
         8: ('..hhhh..', '.hsasah.', 'hachhaas', 'hshsasss', 'hahadhak', 'hsasshsk', '.sasask.', '..sskk..')}
_KEY = dict(h='h1', g='h2', a='a', s='s1', k='s2', c='c0', d='d')

def disc_art(p, n):
    """Диск катка кольцами: светлый обод, пояс болтов через пиксель, кольцо ступицы с тенью, тёмный центр."""
    if n in _DISC:
        for y, row in enumerate(_DISC[n]):
            for x, q in enumerate(row): p.px(x, y, _KEY.get(q, 'h1' if x + y < n - 1 else 's2'))
        return
    r = n / 2; hub = max(1.6, r * .42)
    for y in range(p.h):
        for x in range(p.w):
            dx, dy = x + .5 - p.w / 2, y + .5 - p.h / 2; d = math.hypot(dx, dy); lit = dx + dy < 0
            if d > r - 1.05: c = 'h1' if lit else 's2'
            elif d > r - 2.1: c = 's1' if (x + y) % 2 else 'a'
            elif d < .8: c = 'd'
            elif abs(d - hub) < .6: c = 'c0' if dx + dy < -hub else 'h1' if lit else 's1'
            else: c = 'a' if lit else 's1'
            p.px(x, y, c)

def disc_wheel(m, name, c, r, side, disc=None, w=6.4, rim='tyre', disc_mat='disc', face=None):
    """Каток или колесо восьмигранником: шина кольцом и плоский диск в одной плоскости.
    c — центр, r — радиус, side — 1 правый / -1 левый борт, disc — диаметр диска в пикселях (10 и 8 нарисованы вручную),
    rim='iron' — ведущее колесо, face(p) — свой рисунок диска."""
    x, y, z = c; n = disc or max(4, 2 * round(r * .83)); OR = 1 / math.cos(math.pi / 8); s = side; F = []
    R = lambda q, xx: ring((xx, y, z), q * OR, 8, 'x', .5)
    A, B, C, D = R(r, x - s * w / 2), R(r, x + s * w / 2), R(n / 2, x + s * w / 2), R(n / 2, x - s * w / 2); T = 'c0 h1 h2 a s1 s2 d'.split()
    for i in range(8):
        k = (i + 1) % 8; my = (A[i][1] + A[k][1]) / 2 - y; mz = (A[i][2] + A[k][2]) / 2 - z; l = my / r; lv = 1 if l > .5 else 0 if l > -.3 else -1
        def tread(p, lv=lv): # две резиновые дорожки с поперечным рисунком, между ними канавка под гребень трака
            for yy in range(p.h):
                for xx in range(p.w):
                    e = min(xx, p.w - 1 - xx); q = 3 + yy % 2 - (e == 1) - (e == 0) * (yy % 2 == 0) - (yy == 0) + (yy == p.h - 1)
                    if e >= 2: q = 6 if yy % 2 else 5
                    p.px(xx, yy, T[max(0, min(6, q - lv))])
        def wall(p, lv=lv): # торец шины: блик, основа, тень к стыку граней
            q = max(p.w, p.h)
            for v in range(q): p.px(*((v, 0) if p.w >= p.h else (0, v)), T[max(0, min(6, 3 - lv + (-1 if v == 1 else 1 if v == q - 1 else 0)))])
            if min(p.w, p.h) > 1: # широкая боковина: вторая строка темнее, ближе к диску
                for v in range(q):
                    for t in range(1, min(p.w, p.h)): p.px(*((v, t) if p.w >= p.h else (t, v)), T[max(0, min(6, 4 - lv + (v == q - 1)))])
        F.append(f([A[i], A[k], B[k], B[i]], c=c, mat=rim, bevel=False, deco=tread, v_axis=(0, mz, -my)))
        for P, Q, o in ((B, C, s), (A, D, -s)): F.append(f([P[i], P[k], Q[k], Q[i]], (o, 0, 0), mat=rim, bevel=False, deco=wall, along=(P[i], P[k])))
    art = face or (lambda p: disc_art(p, n))
    F += [f(C, (s, 0, 0), mat=disc_mat, bevel=False, deco=art), f(D, (-s, 0, 0), mat=disc_mat, bevel=False, deco=art)]
    m.mesh(name, F, origin=tuple(c))

# ---------------------------------------------------------------- гусеница
def _fit(row, w):
    n = len(row)
    if w == n: return row
    if w > n: return row[:n // 2] + row[n // 2] * (w - n + 1) + row[n // 2 + 1:]
    return row[:(w + 1) // 2] + row[n - w // 2:]

class Track:
    """Гусеница по схеме PJM-Vehicles: движок берёт одну кость link и сам раскладывает её по линии катков.
    front, rear — (z, y, r) переднего и заднего колеса; road — [(z, y, r)] опорных катков; радиусы без ленты.
    x — центр ленты по модулю, width и thick — трак, link — желаемая длина трака."""
    OUT = {'dark': ('hchhghhcg', 'gaskaksag', 'asddhddsa', 'gaskaksag', '.kddsddk.'), 'open': ('hchhghhcg', 'gaskaksag', 'as..h..sa', 'gaskaksag', '.kddsddk.')}
    IN = ('hggshsggh', 'aghkakhga', 'asddhddsa', 'sahkakhas', '.kddsddk.')
    def __init__(s, x, front, rear, road, width=9, thick=1, link=5, look='dark'):
        s.x, s.front, s.rear, s.w, s.t = x, front, rear, width, thick; s.road = sorted(road, reverse=True)
        s.spots, s.pitch = s._spots(link); mid = (min(q[1] for q in s.spots) + max(q[1] for q in s.spots)) / 2
        s.top = min((i for i, q in enumerate(s.spots) if q[1] > mid), key=lambda i: abs(s.spots[i][0]))
        rows = list(s.OUT[look]); inn = list(s.IN)
        if look == 'open': inn[2] = rows[2]
        s.d_out, s.d_in = s._pix(rows), s._pix(inn)
        s.d_front, s.d_back = s._pix(rows[:1]), s._pix(rows[-1:]); s.d_w, s.d_e = s._pix(('hagk.',), 1), s._pix(('.kgah',), 1)
    def _pix(s, rows, edge=0):
        def d(p):
            for y in range(p.h):
                row = _fit(rows[min(len(rows) - 1, y * len(rows) // p.h)], p.w)
                for x, q in enumerate(row): p.hole(x, y) if q == '.' else p.px(x, y, _KEY[q])
        return d
    def _spots(s, want): # та же ломаная, что в client/TrackPath.java; здесь вперёд +Z, как в игре
        R = [(-z, y, r + s.t / 2) for z, y, r in [s.rear] + s.road + [s.front]]; n = len(R); N = []; P = []
        for i in range(n):
            a, c = R[i], R[(i + 1) % n]; dz, dy = c[0] - a[0], c[1] - a[1]
            N.append(math.atan2(dy, dz) - math.acos(max(-1, min(1, (a[2] - c[2]) / math.hypot(dz, dy)))))
        for i, (z, y, r) in enumerate(R):
            t = (N[i] - N[i - 1] + math.pi / 2) % (2 * math.pi) - math.pi / 2; k = math.ceil(t / .3) if t > 0 else 0
            for q in range(k + 1): a = N[i - 1] + (t / 2 if k == 0 else t * q / k); P.append((z + r * math.cos(a), y + r * math.sin(a)))
        P = np.array(P + P[:1]); d = np.r_[0, np.cumsum(np.hypot(*np.diff(P, axis=0).T))]; cnt = round(d[-1] / want); st = d[-1] / cnt; o = []
        for i in range(cnt):
            k = max(1, int(np.searchsorted(d, i * st))); e = P[k] - P[k - 1]; p = P[k - 1] + e * (i * st - d[k - 1]) / (d[k] - d[k - 1]); o.append((p[0], p[1], math.atan2(e[1], e[0])))
        return o, st
    def link(s, m):
        """Кость link: один трак плашмя на верхней ветви левого борта, наружу вверх. Ровно один куб — этого ждёт движок."""
        z, y, _ = s.spots[s.top]; z = -z; x = -s.x; a, b, c = s.w / 2, s.t / 2, s.pitch / 2
        with m.group('link', (x, y, z)):
            m.cube('link', (x - a, y - b, z - c), (x + a, y + b, z + c), 'iron', bevel=False, deco=dict(u=s.d_out, d=s.d_in, e=s.d_e, w=s.d_w, n=s.d_front, s=s.d_back))
    def ribbon(s, m, name, side):
        """Вся лента одним мешем, только для вида в Blockbench: в игре её прячут через hide."""
        cx = side * s.x; F = []; K = dict(mat='iron', bevel=False)
        for i, (pz, py, a) in enumerate(s.spots):
            if side < 0 and i == s.top: continue # здесь лежит кость link
            t = (math.cos(a), math.sin(a)); n = (t[1], -t[0]); u = s.pitch / 2; x0, x1 = cx - s.w / 2, cx + s.w / 2
            V = lambda x, q, h: (x, py + t[1] * q + n[1] * (h - s.t / 2), -(pz + t[0] * q + n[0] * (h - s.t / 2)))
            N3 = (0, n[1], -n[0]); B3 = (0, -n[1], n[0]); T3 = (0, t[1], -t[0]); back = (0, -t[1], t[0])
            for h, o, d in ((s.t, N3, s.d_out), (0, B3, s.d_in)): F.append(f([V(x0, -u, h), V(x1, -u, h), V(x1, u, h), V(x0, u, h)], o, v_axis=back, deco=d, **K))
            for x, o, d in ((x0, -1, s.d_w), (x1, 1, s.d_e)): F.append(f([V(x, -u, 0), V(x, u, 0), V(x, u, s.t), V(x, -u, s.t)], (o, 0, 0), v_axis=B3, deco=d, **K))
            for q, o, d in ((u, T3, s.d_front), (-u, back, s.d_back)): F.append(f([V(x0, q, 0), V(x1, q, 0), V(x1, q, s.t), V(x0, q, s.t)], o, v_axis=B3, deco=d, **K))
        m.mesh(name, F, origin=(cx, 12, 0))
    def pjm(s):
        """Числа для JSON машины: блоки, вперёд +Z, влево +X."""
        g = lambda v: round(v / 16, 4); w = lambda q: [g(s.x), g(q[1]), g(-q[0])]
        return dict(tracks=dict(front=w(s.front), rear=w(s.rear), radius=g(s.front[2]), rear_radius=g(s.rear[2]), width=g(s.w), thickness=g(s.t), pitch=g(s.pitch)),
            hide=['trackL', 'trackR'], links_per_side=len(s.spots), physics_wheels=[dict(z=g(-z), y=g(y), radius=g(r + s.t)) for z, y, r in s.road])
    def report(s): print('PJM-Vehicles:', json.dumps(s.pjm(), ensure_ascii=False))

# ---------------------------------------------------------------- листы, блоки и трубы под любым углом
def slab(P, N, t, mat, deco=None, back=None, hideback=False, edge='a', edeco=None, bmat=None):
    """Плита: P — выпуклый наружный контур, N — наружу, t — толщина внутрь."""
    P = [np.array(q, float) for q in P]; N = np.array(N, float); N /= np.linalg.norm(N); B = [q - N * t for q in P]; c = np.mean(P, 0) - N * t / 2
    F = [f([tuple(q) for q in P], tuple(N), mat, deco)]
    if not hideback: F.append(f([tuple(q) for q in B], tuple(-N), bmat or mat, back, tone=None if back else 's1', bevel=bool(back)))
    for i in range(len(P)):
        j = (i + 1) % len(P); q = [P[i], P[j], B[j], B[i]]; e = P[j] - P[i]; o = np.cross(e, N); o = o if o @ (np.mean(q, 0) - c) > 0 else -o; o = o / np.linalg.norm(o)
        F.append(f([tuple(v) for v in q], tuple(o), mat, edeco, tone=('h1' if o[1] > .5 else 's2' if o[1] < -.5 else edge), bevel=False, along=(tuple(P[i]), tuple(P[j]))))
    return F
def tile(o, U, V, N, w, h, t, mat, deco=None, bev=0, edge='s1', back=False):
    """Блок на плоскости: o — угол, U и V — оси листа, N — наружу; bev — скос верхней грани, back — изнанка, если она выступает над листом."""
    o, U, V, N = (np.array(q, float) for q in (o, U, V, N)); R = lambda d, k: [o + U * (d if a == 0 else w - d) + V * (d if b == 0 else h - d) + N * k for a, b in ((0, 0), (1, 0), (1, 1), (0, 1))]
    T = R(bev, t); B = R(0, 0); c = np.mean(T + B, 0); F = [f([tuple(q) for q in T], tuple(N), mat, deco)] + ([f([tuple(q) for q in B], tuple(-N), mat, tone='s2', bevel=False)] if back else [])
    for i in range(4):
        j = (i + 1) % 4; q = [T[i], T[j], B[j], B[i]]; e = T[j] - T[i]; n = np.cross(e, B[i] - T[i]); n = n if n @ (np.mean(q, 0) - c) > 0 else -n; n = n / np.linalg.norm(n)
        F.append(f([tuple(v) for v in q], tuple(n), mat, tone='h1' if n[1] > .5 else 's2' if n[1] < -.4 else edge, bevel=False, along=(tuple(T[i]), tuple(T[j]))))
    return F
def rod(p0, p1, r0, r1, n, mat, cap0=None, cap1=None, ph=.5, side=None):
    """Гранёный цилиндр между любыми двумя точками; cap — рисунок торца или False, чтобы его не было."""
    p0, p1 = np.array(p0, float), np.array(p1, float); a = (p1 - p0) / np.linalg.norm(p1 - p0); u = np.cross(a, (0, 1, 0) if abs(a[1]) < .9 else (0, 0, 1)); u /= np.linalg.norm(u); v = np.cross(u, a)
    R = lambda c, r: [c + r * (math.cos(2 * math.pi * (i + ph) / n) * u + math.sin(2 * math.pi * (i + ph) / n) * v) for i in range(n)]
    A, B = R(p0, r0), R(p1, r1); F = []
    for i in range(n):
        j = (i + 1) % n; q = [A[i], A[j], B[j], B[i]]; o = np.mean(q, 0) - (p0 + p1) / 2; o = o - a * (o @ a); y = o[1] / max(.01, np.linalg.norm(o)); k = 'h2' if y > .6 else 'a' if y > -.2 else 'b' if y > -.6 else 's1'
        F.append(f([tuple(t) for t in q], tuple(o), mat, side, tone=k, bevel=False, along=(tuple(A[i]), tuple(B[i]))))
    for P, o, d in ((A, -a, cap0), (B, a, cap1)):
        if d is not False: F.append(f([tuple(t) for t in P], tuple(o), mat, d or None, bevel=not d))
    return F
def steering(c, n, r=4., w=1., low=True):
    """Руль в стиле мода, как у БТР-4Е, M-ATV и «Тигра»: восьмигранный обод w×w с углами на ус, перекладина, спица вниз (low) и квадратная ступица. c — центр, n — к водителю, r — до угла обода."""
    c, n = np.array(c, float), np.array(n, float) / np.linalg.norm(n); u = np.array([1., 0, 0]); v = np.cross(n, u); K8 = math.cos(math.pi / 8); q = r - w / K8; h = w / 2; B = Bag()
    P = lambda R, i, z: tuple(c + (u * math.cos(math.pi * (2 * i + 1) / 8) + v * math.sin(math.pi * (2 * i + 1) / 8)) * R + n * z)
    for i in range(8):                           # свет сверху слева: лицо обода светлее на четырёх гранях
        a = math.pi * (i + 1) / 4; o = u * math.cos(a) + v * math.sin(a)
        for Q, N, t in (((P(r, i, h), P(r, i + 1, h), P(q, i + 1, h), P(q, i, h)), n, 'h1' if i < 4 else 'a'), ((P(r, i, -h), P(r, i + 1, -h), P(q, i + 1, -h), P(q, i, -h)), -n, 's2'),
                        ((P(r, i, h), P(r, i + 1, h), P(r, i + 1, -h), P(r, i, -h)), o, 'a'), ((P(q, i, h), P(q, i + 1, h), P(q, i + 1, -h), P(q, i, -h)), -o, 's1')): B.F.append(f(list(Q), tuple(N), 'tyre', lambda p, t=t: (p.fill(t), setattr(p, 'done', True)), bevel=False))      # done: доводка граней не кладёт пятен на обод
    e = q * K8 + .05; k = dict(rot=(-math.degrees(math.atan2(n[1], n[2])), 0, 0), o=tuple(c)); at_ = lambda x, y, z: (c[0] + x, c[1] + y, c[2] + z)      # коробки в осях руля: x вправо, y вверх по кругу, z к водителю
    B.box(at_(-e, -.5, -.6), at_(e, .5, 0), 'tyre', hide='ew', **k)
    if low: B.box(at_(-.5, -e, -.6), at_(.5, -.5, 0), 'tyre', hide='ud', **k)
    return B.box(at_(-1, -1, -.9), at_(1, 1, .3), 'iron', hide='', **k).F
def smoke_tube(B, o, d, L=2.5, r=1., cup=True, k=.16, n=1.6, mat='olive', cap='iron'):
    """Дымовой гранатомёт — единый вид для всех машин: квадратная труба в цвет брони, под ней стакан, на срезе чёрный колпак с бликом в углу.
    B — Bag, o — основание, d — направление выстрела, L — длина трубы, r — полуширина, cup=False — без стакана (ряд труб на общей полке), k и n — выступ и длина колпака."""
    o, d = np.array(o, float), np.array(d, float); d /= np.linalg.norm(d); u = np.cross(d, (0, 1, 0)); u /= np.linalg.norm(u); v = np.cross(u, d); K = dict(bevel=False)      # u — вправо, v — вверх поперёк трубы
    sq = lambda t, q: [tuple(o + d * t + u * a * q + v * b * q) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))]; up = lambda p: sum((c - e) * w for c, e, w in zip(where(p), o, v))
    def rows(T, side):                           # тона рядами от колпака к основанию; на боку верхняя половина на ступень светлее нижней
        def g(p):
            for y in range(p.h):
                t = T[-1] if y == p.h - 1 and len(T) > 2 else T[min(len(T) - 1, y)]; p.rect(0, y, p.w, 1, t)
                if side: R = up(p) < 0; R[:y] = R[y + 1:] = False; tone_at(p, R, TONES[min(7, TONES.index(t) + 1)])
        return g
    def tube(a, b, q, mt, low, side, top):
        A, C = sq(a, q), sq(b, q)
        for i, (N, T) in enumerate(((-v, low), (u, side), (v, top), (-u, side))): j = (i + 1) % 4; B.F.append(f([A[i], A[j], C[j], C[i]], tuple(N), mt, rows(T, i % 2), v_axis=tuple(-d), **K))
    def face(t, q, s, mt, deco): B.F.append(f(sq(t, q), tuple(d * s), mt, deco, v_axis=tuple(-v), **K))
    t0, q0 = (-.55, r + .24) if cup else (-.6, r)
    tube(1 if cup else t0, L, r, mat, ('d', 's2', 's2', 'd'), ('h2', 'a', 'b', 's1'), ('c0', 'h1', 'h2', 'b')); face(t0, q0, -1, mat, lambda p: p.fill('s1'))
    if cup: tube(t0, 1, q0, mat, ('s2', 'd'), ('h2', 's1'), ('h1', 'b')); face(1, q0, 1, mat, lambda p: (p.fill('b'), p.rect(0, 0, p.w, 1, 'h1')))
    tube(L, L + n, r + k, cap, ('s2', 'd'), ('h2', 's1'), ('c0', 'h2')); face(L, r + k, -1, cap, lambda p: p.fill('s2'))
    face(L + n, r + k, 1, cap, lambda p: (p.fill('a'), p.rect(0, p.h - 1, p.w, 1, 's2'), p.px(p.w - 1, 0, 's1'), p.px(0, 0, 'h1'))); return B
def pipe_in(p0, p1, r, n, mat, tone='d', ph=.5):
    """Стенки трубы, видимые изнутри."""
    F = rod(p0, p1, r, r, n, mat, False, False, ph); c = (np.array(p0, float) + np.array(p1, float)) / 2
    return [q | dict(out=tuple(-np.array(q['out'])), tone=tone) for q in F]
class Contour:
    """Контур башни из прямых: у каждой свой угол, высота меняет только удаление. Так все грани остаются плоскими."""
    def __init__(s, *pairs): # пары точек (x,z) — рёбра верхнего контура по кругу
        s.N = []
        for (x0, z0), (x1, z1) in pairs: n = np.array([z1 - z0, x0 - x1], float); s.N.append(n / np.linalg.norm(n))
    def at(s, y, D):
        V = []
        for i in range(len(s.N)): V.append(np.linalg.solve(np.array([s.N[i - 1], s.N[i]]), [D[i - 1], D[i]]))
        return [(float(x), y, float(z)) for x, z in V]

# ---------------------------------------------------------------- гладкий люк, колонна мачты, медицинский знак
_K8 = math.tan(math.pi / 8)
def oct8(r, c=(0, 0)):
    """Ровный восьмигранник радиуса r вокруг c: точки (x, z), первая грань смотрит вперёд."""
    return [(c[0] + x * r, c[1] + z * r) for x, z in ((-_K8, -1), (_K8, -1), (1, -_K8), (1, _K8), (_K8, 1), (-_K8, 1), (-1, _K8), (-1, -_K8))]
def smooth_hatch(m, name, c, y, r=5.6, h=1.8, glass=False, mat='olive', inner='case', bore=None):
    """Гладкий люк на крыше высотой y: кольцо и крышка с фаской, петли, замок и выштамповка нарисованы. Крышка — кость name с осью у задней кромки. glass — приборы по кругу, кольцо 3.6."""
    h = 3.6 if glass else h; x, z = c; y1 = y + h; U = lambda P, q: [(a, q, b) for a, b in P]; P, Q = oct8(r + 1, c), oct8(bore or r - .5, c); F = []
    def side(p):
        p.fill('b'); p.rect(0, 0, p.w, 1, 'h1')
        if glass: p.rect(0, 1, p.w, 2, 's2'); p.glass(1, 1, p.w - 2, 2)
        elif p.h > 1: p.px(p.w // 2, p.h - 1, 's2')
    def lip(p): X, _, Z = where(p); a, b = abs(X - x), abs(Z - z); p.fill('h1'); tone_at(p, np.maximum(np.maximum(a, b), (a + b) * .707) < r + .3, 's1')
    for i in range(8):
        j = (i + 1) % 8; o = (P[i][0] + P[j][0] - 2 * x, 0, P[i][1] + P[j][1] - 2 * z); F += [f(U([P[i], P[j]], y1) + U([P[j], P[i]], y), o, mat, side, bevel=False), f(U([P[i], P[j]], y1) + U([Q[j], Q[i]], y1), (0, 1, 0), mat, lip, bevel=False)]
    m.mesh(name + '_ring', F + tunnel(U(Q, y1), U(Q, y - .9), 'rubber'), origin=(x, y, z)); T, D = 'h1 h1 a b b b a h1'.split(), 'a a b s1 s1 s1 b a'.split()
    def top(p):
        p.fill('a'); X, _, Z = where(p); a, b = X - x, Z - z + .3; k = r / 5.6; e = np.maximum(abs(a) - 3.1 * k, abs(b) - 2.3 * k); e = (e > -1) & (e <= 0); tone_at(p, e, 'h1'); tone_at(p, e & ((b < -1.3 * k) | (a < -2.1 * k)), 's1')
        tone_at(p, (abs(a) < 1.5) & line_at(Z, z), 'd'); tone_at(p, (abs(abs(a) - 2 * k) < 1) & (b > 3.2 * k), 's2')
    C = oct8(bore + .35 if bore else r + .2, c); piv = (x, y1 + .2, z + r + .2)
    with m.group(name, piv): m.mesh(name, loft(U(C, y1 + .1), U(grow(C, -1.5), y1 + 1), side=lambda i: dict(mat=mat, bevel=False, deco=lambda p: (p.fill(D[i]), p.rect(0, 0, p.w, 1, T[i]))), capA=dict(mat=inner, deco=lambda p: patch(p, T=DARK)), capB=dict(mat=mat, deco=top)), origin=piv)
def column(c, r, y0, y1, mat='iron'):
    """Колонна мачты: кромки граней, тон по кругу от света к тени, поясок, тень под головой, фланец с болтами. Возвращает грани для Bag.add."""
    T = [('h1', 'a', 's1'), ('a', 'b', 's2'), ('b', 's1', 's2'), ('s1', 's2', 'd'), ('b', 's1', 's2'), ('b', 's1', 's2'), ('h1', 'a', 'b'), ('c0', 'h2', 'a')]; U = lambda q, y: [(a, y, b) for a, b in oct8(q, c)]
    def side(i):
        def d(p): l, k, s = T[i]; p.fill(k); p.rect(0, 0, 1, p.h, l); p.rect(p.w - 1, 0, 1, p.h, s); p.rect(0, 0, p.w, 2, 'd'); y = p.h // 2 + 1; p.rect(0, y, p.w, 1, l); p.rect(0, y + 1, p.w, 1, 'd')
        return dict(mat=mat, bevel=False, deco=d)
    def flange(p): p.fill('a'); p.edge(); u, v = p.w // 2, p.h // 2; n = round(r + .9); k = round(n * .72); [p.px(u + a, v + b, 'd') for a, b in ((-n, 0), (n - 1, 0), (0, -n), (0, n - 1), (-k, -k), (k - 1, k - 1), (k - 1, -k), (-k, k - 1))]
    return loft(U(r, y0), U(r, y1), side=side) + loft(U(r + 2, y0 - .8), U(r + 2, y0), side=lambda i: dict(mat=mat, bevel=False, deco=strip(T[i][0])), capB=dict(mat=mat, deco=flange))
def medcross(p):
    """Рисунок знака: лист нечётный, крест ровно по центру, лучи равные, без канта. Свет на верхних кромках лучей, тень на нижних."""
    W, S = M['sign'], M['signal']; w, h = p.w, p.h; y, x = np.mgrid[0:h, 0:w]; u, v = abs(x - (w - 1) / 2), abs(y - (h - 1) / 2); r = (min(w, h) - 1) // 2; t, L = (1.5 if r > 2 else .5), r - .5; q = ((u < t) & (v < L)) | ((v < t) & (u < L))
    p.fill(W['a']); I = p.img[..., :3]; I[y < h / 3] = W['c0']; I[y > h * 2 / 3] = W['s1']; e = np.pad(q, 1); I[q] = S['a']; I[q & ~e[:-2, 1:-1]] = S['h1']; I[q & ~e[2:, 1:-1]] = S['s1']
def medsign(o, U, V, N, r=4.5, h=.45):
    """Белый круг с красным крестом: восьмигранная плита толщиной h на стенке. o — центр на стенке, U и V — вправо и вниз по ней, N — наружу. r — 4.5 или 5.5: ширина обязана выйти нечётной."""
    o, U, V, N = (np.array(q, float) for q in (o, U, V, N)); U, V, N = (q / np.linalg.norm(q) for q in (U, V, N)); return slab([tuple(o + U * a + V * b + N * h) for a, b in oct8(r)], tuple(N), h, 'sign', medcross, hideback=True, edeco=lambda p: p.fill(M['sign']['a']))
