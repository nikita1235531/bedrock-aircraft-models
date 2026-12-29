"""Сопла и мотогондолы в пиксельном стиле: восемь крупных граней, у каждой свой ровный тон по свету, створки — продольные полосы в пиксель, толстый срез, внутри чёрная глубина. Лопаток и диска турбины нет."""
from geo import *
T8 = ('h1', 'h2', 'a', 'b', 's1', 's2')
def tone8(m, up=0): return max(0, min(5, (1 if math.sin(m) > .8 else 2 if math.sin(m) > .3 else 3 if math.sin(m) > -.3 else 4) + up))
def nozzle(F, cx, cy, bands, inner, step=3, mat='hot', n=8, grow=1.045):
    """bands — [(z, r, вид пояса до следующей точки)] от мотогондолы к срезу: ring — гладкое кольцо, petal — створки, smooth — труба без створок; inner — [(z, r)] от кромки вглубь. Всё в юнитах, step — шаг полос."""
    P = lambda a, r, z: (cx + r * grow * math.cos(a), cy + r * grow * math.sin(a), z); A = [math.tau * (i + .5) / n for i in range(n + 1)]; z0, ze = bands[0][0], bands[-1][0]
    def put(Q, out, mt, d): F.append(f([tuple(q) for q in Q], tuple(out), mt, d, bevel=False, **(dict(v_axis=(0, 0, 1)) if abs(out[2]) < .9 else {})))
    for i in range(n):
        a, b = A[i], A[i + 1]; m = (a + b) / 2; o = U3((math.cos(m), math.sin(m), 0)); k = tone8(m)
        for (za, ra, kind), (zb, rb, _) in zip(bands, bands[1:]):
            def d(p, kind=kind, zb=zb, k=k):
                p.fill(T8[max(0, k - 1)] if kind == 'ring' else T8[k])
                if kind == 'petal':
                    for c in range(p.w): c % step == 0 and p.rect(c, 0, 1, p.h, 'd' if k > 2 else 's2'); c % step == 1 and p.rect(c, 0, 1, p.h, T8[max(0, k - 1)])
                if zb != ze: tone_at(p, line_at(where(p)[2], zb - .5), 's2')
            put([P(a, ra, za), P(b, ra, za), P(b, rb, zb), P(a, rb, zb)], o, mat, d)
        r0, re = bands[0][1], bands[-1][1]; ri = max(r0 * .7, inner[1][1] + .05); put([P(a, r0, z0), P(b, r0, z0), P(b, ri, z0), P(a, ri, z0)], (0, 0, -1), mat, lambda p: p.fill('s2'))
        put([P(a, re, ze), P(b, re, ze), P(b, inner[0][1], ze), P(a, inner[0][1], ze)], (0, 0, 1), mat, lambda p: p.fill('b'))
        for j, ((za, ra), (zb, rb)) in enumerate(zip(inner, inner[1:])): put([P(a, ra, za), P(b, ra, za), P(b, rb, zb), P(a, rb, zb)], -o, 'soot', lambda p, j=j, m=m: p.fill('s1' if j == 0 and math.sin(m) < -.3 else 's2'))
    put([P(a, inner[-1][1], inner[-1][0]) for a in A[:n]], (0, 0, 1), 'soot', lambda p: p.fill('0b0c0d'))
def hump(F, V_, cx, HP, mats):
    """Горб мотогондолы над палубой: плавно вырастает и переходит в кольцо сопла. HP — (станция, полуширина, верх, низ); mats — краска каждого пояса."""
    def sec(s, w, hi, lo): m = lo + (hi - lo) * .52; return [V_(cx + a * w, y, s) for a, y in ((-1, lo), (-1, m), (-.45, hi), (.45, hi), (1, m), (1, lo))]
    R = [sec(*h) for h in HP]
    for A, B, mt in zip(R, R[1:], mats):
        for i, o in enumerate(((-1, 0, 0), (-1, 1.2, 0), (0, 1, 0), (1, 1.2, 0), (1, 0, 0))): patch4(F, [A[i], A[i + 1], B[i + 1], B[i]], o, mt)
    F.append(f(R[0], (0, 0, -1), mats[0], tone='s1', bevel=False))
def engine_tube(F, V_, cx, S, n=8, grow=1.045):
    """Мотогондола перед соплом: восьмигранная труба с теми же гранями, вырастает из палубы и подходит к кольцу сопла. S — (станция, высота оси, радиус, краска пояса до следующей точки): skin — обшивка корпуса, иначе металл."""
    A = [math.tau * (i + .5) / n for i in range(n + 1)]; P = lambda a, h: V_(cx + h[2] * grow * math.cos(a), h[1] + h[2] * grow * math.sin(a), h[0])
    for i in range(n):
        a, b = A[i], A[i + 1]; m = (a + b) / 2; o = U3((math.cos(m), math.sin(m), 0)); k = tone8(m)
        for A_, B_ in zip(S, S[1:]):
            if A_[0] < 15.3 and math.sin(m) < -.1: continue                                       # низ трубы внутри корпуса
            Q = [P(a, A_), P(b, A_), P(b, B_), P(a, B_)]
            if A_[3] == 'skin': patch4(F, Q, o, O); continue
            F.append(f(Q, tuple(o), A_[3], lambda p, k=k, z=Q[2][2]: (p.fill(T8[k]), p.rect(0, 0, 1, p.h, T8[max(0, k - 1)]), tone_at(p, line_at(where(p)[2], z - .5), 's2')), bevel=False, v_axis=(0, 0, 1)))
