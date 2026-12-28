"""Bake the cockpits of all aircraft: tools/aircraft/cabins.py [names]. The style is described in docs/cockpits.md."""
import sys
from cabkit import *

R, O, B, Y, G, K = C(255, 62, 20), C(224, 144, 84), C(76, 150, 250), C(176, 166, 120), C(70, 200, 90), C(84, 84, 84)
M = C(145, 145, 145)


def station(c, z, top, half, low, k, cols, ped, back, cushion, head, width, frame, pad, style, wide, drop=.10, lean=16, tag='', fields=None, reach=.46, long=.30):
    """One seat behind its own board: board, pedestal, sills, grips and seat."""
    b = Board(c, z, top, c.colour, k, lean, tag=tag).build(half, low, cols); b.pedestal(long, cols=ped)
    y = ledges(c, z+.08, back+.10, drop, wide, c.colour); s = tag or ''
    zg = back-reach; w = c.edge(zg)[0]-SEAL-wide/2+.02
    grip(c, 'move_fb_stick_r'+s, w-.02, y(zg)-.004, zg); grip(c, 'move_fb_power_l'+s, -w+.02, y(zg+.03)-.004, zg+.03, flip=-1)
    cluster(c, w-.01, y(zg+.20), zg+.20, fields or {}); seat(c, 0, cushion, back, head, width, frame, pad, style); return b


def mig29():
    c = Cab('mig_29', C(66, 66, 66), [(-5.585, .12, 2.694), (-5.505, .23, 2.675), (-5.379, .37, 2.47), (-4.603, .351, 2.712), (-3.961, .304, 2.843), (-3.28, .349, 2.85)], 1.94, C(48, 48, 48))
    tub(c, -5.15, -3.60, deck=True); shield(c, -4.76, 2.825, None, c.colour)
    station(c, -4.735, 2.84, .275, .32, .84, dict(left={}, right={}), {}, -3.912, 2.3826, 3.14, .40, C(66, 66, 66), C(48, 56, 54), 'check', .115, drop=.17, reach=.58)
    lights(c, -.13, 2.827, -4.735); return c, ('mig_29_ua',)


def su30():
    S = C(88, 122, 150); keysA = dict(left_top={0: R}, left={0: R}, right_top={0: B, 3: B, 4: O, 5: O}, right={0: O, 1: B, 5: B}, toggles=[M, R]); ped = {('t', 1): C(96, 50, 70), ('t', 4): C(96, 50, 70), ('l', 5): O, ('r', 1): B, ('r', 4): O}
    c = Cab('su_30', S, [(-6.707, .125, 3.157), (-6.625, .396, 2.929), (-6.476, .409, 2.659), (-5.506, .464, 3.184), (-4.1, .487, 3.554), (-3.432, .44, 3.595), (-2.886, .441, 3.535)], 2.42, C(56, 78, 98))
    tub(c, -5.95, -4.40); shield(c, -5.49, 3.475, None, S); grey, pad = C(66, 66, 66), C(80, 80, 80); F = {(0, 0): R, (1, 1): R, (2, 0): O}
    station(c, -5.465, 3.49, .36, .43, 1., keysA, ped, -4.660, 2.9811, 3.84, .46, grey, pad, 'stripe', .15, drop=.10, fields=F)
    keep = c.floor; c.floor = 2.62; tub(c, -4.40, -2.95); shelf(c, -4.40, -3.955, S, crown=lambda z: np.interp(z, [-4.40, -4.22, -3.955], [3.62, 3.74, 3.80]), line=True); shelf(c, -2.95, -2.886, c.dark)
    station(c, -3.93, 3.815, .36, .43, .96, keysA, ped, -3.122, 3.1897, 4.04, .46, grey, pad, 'stripe', .15, drop=.10, tag='2', fields=F); c.floor = keep; lights(c, -.17, 3.477, -5.47); return c, ()


def su33():
    A = C(110, 190, 225); cols = dict(left_top={0: A, 2: R, 3: R, 5: R}, left={0: R, 1: A, 4: A}, right_top={0: Y, 1: A, 2: A, 5: R}, right={0: R, 2: Y, 5: Y}, mid={0: A, 2: Y, 5: A}, toggles=[M, R]); ped = {('t', 0): Y, ('t', 3): A, ('l', 1): A, ('l', 4): Y, ('r', 0): Y, ('r', 3): A}
    c = Cab('su_33', C(70, 70, 72), [(-6.686, .118, 3.179), (-6.605, .389, 2.951), (-6.456, .402, 2.68), (-5.405, .499, 3.233), (-4.942, .467, 3.327), (-4.371, .428, 3.344), (-3.731, .418, 3.290)], 2.36, C(50, 50, 52))
    tub(c, -6.08, -4.42, deck=True); shield(c, -5.63, 3.445, None, c.colour)
    station(c, -5.605, 3.46, .38, .44, 1., cols, ped, -4.705, 2.794, 3.77, .48, C(60, 60, 61), C(70, 70, 71), 'cross', .15, drop=.10, fields={(0, 0): A, (1, 0): A, (2, 1): Y, (0, 2): A}); lights(c, -.17, 3.447, -5.61); return c, ()


def rafale():
    c = Cab('rafale_c', C(72, 74, 78), [(-5.81, .413, 2.412), (-5.006, .597, 2.412), (-4.24, .648, 2.41), (-3.393, .622, 2.438), (-2.692, .492, 2.448)], 1.92, C(46, 48, 52)); T = C(100, 230, 192)
    cols = dict(left_top={1: T}, right_top={4: T, 5: O}, left={0: O}, right={0: T, 5: O}, toggles=[O, M]); tub(c, -5.55, -4.02, deck=True); shield(c, -5.08, 2.845, None, c.colour)
    station(c, -5.055, 2.86, .40, .46, 1.1, cols, {('t', 0): O, ('t', 5): O, ('l', 2): T, ('r', 3): T}, -4.253, 2.4688, 3.09, .46, C(58, 60, 63), C(62, 64, 66), 'stripe', .20, drop=.035, long=.20, fields={(0, 0): O, (1, 1): T, (2, 2): O}); lights(c, -.18, 2.847, -5.06); return c, ()


def f16():
    c = Cab('f16c', C(92, 95, 98), [(-4.552, .162, 2.547), (-4.47, .315, 2.418), (-4.362, .398, 2.249), (-4.246, .398, 2.067), (-3.63, .381, 2.495), (-2.866, .525, 2.433), (-2.104, .425, 2.514), (-1.348, .291, 2.595)], 1.72, C(60, 62, 65))
    cols = dict(left_top={0: G}, right_top={5: G, 4: G}, left={5: O}, right={0: O}, toggles=[M, G]); tub(c, -3.98, -2.32, deck=True); shield(c, -3.53, 2.745, None, c.colour)
    station(c, -3.505, 2.76, .31, .355, .92, cols, {('t', 2): G, ('t', 3): G, ('l', 0): O, ('r', 5): O}, -2.625, 2.203, 3.07, .46, C(74, 76, 78), C(74, 82, 62), 'plain', .15, drop=.10, fields={(0, 0): G, (2, 0): R, (1, 2): O}); lights(c, -.16, 2.747, -3.51); return c, ()


def f22():
    c = Cab('f22', C(84, 86, 78), [(-7.514, .02, 2.381), (-7.365, .395, 2.273), (-7.295, .405, 2.137), (-5.807, .396, 2.668), (-5.095, .403, 2.66), (-4.319, .408, 2.538)], 1.72, C(56, 58, 52)); W = C(190, 214, 222)
    cols = dict(left_top={0: B, 1: B}, right_top={5: B}, right={0: B, 5: R}, left={5: R}, toggles=[W, W]); tub(c, -7.00, -5.40, deck=True); shield(c, -6.55, 2.735, None, c.colour)
    station(c, -6.525, 2.745, .30, .36, .92, cols, {('t', 0): R, ('t', 5): R, ('l', 5): R, ('r', 5): G}, -5.683, 2.1855, 3.04, .46, C(66, 68, 62), C(112, 122, 126), 'plain', .14, drop=.10, fields={(0, 0): R, (1, 0): R, (2, 2): G}); lights(c, -.16, 2.737, -6.53); return c, ()


def pair(c, z, top, half, low, k, cols, ped, back, cushion, head, x, wide, frame, pad, style, drop, lean=14, reach=.50, fields=None):
    """Two seats behind one board."""
    b = Board(c, z, top, c.colour, k, lean, turn=6).build(half, low, cols, wide=.86, twin=True); b.pedestal(.34, slope=26, cols=ped, width=.32)
    # A low tunnel carries the pedestal back between the seats.
    t = c.bone('console_boxes'); e = b.at(0, b.bottom)[1]-.045-.34*np.sin(np.radians(26)); z1 = z+.12+.30; w = .075; e = max(e, max(c.base(q, -w, 0, w) for q in (z1, z1+.15, z1+.3, back))+.12); c.box(t, (-w, c.base(back, -w, 0, w), z1), (w, e, back+.05), c.colour, skip='b')
    y = ledges(c, z+.08, back+.10, drop, wide, c.colour); zg = back-reach; o = c.edge(zg)[0]-SEAL-wide/2+.02
    grip(c, 'move_fb_power_l', -o+.01, y(zg)-.004, zg, flip=-1); grip(c, 'move_fb_stick_r', o-.01, y(zg)-.004, zg); cluster(c, o, y(zg+.20), zg+.20, fields or {}); cluster(c, -o, y(zg+.20), zg+.20, fields or {})
    grip(c, 'move_fb_stick_l', -.03, e-.004, z1+.10); grip(c, 'move_fb_power_r', .03, e-.004, z1+.26, flip=-1)
    for sd in (-1, 1): seat(c, sd*x, cushion, back, head, .46, frame, pad, style)


def su24():
    T = C(74, 128, 138); c = Cab('su_24m', T, [(-7.576, .56, 3.142), (-6.63, .754, 3.145), (-5.992, .792, 3.145), (-5.218, .815, 3.154)], 2.42, C(50, 86, 94)); tub(c, -6.78, -5.20); shield(c, -6.31, 3.385, None, T, flat=.72)
    pair(c, -6.285, 3.40, .68, .74, .98, dict(left={0: R, 1: R}, right={0: O, 3: O}, mid={0: O, 5: O}, toggles=[R, M]), {('t', 0): O, ('t', 5): O, ('l', 2): R, ('r', 2): R}, -5.368, 2.8673, 3.70, .338, .14, C(60, 60, 58), C(84, 80, 66), 'stripe', .10, fields={(0, 0): O, (1, 1): R}); lights(c, -.32, 3.387, -6.29); return c, ('su_24m_ua',)


def su34():
    T = C(26, 146, 172); c = Cab('su_34', T, [(-6.716, .179, 3.0), (-6.649, .561, 2.761), (-6.548, .658, 2.523), (-5.487, .742, 2.80), (-4.858, .764, 2.94), (-3.928, .842, 3.064)], 2.22, C(18, 98, 116)); tub(c, -5.92, -4.10); shield(c, -5.43, 3.255, None, T, flat=.70)
    pair(c, -5.405, 3.27, .60, .71, .98, dict(left_top={}, toggles=[R, M]), {}, -4.392, 2.6466, 3.60, .306, .14, C(64, 61, 61), C(54, 46, 46), 'stripe', .10, fields={(0, 0): R, (2, 1): R}); lights(c, -.30, 3.257, -5.41); return c, ()


def lights(c, x, y, z):
    """Master warning on the shield."""
    n = c.bone('move_fb_warn'); c.box(n, (x-.022, y, z-.045), (x+.022, y+.026, z), C(250, 56, 30), skip='b')


ALL = dict(mig_29=mig29, su_24m=su24, su_30=su30, su_33=su33, su_34=su34, rafale_c=rafale, f16c=f16, f22=f22)
if __name__ == '__main__':
    for n in sys.argv[1:] or ALL: c, copies = ALL[n](); c.save(copies)
