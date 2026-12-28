"""Bake the Rafale C airframe: tools/aircraft/rafale.py writes rafale_c.mesh, its cabin and livery.

Stations were measured on the three-view drawing of the Rafale B (15.27 m long, 10.9 m span) and compared
with a single-seat model from twelve sides. Metres from the nose tip, the axis and the ground, times 20.
"""
import math
import meshkit
from meshkit import *
from gearkit import Kit
from rafale_paint import paint

meshkit.LIVERIES = 1
OFFSET = (0, .10, -8.10)
REV = 'a630d36'
CABIN_Y = -.60                          # the previous cockpit stood too tall
old = Donor('rafale_c', ('rafale_c',), REV)
m20 = lambda pts: [(x*20, y*20) for x, y in pts]
def loft_(name, bone, st, **k): return Mesh(name, bone, k.pop('mat', 'skin'), k.pop('side', 0)).loft([full(m20(h), s*20) for s, h in st], **k)

root = Bone('airframe')
kit = Kit('', OFFSET); P = kit.P
spine = Bone('pilot_spine'); fin_ = Bone('pilot_fin_r'); extra = Bone('detail_access'); BN = {}
for s, S in ((1, 'r'), (-1, 'l')): BN['duct', s] = Bone('duct_'+S)
well = lambda x, w, a, b: (P(x-w, 0, 0)[0], P(x+w, 0, 0)[0], P(0, 0, a)[2], P(0, 0, b)[2])
MAIN, NOSE, ROOF = (.70, .28, -.36, 1.80), (0, .235, -3.52, -1.55), 2.15
# ---------------------------------------------------------------- forebody, open above the cabin
FORE = [(0, [(.02, 1.55), (.04, 1.545), (.045, 1.53), (.03, 1.51), (.015, 1.505)]), (.8, [(.10, 1.80), (.20, 1.73), (.25, 1.60), (.17, 1.48), (.07, 1.44)]), (1.5, [(.18, 2.04), (.35, 1.92), (.42, 1.72), (.30, 1.46), (.13, 1.38)]),
        (2.32, [(.42, 2.32), (.55, 2.17), (.59, 1.87), (.43, 1.44), (.20, 1.33)]), (3.1, [(.62, 2.33), (.69, 2.2), (.72, 1.93), (.54, 1.46), (.26, 1.28)]), (4.2, [(.66, 2.34), (.84, 2.25), (.90, 2.02), (.62, 1.50), (.30, 1.22)]),
        (4.5, [(.66, 2.34), (.88, 2.26), (.94, 2.04), (.62, 1.5), (.30, 1.10)]), (5.08, [(.64, 2.35), (.98, 2.30), (1.05, 2.12), (.33, 1.90), (.30, 1.10)]),        # undercut: the cheeks feed the intakes
        (5.42, [(.62, 2.36), (1.02, 2.31), (1.14, 2.12), (.33, 1.92), (.30, 1.10)]), (6.6, [(.55, 2.44), (1.04, 2.36), (1.28, 2.10), (.33, 1.95), (.30, 1.10)])]
F = [full(m20(h), s*20) for s, h in FORE]; m = Mesh('forebody', root)
for k, (a, b) in enumerate(zip(F, F[1:])):
    for i in range(10):
        j = (i+1) % 10
        if i == 9 and 3 <= k <= 7 or i == 4 and k >= 6: continue
        m.f(a[i], a[j], b[j], b[i])
m.f(*F[0][::-1], mat='metal')
c = Mesh('cabin_wall', root, 'dark')
for s_, w in ((2.34, .42), (5.40, .60)):
    q = [(-w*20, 41, s_*20), (w*20, 41, s_*20), (w*20, 46.4, s_*20), (-w*20, 46.4, s_*20)]; c.f(*(q if s_ > 4 else q[::-1]))
NOSE_BELLY = [(-6, 22, 90), (6, 22, 90), (6, 22, 132), (-6, 22, 132)]
Mesh('belly', root).cut(NOSE_BELLY, [well(*NOSE)])
# ---------------------------------------------------------------- centre body and nacelles
BODY = [(6.14, [(.5, 2.36), (1.0, 2.30), (1.20, 2.08), (1.24, 1.5), (1.02, 1.10)]), (6.6, [(.55, 2.46), (1.05, 2.38), (1.30, 2.12), (1.33, 1.5), (1.02, 1.10)]), (10.5, [(.5, 2.5), (1.02, 2.42), (1.32, 2.1), (1.32, 1.55), (1.02, 1.10)]),
        (12.2, [(.45, 2.48), (1.0, 2.40), (1.28, 2.08), (1.26, 1.65), (.98, 1.28)]), (13.1, [(.3, 2.42), (.88, 2.35), (1.16, 2.08), (1.16, 1.72), (.8, 1.50)]), (13.5, [(.1, 2.2), (.7, 2.22), (1.0, 2.0), (1.0, 1.78), (.7, 1.62)])]
F = [full(m20(h), s*20) for s, h in BODY]; m = Mesh('centre', root)
for k, (a, b) in enumerate(zip(F, F[1:])):
    for i in range(10):
        if i == 4 and k < 2: continue
        j = (i+1) % 10; m.f(a[i], a[j], b[j], b[i])
cap = lambda pts: [(x*20, y*20, 122.8) for x, y in pts]          # front frame with a gap for the nose wheel bay
for s in (1, -1):
    q = cap([(s*x, y) for x, y in ((.30, 1.10), (.30, 2.36), (.5, 2.36), (1.0, 2.30), (1.20, 2.08), (1.24, 1.5), (1.02, 1.10))]); m.f(*(q if s > 0 else q[::-1]), mat='duct')
m.f(*cap([(-.30, ROOF+.02), (-.30, 2.36), (.30, 2.36), (.30, ROOF+.02)]), mat='duct')
MAIN_BELLY = [(-20.4, 22, 122.8), (20.4, 22, 122.8), (20.4, 22, 210), (-20.4, 22, 210)]
Mesh('belly', root).cut(MAIN_BELLY, [(-6, 6, 122.8, 132)]+[well(s*MAIN[0], *MAIN[1:]) for s in (1, -1)])
EX, EY, NS = 14.6, 38.4, 8
for s, S in ((1, 'r'), (-1, 'l')):
    A = [octo(s*EX, EY, r, z, NS) for r, z in ((8.6, 244), (9.7, 252), (9.7, 262), (9.2, 271), (8.3, 271.4), (8.3, 268))]
    m = Mesh('nacelle', root, 'nacelle', s); m.loft(A[:4]); m.loft(A[3:], mats=['lip']*NS)
    g = Bone('move_fb_jet_'+S, '', (s*EX, EY, 284)); q = lambda R, z: octo(s*EX, EY, R, z, NS)
    Mesh('petals', g, 'petal', s).loft([q(8.6, 268), q(9.0, 273), q(8.7, 273.4), q(8.6, 277), q(7.5, 284)])
    Mesh('lip', g, 'lipmetal', s).loft([q(7.5, 284), q(6.7, 284.1)]); Mesh('throat', g, 'nozin', s).loft([q(6.7, 284.1), q(6.4, 275)])
    k = Bone('rim_'+S, '', g.pivot); Mesh('burner', k, 'burn', s).f(*q(6.4, 275))
    for i in range(NS):
        a_ = 2*math.pi*(i+.5)/NS; ca, sa = math.cos(a_), math.sin(a_); t = V(-sa, ca, 0)*.42; o = V(ca, sa, 0)*.35
        c0, c1 = V(s*EX+ca*8.75, EY+sa*8.75, 273.6), V(s*EX+ca*7.6, EY+sa*7.6, 283.4); m = Mesh('link', k, 'lipmetal', s)
        m.f(c0-t+o, c0+t+o, c1+t+o, c1-t+o); m.f(c0-t+o, c1-t+o, c1-t-o, c0-t-o); m.f(c0+t+o, c0+t-o, c1+t-o, c1+t+o); m.f(c1-t+o, c1+t+o, c1+t-o, c1-t-o)
loft_('spine', spine, [(5.36, [(.22, 2.86), (.44, 2.68), (.60, 2.35)]), (6.5, [(.24, 2.88), (.48, 2.72), (.62, 2.42)]), (7.8, [(.2, 2.77), (.42, 2.66), (.56, 2.46)]), (9.5, [(.16, 2.67), (.34, 2.61), (.5, 2.49)]), (11.8, [(.14, 2.64), (.24, 2.6), (.4, 2.46)])], cap0='dark', cap1='skin')
rect = lambda w, a, b, s_: [(-w*20, b*20, s_*20), (-w*20, a*20, s_*20), (w*20, a*20, s_*20), (w*20, b*20, s_*20)]
Mesh('chute_box', spine, 'skin').loft([rect(.10, 2.50, 2.62, 11.0), rect(.20, 2.40, 2.68, 11.9), rect(.20, 2.38, 2.68, 14.34), rect(.15, 2.42, 2.64, 14.5)], cap0='skin', cap1='white')
# ---------------------------------------------------------------- intakes under the shoulders
o = [(.40, 1.86), (.37, 1.34), (.48, 1.08), (1.02, 1.07), (1.27, 1.34), (1.30, 1.72), (1.14, 1.92)]; o1 = [(.42, 1.95), (.37, 1.34), (.48, 1.105), (1.04, 1.105), (1.315, 1.46), (1.31, 1.88), (1.18, 2.10)]
cx, cy = sum(p[0] for p in o)/7, sum(p[1] for p in o)/7; inn = lambda d: [(x+(cx-x)*d, y+(cy-y)*d) for x, y in o]
lipz = lambda y: 5.15+(y-1.08)*.12
D = Mesh('intake', BN['duct', 1], 'skin', 1); at = lambda pts, f: [(x*20, y*20, f(y)*20) for x, y in pts]
O0, O1, N0, N1 = at(o, lipz), at(o1, lambda y: 6.9), at(inn(.09), lipz), at(inn(.20), lambda y: 6.1)
for k in range(7):
    j = (k+1) % 7; D.f(O0[k], O0[j], O1[j], O1[k]); D.f(N0[j], N0[k], N1[k], N1[j], mat='duct'); D.f(O0[j], O0[k], N0[k], N0[j], mat='intake')
D.f(*N1[::-1], mat='fan'); D.mirror(BN['duct', -1])
# ---------------------------------------------------------------- canards on their fairings
for s, S in ((1, 'r'), (-1, 'l')):
    f = Bone('canard_pivot_'+S); m = Mesh('fairing', f, 'skin', 1); r4 = lambda x0, x1, y0, y1, s_: [(x0*20, y1*20, s_*20), (x0*20, y0*20, s_*20), (x1*20, y0*20, s_*20), (x1*20, y1*20, s_*20)]
    m.loft([r4(.90, .98, 2.08, 2.20, 4.75), r4(.95, 1.30, 2.04, 2.31, 5.35), r4(1.0, 1.36, 2.04, 2.33, 6.4), r4(1.1, 1.30, 2.06, 2.30, 7.3)], cap0='skin', cap1='skin')
    if s < 0: f.ch.remove(m); m.mirror(f)
    g = Bone('move_fb_canard_'+S, '', (s*27.2, 43.8, 120)); m = Mesh('canard', g, 'canard', 1); rows = []
    for x in (1.30, 2.40, 2.56):
        a = 5.24+(x-1.35)*.9+max(0, x-2.40)*1.6; b = 6.46+(x-1.35)*.36; h = (.052-(x-1.3)*.026)*20; rows.append((x*20, [a*20, (a+(b-a)*.12)*20, (a+(b-a)*.5)*20, b*20], [.2, h*.7, h, .2]))
    m.slab(rows, lambda x, z, h: (x, (2.19+(x/20-1.35)*.17)*20+h, z))
    if s < 0: g.ch.remove(m); m.mirror(g)
# ---------------------------------------------------------------- delta wing
zL = lambda x: (6.46+(x-1.49)*3.5 if x < 1.9 else 7.895+(x-1.9)*1.0155)*20
HZ = 240.
zT = lambda x: (12.9-(x-1.45)*.065)*20
yc = lambda x: (1.93-(x-1.25)*.098)*20
TH = lambda x: (.115-(x-1.25)*.0205)*20
prof = lambda c: float(np.interp(c, [0, .08, .35, .7, 1], [.12, .60, 1, .86, .56]))
CS = (0, .08, .35, .7, 1)
def scar(b, x, s_, r, level):
    for t in (1, -1):
        c_ = (s_*20-zL(x))/(HZ-zL(x)); h = lambda u: t*(TH(u)*prof(c_)+.35); q = [((x-r)*20, yc(x-r)+h(x-r), (s_-r)*20), ((x-r)*20, yc(x-r)+h(x-r), (s_+r)*20), ((x+r)*20, yc(x+r)+h(x+r), (s_+r)*20), ((x+r)*20, yc(x+r)+h(x+r), (s_-r)*20)]
        Mesh('scar', b, 'scar%d' % level, 1).F.append(([V(*p) for p in (q if t > 0 else q[::-1])], 'scar%d' % level))
for s, S in ((1, 'r'), (-1, 'l')):
    flex = Bone('move_fb_flex_'+S); mid = Bone('move_fb_midwing_'+S, flex); tip = Bone('move_fb_break_'+S, flex)
    def flip(m):
        if s < 0: b = m.g; b.ch.remove(m); m = m.mirror(b)
        return m
    def panel(b, xs): return flip(Mesh('wing', b, 'wing', 1).slab([(x, [zL(x)+(HZ-zL(x))*c for c in CS], [TH(x)*prof(c) for c in CS]) for x in xs], lambda x, z, h: (x*20, yc(x)+h, z)))
    panel(flex, (1.18, 1.49, 1.9, 2.5)); panel(mid, (2.5, 3.4, 4.2)); panel(tip, (4.2, 5.17))
    def elevon(name, parent, x0, x1, pivot=None):
        g = Bone(name+S, parent, pivot or (s*(x0+x1)*10, yc((x0+x1)/2), HZ)); d = lambda x: zT(x)-HZ
        flip(Mesh('elevon', g, 'wing', 1).slab([(x, [HZ, HZ+d(x)*.5, zT(x)], [TH(x)*.56, TH(x)*.34, .2]) for x in (x0, x1)], lambda x, z, h: (x*20, yc(x)+h, z)))
        flip(Mesh('tongue', g, 'slot', 1).slab([(x, [HZ-2.2, HZ+.2], [TH(x)*.34, TH(x)*.50]) for x in (x0+.02, x1-.02)], lambda x, z, h: (x*20, yc(x)+h, z))); return g
    elevon('move_fb_flap_', flex, 1.36, 2.66); ail = elevon('move_fb_ail_', flex, 2.66, 4.2); elevon('move_fb_ailbreak_', ail, 4.2, 5.12, tuple(ail.pivot))
    # Missile rail on the tip, lights ahead of it
    g = Bone('move_fb_tip_'+S, flex); yt = yc(5.2); r_ = lambda w, h, s_: [((5.255-w)*20, yt+h*20, s_*20), ((5.255-w)*20, yt-h*20, s_*20), ((5.255+w)*20, yt-h*20, s_*20), ((5.255+w)*20, yt+h*20, s_*20)]
    flip(Mesh('rail', g, 'pod', 1).loft([r_(.03, .02, 10.15), r_(.09, .05, 10.5), r_(.09, .055, 12.8), r_(.07, .04, 13.0)], cap0='pod', cap1='pod')); box('lamp', g, (s*104.2, yt+1.05, 211), (s*106, yt+1.6, 215), 'green' if s > 0 else 'red', s)
    k = Bone('nav_lens_'+S, g); box('lens', k, (s*105.2, yt-.4, 209.4), (s*107.0, yt+.5, 211.6), 'green' if s > 0 else 'red', s)
    for n, (x, s_) in enumerate(((1.95, 10.4), (3.3, 10.9), (4.65, 11.4))):
        for level in (1, 2):
            k = Bone(f'move_fb_scar{n}_{level}_{S}', (flex, mid, tip)[n]); scar(k, x, s_, .20 if level == 1 else .34, level)
            for m in list(k.ch): flip(m)
    k = Bone('move_fb_breakcap_'+S, flex); m = Mesh('cap', k, 'torn', 1); x = 4.203; up = [(x*20, yc(x)+TH(x)*prof(c_), zL(x)+(HZ-zL(x))*c_) for c_ in CS]; lo = [(a, 2*yc(x)-b, d) for a, b, d in up]
    for i in range(4): m.f(up[i], up[i+1], lo[i+1], lo[i])
    flip(m); k = Bone('move_fb_breakcap_torn_'+S, flex); m = Mesh('shards', k, 'torn', 1)
    for c_, l in ((.2, 4), (.45, 6), (.75, 3)):
        h = lambda c_, u=x: (u*20, yc(u), zL(u)+(HZ-zL(u))*c_); a, b = h(c_), h(c_+.07); e = (x*20+l, yc(x)+.4, a[2]+2); m.f(a, b, e); m.f(e, b, a)
    flip(m)
# ---------------------------------------------------------------- fin, rudder, sensor pod
fl = lambda y: (11.33+(y-3.06)*1.386 if y >= 3.06 else 10.2+(y-2.6)*2.456)*20
ft = lambda y: (14.05+(y-2.68)*.465)*20
fh = lambda y: (13.18+(y-2.68)*.62)*20
fth = lambda y: (.085-(y-2.6)*.024)*20
fmp = lambda y, z, h: (h, y*20, z)
def fin(name, b, ys, end): return Mesh(name, b, 'fin').slab([(y, [fl(y), fl(y)+6, fl(y)+(end(y)-fl(y))*.5, end(y)], [.25, fth(y)*.7, fth(y), fth(y)*.62]) for y in ys], fmp)
fin('fin', fin_, (2.58, 3.06, 4.68), fh)
r = Bone('move_fb_rudder_r', fin_, (0, 3.68*20, fh(3.68))); Mesh('rudder', r, 'fin').slab([(y, [fh(y), fh(y)+(ft(y)-fh(y))*.5, ft(y)], [fth(y)*.62, fth(y)*.4, .2]) for y in (2.74, 4.64)], fmp)
Mesh('pod', fin_, 'pod').loft([rect(.05, 4.74, 4.88, 13.30), rect(.11, 4.67, 4.95, 13.46), rect(.11, 4.67, 4.95, 15.0), rect(.08, 4.70, 4.92, 15.17)], cap0='dark', cap1='dark')
Mesh('fin_cap', fin_, 'fin').slab([(4.94, [273.4, 279, 288, 302], [.3, 1.1, 1.1, .3]), (5.18, [281, 285, 291, 300.6], [.2, .8, .8, .2]), (5.29, [287, 289, 292, 297], [.1, .4, .4, .1])], fmp)
# ---------------------------------------------------------------- small details
for s in (1, -1): box('osf', extra, (s*1.0, 44.6, 38), (s*4.0, 48.0, 42.6), 'pod', s); box('osf_glass', extra, (s*1.4, 45.8, 37.7), (s*3.6, 47.6, 38.1), 'lens', s, skip='S')
box('gun_port', extra, (18.6, 40.4, 92), (19.8, 42, 100), 'dark', 1); box('antenna', extra, (-.35, 54, 146), (.35, 63, 150), 'pod', rot=[-24, 0, 0])
box('pitot', extra, (8.0, 32.5, 28), (8.7, 33.2, 38), 'metal', 1); box('pitot', extra, (-8.7, 32.5, 28), (-8.0, 33.2, 38), 'metal', -1); box('blade', extra, (-.3, 21, 78), (.3, 26, 82), 'white')
for s in (1, -1): box('vent', extra, (s*7.6, 49.2, 176), (s*13.6, 49.9, 183), 'dark', s, skip='D')
Mesh('chine', extra, 'skin').loft([rect(.03, 2.60, 2.66, 9.2), rect(.05, 2.60, 2.78, 10.3)], cap0='skin', cap1='skin')
old.take('probe', (0, CABIN_Y, 0))
# ---------------------------------------------------------------- gear: 790 mm main tyres, twin nose wheels
kit.bay(0, NOSE_BELLY, NOSE, ROOF)
for leg in (-1, 1): kit.bay(leg, MAIN_BELLY, MAIN, ROOF)
bar = kit.bar
for s in (1, -1):
    h, x = (s*.66, 1.42, 1.56), (s*1.51, .395, 1.56); g, st, bo = kit.leg_bones(s, h, x); w = Bone(f'move_fb_wheel_{s}', bo, bo.pivot)
    t = lambda f, dz=0: tuple(V(*h)+(V(*x)-V(*h))*f+V(0, 0, dz))
    bar(st, t(-.03), t(.55), .12, .17); bar(st, t(.55), t(.94), .10, .11, 'strut'); bar(st, t(.50), t(.58), .18, .20, 'metal')
    bar(st, t(.08, -.38), t(.62, -.05), .07, .07, 'strut'); bar(st, t(.08, -.38), t(0, -.02), .06, .06); bar(st, t(.60, .08), t(.76, .17), .06, .04, 'metal'); bar(st, t(.76, .17), t(.92, .07), .06, .04, 'metal')
    a = V(*x); bar(bo, tuple(a-V(s*.16, -.06, 0)), tuple(a+V(s*.02, 0, 0)), .11, .12, 'strut'); kit.wheel(w, x[0]-.14, x[0]+.14, x[1], x[2], .42)
h, x = (0, 1.60, -3.21), (0, .26, -3.21); g, st, bo = kit.leg_bones(0, h, x); w = Bone('move_fb_wheel_0', bo, bo.pivot)
bar(st, (0, 1.62, -3.21), (0, .82, -3.21), .13, .14); bar(st, (0, .82, -3.21), (0, .26, -3.21), .08, .09, 'strut'); bar(st, (0, .88, -3.21), (0, .78, -3.21), .17, .18, 'metal')
bar(st, (0, 1.54, -2.90), (0, .92, -3.16), .06, .06, 'strut'); bar(st, (0, .74, -3.16), (0, .58, -3.06), .06, .035, 'metal'); bar(st, (0, .58, -3.06), (0, .38, -3.16), .06, .035, 'metal')
L = Bone('move_fb_lenses', st)
for s in (1, -1): box('lamp', st, P(s*.05, .70, -3.32), P(s*.14, .79, -3.24), 'pod', skip='N'); box('lens', L, P(s*.058, .708, -3.324), P(s*.132, .782, -3.318), 'lamp', skip='SEWUD')
bar(bo, (-.05, .26, -3.21), (.05, .26, -3.21), .10, .10, 'strut')
for q_ in (1, -1): kit.wheel(w, q_*.03, q_*.18, .26, -3.21, .28)
# ---------------------------------------------------------------- cabin and canopy, lowered as one piece
for n in ('move_fb_canopy', 'windscreen_frame', 'fixed_glass', 'glass', 'pilot_seat', 'move_fb_stick_r', 'move_fb_power_l', 'console', 'move_fb_dials', 'hud_frame', 'move_fb_ready', 'seal_fixed_glass', 'seal_glass'): old.take(n, (0, CABIN_Y, 0))
old.take('move_boarding_0', shape=lambda q: np.stack([q[:, 0], 2.34+(q[:, 1]-2.94)*(2.34/2.94), q[:, 2]], 1))
# ---------------------------------------------------------------- pylons. Slot 2 is the wingtip rail
STATIONS, RAILS = [(2.16, 1.11, 1.80), (3.50, 1.295, 2.80), (5.49, 1.65, 3.55)], [(.30, .50, 1.62), (.105, .38, 1.24)]
for i, (x, y, z) in enumerate(STATIONS):
    for s, S in ((1, 'r'), (-1, 'l')):
        b = Bone(('move_fb_tip_rail_' if i == 2 else 'move_fb_pylon_')+f'{i}_{S}', 'move_fb_flex_'+S, (s*x, y, z), blocks=True)
        if i < 2: kit.pylon(b, s, x, y, z, *RAILS[i])
        else: box('adapter', b, P(s*5.33, y-.03, z-.95), P(s*5.42, y+.03, z+.95), 'metal', s)

if __name__ == '__main__':
    save('rafale_c', ('rafale_c',), paint, OFFSET)
    shift_mesh('aircraft/cab_rafale_c.mesh', REV, (0, CABIN_Y, 0))
