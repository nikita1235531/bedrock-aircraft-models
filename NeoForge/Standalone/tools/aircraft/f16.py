"""Bake the F-16C Block 52: tools/aircraft/f16.py writes f16c.mesh and its livery.

Wing, tail, inlet and gear are measured on the three-view drawing (15 m long, 9.45 m without launchers), gear details on
a model turned through twelve views. Blocks: the drawing station minus 7.7. The cabin and its glass are unchanged.
"""
import meshkit
meshkit.LIVERIES = 1
from meshkit import *
from gearkit import Kit
from wingkit import Wing, line
from livery import *

OFFSET = (0, 0, -7.70); old = Donor('f16c', ('f16c',), 'a630d36'); kit = Kit('', OFFSET); P, bar = kit.P, kit.bar
SIDES = ((1, 'r'), (-1, 'l'))
rect = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
def mirrored(m, bone, s):
    if s < 0: m.g.ch.remove(m); return m.mirror(bone)
    return m
ring = lambda h, z: [P(x, y, z) for x, y, _ in full(h, 0)]
def loft(name, bone, st, mat='skin', side=0, **k): return Mesh(name, bone, mat, side).loft([ring(h, z) for z, h in st], **k)
def tube(name, bone, st, s, mat='skin', **k): return mirrored(Mesh(name, bone, mat, 1).loft([[P(x, y, z) for x, y in h] for z, h in st], **k), bone, s)
well = lambda x, w, a, b: (P(x-w, 0, 0)[0], P(x+w, 0, 0)[0], P(0, 0, a)[2], P(0, 0, b)[2])
root, spine, extra, mast = Bone('airframe'), Bone('pilot_spine'), Bone('detail_access'), Bone('pitot_mast')

# ---------------------------------------------------------------- forebody blended into the strakes
HULL = [(-7.35, [(.02, 1.73), (.03, 1.72), (.035, 1.71), (.035, 1.70), (.035, 1.69), (.03, 1.68), (.015, 1.67)]),
        (-6.60, [(.09, 1.98), (.17, 1.92), (.215, 1.80), (.225, 1.755), (.225, 1.72), (.17, 1.60), (.07, 1.545)]),
        (-5.60, [(.18, 2.27), (.34, 2.18), (.45, 2.00), (.475, 1.90), (.475, 1.85), (.35, 1.61), (.15, 1.52)]),
        (-4.95, [(.21, 2.41), (.41, 2.30), (.54, 2.08), (.58, 1.96), (.58, 1.91), (.42, 1.65), (.18, 1.53)]),
        (-4.57, [(.17, 2.56), (.42, 2.36), (.575, 2.11), (.62, 1.975), (.62, 1.925), (.44, 1.66), (.19, 1.54)]),
        (-4.24, [(.415, 2.10), (.50, 2.12), (.59, 2.07), (.66, 1.985), (.66, 1.935), (.46, 1.67), (.20, 1.55)]),
        (-3.63, [(.395, 2.50), (.52, 2.37), (.64, 2.15), (.76, 1.99), (.76, 1.94), (.50, 1.69), (.22, 1.56)]),
        (-2.87, [(.535, 2.445), (.63, 2.33), (.76, 2.16), (.93, 1.995), (.93, 1.94), (.54, 1.72), (.24, 1.58)]),
        (-2.10, [(.435, 2.52), (.60, 2.36), (.82, 2.17), (1.12, 2.00), (1.12, 1.945), (.58, 1.74), (.25, 1.60)]),
        (-1.35, [(.305, 2.61), (.54, 2.42), (.88, 2.18), (1.33, 2.00), (1.33, 1.945), (.62, 1.76), (.26, 1.62)]),
        (-.84, [(.29, 2.63), (.52, 2.46), (.90, 2.20), (1.40, 2.01), (1.40, 1.94), (.66, 1.77), (.26, 1.63)]),
        (1.30, [(.27, 2.65), (.50, 2.53), (.86, 2.28), (1.40, 2.02), (1.40, 1.93), (.72, 1.72), (.26, 1.62)]),
        (2.12, [(.26, 2.66), (.50, 2.55), (.84, 2.29), (1.40, 2.02), (1.40, 1.93), (.72, 1.70), (.26, 1.60)]),
        (2.16, [(.26, 2.66), (.50, 2.55), (.80, 2.29), (1.125, 2.03), (1.125, 1.90), (.72, 1.70), (.26, 1.60)]),
        (4.30, [(.24, 2.60), (.46, 2.48), (.64, 2.28), (1.12, 2.01), (1.12, 1.87), (.62, 1.62), (.24, 1.45)]),
        (5.60, [(.20, 2.45), (.38, 2.34), (.52, 2.14), (1.10, 2.00), (1.10, 1.88), (.52, 1.70), (.20, 1.43)])]
m = Mesh('hull', root); F = [ring(h, z) for z, h in HULL]; N = 14
for (z, _), a, b in zip(HULL, F, F[1:]):
    for i in range(N):
        if i == 13 and -4.3 < z < -1.4: continue
        j = (i+1) % N; m.f(a[i], a[j], b[j], b[i])
m.f(*F[0][::-1], mat='metal'); m.f(*F[-1])
for s, S in SIDES: m = Mesh('shelf_end', root, 'skin', s); q = [P(s*x, y, 5.60) for x, y in ((.50, 2.02), (1.10, 2.00), (1.10, 1.88), (.50, 1.72))]; m.f(*(q if s < 0 else q[::-1]))
c = Mesh('cabin_wall', root, 'inner'); W_ = [(-4.20, .375, 2.08), (-3.63, .375, 2.47), (-2.87, .50, 2.42), (-2.10, .42, 2.49)]; fl = 1.955
for s in (1, -1):
    for (z0, x0, y0), (z1, x1, y1) in zip(W_, W_[1:]): c.f(*[P(s*x, y, z) for x, y, z in ((x0, fl, z0), (x1, fl, z1), (x1, y1, z1), (x0, y0, z0))][::s])
for (z0, x0, _), (z1, x1, _) in zip(W_, W_[1:]): c.f(P(-x0, fl, z0), P(x0, fl, z0), P(x1, fl, z1), P(-x1, fl, z1))
c.f(P(-.42, fl, -2.11), P(.42, fl, -2.11), P(.42, 2.50, -2.11), P(-.42, 2.50, -2.11)); c.f(P(-.42, 2.50, -2.11), P(.42, 2.50, -2.11), P(.29, 2.60, -1.35), P(-.29, 2.60, -1.35)); c.f(P(-.42, fl, -4.20), P(.42, fl, -4.20), P(.40, 2.08, -4.22), P(-.40, 2.08, -4.22))
loft('spine', spine, [(-1.355, [(.10, 2.985), (.225, 2.905), (.315, 2.78), (.32, 2.56)]), (-.60, [(.11, 2.83), (.24, 2.76), (.34, 2.66), (.38, 2.48)]), (.30, [(.12, 2.73), (.26, 2.69), (.36, 2.60), (.42, 2.45)]), (1.80, [(.11, 2.74), (.22, 2.70), (.32, 2.62), (.40, 2.48)]),
    (3.30, [(.06, 3.11), (.13, 3.04), (.17, 2.86), (.30, 2.52)]), (5.20, [(.06, 3.13), (.12, 3.08), (.15, 2.94), (.24, 2.42)]), (6.10, [(.05, 3.12), (.11, 3.07), (.12, 2.92), (.12, 2.62)])], cap0='inner', cap1='skin'); box('chute_box', extra, P(-.075, 2.70, 6.09), P(.075, 2.98, 6.16), 'metal', skip='N')
# ---------------------------------------------------------------- chin inlet, duct and trunk with the wheel bays
TR = lambda z: -3.72+(1.55-z)*.50
LIP = [(.40, 1.49), (.70, 1.585), (.80, 1.42), (.76, 1.14), (.45, .955)]; BLIST = [(.70, 1.78), (.86, 1.58), (.95, 1.36), (.95, 1.06), (.93, .955)]
TRUNK = [(-3.05, [(.40, 1.72), (.72, 1.76), (.81, 1.46), (.765, 1.15), (.45, .955)]), (-2.20, [(.40, 1.75), (.74, 1.80), (.81, 1.48), (.765, 1.15), (.45, .955)]), (-.60, [(.40, 1.75), (.74, 1.82), (.81, 1.50), (.765, 1.15), (.45, .955)]), (-.10, [(.40, 1.75), (.74, 1.82), (.82, 1.52), (.80, 1.17), (.46, .955)]),
         (.48, BLIST), (2.36, BLIST), (3.05, [(.40, 1.80), (.72, 1.86), (.80, 1.52), (.74, 1.20), (.45, 1.00)]), (4.10, [(.40, 1.90), (.66, 1.90), (.72, 1.60), (.62, 1.30), (.36, 1.14)]), (5.30, [(.30, 1.95), (.545, 1.95), (.545, 1.68), (.44, 1.46), (.24, 1.36)])]
lipz = [P(x, y, TR(y)) for x, y, _ in full(LIP, 0)]; R = [lipz]+[ring(h, z) for z, h in TRUNK]; Z = [-3.5]+[z for z, _ in TRUNK]; m = Mesh('trunk', root); n = 10
for z, a, b in zip(Z, R, R[1:]):
    for i in range(n):
        if i == 4 and (-2.3 < z < -.7 or .4 < z < 2.3): continue
        j = (i+1) % n; m.f(a[i], a[j], b[j], b[i])
D = [(.36, 1.505), (.655, 1.555), (.745, 1.41), (.705, 1.165), (.42, 1.00)]; n0 = [P(x, y, TR(y)) for x, y, _ in full(D, 0)]; n1 = ring([(.34, 1.68), (.57, 1.70), (.67, 1.56), (.60, 1.435), (.38, 1.40)], -2.2); n2 = ring([(.28, 1.76), (.48, 1.74), (.56, 1.62), (.48, 1.50), (.28, 1.46)], -.7)
for i in range(n): j = (i+1) % n; m.f(lipz[j], lipz[i], n0[i], n0[j], mat='intake'); m.f(n0[j], n0[i], n1[i], n1[j], mat='duct'); m.f(n1[j], n1[i], n2[i], n2[j], mat='duct')
Mesh('trunk_end', root).f(*R[-1]); m.f(*n2[::-1], mat='fan'); box('inlet_strut', root, P(-.022, 1.0, -3.0), P(.022, 1.66, -2.45), 'intake'); box('diverter', root, P(-.30, 1.48, -3.45), P(.30, 1.80, -2.6), 'inner')
NOSE_B = [P(x, .955, z) for x, z in ((-.45, -2.20), (.45, -2.20), (.45, -.60), (-.45, -.60))]; MAIN_B = [P(x, .955, z) for x, z in ((-.93, .48), (.93, .48), (.93, 2.36), (-.93, 2.36))]
NOSE, MAIN = (0, .31, -2.10, -.74), (.55, .362, .56, 2.26); Mesh('belly', root).cut(NOSE_B, [well(*NOSE)]); Mesh('belly', root).cut(MAIN_B, [well(s*MAIN[0], *MAIN[1:]) for s in (-1, 1)])
# ---------------------------------------------------------------- engine
EY, NS = 38.6, 8; px = lambda z: (z+7.7)*20; o = lambda r, z: octo(0, EY, r, px(z), NS)
A = [o(9.8, 4.9), o(11.4, 5.5), o(11.4, 5.98), o(10.6, 6.04), o(10.1, 6.05), o(10.1, 5.8)]; m = Mesh('nacelle', root, 'nacelle'); m.loft(A[:4]); m.loft(A[3:], mats=['lip']*NS)
nz = Bone('move_fb_nozzle_l', '', (0, EY, px(6.0))); Bone('move_fb_jet_l', '', (0, EY, px(6.72))); g = Bone('pilot_rim_l', nz, (0, 0, 0))
Mesh('collar', g, 'petal').loft([o(10.4, 5.9), o(10.9, 6.08)]); Mesh('petals', g, 'petal').loft([o(10.9, 6.08), o(10.6, 6.11), o(10.6, 6.36), o(8.4, 6.85)]); Mesh('lip', g, 'lipmetal').loft([o(8.4, 6.85), o(7.6, 6.86)]); Mesh('throat', g, 'nozin').loft([o(7.6, 6.86), o(8.0, 6.2)])
Mesh('burner', Bone('rim_back_l', g, (0, 0, 0)), 'burn').f(*o(8.0, 6.2)); k = Bone('detail_pilot_rim_l', g, (0, 0, 0))
for i in range(NS):
    a_ = math.tau*(i+.5)/NS; ca, sa = math.cos(a_), math.sin(a_); t, u = V(-sa, ca, 0)*.5, V(ca, sa, 0)*.45; c0, c1 = V(ca*10.8, EY+sa*10.8, px(6.12)), V(ca*8.5, EY+sa*8.5, px(6.82)); m = Mesh('link', k, 'lipmetal')
    m.f(c0-t+u, c0+t+u, c1+t+u, c1-t+u); m.f(c0-t+u, c1-t+u, c1-t-u, c0-t-u); m.f(c0+t+u, c0+t-u, c1+t-u, c1+t+u); m.f(c1-t+u, c1+t+u, c1+t-u, c1-t-u)
# ---------------------------------------------------------------- wing with leading-edge flap and flaperon
W = Wing(line((1.40, 6.86), (4.73, 9.50)), line((1.40, 7.54), (4.73, 9.81)), line((1.13, 9.85), (3.73, 10.28)), line((1.13, 10.70), (4.73, 10.70)), line((1.40, 1.975), (4.73, 1.975)), line((1.40, .062), (4.73, .026))); CUT = 3.80
for s, S in SIDES:
    flex = Bone('move_fb_flex_'+S); tip = Bone('move_fb_break_'+S, flex)
    W.box(flex, (1.36, 1.46), s, lead=True); W.box(flex, (1.46, 2.4, 3.73), s); W.box(flex, (3.73, CUT), s, trail=True); W.box(tip, (CUT, 4.3, 4.73), s, lead=True, trail=True)
    W.surface('move_fb_slat_0_'+S, flex, 1.46, 2.65, s, rear=False); W.surface('move_fb_slat_1_'+S, flex, 2.65, CUT, s, rear=False); W.surface('move_fb_ail_'+S, flex, 1.145, 3.73, s)
    g = Bone('move_fb_tip_'+S, tip); lamp = 'green' if s > 0 else 'red'
    tube('launcher', g, [(.95, rect(4.76, 4.84, 1.93, 1.99)), (1.25, rect(4.71, 4.88, 1.90, 2.045)), (3.10, rect(4.71, 4.88, 1.90, 2.045)), (3.30, rect(4.75, 4.85, 1.93, 2.02))], s, 'pod', cap0='pod', cap1='pod')
    box('nav_light', g, P(s*4.875, 1.94, 1.9), P(s*4.905, 2.01, 2.15), lamp, s); box('nav_lens', Bone('nav_lens_'+S, g), P(s*4.90, 1.95, 1.94), P(s*4.915, 2.0, 2.11), lamp, s)
    W.scars((flex, flex, tip), ((1.95, 9.3), (3.2, 9.6), (4.3, 10.1)), S, s); W.stump(CUT, flex, S, s)
    T = Wing(line((1.14, 12.00), (2.95, 13.57)), None, None, line((1.14, 14.45), (2.67, 14.41), (2.95, 14.14)), line((1.14, 1.945), (2.95, 1.63)), line((1.14, .055), (2.95, .020)), 'tail'); g = Bone('move_fb_tail_'+S, '', (s*1.16*20, 1.945*20, 13.35*20))
    zs = lambda x: [T.lead(x), T.lead(x)+(T.trail(x)-T.lead(x))*.14, T.lead(x)+(T.trail(x)-T.lead(x))*.5, T.trail(x)]; T._slab('stabilator', g, (1.145, 2.67, 2.95), zs, 'tail', side=s); T._slab('spigot', g, (1.06, 1.15), lambda x: [13.1, 13.35, 13.6], 'slot', side=s)
    # split speed brakes at the end of the shelf
    for name, y0, y1 in (('upper', 1.945, 2.000), ('lower', 1.880, 1.935)):
        b = Bone(f'move_fb_brake_{name}_{S}', '', P(s*.85, (y0+y1)/2, 5.62)); tube('brake', b, [(5.605, rect(.62, 1.10, y0, y1)), (6.45, rect(.60, 1.10, y0+.012*(name == 'lower'), y1-.012*(name == 'upper')))], s, cap0='skin', cap1='skin')
    tube('ventral', root, [(2.62, [(.60, 1.22), (.76, .56), (.765, .56), (.62, 1.22)]), (3.10, [(.585, 1.22), (.745, .56), (.78, .56), (.635, 1.22)]), (3.88, [(.60, 1.20), (.745, .76), (.76, .76), (.62, 1.20)])], s, 'fin', cap0='fin', cap1='fin')
# ---------------------------------------------------------------- fin
b = Bone('pilot_fin_l'); Bone('pilot_fin_r'); LE, TE, HI = line((3.0, 3.38), (5.30, 6.15)), line((3.02, 6.02), (5.30, 7.17)), line((3.16, 5.27), (5.05, 6.60)); tk = lambda y: .085-(y-3.0)*.024; fm = lambda y, z, h: P(h, y, z)
def fin(ys, end, name='fin'): return Mesh(name, b, 'fin').slab([(y, [LE(y), LE(y)+min(.30, (end(y)-LE(y))*.25), LE(y)+(end(y)-LE(y))*.5, end(y)], [.012, tk(y)*.7, tk(y), tk(y)*.62 if end is HI else .012]) for y in ys], fm)
fin((3.0, 3.17), TE); fin((3.17, 5.04), HI); fin((5.04, 5.30), TE, 'fin_tip')
r = Bone('move_fb_rudder_l', b, P(0, 4.10, HI(4.10))); Mesh('rudder', r, 'fin').slab([(y, [HI(y), (HI(y)+TE(y))/2, TE(y)], [tk(y)*.62, tk(y)*.4, .010]) for y in (3.18, 5.03)], fm); Mesh('rudder_lip', r, 'slot').slab([(y, [HI(y)-.09, HI(y)+.01], [tk(y)*.25, tk(y)*.5]) for y in (3.20, 5.01)], fm); Bone('move_fb_rudder_r', b, r.pivot)
# ---------------------------------------------------------------- small details
Mesh('pitot', mast, 'metal').loft([octo(0, 34, q, z, 4) for q, z in ((.3, px(-7.95)), (.5, px(-7.7)), (.75, px(-7.30)))], cap0='dark')
box('muzzle', extra, P(-.90, 2.17, -2.55), P(-.70, 2.27, -1.95), 'metal', -1); box('muzzle', extra, P(-.86, 2.19, -2.57), P(-.74, 2.25, -2.54), 'dark', -1); box('blade', extra, P(-.015, 2.70, 1.30), P(.015, 2.98, 1.45), 'metal', rot=[-24, 0, 0]); box('beacon', extra, P(-.035, 5.27, 6.4), P(.035, 5.34, 6.55), 'red'); box('antenna', extra, P(-.012, 1.34, -5.35), P(.012, 1.54, -5.2), 'dark')
box('door_light', extra, P(-.22, 2.655, -.35), P(.22, 2.735, -.30), 'inner')
for s in (1, -1):
    box('aoa', extra, P(s*.44, 1.88, -5.75), P(s*.56, 1.90, -5.69), 'metal', s)
    for i in range(3): box('static_wick', extra, P(s*(2.0+i*.28), 1.80-i*.047, 6.70), P(s*(2.012+i*.28), 1.808-i*.047, 6.86), 'dark', s)
# ---------------------------------------------------------------- gear: single wheels, all three end flat
kit.bay(0, NOSE_B, NOSE, 1.345, single=-1)
for leg in (-1, 1): kit.bay(leg, MAIN_B, MAIN, 1.44)
R_ = .28; ay = R_*.924; h, x = (0, 1.16, -1.95), (0, ay, -1.95); g, st, bo = kit.leg_bones(0, h, x); w = Bone('move_fb_wheel_0', bo, bo.pivot); bar(st, (0, 1.18, -1.95), (0, .66, -1.95), .11, .12); bar(st, (0, .68, -1.95), (0, .58, -1.95), .14, .15, 'metal')
bar(st, (-.02, .60, -1.95), (-.14, .56, -1.95), .06, .07, 'strut'); bar(st, (-.14, .60, -1.95), (-.14, ay-.04, -1.95), .045, .08, 'strut'); bar(st, (0, 1.08, -1.87), (0, .72, -1.88), .05, .05, 'strut'); bar(bo, (-.15, ay, -1.95), (-.05, ay, -1.95), .07, .07, 'strut'); kit.wheel(w, -.095, .095, ay, -1.95, R_)
L = Bone('move_fb_lenses', st); box('lamp', st, P(-.10, .84, -2.045), P(.10, .96, -1.99), 'metal', skip='N')
for q in (1, -1): box('lens', L, P(q*.01, .85, -2.049), P(q*.09, .95, -2.043), 'lamp', q, skip='SEWUD')
R_ = .32; ay = R_*.924
for s in (1, -1):
    h, e, a = (s*.55, 1.30, 2.10), (s*1.045, ay, 2.10), (s*1.21, ay, 2.10); g, st, bo = kit.leg_bones(s, h, e); bo.pivot = V(*P(*a)); w = Bone(f'move_fb_wheel_{s}', bo, bo.pivot); t = lambda f, d=0, dz=0: tuple(V(*h)+(V(*e)-V(*h))*f+V(s*d*.9, d*.45, dz))
    bar(st, t(-.02), t(.55), .11, .12); bar(st, t(.55), t(1.0), .08, .09, 'strut'); bar(st, t(.50), t(.58), .14, .15, 'metal'); bar(st, t(.04, 0, -.09), t(.86, 0, -.055), .045, .045, 'strut'); bar(st, t(.93), t(1.05), .11, .12, 'gear')
    bar(bo, tuple(V(*e)-V(s*.02, 0, 0)), tuple(V(*a)-V(s*.06, 0, 0)), .08, .08, 'strut'); kit.wheel(w, a[0]-.11, a[0]+.11, ay, 2.10, R_)
for q in ('move_fb_canopy', 'glass', 'fixed_glass', 'detail_frame', 'seal_fixed_glass', 'seal_glass', 'move_boarding_0'): old.take(q, pivot=(0, 2.54, -1.42) if q == 'move_fb_canopy' else None)      # the hood swings up over the rear window
STATIONS, RAILS = [(2.18, 1.323, 1.118), (3.23, 1.343, 1.613), (4.795, 1.76, 2.30)], [(.09, .51, 1.20), (.09, .50, 1.10), (.07, .10, 1.10)]
for i, (x, y, z) in enumerate(STATIONS):
    for s, S in SIDES: kit.pylon(Bone(('move_fb_tip_rail_' if i == 2 else 'move_fb_pylon_')+f'{i}_{S}', 'move_fb_flex_'+S, (s*x, y, z), blocks=True), s, x, y, z, *RAILS[i])

# ================================================================ paint
TOP, UPPER, LOWER, NOSE_C, PALE = C(112, 119, 129), C(124, 131, 140), C(146, 153, 160), C(98, 104, 112), C(206, 212, 217)
def tones(c, Q, n, live):
    x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; mt = c['mat']; r = np.empty(x.shape+(3,)); r[:] = TOP; b_ = np.floor((x+(y-40)*.7)/3)*3; zz = np.floor(z/3); r[.7*noise(zz/11, b_/36+7, 5)+.3*noise(zz/4, b_/14, 8) > .55] = TOP*.94
    if mt == 'fin': r[:] = UPPER; r[(y > 5.04*20)] = NOSE_C
    if n[1] < -.4: r[:] = LOWER
    if mt == 'skin':
        r[(z < px(-3.5)) & (n[1] > -.4)] = UPPER; r[z < px(-5.60)] = NOSE_C; r[(z > px(4.6)) & (np.abs(x) < 12) & (y < 54)] = C(104, 104, 106)
    if mt == 'pod': r[:] = UPPER
    return r
def marks(c, img, em):
    Q, n, mt = c['P'], c['n'], c['mat']; x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; X = np.abs(x); k_ = np.floor(z); dark = C(66, 72, 82)
    if mt == 'skin':
        img[k_ == np.floor(px(-5.6)), :3] *= .72
        if abs(n[0]) > .5 and n[1] < .8 and X.min() > 7 and y.max() < 47 and k_.min() > px(2.2): star_bar(img, (z-px(3.5))*(1 if n[0] < 0 else -1), y-44, 4.6, PALE)
        if n[1] > .9 and X.max() < 12 and k_.min() > px(-.9) and k_.max() < px(2): img[(np.abs(X-5) < .6) & (z > px(.5)) & (z < px(1.2)), :3] = PALE; img[(X < 5.5) & (np.abs(z-px(.5)) < .6), :3] = PALE
    if mt == 'wing' and abs(n[1]) > .8 and (n[1] > 0) == (x.mean() < 0): star_bar(img, X-60, -(z-px(1.35)), 5.2, PALE)
    if mt == 'fin' and abs(n[0]) > .8 and y.max() > 64: lettering(img, z, y, n, 'WA', px(5.15), px(6.15), 91, dark, 2); lettering(img, z, y, n, '90-080', px(4.55), px(5.6), 78, dark, 1)
paint = Livery(tones, marks, duct=(80, 140), fan=(0, 32.2), nacelle=((px(4.9), C(108, 106, 106)), (px(5.8), C(86, 82, 82))), petal=((px(5.8), C(66, 64, 68)), (px(6.08), C(58, 57, 62)), (px(6.36), C(76, 72, 73)), (px(6.62), C(90, 83, 79))), burner=(0, EY, 8.0), pale=.95)
if __name__ == '__main__': save('f16c', ('f16c',), paint, OFFSET)
