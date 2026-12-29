"""Стёкла фонаря как в наборе PJM: голубой кант в пиксель по краю окна и пара квадратных бликов в верхнем углу, снаружи и изнутри. Полосы режутся по самим граням, поэтому на косой кромке нет лесенки."""
from geo import *
def planar(a, b, c, d): n = np.cross(U3(b) - a, U3(c) - a); return abs((U3(d) - a) @ n / np.linalg.norm(n)) < .1
def _clip(P, g):
    R = []
    for a, b in zip(P, P[1:] + P[:1]):
        u, v = g(a), g(b)
        if u >= 0: R.append(a)
        if u * v < 0: R.append(a + (b - a) * u / (u - v))
    return R
def _split(Q, tris): return [[Q[i] for i in t] for t in tris] if tris else [Q] if len(Q) == 3 or planar(*Q[:4]) else [Q[:3], [Q[0], Q[2], Q[3]]]
def _in(t, a, e): v = np.mean(t, 0) - a; v = v - e * (v @ e); return v / np.linalg.norm(v)                        # внутрь этого треугольника поперёк ребра
def _norm(T_, o):
    n = sum((lambda m: m if m @ U3(o) > 0 else -m)(np.cross(t[1] - t[0], t[2] - t[0])) for t in T_); return n / np.linalg.norm(n)
def trim_(F, Q, o, kant=(), tris=None, at_=None, glint=True, skip=1.9, size=1.4, inside=True, inglint=False):
    """kant — ((ребро, отступ), ...): голубая полоска шириной в пиксель вдоль ребра, отступив на ширину рамы. at_ — номер угла для бликов, иначе верхний передний."""
    Q = [U3(q) for q in Q]; N = len(Q); c = np.mean(Q, 0); T_ = _split(Q, tris); n = _norm(T_, o); G = []
    for i, d0 in kant:
        a, b = Q[i], Q[(i + 1) % N]; e = (b - a) / np.linalg.norm(b - a); m = np.cross(n, e); m = m if m @ (c - a) > 0 else -m; G.append((a, m, d0, (a + b) / 2, e, np.linalg.norm(b - a)))
    def put(P, t, tone, side=0):
        if len(P) < 3: return
        m = np.cross(t[1] - t[0], t[2] - t[0]); m /= np.linalg.norm(m); m = m if m @ n > 0 else -m
        A = np.linalg.norm(sum((np.cross(P[k] - P[0], P[k + 1] - P[0]) for k in range(1, len(P) - 1)), U3((0, 0, 0)))) / 2
        if A > .06: [F.append(f([tuple(q + m * h) for q in P], tuple(m * s), 'glass', lambda p: p.fill(tone), bevel=False)) for s, h in ((1, -.07), (-1, -.23)) if side in (0, s) and (inside or s > 0)]
    for k, (a, m, d0, mid, e_, L_) in enumerate(G):
        lit = (mid - c)[1] > .25 * np.linalg.norm(mid - c)
        for t in T_:
            mt = _in(t, a, e_); P = _clip(_clip(list(t), lambda q: (q - a) @ mt - d0), lambda q: d0 + .9 - (q - a) @ mt)
            P = _clip(_clip(P, lambda q: (q - a) @ e_ + 2.5), lambda q: L_ + 2.5 - (q - a) @ e_) if len(P) > 2 else P
            for a2, m2, d2, _, e2, _ in G[:k]:
                m2 = _in(t, a2, e2)
                if len(P) < 3: break
                P = _clip(P, lambda q: (q - a2) @ m2 - d2 - .9)
            put(P, t, 'h2' if lit else 'b')
    if not glint: return
    k = max(range(N), key=lambda i: Q[i][1] * 2 - Q[i][2] * .3) if at_ is None else at_; q0 = Q[k]; e = c - q0; z = size
    r = np.cross(n, (0, 1, 0)) if abs(n[1]) < .9 else U3((0, 0, 1)) - n * n[2]; r /= np.linalg.norm(r); r = r if r @ e > 0 else -r; g = np.cross(n, r); g = g if g @ e > 0 else -g
    D = []                                                                                    # пара встаёт в ближайшее к углу место, где целиком помещается между кантами
    for i in range(N):
        a, b = Q[i], Q[(i + 1) % N]; e = (b - a) / np.linalg.norm(b - a); m = np.cross(n, e); m = m if m @ (c - a) > 0 else -m; D.append((a, m, max([d + 1.4 for q, d in kant if q == i] or [.35])))
    P0 = lambda a, b: [q0 + r * (a + x * z) + g * (b + y * z) for x, y in ((0, 1), (0, 2), (1, 2), (1, 0), (2, 0), (2, 1), (1, 1))]
    S_ = sorted(((a + b + abs(a - b) * .3, a, b) for a in np.arange(-4, 16, .5) for b in np.arange(-1, 16, .5))); w = next(((a, b) for _, a, b in S_ if all((q - o_) @ m >= d for q in P0(a, b) for o_, m, d in D)), None)
    if w is None: return
    for zz, sd in ((z, 1), (z * .5, -1))[:1 + bool(inglint and inside)]:                       # изнутри блики вдвое мельче: обзору не мешают
        for a, b in ((0, zz), (zz, 0)):
            a, b = a + w[0], b + w[1]; l0, l1 = q0 @ r, q0 @ g
            for t in T_:
                P = list(t)
                for h in (lambda q: q @ r - l0 - a, lambda q: l0 + a + zz - q @ r, lambda q: q @ g - l1 - b, lambda q: l1 + b + zz - q @ g): P = _clip(P, h)
                put(P, t, 'c0', side=sd)
def rail(F, Q, o, i, w, t=.6, prev=(), tris=None):
    """Рама вдоль ребра i шириной w: снаружи, изнутри и торец. Идёт по обоим треугольникам кривого стекла, щели под ней нет."""
    Q = [U3(q) for q in Q]; N = len(Q); c = np.mean(Q, 0); T_ = _split(Q, tris); a, b = Q[i], Q[(i + 1) % N]; e = (b - a) / np.linalg.norm(b - a)
    for tr in T_:
        n = np.cross(tr[1] - tr[0], tr[2] - tr[0]); n /= np.linalg.norm(n); n = n if n @ U3(o) > 0 else -n; m = _in(tr, a, e)
        P = _clip(list(tr), lambda q: w - (q - a) @ m); l_ = np.linalg.norm(b - a); P = _clip(_clip(P, lambda q: (q - a) @ e + 2.5), lambda q: l_ + 2.5 - (q - a) @ e) if len(P) > 2 else P
        for i2, w2 in prev:
            a2, b2 = Q[i2], Q[(i2 + 1) % N]; e2 = (b2 - a2) / np.linalg.norm(b2 - a2); m2 = _in(tr, a2, e2); P = _clip(P, lambda q: (q - a2) @ m2 - w2) if len(P) > 2 else P
        if len(P) < 3: continue
        F.append(f([tuple(q) for q in P], tuple(n), 'frame', lambda p: p.fill('a'), bevel=False)); F.append(f([tuple(q - n * t) for q in P], tuple(-n), 'trim', lambda p: p.fill('s1'), bevel=False)); L = [q for q in P if abs((q - a) @ m - w) < 1e-6]
        if len(L) == 2 and np.linalg.norm(L[0] - L[1]) > .05: F.append(f([tuple(L[0]), tuple(L[1]), tuple(L[1] - n * t), tuple(L[0] - n * t)], tuple(m), 'trim', tone='s2', bevel=False))
def window_(F, Q, o, fr, kant=(), tris=None, **k):
    """Одно стекло фонаря: дымчатый лист, рама, кант, блики. tris — на какие треугольники делится гнутое окно; рама и кант идут по всем сразу."""
    for t in _split([U3(q) for q in Q], tris): gpane(F, [tuple(q) for q in t], o, (0,) * len(t), glint=False)
    [rail(F, Q, o, i, w, prev=[(k_, w_) for k_, w_ in enumerate(fr[:i]) if w_], tris=tris) for i, w in enumerate(fr) if w]; trim_(F, Q, o, kant, tris, **k)
def win(F, Q, o, fr, glint=False, **k):
    """Окно по ширинам рам: где рама есть, за ней идёт кант."""
    window_(F, Q, o, tuple(w or 0 for w in fr), tuple((i, w) for i, w in enumerate(fr) if w), glint=glint, inglint=True, **k)
