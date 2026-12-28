"""Bake the MiG-29 (9-12): tools/aircraft/mig29.py writes mig_29.mesh and both liveries.

Stations come from the three-view drawing (17.32 m with the probe, 11.36 m span), details from photographs and a
model turned through twelve views. Metres from the radome tip, the axis and the ground. The cabin is unchanged.
"""
import math
import meshkit
from meshkit import *
from gearkit import Kit
from wingkit import Wing, line
from livery import *

OFFSET = (0, 0, -8.22); REV = 'a630d36'
old = Donor('mig_29', ('mig_29', 'mig_29'), REV)      # the canopy frame stays dark on both liveries
kit = Kit('', OFFSET); P = kit.P; bar = kit.bar
def loft(name, bone, st, mat='skin', side=0, **k): return Mesh(name, bone, mat, side).loft([full([(x*20, y*20) for x, y in h], s*20) for s, h in st], **k)
def tube(name, bone, st, mat='skin', side=0, **k):
    """Open or closed loft of polygons listed as (x, y) in metres at a station."""
    return Mesh(name, bone, mat, side).loft([[(x*20, y*20, s*20) for x, y in h] for s, h in st], **k)
rect = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
well = lambda x, w, a, b: (P(x-w, 0, 0)[0], P(x+w, 0, 0)[0], P(0, 0, a)[2], P(0, 0, b)[2])
def mirrored(m, bone, s):
    if s < 0: m.g.ch.remove(m); return m.mirror(bone)
    return m
SIDES = ((1, 'r'), (-1, 'l'))
MAIN, NOSE, ROOF = (1.39, .21, -.25, 1.86), (0, .28, -2.44, -.03), 2.10

root = Bone('airframe'); spine = Bone('pilot_spine'); extra = Bone('detail_access'); mast = Bone('pitot_mast')
# ---------------------------------------------------------------- hull with the leading-edge extensions, open above the cabin
HULL = [(0, [(.02, 1.75), (.03, 1.74), (.035, 1.73), (.035, 1.725), (.035, 1.72), (.03, 1.71), (.015, 1.70)]),
        (.8, [(.10, 2.05), (.19, 1.98), (.235, 1.88), (.245, 1.82), (.245, 1.79), (.19, 1.65), (.08, 1.56)]),
        (1.8, [(.18, 2.40), (.35, 2.29), (.45, 2.10), (.47, 1.97), (.47, 1.91), (.36, 1.61), (.15, 1.47)]),
        (2.63, [(.18, 2.71), (.39, 2.49), (.50, 2.16), (.53, 1.99), (.53, 1.93), (.40, 1.62), (.17, 1.48)]),
        (2.82, [(.39, 2.50), (.445, 2.42), (.52, 2.18), (.55, 2.02), (.55, 1.96), (.41, 1.63), (.18, 1.49)]),
        (3.6, [(.39, 2.69), (.50, 2.46), (.60, 2.25), (.70, 2.14), (.70, 2.09), (.48, 1.72), (.22, 1.53)]),
        (4.95, [(.385, 2.83), (.56, 2.55), (.70, 2.32), (1.02, 2.16), (1.02, 2.11), (.58, 1.86), (.30, 1.63)]),
        (5.75, [(.40, 2.76), (.58, 2.55), (.80, 2.33), (1.20, 2.15), (1.20, 2.09), (.62, 1.92), (.32, 1.68)]),
        (7.58, [(.38, 2.58), (.60, 2.44), (1.0, 2.29), (1.66, 2.10), (1.66, 1.98), (1.2, 1.88), (.32, 1.68)]),
        (7.86, [(.375, 2.57), (.60, 2.43), (1.0, 2.285), (1.66, 2.10), (1.66, 1.975), (1.15, 1.88), (.32, 1.68)]), (8.3, [(.37, 2.54), (.60, 2.41), (1.0, 2.28), (1.66, 2.10), (1.66, 1.97), (1.15, 1.88), (.32, 1.68)]),
        (10.19, [(.337, 2.42), (.565, 2.33), (1.04, 2.255), (1.66, 2.10), (1.66, 1.945), (1.15, 1.863), (.32, 1.697)]),
        (10.6, [(.33, 2.40), (.56, 2.32), (1.05, 2.25), (1.66, 2.10), (1.66, 1.94), (1.2, 1.86), (.32, 1.70)]),
        (12.4, [(.29, 2.28), (.54, 2.24), (1.02, 2.21), (1.60, 2.07), (1.60, 1.90), (1.2, 1.82), (.32, 1.74)]),
        (13.3, [(.26, 2.20), (.50, 2.10), (.90, 2.04), (1.10, 1.92), (1.10, 1.82), (.90, 1.72), (.30, 1.76)])]
F = [full([(x*20, y*20) for x, y in h], s*20) for s, h in HULL]; m = Mesh('hull', root); N = len(F[0])
for k, (a, b) in enumerate(zip(F, F[1:])):
    s0 = HULL[k][0]
    for i in range(N):
        j = (i+1) % N
        if i == N-1 and 2.8 < s0 < 4.9 or i == 6 and 5.7 < s0 < 8.2 or i in (4, 8) and 7.8 < s0 < 10.1: continue       # cabin opening, belly with the nose wheel bay
        m.f(a[i], a[j], b[j], b[i])
m.f(*F[0][::-1], mat='metal')
NOSE_BELLY = [(-6.4, 33.6, 115), (6.4, 33.6, 115), (6.4, 33.6, 166), (-6.4, 33.6, 166)]
Mesh('belly', root).cut(NOSE_BELLY, [well(*NOSE)])
c = Mesh('cabin_wall', root, 'inner')                      # lining under the sill and behind the seat
c.f((-7.4, 39.5, 57), (-7.4, 39.5, 98.4), (-7.4, 56.4, 98.4), (-7.4, 53.6, 72), (-7.4, 49.2, 57)); c.f((7.4, 49.2, 57), (7.4, 53.6, 72), (7.4, 56.4, 98.4), (7.4, 39.5, 98.4), (7.4, 39.5, 57))
c.f((7.4, 39.5, 57), (-7.4, 39.5, 57), (-7.4, 49.2, 57), (7.4, 49.2, 57)); c.f((-7.4, 39.5, 98.4), (7.4, 39.5, 98.4), (7.4, 56.6, 98.4), (-7.4, 56.6, 98.4)); c.f((-7.4, 38.6, 57), (7.4, 38.6, 57), (7.4, 38.6, 98.4), (-7.4, 38.6, 98.4))
c.f(*[(x*20, y*20, 99.2) for x, y in ((-.32, 2.80), (.32, 2.80), (.28, 2.94), (.08, 3.09), (-.08, 3.09), (-.28, 2.94))])      # frame that the hood closes on
loft('spine', spine, [(4.975, [(.12, 2.94), (.30, 2.88), (.40, 2.80)]), (5.34, [(.14, 3.12), (.35, 2.95), (.43, 2.76)]), (5.75, [(.17, 3.05), (.38, 2.88), (.46, 2.70)]), (8.05, [(.16, 2.74), (.36, 2.63), (.46, 2.48)]), (10.6, [(.14, 2.46), (.28, 2.41), (.40, 2.32)]), (12.9, [(.10, 2.29), (.20, 2.25), (.30, 2.14)])], cap0='inner', cap1='skin')
# Flat tail between the engines with the brake parachute
tube('beaver', root, [(12.6, rect(-.30, .30, 1.78, 2.20)), (13.1, rect(-.24, .24, 1.80, 2.12)), (13.3, rect(-.20, .20, 1.81, 2.11)), (14.1, rect(-.20, .20, 1.83, 2.09)), (14.35, rect(-.15, .15, 1.85, 2.07))], cap0='skin', cap1='white')
# ---------------------------------------------------------------- engines: raked intakes, ducts, nacelles, nozzles
EX, EY, NS = 15., 33., 8
for s, S in SIDES:
    d = Bone('pilot_intake_'+S); f = Bone('pilot_fairing_'+S)
    o = [(.38, 1.77), (.38, 1.02), (.47, .93), (.93, .93), (1.05, 1.08), (1.13, 1.48), (1.13, 1.77)]
    ST = [(8.0, [(.36, 1.90), (.35, 1.03), (.46, .93), (.95, .93), (1.08, 1.08), (1.14, 1.45), (1.14, 1.92)]), (10.4, [(.34, 1.90), (.30, 1.18), (.48, 1.0), (.95, 1.0), (1.12, 1.20), (1.14, 1.5), (1.14, 1.92)]),
          (12.3, [(.34, 2.0), (.20, 1.65), (.40, 1.22), (.80, 1.11), (1.16, 1.30), (1.27, 1.66), (1.15, 2.0)]), (12.95, [(.42, 1.98), (.26, 1.65), (.44, 1.28), (.80, 1.18), (1.10, 1.34), (1.20, 1.66), (1.08, 1.98)])]
    lip = lambda y: 5.60+(1.77-y)*2.03; cx, cy = sum(p[0] for p in o)/7, sum(p[1] for p in o)/7; inn = lambda q: [(x+(cx-x)*q, y+(cy-y)*q) for x, y in o]
    R = [[(x*20, y*20, lip(y)*20) for x, y in o]]+[[(x*20, y*20, z*20) for x, y in h] for z, h in ST]
    m = Mesh('nacelle_box', d, 'skin', 1)
    for a, b in zip(R, R[1:]):
        for i in range(7): j = (i+1) % 7; m.f(a[i], a[j], b[j], b[i])
    n0, n1, n2 = [(x*20, y*20, lip(y)*20) for x, y in inn(.085)], [(x*20, y*20, 7.6*20) for x, y in inn(.10)], [(x*20, y*20, 9.3*20) for x, y in inn(.17)]
    for i in range(7):
        j = (i+1) % 7; m.f(R[0][j], R[0][i], n0[i], n0[j], mat='intake'); m.f(n0[j], n0[i], n1[i], n1[j], mat='duct'); m.f(n1[j], n1[i], n2[i], n2[j], mat='duct')
    m.f(*n2[::-1], mat='fan'); m.f(*R[-1], mat='lip'); mirrored(m, d, s)
    m = Mesh('ramp', d, 'intake', 1); m.f((8, 35.2, 113), (22, 35.2, 113), (22, 28.4, 136), (8, 28.4, 136)); m.f((8, 28.4, 136), (22, 28.4, 136), (22, 33.5, 158), (8, 33.5, 158)); mirrored(m, d, s)
    # Wheel bay blister under the wing root
    m = tube('blister', f, [(7.15, rect(1.16, 1.36, 1.62, 1.98)), (7.85, rect(1.13, 1.65, 1.16, 2.0)), (10.20, rect(1.13, 1.65, 1.16, 2.0)), (11.5, rect(1.14, 1.42, 1.62, 1.98))], side=1, cap0='skin', cap1='skin')
    m.F = [q for q in m.F if not (all(abs(p[1]-23.2) < .01 for p in q[0]) or all(abs(p[1]-40) < .01 for p in q[0]))]; mirrored(m, f, s)
    A = [octo(s*EX, EY, r, z, NS) for r, z in ((10.6, 246), (12.3, 256), (12.3, 262), (11.7, 268), (11.0, 268.4), (11.0, 264))]
    m = Mesh('nacelle', root, 'nacelle', s); m.loft(A[:4]); m.loft(A[3:], mats=['lip']*NS)
    n = Bone('move_fb_nozzle_'+S, '', (s*EX, EY, 282.4)); Bone('move_fb_jet_'+S, '', (s*EX, EY, 282.4)); g = Bone('pilot_rim_'+S, n, (0, 0, 0)); q = lambda R_, z: octo(s*EX, EY, R_, z, NS)
    Mesh('collar', g, 'petal', s).loft([q(11.3, 264.5), q(11.6, 271)]); Mesh('petals', g, 'petal', s).loft([q(11.6, 271), q(11.2, 271.4), q(11.0, 279), q(9.6, 288.8)])
    Mesh('lip', g, 'lipmetal', s).loft([q(9.6, 288.8), q(8.7, 289)]); Mesh('throat', g, 'nozin', s).loft([q(8.7, 289), q(8.2, 276)]); k = Bone('rim_back_'+S, g, (0, 0, 0)); Mesh('burner', k, 'burn', s).f(*q(8.2, 276))
    k = Bone('detail_pilot_rim_'+S, g, (0, 0, 0))
    for i in range(NS):
        a_ = math.tau*(i+.5)/NS; ca, sa = math.cos(a_), math.sin(a_); t = V(-sa, ca, 0)*.5; u = V(ca, sa, 0)*.45; c0, c1 = V(s*EX+ca*11.3, EY+sa*11.3, 271.6), V(s*EX+ca*9.7, EY+sa*9.7, 288); m = Mesh('link', k, 'lipmetal', s)
        m.f(c0-t+u, c0+t+u, c1+t+u, c1-t+u); m.f(c0-t+u, c1-t+u, c1-t-u, c0-t-u); m.f(c0+t+u, c0+t-u, c1+t-u, c1+t+u); m.f(c1-t+u, c1+t+u, c1+t-u, c1-t-u)
MAIN_BELLY = lambda s: [(min(s*22.6, s*33.2), 23.2, 157), (max(s*22.6, s*33.2), 23.2, 157), (max(s*22.6, s*33.2), 23.2, 204), (min(s*22.6, s*33.2), 23.2, 204)]
for s, S in SIDES: Mesh('belly', root, 'skin', s).cut(MAIN_BELLY(s), [well(s*MAIN[0], *MAIN[1:])])
# ---------------------------------------------------------------- wing: three slats, slotted flap, aileron, breaking tip
W = Wing(lead=line((1.64, 7.58), (4.87, 10.70), (5.25, 11.15), (5.45, 11.5), (5.62, 12.0)), slat=line((1.64, 8.02), (4.87, 10.92), (5.62, 12.05)), rear=line((1.64, 10.93), (3.55, 11.55), (3.552, 11.66), (4.87, 11.90), (5.62, 12.10)),
         trail=line((1.64, 11.76), (4.87, 12.33), (5.62, 12.46)), y=line((1.64, 2.03), (5.62, 1.725)), half=line((1.64, .115), (4.87, .055), (5.62, .035)))
CUT = 4.87
for s, S in SIDES:
    flex = Bone('move_fb_flex_'+S); tip = Bone('move_fb_break_'+S, flex)
    W.box(flex, (1.77, 2.6, 3.55), s); W.box(flex, (3.552, 4.2, CUT), s); W.box(tip, (CUT, 5.25, 5.45, 5.62), s, lead=True, trail=True)
    for k, (a, b) in enumerate(((1.667, 2.75), (2.75, 3.85), (3.85, CUT))): W.surface(f'move_fb_slat_{k}_{S}', flex, a, b, s, rear=False)
    W.box(flex, (1.61, 1.77), s, trail=True); W.surface('move_fb_flap_'+S, flex, 1.77, 3.55, s); W.surface('move_fb_ail_'+S, flex, 3.555, CUT, s)
    g = Bone('move_fb_tip_'+S, tip); k = Bone('nav_lens_'+S, g); lamp = 'green' if s > 0 else 'red'
    box('nav_light', g, P(s*5.54, 1.70, 3.86), P(s*5.665, 1.752, 4.10), lamp, s); box('nav_lens', k, P(s*5.62, 1.71, 3.83), P(s*5.68, 1.742, 4.02), lamp, s)
    W.scars((flex, flex, tip), ((2.5, 10.1), (4.1, 11.1), (5.15, 11.75)), S, s); W.stump(CUT, flex, S, s)
    # -- Fin on its boom, canted six degrees. The rudder keeps its own hinge line.
    b = Bone('pilot_fin_'+S); cant = lambda y: 1.60+(y-2.10)*.105; tk = lambda y: .075-(y-2.1)*.018
    fmap = lambda y, z, h: ((cant(y))*20+h, y*20, z*20)
    LE, TE, HI = line((2.02, 10.95), (2.52, 11.55), (4.42, 13.72), (4.80, 14.02)), line((2.0, 14.35), (2.6, 14.42), (4.55, 14.62), (4.80, 14.30)), line((2.5, 13.80), (3.86, 14.18))
    def fin(ys, end, name='fin', bone=b): return mirrored(Mesh(name, bone, 'fin', 1).slab([(y, [LE(y), LE(y)+min(.30, (end(y)-LE(y))*.25), LE(y)+(end(y)-LE(y))*.5, end(y)], [.012, tk(y)*.7, tk(y), tk(y)*.62 if end is HI else .012]) for y in ys], lambda y, z, h: fmap(y, z, h*20)), bone, s)
    fin((2.02, 2.52), TE); fin((2.52, 3.84), HI); fin((3.84, 4.42), TE); fin((4.42, 4.80), TE, 'fin_tip')
    r = Bone('move_fb_rudder_'+S, b, (s*cant(3.18)*20, 3.18*20, HI(3.18)*20)); mirrored(Mesh('rudder', r, 'fin', 1).slab([(y, [HI(y), (HI(y)+TE(y))/2, TE(y)], [tk(y)*.62, tk(y)*.4, .010]) for y in (2.52, 3.84)], lambda y, z, h: fmap(y, z, h*20)), r, s)
    mirrored(Mesh('rudder_lip', r, 'slot', 1).slab([(y, [HI(y)-.10, HI(y)+.01], [tk(y)*.25, tk(y)*.5]) for y in (2.57, 3.80)], lambda y, z, h: fmap(y, z, h*20)), r, s)
    m = tube('boom', b, [(10.9, rect(1.42, 1.60, 1.90, 2.06)), (11.6, rect(1.40, 1.74, 1.84, 2.13)), (14.1, rect(1.42, 1.74, 1.85, 2.10)), (14.7, rect(1.50, 1.68, 1.92, 2.04))], side=1, cap0='skin', cap1='skin'); mirrored(m, b, s)
    m = tube('sensor', b, [(14.0, rect(1.82, 1.88, 4.06, 4.12)), (14.3, rect(1.79, 1.91, 4.03, 4.15)), (14.75, rect(1.80, 1.90, 4.04, 4.14)), (14.95, rect(1.84, 1.86, 4.08, 4.10))], 'white', side=1, cap0='white', cap1='dark'); mirrored(m, b, s)
    # -- Stabilator about its spigot
    g = Bone('move_fb_tail_'+S, '', (s*33.4, 39.4, 281)); T = Wing(line((1.60, 12.60), (3.45, 14.72), (3.80, 15.35)), None, None, line((1.60, 14.95), (3.45, 15.90), (3.80, 15.72)), line((1.60, 1.97), (3.80, 1.84)), line((1.60, .062), (3.80, .022)), 'tail')
    zs = lambda x: [T.lead(x), T.lead(x)+(T.trail(x)-T.lead(x))*.14, T.lead(x)+(T.trail(x)-T.lead(x))*.5, T.trail(x)]; T._slab('stabilator', g, (1.78, 3.45, 3.80), zs, 'tail', side=s); T._slab('spigot', g, (1.70, 1.80), lambda x: [13.75, 14.0, 14.3], 'slot', side=s)
# ---------------------------------------------------------------- air brakes above and below the flat tail
for n, y, up in (('upper', 2.125, 1), ('lower', 1.795, -1)):
    g = Bone('move_fb_brake_'+n, '', (0, y*20, 13.25*20)); box('brake', g, (-3.8, y*20-.05, 265), (3.8, (y+.035*up)*20, 280), 'skin'); box('ram', g, (-.8, y*20-up*1.6, 270), (.8, y*20, 272.5), 'strut')
# ---------------------------------------------------------------- relief intakes on the extensions
for s, S in SIDES:
    top = lambda x, z: np.interp(z, (5.75, 7.58), (np.interp(x, (.58, .80, 1.20), (2.55, 2.33, 2.15)), np.interp(x, (.60, 1.0, 1.66), (2.44, 2.29, 2.10))))
    for i in range(5):
        z = 6.02+i*.23; g = Bone(f'move_fb_louvre_{i}_{S}', '', (s*.90*20, top(.90, z)*20+.3, z*20)); m = Mesh('louvre', g, 'grille', s); xs = (.70, 1.06); q = [(s*x*20, top(x, w)*20+.55, w*20) for x, w in ((xs[0], z), (xs[1], z), (xs[1], z+.19), (xs[0], z+.19))]
        m.f(*(q[::-1] if s > 0 else q)); lo = [(a, b-.5, d) for a, b, d in q]
        for j in range(4): e = (j+1) % 4; m.f(q[j], q[e], lo[e], lo[j])
# ---------------------------------------------------------------- small details
Mesh('pitot', mast, 'metal').loft([octo(0, 34.6, r, z, 4) for r, z in ((.35, -22.4), (.6, -12), (1.0, 1))], cap0='dark'); box('vane', mast, (-2.4, 34.4, -13), (2.4, 34.8, -10.6), 'metal'); box('vane', mast, (-.2, 32.2, -13), (.2, 37, -10.6), 'metal')
Mesh('irst', extra, 'white').loft([octo(3.4, 52.6, r, z, 8) for r, z in ((1.0, 46), (1.9, 47.4), (1.9, 52))], cap0='lens', cap1='white')
box('gun_port', extra, (-17.4, 43.8, 88), (-14.4, 45.3, 97), 'metal', -1); box('muzzle', extra, (-16.7, 44.1, 87.5), (-15.3, 45.0, 88.2), 'dark', -1); box('antenna', extra, (-.35, 58, 122), (.35, 70, 126), 'metal', rot=[-26, 0, 0]); box('blade', extra, (-.3, 26.4, 50), (.3, 30, 55), 'dark'); box('beacon', extra, (-.8, 53.6, 166), (.8, 55.4, 169), 'red')
for s in (1, -1):
    box('aoa', extra, (s*8.6, 41, 39), (s*12, 41.4, 40.6), 'metal', s); box('fence', extra, (s*28.6, 42.4, 184), (s*31.2, 45.2, 216), 'skin', s)          # flare dispensers ahead of the fins
    for i in range(4): box('cell', extra, (s*29, 45.1, 187+i*7), (s*30.8, 45.4, 192+i*7), 'dark', s)
# ---------------------------------------------------------------- gear: 840 mm main wheels, twin 570 mm nose wheels with a guard
kit.bay(0, NOSE_BELLY, NOSE, 2.42)
for leg in (-1, 1): kit.bay(leg, MAIN_BELLY(leg), (MAIN[0], *MAIN[1:]), ROOF)
for s in (1, -1):
    h, x = (s*1.39, 1.58, 1.58), (s*1.54, .415, 1.58); g, st, bo = kit.leg_bones(s, h, x); w = Bone(f'move_fb_wheel_{s}', bo, bo.pivot); t = lambda f, dz=0: tuple(V(*h)+(V(*x)-V(*h))*f+V(0, 0, dz))
    bar(st, t(-.03), t(.55), .13, .16); bar(st, t(.55), t(.93), .09, .10, 'strut'); bar(st, t(.50), t(.58), .16, .19, 'metal'); bar(st, t(.12, -.34), t(.62, -.05), .06, .06, 'strut'); bar(st, t(.12, -.34), t(.02, -.02), .055, .055)
    bar(st, t(.60, .08), t(.76, .16), .05, .04, 'metal'); bar(st, t(.76, .16), t(.92, .06), .05, .04, 'metal'); a = V(*x); bar(bo, tuple(a-V(s*.15, 0, 0)), tuple(a+V(s*.02, 0, 0)), .10, .11, 'strut'); kit.wheel(w, x[0]-.145, x[0]+.145, x[1], x[2], .44)
h, x = (0, 1.98, -2.12), (0, .285, -2.12); g, st, bo = kit.leg_bones(0, h, x); w = Bone('move_fb_wheel_0', bo, bo.pivot)
bar(st, (0, 2.0, -2.12), (0, .98, -2.12), .13, .14); bar(st, (0, .98, -2.12), (0, .285, -2.12), .08, .09, 'strut'); bar(st, (0, 1.04, -2.12), (0, .92, -2.12), .17, .18, 'metal'); bar(st, (0, 1.88, -1.82), (0, 1.10, -2.06), .06, .06, 'strut')
bar(st, (0, .86, -2.06), (0, .68, -1.96), .06, .035, 'metal'); bar(st, (0, .68, -1.96), (0, .46, -2.06), .06, .035, 'metal'); L = Bone('move_fb_lenses', st)
for s in (1, -1): box('lamp', st, P(s*.06, 1.10, -2.26), P(s*.17, 1.21, -2.16), 'metal', s, skip='N'); box('lens', L, P(s*.07, 1.11, -2.264), P(s*.16, 1.20, -2.258), 'lamp', s, skip='SEWUD')
bar(bo, (-.06, .285, -2.12), (.06, .285, -2.12), .11, .11, 'strut')
for q_ in (1, -1): kit.wheel(w, q_*.035, q_*.215, .285, -2.12, .305)
for (y0, z0), (y1, z1) in zip([(.62, -1.98), (.50, -1.81), (.285, -1.775)], [(.50, -1.81), (.285, -1.775), (.13, -1.84)]): Mesh('guard', bo, 'gear').f(P(-.225, y0, z0), P(.225, y0, z0), P(.225, y1, z1), P(-.225, y1, z1)).f(P(-.225, y1, z1+.012), P(.225, y1, z1+.012), P(.225, y0, z0+.012), P(-.225, y0, z0+.012))
for s in (1, -1): bar(bo, (s*.235, .285, -2.12), (s*.235, .36, -1.78), .018, .045, 'gear')
# ---------------------------------------------------------------- cabin glass, ladder, parachute-free cabin parts
for n in ('move_fb_canopy', 'glass', 'fixed_glass', 'seal_glass', 'seal_fixed_glass', 'move_boarding_0'): old.take(n)
# ---------------------------------------------------------------- pylons: two inner pairs share a loadout slot
STATIONS, RAILS = [(3.06, 1.42, 2.02), (2.23, 1.47, 1.55), (3.95, 1.43, 2.55)], [(.119, .43, 1.28), (.119, .44, 1.30), (.085, .40, 1.05)]
for i, (x, y, z) in enumerate(STATIONS):
    for s, S in SIDES: kit.pylon(Bone(f'move_fb_pylon_{i}_{S}', 'move_fb_flex_'+S, (s*x, y, z), blocks=True), s, x, y, z, *RAILS[i])

# ================================================================ paint
PALE, GREEN, DARK = C(166, 174, 180), C(134, 150, 145), C(92, 97, 102)
def tones(c, Q, n, ua):
    x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; mt = c['mat']; r = np.empty(x.shape+(3,))
    if ua: r[:] = pixel_camo(Q, n)
    else:
        r[:] = PALE; b = np.floor((x+(y-40)*.7)/3)*3
        if n[1] > -.4: r[.68*noise(np.floor(z/3)/9.5, b/33+7, 5)+.32*noise(np.floor(z/3)/4, b/14, 8) > .53] = GREEN
        else: r[:] = PALE*1.05
    if mt == 'skin': r[z < 36] = DARK
    if mt == 'fin': r[(y > 4.42*20) & (z > 200)] = DARK
    return r
def marks(c, img, em):
    Q, n, mt, ua = c['P'], c['n'], c['mat'], c['livery']; x, y, z = Q[..., 0], Q[..., 1], Q[..., 2]; X = np.abs(x); k = np.floor(z)
    sign = trident if ua else red_star; red = C(236, 202, 62) if ua else C(196, 40, 40)
    if mt == 'skin':
        img[k == 36, :3] *= .72
        if abs(n[0]) > .95 and X.min() > 32 and k.max() < 212 and k.min() > 150: lettering(img, z, y, n, '11' if ua else '51', 159, 181, 37.4, red, 2)
        if abs(n[0]) > .5:
            for a, b in ((60, 40), (252, 34)): h = np.floor(b-y); m = (h >= 0) & (h < 3) & (np.abs(k-a) <= 2-h); img[m, :3] = C(206, 58, 48)
    if mt == 'wing' and abs(n[1]) > .8: sign(img, X-(86 if n[1] > 0 else 70), -(z-(222 if n[1] > 0 else 214)), 6)
    if mt == 'fin' and abs(n[0]) > .8:
        sign(img, z-264, y-66, 6.4)
        if not ua: lettering(img, z, y, n, '51', 268, 284, 86.5, C(236, 240, 242))
paint = Livery(tones, marks, duct=(118, 186), fan=(15.1, 27.2), nacelle=((258, C(116, 113, 111)), (263, C(92, 87, 86))), petal=((264, C(70, 68, 72)), (271, C(58, 57, 63)), (279, C(76, 71, 72)), (285, C(92, 84, 80))), burner=(EX, EY, 8.2))

if __name__ == '__main__': save('mig_29', ('mig_29', 'mig_29_ua'), paint, OFFSET)
