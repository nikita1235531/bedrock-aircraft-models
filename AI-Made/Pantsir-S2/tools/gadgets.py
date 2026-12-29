"""Приборы, экраны и рычаги кабины. Рисунок свой, пиксель мельче обычного (res), чтобы с места всё читалось."""
from geo import *
WHITE, GREY, ORG, RED, GRN, INK = 'dfe3e0', '7d8688', 'd9801f', 'b8302a', '61a71c', '101214'
def dial(p, x, y, r, needle=.62, warn=None):
    """Круглый прибор: ободок, чёрное поле, риски, красная зона, стрелка."""
    for j in range(int(y - r), int(y + r) + 1):
        for i in range(int(x - r), int(x + r) + 1):
            dx, dy = i + .5 - x, j + .5 - y; d = math.hypot(dx, dy)
            if d <= r: p.px(i, j, INK if d <= r - 1 else '6f787b' if dx + dy < 0 else '2b2f32')
    n = 10 if r > 4 else 6
    for k in range(n + 1):
        t = .375 + .75 * k / n; a = math.tau * t; q = r - 1.7
        p.px(int(x + q * math.cos(a)), int(y + q * math.sin(a)), RED if warn and k >= n - warn else GREY if r <= 4 else WHITE if k % 2 == 0 else GREY)
    a = math.tau * needle; [p.px(int(x + math.cos(a) * k * .5), int(y + math.sin(a) * k * .5), ORG) for k in range(int((r - 2.2) * 2))]; p.px(int(x), int(y), GREY)
def lamps(p, x, y, C, step=3): [(p.rect(x + i * step, y, 2, 2, INK), p.rect(x + i * step, y, 2, 1, c), p.px(x + i * step, y + 1, c)) for i, c in enumerate(C)]
def keys(p, x, y, nx, ny, dx=4, dy=4, w=3, h=3, on=()):
    for j in range(ny):
        for i in range(nx): a, b = x + i * dx, y + j * dy; p.rect(a, b, w, h, '262a2d'); p.rect(a, b, w, 1, '5b6468'); (i, j) in on and p.rect(a + 1, b + 1, w - 2, 1, GRN)
def base(p, t='b'): p.fill(t); p.edge()
def fine(B, a, b, mat, deco=None, res=4, **k):
    """Коробка с мелким пикселем на гранях, которые рисует deco."""
    n = len(B.F); B.box(a, b, mat, deco, **k)
    for q in B.F[n:]: q.update(res=res)
def scope(p):
    """Экран обзора: круги дальности, сектор, отметки целей, строки по бокам."""
    W, H = p.w, p.h; p.fill('0d1a14'); r = H / 2 - 1.5; x, y = W * .42, H / 2
    for j in range(H):
        for i in range(W):
            d = math.hypot(i + .5 - x, j + .5 - y); a = math.atan2(j + .5 - y, i + .5 - x)
            if abs(d - r) < .55 or abs(d - r * .52) < .5: p.px(i, j, '2f7d3a')
            elif d < r and -1.2 < a < -.75: p.px(i, j, '1b4424')
    [p.px(int(x), j, '225c2c') for j in range(int(y - r), int(y + r), 2)]; [p.px(i, int(y), '225c2c') for i in range(int(x - r), int(x + r), 2)]
    for a, b, c in ((.5, -.42, '7ee07a'), (-.45, -.3, 'd9801f'), (.2, .55, '7ee07a')): p.rect(int(x + a * r), int(y + b * r), 2, 2, c)
    [p.rect(int(x + r) + 2, 2 + 3 * k, n, 1, '4fb45a') for k, n in enumerate((4, 3, 5, 3, 4)) if 2 + 3 * k < H - 1]
def sight(p):
    """Экран прицела: небо, полоса земли, рамка цели, перекрестие."""
    W, H = p.w, p.h; [p.rect(0, j, W, 1, '8d9896' if j < H * .3 else '7a8583' if j < H * .62 else '3f4846' if j < H * .8 else '2f3735') for j in range(H)]; x, y = W // 2, H // 2 - 1
    [p.px(i, y, 'e6ebe8') for i in range(x - 8, x + 8) if abs(i - x) > 2]; [p.px(x, j, 'e6ebe8') for j in range(y - 5, y + 6) if abs(j - y) > 2]
    for a in (-4, 3): [p.px(x + a, y + b, '7ee07a') for b in (-3, -2, 1, 2)]
    p.rect(x - 1, y, 2, 1, '2a302e'); p.rect(1, 1, 5, 1, '7ee07a'); p.rect(1, H - 2, 8, 1, '7ee07a'); p.rect(W - 6, H - 2, 5, 1, '7ee07a')
def screen(m, B, name, x0, x1, y0, y1, z, art, tilt=12):
    """Монитор: корпус с клавишами по краям и отдельная кость экрана под картинку мода."""
    c = ((x0 + x1) / 2, (y0 + y1) / 2, z); r = dict(rot=(tilt, 0, 0), o=c)
    def bez(p): base(p); [p.rect(i, p.h - 3, 2, 2, '5b6468') for i in range(4, p.w - 5, 4)]; [p.rect(p.w - 3, j, 2, 2, '5b6468') for j in range(3, p.h - 6, 4)]; p.px(2, p.h - 3, GRN)
    fine(B, (x0, y0, z - 1.8), (x1, y1, z), 'case', dict(s=bez, u=lambda p: base(p, 'h1')), **r)
    g = Bag(); fine(g, (x0 + .5, y0 + 1.05, z + .02), (x1 - 1.05, y1 - .5, z + .06), 'case', dict(s=art), hide='newud', **r); return lambda: put(m, g, name, c)
def put(m, B, name, c):
    with m.group(name, c): B.put(m, name, c)
def lever(m, name, x, y, z, h, tilt=12, knob='tyre', w=.5, k=1.5, boot=True):
    """Рычаг в своей кости: ось внизу, стержень, рукоятка."""
    B = Bag(); r = dict(rot=(tilt, 0, 0), o=(x, y, z))
    if boot: B.box((x - 1.3, y, z - 1.3), (x + 1.3, y + .6, z + 1.3), 'rubber', dict(u=lambda p: p.edge()), hide='d')
    fine(B, (x - w / 2, y + .5, z - w / 2), (x + w / 2, y + h, z + w / 2), 'iron', dict.fromkeys('nsew', lambda p: (p.fill('a'), p.rect(0, 0, 1, p.h, 'h1'))), hide='d', **r); fine(B, (x - k / 2, y + h, z - k / 2), (x + k / 2, y + h + k * 1.1, z + k / 2), knob, dict.fromkeys('nsewu', lambda p: (p.fill('b'), p.edge())), **r); put(m, B, name, (x, y, z))
def pedal(m, name, x, y, z, w=1.8, h=2.6, tilt=28):
    B = Bag(); r = dict(rot=(tilt, 0, 0), o=(x, y, z)); fine(B, (x - w / 2, y, z - .3), (x + w / 2, y + h, z + .3), 'iron', dict(s=lambda p: (p.fill('b'), p.edge(), [p.rect(1, j, p.w - 2, 1, 's2') for j in range(2, p.h - 1, 2)])), **r); put(m, B, name, (x, y, z))
def bottle(B, x, y, z, s=1):
    """Огнетушитель: квадратный, красный, с белой этикеткой."""
    B.box((x - 1.6, y, z - 1.6), (x + 1.6, y + 6.4, z + 1.6), 'red', dict.fromkeys('nsew', lambda p: (p.fill('b'), p.edge(), p.rect(0, 2, p.w, 2, WHITE)))); B.box((x - .7, y + 6.4, z - .7), (x + .7, y + 7.8, z + .7), 'iron', hide='d')
