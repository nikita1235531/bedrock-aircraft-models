"""Приборы и мелкие части ручек в крупном пикселе кабины."""
from geo import *
WHITE, GREY, ORG, RED, GRN, SKY, EARTH = 'dfe3e0', '7d8688', 'e08a2a', 'c0302a', '55c24a', '6d818f', '5a4636'
def dial(p, x, y, r, kind='plain', needle=.12):
    """Круглый прибор в мелких пикселях: ободок, чёрное поле, риски, стрелка."""
    for j in range(int(y - r) - 1, int(y + r) + 2):
        for i in range(int(x - r) - 1, int(x + r) + 2):
            dx, dy = i + .5 - x, j + .5 - y; d = math.hypot(dx, dy)
            if d > r: continue
            c = '2f3336' if d > r - .95 and dx + dy < 0 else '0c0d0e' if d > r - .95 else '15171a'
            if kind == 'adi' and d <= r - .95: c = SKY if dy < -.4 else EARTH if dy > .4 else WHITE
            p.px(i, j, c)
    if kind in ('plain', 'clock', 'hsi', 'vvi') and r > 2.4:
        for k in range(12 if r > 4 else 8): a = math.tau * k / (12 if r > 4 else 8); p.px(int(x + (r - 1.6) * math.cos(a)), int(y + (r - 1.6) * math.sin(a)), GREY)
    a = math.tau * needle - math.pi / 2; n = max(1, int(r - 1.6))
    if kind == 'adi': [p.px(int(x + k), int(y), ORG) for k in (-3, -2, 1, 2)]; p.px(int(x), int(y) + 1, ORG)
    elif kind == 'vvi': [p.px(int(x + k), int(y), ORG) for k in range(-n + 1, n)]; [p.px(int(x), int(y + k), ORG) for k in range(-n + 1, n)]
    elif kind == 'hsi': [p.px(int(x), int(y + k), WHITE) for k in range(-n + 1, n)]; [p.px(int(x + k), int(y) + 1, WHITE) for k in (-2, -1, 1, 2)]; p.px(int(x - r + 1), int(y), ORG); p.px(int(x + r - 1), int(y), ORG)
    else: [p.px(int(x + math.cos(a) * k), int(y + math.sin(a) * k), WHITE) for k in range(n + 1)]
def lamp(p, x, y, w, h, c): p.rect(x, y, w, h, '0e0f10'); p.rect(x, y, w - 1, h - 1, c)
def art(kind):
    def d(p):
        W, H = p.w, p.h
        for j in range(H):
            for i in range(W):
                t = i / max(1, W - 1); c = 'c0' if t < .2 else 'h1' if t < .4 else 'a' if t < .7 else 's1'
                if kind == 'grip' and j % 3 == 2: c = {'c0': 'a', 'h1': 'b', 'a': 's1', 's1': 'd'}[c]
                if kind == 'rod' and j % 6 == 5: c = 's1'
                p.px(i, j, c)
        if kind == 'head': p.fill('a'); p.edge(); p.rect(1, 1, 1, 1, RED); p.px(W - 2, 1, GREY)
    return d
def small(B, a, b, mat, kind, **k):
    """Коробочка ручки в мелких пикселях."""
    n = len(B.F); B.box(a, b, mat, dict.fromkeys('nsew', art(kind)), **k); [q.update(res=5) for q in B.F[n:]]
