"""Bake the cockpits of all aircraft: tools/aircraft/cabins.py [names]. Sources of the layouts are in docs/cockpits.md."""
import sys
from cabkit import *

GREY, DARK = C(104, 110, 114), C(40, 43, 47)


def mig29():
    c = Cab('mig_29', GREY, [(-5.585, .12, 2.694), (-5.505, .23, 2.675), (-5.379, .37, 2.47), (-4.603, .351, 2.712), (-3.961, .304, 2.843), (-3.28, .349, 2.85)], 1.94)
    tub(c, -5.15, -3.60, deck=True); coaming(c, -4.74, 2.815, 2.74, C(52, 55, 59)); shelf_side(c, -4.74, -4.30, .05)
    b = Board(c, c.bone('instrument_board'), (0, 2.80, -4.725), .54, .43, 12, low=.64)
    b.switches(-.200, .045, .16, .06, 4, 1, C(40, 43, 46), red=1); b.screen(.215, .080, .125, .100, 0, keys=False)
    b.dial(-.268, .145, .050, 0); b.horizon(-.150, .150, .054); b.dial(-.030, .145, .050, 5); b.dial(-.262, .265, .050, 2); b.compass(-.150, .275, .054); b.gauge(-.036, .260, .046, 60)
    b.dial(.085, .160, .052, 1); b.dial(.085, .280, .052, 3); b.warning(.232, .260, .055); b.line(.026, .20, .010, .24); b.switches(0, .385, .40, .05, 8, 1, red=1); b.build()
    pedestal(c, 0, 2.36, -4.62, .15, .26); consoles(c, -4.60, -3.80, 2.55, .215); seat(c, 0, 2.3826, -3.912, 3.14)
    hud(c, 0, 2.82, -4.72, w=.17, h=.165, body=.19); stick(c, 'c', 0, 2.10, -4.42, .50); throttle(c, 'l', -.285, 2.56, -4.36); gear_lever(c, 'l', -.325, 2.60, -4.64); pedals(c, 0, 2.03, -4.95); lamps(c, -.20, 2.815, -4.70, -.300, 2.42, -4.63); return c, ('mig_29_ua',)


def su24():
    c = Cab('su_24m', C(94, 122, 132), [(-7.576, .56, 3.142), (-6.63, .754, 3.145), (-5.992, .792, 3.145), (-5.218, .815, 3.154)], 2.42)
    tub(c, -6.78, -5.20); coaming(c, -6.30, 3.375, 3.22, C(62, 66, 68), flat=.90); X = .338; shelf_side(c, -6.30, -5.85, .06)
    b = Board(c, c.bone('instrument_board'), (0, 3.355, -6.285), 1.36, .54, 12, low=1.48); b.seam(-.42, .28, .56, .46); b.seam(.42, .28, .56, .46)
    b.dial(-.590, .150, .056, 0); b.horizon(-.455, .155, .066); b.dial(-.320, .150, .056, 5); b.dial(-.590, .300, .056, 2); b.compass(-.455, .315, .066); b.dial(-.320, .290, .056, 4); b.switches(-.48, .455, .36, .06, 7, 1, red=1)
    b.dial(-.120, .160, .058, 1); b.dial(.010, .160, .058, 3); b.gauge(-.120, .300, .054, 220, (90, 40)); b.gauge(.010, .300, .054, 130); b.lamps(-.055, .050, .24, .04, 6, 1, {(1, 0): 1, (4, 0): 2})
    b.screen(.215, .110, .155, .120, 1, keys=False, deep=.05); b.screen(.215, .330, .155, .150, 0, keys=False, deep=.035, frame=C(46, 50, 54)); b.horizon(.430, .165, .062); b.compass(.430, .315, .062); b.dial(.575, .160, .056, 0); b.dial(.575, .300, .056, 2); b.switches(.50, .455, .34, .06, 7, 1, red=1); b.build()
    pedestal(c, 0, 3.06, -6.02, .20, .82, slope=.10); consoles(c, -6.02, -5.30, 3.02, .29, cx=-X, sides=(-1,), inside=.1); consoles(c, -6.02, -5.30, 3.02, .29, cx=X, sides=(1,), inside=.1)
    for k, x in (('l', -X), ('r', X)): seat(c, x, 2.8673, -5.368, 3.70, width=.40); stick(c, k, x, 2.55, -5.88, .56, grip=C(150, 172, 180), boot=C(52, 78, 48) if k == 'l' else DARK); pedals(c, x, 2.50, -6.46)
    throttle(c, 'l', -.715, 3.03, -5.80); throttle(c, 'r', .06, 3.12, -5.72); gear_lever(c, 'l', -.735, 3.13, -6.20); hud(c, -X, 3.375, -6.27, w=.18, h=.17, body=.20)
    b2 = c.bone('pilot_hud'); hood(c, b2, .170, 3.36, -6.27, .19, .16, C(48, 51, 54)); lamps(c, -.62, 3.375, -6.26, -.700, 2.93, -6.16); return c, ('su_24m_ua',)


def su30():
    c = Cab('su_30', C(112, 124, 134), [(-6.707, .125, 3.157), (-6.625, .396, 2.929), (-6.476, .409, 2.659), (-5.506, .464, 3.184), (-4.1, .487, 3.554), (-3.432, .44, 3.595), (-2.886, .441, 3.535)], 2.42)
    c.floor = 2.42; tub(c, -5.95, -4.40); two = c; coaming(c, -5.48, 3.465, 3.24, C(70, 74, 78)); shelf_side(c, -5.48, -5.05, .05)
    b = Board(c, c.bone('instrument_board'), (0, 3.45, -5.465), .80, .47, 12, low=.86); keys(b, 0, .055, .19, .09)
    b.screen(-.320, .180, .145, .145, 0); b.screen(-.128, .180, .145, .145, 1); b.screen(.150, .180, .145, .145, 2); b.dial(.010, .160, .044, 0); b.horizon(.010, .260, .044); b.dial(.320, .150, .056, 1); b.dial(.320, .275, .056, 3)
    b.switches(-.225, .345, .36, .06, 7, 1, C(160, 166, 166)); b.switches(.150, .345, .20, .06, 4, 1, C(160, 166, 166), red=1); b.build()
    pedestal(c, 0, 2.98, -5.36, .16, .24); consoles(c, -5.34, -4.50, 3.13, .225, base=C(120, 130, 138)); seat(c, 0, 2.9811, -4.660, 3.84)
    hud(c, 0, 3.47, -5.46, w=.19, h=.18, body=.20); stick(c, 's', 0, 2.68, -5.15, .54); throttle(c, 'l', -.37, 3.14, -5.10); gear_lever(c, 'l', -.41, 3.20, -5.38); pedals(c, 0, 2.55, -5.70)
    # rear crew: the tall hood with the big screen
    r = c.rail; room(c, -4.40, -2.95, 2.62); shelf(c, -4.40, -3.94, C(62, 66, 70), crown=lambda z: np.interp(z, [-4.40, -4.25, -3.94], [3.62, 3.70, 3.78]))
    b = Board(c, 'instrument_board', (0, 3.985, -3.915), .34, .68, 9, low=.88); b.screen(0, .125, .175, .155, 3, frame=C(44, 47, 51))
    b.screen(-.235, .365, .140, .140, 0); b.screen(.060, .365, .140, .140, 1); b.screen(.245, .365, .140, .140, 2); b.dial(-.090, .325, .042, 0); b.horizon(-.090, .425, .042)
    b.dial(-.285, .525, .050, 2); b.compass(-.170, .530, .050); b.dial(.10, .530, .050, 1); b.switches(.275, .525, .15, .06, 3, 1, C(160, 166, 166), red=1); b.build()
    t = c.bone('pilot_tub')
    for sd in (-1, 1): c.beam(t, (sd*.175, 3.99, -3.93), (sd*.175, 3.955, -3.80), .02, C(74, 78, 82), wide=.02); c.beam(t, (sd*.18, 3.98, -3.86), (sd*.44, 3.60, -3.88), .018, C(74, 78, 82), wide=.06)
    c.beam(t, (-.18, 3.992, -3.86), (.18, 3.992, -3.86), .018, C(74, 78, 82), wide=.14)
    consoles(c, -3.80, -3.02, 3.35, .225, base=C(120, 130, 138)); seat(c, 0, 3.1897, -3.122, 4.04); stick(c, 's2', 0, 2.88, -3.62, .54); throttle(c, 'l2', -.35, 3.36, -3.56); pedals(c, .00001, 2.75, -4.12); shelf(c, -2.95, -2.886, C(62, 66, 70)); lamps(c, -.24, 3.465, -5.44, -.385, 3.05, -5.36); return c, ()


def su33():
    c = Cab('su_33', C(74, 124, 150), [(-6.686, .118, 3.179), (-6.605, .389, 2.951), (-6.456, .402, 2.68), (-5.405, .499, 3.233), (-4.942, .467, 3.327), (-4.371, .428, 3.344), (-3.731, .418, 3.290)], 2.36)
    tub(c, -6.08, -4.42, deck=True); coaming(c, -5.62, 3.435, 3.20, C(60, 64, 66)); shelf_side(c, -5.62, -5.15, .05)
    b = Board(c, c.bone('instrument_board'), (0, 3.42, -5.605), .84, .47, 12, low=.90); b.switches(-.30, .050, .24, .06, 5, 1, DARK, red=2); b.screen(.300, .085, .155, .115, 0, frame=C(50, 60, 68))
    b.dial(-.385, .165, .055, 0); b.horizon(-.255, .170, .060); b.dial(-.125, .165, .055, 5); b.dial(-.385, .295, .055, 2); b.compass(-.255, .310, .060); b.gauge(-.125, .290, .050, 60, (330, 70))
    b.dial(.040, .175, .057, 1); b.dial(.040, .305, .057, 3); b.gauge(.160, .175, .048, 210, (100, 40)); b.dial(.160, .300, .048, 4); b.warning(.310, .290, .060); b.line(-.040, .235, .010, .26); b.switches(0, .425, .56, .05, 10, 1, red=1); b.build()
    pedestal(c, 0, 2.95, -5.50, .15, .26); consoles(c, -5.48, -4.55, 3.06, .235); seat(c, 0, 2.794, -4.705, 3.77, width=.40)
    hud(c, 0, 3.44, -5.60, w=.18, h=.175, body=.20); hook = c.bone('pilot_hud'); stick(c, 'c', 0, 2.55, -5.30, .54, grip=C(120, 156, 172)); throttle(c, 'l', -.40, 3.07, -5.22); gear_lever(c, 'l', -.44, 3.14, -5.52); pedals(c, 0, 2.48, -5.84); lamps(c, -.24, 3.435, -5.58, -.410, 3.00, -5.49); return c, ()


def su34():
    c = Cab('su_34', C(82, 140, 162), [(-6.716, .179, 3.0), (-6.649, .561, 2.761), (-6.548, .658, 2.523), (-5.487, .742, 2.80), (-4.858, .764, 2.94), (-3.928, .842, 3.064)], 2.22)
    tub(c, -5.92, -4.10); coaming(c, -5.42, 3.295, 2.98, C(66, 70, 74), flat=.76); X = .306; shelf_side(c, -5.42, -4.95, .05)
    b = Board(c, c.bone('instrument_board'), (0, 3.28, -5.405), 1.12, .56, 11, low=1.44); b.seam(0, .28, .44, .52)
    b.screen(-.112, .105, .165, .145, 0); b.screen(.112, .105, .165, .145, 1); b.screen(-.112, .320, .165, .145, 2); keys(b, .112, .330, .18, .18)
    b.dial(-.528, .135, .050, 0); b.horizon(-.408, .140, .060); b.dial(-.285, .135, .050, 5); b.dial(-.548, .265, .050, 2); b.compass(-.418, .285, .060); b.dial(-.290, .270, .050, 1); b.switches(-.46, .430, .38, .06, 7, 1, red=1)
    b.screen(.300, .130, .125, .120, 3); b.horizon(.435, .135, .054); b.dial(.540, .135, .046, 0); b.dial(.305, .285, .050, 3); b.compass(.430, .280, .056); b.dial(.550, .265, .050, 2); b.switches(.46, .430, .38, .06, 7, 1, red=1); b.build()
    pedestal(c, 0, 2.90, -5.12, .22, .72, slope=.10); consoles(c, -5.10, -4.25, 2.83, .28, cx=-X, sides=(-1,), inside=.11); consoles(c, -5.10, -4.25, 2.83, .28, cx=X, sides=(1,), inside=.11)
    for k, x in (('l', -X), ('r', X)): seat(c, x, 2.6466, -4.392, 3.62, width=.40); stick(c, k, x, 2.36, -5.00, .54, grip=C(120, 158, 172)); pedals(c, x, 2.30, -5.58)
    throttle(c, 'l', -.68, 2.84, -4.92); throttle(c, 'r', .06, 2.97, -4.80); gear_lever(c, 'l', -.70, 2.94, -5.30); hud(c, -X, 3.30, -5.40, w=.19, h=.10, body=.21, high=.06); lamps(c, -.50, 3.295, -5.38, -.675, 2.76, -5.28); return c, ()


def rafale():
    B = C(58, 61, 66); c = Cab('rafale_c', B, [(-5.81, .413, 2.412), (-5.006, .597, 2.412), (-4.24, .648, 2.41), (-3.393, .622, 2.438), (-2.692, .492, 2.448)], 1.92)
    tub(c, -5.55, -4.02, deck=True); coaming(c, -5.06, 2.80, 2.62, C(44, 46, 50)); shelf_side(c, -5.06, -4.72, .03)
    b = Board(c, c.bone('instrument_board'), (0, 2.785, -5.045), .80, .46, 14, low=.76, colour=C(50, 53, 57)); b.screen(0, .125, .235, .185, 1, keys=False, rim=.026, deep=.03, frame=C(34, 36, 40))
    b.screen(-.262, .150, .165, .160, 0, keys=False, rim=.02); b.screen(.262, .150, .165, .160, 3, keys=False, rim=.02); b.dial(-.215, .335, .050, 0); b.screen(0, .330, .150, .110, 2, keys=False, rim=.02); b.dial(.215, .335, .050, 2); b.build()
    pedestal(c, 0, 2.34, -4.93, .17, .24); consoles(c, -4.95, -4.10, 2.385, .27, base=C(64, 67, 72)); seat(c, 0, 2.4688, -4.253, 3.09, kind='mk16')
    hud(c, 0, 2.80, -5.05, w=.24, h=.17, body=.22, high=.05); stick(c, 'r', .43, 2.385, -4.66, .17, side=True); throttle(c, 'l', -.43, 2.395, -4.66, levers=1); gear_lever(c, 'l', -.40, 2.52, -4.98); pedals(c, 0, 2.05, -5.30); lamps(c, -.22, 2.80, -5.02, -.350, 2.42, -4.94); return c, ()


def f16():
    G = C(86, 90, 94); c = Cab('f16c', G, [(-4.552, .162, 2.547), (-4.47, .315, 2.418), (-4.362, .398, 2.249), (-4.246, .398, 2.067), (-3.63, .381, 2.495), (-2.866, .525, 2.433), (-2.104, .425, 2.514), (-1.348, .291, 2.595)], 1.72)
    tub(c, -3.98, -2.32, deck=True); coaming(c, -3.50, 2.725, 2.58, C(46, 48, 52)); shelf_side(c, -3.50, -3.12, .03)
    b = Board(c, c.bone('instrument_board'), (0, 2.71, -3.485), .66, .50, 13, low=.62, colour=C(62, 65, 69)); keys(b, 0, .060, .17, .10); b.warning(-.155, .055, .045); b.screen(.165, .050, .110, .060, 3, keys=False, rim=.012, row=(388, 72, 508, 126))
    b.screen(-.215, .190, .130, .130, 0); b.screen(.215, .190, .130, .130, 1); b.dial(-.058, .175, .048, 0); b.dial(.058, .175, .048, 2); b.horizon(0, .285, .052); b.compass(0, .405, .052); b.dial(-.200, .345, .048, 3); b.dial(.200, .345, .048, 1); b.build()
    pedestal(c, 0, 2.25, -3.37, .16, .22); consoles(c, -3.36, -2.44, 2.375, .235, base=C(74, 77, 81)); seat(c, 0, 2.203, -2.625, 3.07, kind='aces')
    hud(c, 0, 2.73, -3.49, w=.20, h=.20, body=.18, high=.045, lean=22); stick(c, 'r', .37, 2.375, -3.06, .17, side=True); throttle(c, 'l', -.37, 2.385, -3.06, levers=1); gear_lever(c, 'l', -.33, 2.42, -3.40); pedals(c, 0, 1.86, -3.72); lamps(c, -.20, 2.725, -3.46, -.300, 2.28, -3.37); return c, ()


def f22():
    B = C(56, 58, 62); c = Cab('f22', B, [(-7.514, .02, 2.381), (-7.365, .395, 2.273), (-7.295, .405, 2.137), (-5.807, .396, 2.668), (-5.095, .403, 2.66), (-4.319, .408, 2.538)], 1.72)
    tub(c, -7.00, -5.40, deck=True); coaming(c, -6.52, 2.70, 2.52, C(42, 44, 48)); shelf_side(c, -6.52, -6.12, .03)
    b = Board(c, c.bone('instrument_board'), (0, 2.685, -6.505), .68, .50, 13, low=.70, colour=C(46, 48, 52)); keys(b, 0, .045, .17, .075); b.screen(-.165, .050, .105, .060, 5, keys=False, rim=.012, row=(388, 130, 508, 184)); b.screen(.165, .050, .105, .060, 5, keys=False, rim=.012, row=(386, 2, 510, 62))
    b.screen(0, .195, .180, .165, 0, rim=.024); b.screen(-.235, .195, .130, .135, 1); b.screen(.235, .195, .130, .135, 2); b.screen(0, .395, .135, .130, 3); b.switches(-.22, .345, .15, .05, 3, 1, red=1); b.switches(.22, .345, .15, .05, 3, 1); b.build()
    pedestal(c, 0, 2.20, -6.38, .17, .18); consoles(c, -6.40, -5.52, 2.36, .230, base=C(60, 63, 67)); seat(c, 0, 2.1855, -5.683, 3.04, kind='aces')
    hud(c, 0, 2.70, -6.51, w=.25, h=.17, body=.20, high=.035, lean=20); stick(c, 'r', .325, 2.36, -6.08, .17, side=True); throttle(c, 'l', -.325, 2.37, -6.08); gear_lever(c, 'l', -.345, 2.41, -6.42); pedals(c, 0, 1.86, -6.74); lamps(c, -.20, 2.70, -6.48, -.320, 2.24, -6.38); return c, ()


# ---- parts used by several cabins
def pedestal(c, cx, y, z, w, long, slope=.0):
    """The box between the knees, or between the crew when it is long."""
    b = c.bone('console_boxes'); h = y-c.floor; art = c.surface(w, long, c.colour*.85)
    P = [(cx-w/2, y, z), (cx+w/2, y, z), (cx+w/2, y-slope, z+long), (cx-w/2, y-slope, z+long)]; c.quad(b, P, art); s = c.surface
    lo = [(p[0], min(p[1]-.05, c.base(p[2], cx-w/2, cx, cx+w/2)), p[2]) for p in P]
    c.quad(b, [P[3], P[2], lo[2], lo[3]], s(w, h-slope, c.colour*.7)); c.quad(b, [P[0], P[3], lo[3], lo[0]], s(long, h, c.colour*.62)); c.quad(b, [P[2], P[1], lo[1], lo[2]], s(long, h, c.colour*.62))
    n = max(1, int(long/.11))
    for k in range(n):
        q = z+long*(k+.5)/n; v = y-slope*(k+.5)/n; u = cx+(-1) ** k*w*.18; t = .026; c.box(b, (u-t/2, v-.004, q-t/2), (u+t/2, v+t*.7, q+t/2), RED if k == 1 else AMBER if k % 4 == 3 else C(168, 172, 170) if k % 2 else C(34, 36, 40), skip='b')


def shelf_side(c, z0, z1, drop):
    """A ledge under the glass line that hides the joint with the skin."""
    b = c.bone('pilot_tub'); zs = sorted({z0, z1, c.rail[-1, 0], *[z for z in c.rail[:, 0] if z > z0]})
    for a, d in zip(zs, zs[1:]):
        (w0, y0), (w1, y1) = c.edge(a), c.edge(d); art = c.surface(.035, d-a, c.dark*1.15, noise=False); side = c.surface(d-a, .04, c.dark*.9, noise=False)
        for sd in (-1, 1):
            P = [(sd*w0, y0, a), (sd*(w0-.035), y0-.008, a), (sd*(w1-.035), y1-.008, d), (sd*w1, y1, d)]; c.quad(b, P if sd < 0 else [P[1], P[0], P[3], P[2]], art)
            Q = [P[1], P[2], C(*P[2])-C(0, .04, 0), C(*P[1])-C(0, .04, 0)]; c.quad(b, Q if sd > 0 else [Q[1], Q[0], Q[3], Q[2]], side)


def keys(b, x, y, w, h):
    """Up-front keypad with a line display."""
    b.rect(x, y, w, h, C(34, 36, 40), C(80, 84, 88)); b.rect(x, y-h*.28, w*.80, h*.24, C(8, 14, 10)); u, v = b.px(x-w*.34, y-h*.28); b.img[int(v), int(u):int(u+w*.68*PANEL):2] = GREEN
    for i in range(4):
        for j in range(2): u, v = b.px(x-w*.40+w*.80*(i+.5)/4, y+h*(.06+.26*j)); b.img[int(v):int(v)+1, int(u)-1:int(u)+1] = C(170, 172, 168)


def hood(c, bone, x, y, z, w, high, colour):
    """Rubber visor of the radar scope."""
    for sd in (-1, 1): c.box(bone, (x+sd*w/2-.008, y-high, z), (x+sd*w/2+.008, y, z+.12), colour, skip='n')
    c.box(bone, (x-w/2, y-.012, z), (x+w/2, y+.004, z+.13), colour, skip='n')


def room(c, front, back, floor):
    keep = c.floor; c.floor = floor; tub(c, front, back); c.floor = keep


ALL = dict(mig_29=mig29, su_24m=su24, su_30=su30, su_33=su33, su_34=su34, rafale_c=rafale, f16c=f16, f22=f22)
if __name__ == '__main__':
    for n in sys.argv[1:] or ALL: c, copies = ALL[n](); c.save(copies)
