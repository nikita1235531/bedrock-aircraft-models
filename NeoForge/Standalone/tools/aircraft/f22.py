"""Bake the F-22A: tools/aircraft/f22.py writes f22.mesh and its livery.

Planform, fins, inlets and bays are measured on the three-view drawing (18.9 m long, 13.56 m span). Blocks: the drawing
station minus 9.75. The three weapon bays and the wheel bays are real boxes; the cabin and its glass are unchanged.
"""
import meshkit
meshkit.LIVERIES = 1
from meshkit import *
from gearkit import Kit
from wingkit import Wing, line
from livery import *

A0, A1 = (1.20, 1.10), (1.94, 2.08)          # corner of the belly and top of the slanted side
OFFSET = (0, 0, -9.75); old = Donor('f22', ('f22',), 'a630d36'); kit = Kit('', OFFSET); P, bar = kit.P, kit.bar; ZS = 9.75; px = lambda z: (z+ZS)*20
SIDES = ((1, 'r'), (-1, 'l'))
def mirrored(m, bone, s):
    if s < 0: m.g.ch.remove(m); return m.mirror(bone)
    return m
ring = lambda h, z: [P(x, y, z) for x, y, _ in full(h, 0)]
def loft(name, bone, st, mat='skin', side=0, **k): return Mesh(name, bone, mat, side).loft([ring(h, z) for z, h in st], **k)
def tube(name, bone, st, s, mat='skin', **k): return mirrored(Mesh(name, bone, mat, 1).loft([[P(x, y, z) for x, y in h] for z, h in st], **k), bone, s)
rect = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
well = lambda x, w, a, b: (P(x-w, 0, 0)[0], P(x+w, 0, 0)[0], P(0, 0, a)[2], P(0, 0, b)[2])
root, spine, extra = Bone('airframe'), Bone('pilot_spine'), Bone('detail_access')

# ---------------------------------------------------------------- upper hull with the chine. R Y Z: underside, inside the lower body behind the inlets
IN = [(1.935, 2.082), (.62, 2.33), (.20, 2.33)]
HULL = [(-9.95, [(.015, 1.97), (.02, 1.965), (.025, 1.96), (.03, 1.955), (.03, 1.95), (.025, 1.94), (.02, 1.93), (.01, 1.925)]),
        (-9.20, [(.10, 2.13), (.20, 2.09), (.28, 2.02), (.33, 1.975), (.33, 1.95), (.27, 1.87), (.19, 1.78), (.08, 1.73)]),
        (-8.30, [(.17, 2.31), (.34, 2.24), (.48, 2.12), (.57, 2.03), (.57, 2.00), (.47, 1.82), (.34, 1.62), (.16, 1.53)]),
        (-7.53, [(.24, 2.40), (.42, 2.32), (.58, 2.15), (.69, 2.05), (.69, 2.02), (.57, 1.77), (.42, 1.48), (.205, 1.375)]),
        (-7.29, [(.425, 2.17), (.50, 2.20), (.61, 2.13), (.72, 2.06), (.72, 2.03), (.59, 1.77), (.43, 1.46), (.21, 1.35)]),
        (-5.90, [(.415, 2.68), (.53, 2.52), (.68, 2.28), (.83, 2.09), (.83, 2.05), (.68, 1.72), (.47, 1.32), (.225, 1.185)]),
        (-4.95, [(.415, 2.66), (.55, 2.53), (.72, 2.32), (.875, 2.12), (.875, 2.07), (.70, 1.72), (.45, 1.30), (.225, 1.185)]),
        (-4.45, [(.42, 2.57), (.60, 2.50), (.92, 2.34), (1.40, 2.17), (1.40, 2.115), (.84, 2.05), (.44, 1.31), (.225, 1.185)]),
        (-4.21, [(.42, 2.56), (.64, 2.50), (1.02, 2.34), (1.68, 2.165), (1.68, 2.11), (.84, 2.05), (.44, 1.31), (.225, 1.185)]),
        (-4.04, [(.42, 2.56), (.67, 2.50), (1.10, 2.35), (1.88, 2.16), (1.88, 2.105), (.84, 2.05), (.44, 1.31), (.225, 1.185)]),
        (-3.75, [(.42, 2.57), (.70, 2.51), (1.14, 2.36), (1.91, 2.17), (1.91, 2.11), (.84, 2.05), (.44, 1.31), (.225, 1.185)]),
        (-2.90, [(.42, 2.60), (.78, 2.53), (1.22, 2.38), (1.99, 2.195), (1.99, 2.13), (.84, 2.05), (.46, 1.13), (.225, 1.105)]),
        (-2.88, [(.42, 2.60), (.78, 2.53), (1.22, 2.38), (1.99, 2.195), (1.99, 2.13), *IN]),
        (-1.25, [(.42, 2.63), (.86, 2.55), (1.34, 2.41), (2.14, 2.235), (2.14, 2.155), *IN]),
        (2.00, [(.42, 2.60), (.88, 2.53), (1.34, 2.40), (2.06, 2.24), (2.06, 2.14), *IN]),
        (4.60, [(.38, 2.52), (.82, 2.47), (1.26, 2.37), (1.93, 2.20), (1.93, 2.08), (1.898, 2.062), (.60, 2.20), (.20, 2.20)]),
        (6.12, [(.16, 2.37), (.21, 2.365), (1.26, 2.355), (1.31, 2.20), (1.31, 2.05), (1.302, 2.032), (.60, 2.05), (.20, 2.05)])]
m = Mesh('hull', root); F = [ring(h, z) for z, h in HULL]; N = 16
for (z, _), a, b in zip(HULL, F, F[1:]):
    for i in range(N):
        if i == 15 and -7.3 < z < -4.3 or i == 7 and -5.95 < z < -3.8 or z > -3 and 4 < i < 10: continue
        j = (i+1) % N; m.f(a[i], a[j], b[j], b[i])
m.f(*F[0][::-1]); m.f(*F[-1])
c = Mesh('cabin_wall', root, 'inner'); W_ = [(-7.25, .385, 2.15), (-5.90, .385, 2.65), (-4.95, .385, 2.63), (-4.23, .39, 2.52)]; fl = 1.945
for s in (1, -1):
    for (z0, x0, y0), (z1, x1, y1) in zip(W_, W_[1:]): c.f(*[P(s*x, y, z) for x, y, z in ((x0, fl, z0), (x1, fl, z1), (x1, y1, z1), (x0, y0, z0))][::s])
c.f(P(-.39, fl, -7.25), P(.39, fl, -7.25), P(.39, fl, -4.23), P(-.39, fl, -4.23)); c.f(P(-.39, fl, -4.23), P(.39, fl, -4.23), P(.39, 2.53, -4.23), P(-.39, 2.53, -4.23)); c.f(P(-.385, fl, -7.25), P(.385, fl, -7.25), P(.385, 2.15, -7.26), P(-.385, 2.15, -7.26))
c.f(*[P(x, y, -4.20) for x, y in ((-.38, 2.52), (.38, 2.52), (.31, 2.80), (.12, 3.02), (-.12, 3.02), (-.31, 2.80))])
loft('spine', spine, [(-4.19, [(.10, 2.86), (.28, 2.70), (.38, 2.54)]), (-3.80, [(.12, 2.80), (.30, 2.68), (.46, 2.50)]), (-3.25, [(.18, 2.96), (.43, 2.81), (.60, 2.48)]), (-1.25, [(.22, 2.80), (.48, 2.71), (.80, 2.48)]), (2.0, [(.22, 2.72), (.48, 2.66), (.80, 2.47)]), (4.6, [(.18, 2.60), (.38, 2.55), (.60, 2.42)]), (6.2, [(.12, 2.40), (.155, 2.36), (.165, 2.20)])], cap0='inner', cap1='skin')
tube('sting', root, [(5.6, rect(-.165, .165, 1.62, 2.36)), (6.9, rect(-.16, .16, 1.70, 2.28)), (7.5, rect(-.11, .11, 1.80, 2.16)), (7.82, rect(-.03, .03, 1.92, 2.04))], 1, cap0='skin', cap1='skin')
# ---------------------------------------------------------------- slanted inlets
LIP = [(.93, 2.10), (.50, 1.36), (1.10, 1.16), (1.84, 2.07)]; zl = lambda x, y: -4.92+(x-.87)*.87+(2.15-y)*.95; cx, cy = 1.09, 1.67; inn = lambda q: [(x+(cx-x)*q, y+(cy-y)*q) for x, y in LIP]
for s, S in SIDES:
    d = Bone('pilot_intake_'+S); m = Mesh('nacelle_box', d, 'skin', 1); a = [P(x, y, zl(x, y)) for x, y in LIP]; b = [P(x, y, -2.88) for x, y in ((.93, 2.12), (.50, 1.10), A0, A1)]
    n0 = [P(x, y, zl(x, y)) for x, y in inn(.085)]; n1 = [P(x, y, -3.0) for x, y in ((.96, 2.02), (.66, 1.352), (1.12, 1.194), (1.62, 1.98))]; n2 = [P(x, y, -2.3) for x, y in ((.93, 1.98), (.70, 1.339), (1.10, 1.20), (1.48, 1.94))]
    for i in range(4):
        j = (i+1) % 4
        if i: m.f(a[i], a[j], b[j], b[i])          # the wall towards the fuselage is only the duct
        m.f(a[j], a[i], n0[i], n0[j], mat='intake'); m.f(n0[j], n0[i], n1[i], n1[j], mat='duct'); m.f(n1[j], n1[i], n2[i], n2[j], mat='duct')
    m.f(*n2[::-1], mat='fan'); mirrored(m, d, s)
# ---------------------------------------------------------------- lower body: flat belly with three weapon bays, slanted sides with the wheel bays
L_ = math.hypot(A1[0]-A0[0], A1[1]-A0[1]); du, dv = (A1[0]-A0[0])/L_, (A1[1]-A0[1])/L_; SL = lambda u, w, z, s=1: P(s*(A0[0]+du*u-dv*w), A0[1]+dv*u+du*w, z)
BAY = (-2.08, 1.70); GZ = (1.82, 3.66); GU = (.004, 1.19)
LOW = [(-2.88, [(1.30, 2.32), A1, A0]), (-2.16, [(1.30, 2.32), A1, A0]), (1.76, [(1.30, 2.32), A1, A0]), (3.74, [(1.30, 2.32), A1, A0]), (4.60, [(1.30, 2.20), (1.90, 2.06), (1.24, 1.26)]), (6.12, [(1.27, 2.05), (1.30, 2.03), (1.27, 1.47)])]; m = Mesh('lower', root); R = [ring(h, z) for z, h in LOW]
for (z, _), a, b in zip(LOW, R, R[1:]):
    for i in range(6):
        if i in (0, 4, 5) or i == 2 and -2.2 < z < 1.7 or i in (1, 3) and 1.7 < z < 3.7: continue
        j = (i+1) % 6; m.f(a[i], a[j], b[j], b[i])
m.f(*R[-1]); m.f(*[P(x, y, -2.88) for x, y in ((-.46, 1.105), (-.46, 2.1), (.46, 2.1), (.46, 1.105))])
BW = .37; Mesh('belly', root).cut([P(x, 1.10, z) for x, z in ((-1.20, -2.16), (1.20, -2.16), (1.20, 1.76), (-1.20, 1.76))], [well(x, BW, *BAY) for x in (0, .80, -.80)])
for n, x in ((0, 0), (1, -.80), (2, .80)):
    g = Bone(f'bay_well_{n}'); m = Mesh('bay', g, 'bay'); a, b, (z0, z1), top = x-BW, x+BW, BAY, 2.27; m.f(P(a, top, z0), P(b, top, z0), P(b, top, z1), P(a, top, z1))
    for (u, z), (v, w) in (((a, z0), (b, z0)), ((b, z0), (b, z1)), ((b, z1), (a, z1)), ((a, z1), (a, z0))): m.f(P(u, 1.10, z), P(v, 1.10, w), P(v, top, w), P(u, top, z))
    for i in (-1, 1):
        for zz in (-1.0, .7): box('rack', g, P(x+i*.19-.03, 2.19, zz-.18), P(x+i*.19+.03, 2.27, zz+.18), 'strut', skip='U')
    for s, S in SIDES:
        hx = x+s*BW; b_ = Bone(f'move_bay_{n}_{S}', '', P(hx, 1.10, -.19)); lo, hi = sorted((x+s*.004, hx-s*.004)); m = Mesh('door', b_, 'skin', s); m.f(P(lo, 1.10, z0+.006), P(hi, 1.10, z0+.006), P(hi, 1.10, z1-.006), P(lo, 1.10, z1-.006)); box('door_back', b_, P(lo, 1.10, z0+.006), P(hi, 1.135, z1-.006), 'cover', skip='D')
for s, S in SIDES:          # wheel bay in the slanted side
    m = Mesh('side', root, 'skin', 1); z = (1.76, *GZ, 3.74); u = (0, *GU, L_)
    for i in range(3):
        for j in range(3):
            if i == j == 1: continue
            m.F.append(([V(*SL(*p)) for p in ((u[i], 0, z[j]), (u[i+1], 0, z[j]), (u[i+1], 0, z[j+1]), (u[i], 0, z[j+1]))], 'skin'))
    mirrored(m, root, s); g = Bone(f'gear_well_{s}'); m = Mesh('bay', g, 'bay', 1); q = lambda u_, w_, z_: SL(u_, w_, z_); (a, b), (z0, z1) = GU, GZ; T_ = [(a, .50), (.80, .56), (b, .41)]
    for (u0, w0), (u1, w1) in zip(T_, T_[1:]):
        m.f(q(u0, w0, z0), q(u1, w1, z0), q(u1, w1, z1), q(u0, w0, z1)); m.f(q(u0, 0, z0), q(u1, 0, z0), q(u1, w1, z0), q(u0, w0, z0)); m.f(q(u1, 0, z1), q(u0, 0, z1), q(u0, w0, z1), q(u1, w1, z1))
    m.f(q(b, 0, z0), q(b, 0, z1), q(b, .41, z1), q(b, .41, z0)); m.f(q(a, 0, z1), q(a, 0, z0), q(a, .50, z0), q(a, .50, z1))
    mirrored(m, g, s); g = Bone(f'move_fb_door_{s}_0_{s}', '', SL(b, 0, 2.7, s)); e = .006; m = Mesh('cover', g, 'skin', 1); m.f(q(a+e, 0, z0+e), q(b-e, 0, z0+e), q(b-e, 0, z1-e), q(a+e, 0, z1-e)); mirrored(m, g, s)
    m = Mesh('cover_back', g, 'cover', 1); I = [q(a+e, .035, z0+e), q(b-e, .035, z0+e), q(b-e, .035, z1-e), q(a+e, .035, z1-e)]; O = [q(a+e, 0, z0+e), q(b-e, 0, z0+e), q(b-e, 0, z1-e), q(a+e, 0, z1-e)]; m.f(*I[::-1])
    for i in range(4): j = (i+1) % 4; m.f(O[i], I[i], I[j], O[j])
    mirrored(m, g, s)
# ---------------------------------------------------------------- flat nozzles with moving chevron plates
for s, S in SIDES:
    jet = Bone('move_fb_jet_'+S, '', P(s*.738, 1.904, 6.982)); g = Bone('rim_'+S, jet, (0, 0, 0)); g.pivot = jet.pivot; X0, X1 = .205, 1.271; Xm = .738
    for t in (1, -1):          # one plate above, one below
        y = lambda z, d=0: 1.904+t*(np.interp(z, (6.12, 6.45, 7.2), (.435, .43, .31))-d)
        OUT = [[(X0, 6.12), (X1, 6.12)], [(X0, 6.47), (X1, 6.47)], [(X0, 6.72), (X1, 6.72)]]; m = Mesh('plate', g, 'petal', 1)
        for (a, b), (c_, d_) in zip(OUT, OUT[1:]):
            for d0, mt in ((0, 'petal'), (.05, 'nozin')): f = [P(x, y(z, d0), z) for x, z in (a, b, d_, c_)]; m.f(*(f if (t < 0) == (d0 == 0) else f[::-1]), mat=mt)
        a, b, tip = OUT[2][0], OUT[2][1], (Xm, 7.20)
        for d0, mt in ((0, 'petal'), (.05, 'nozin')): f = [P(x, y(z, d0), z) for x, z in (a, b, tip)]; m.f(*(f if (t < 0) == (d0 == 0) else f[::-1]), mat=mt)
        for p, r in ((OUT[0][0], OUT[1][0]), (OUT[1][0], OUT[2][0]), (OUT[2][0], tip), (tip, OUT[2][1]), (OUT[2][1], OUT[1][1]), (OUT[1][1], OUT[0][1])): f = [P(p[0], y(p[1]), p[1]), P(r[0], y(r[1]), r[1]), P(r[0], y(r[1], .05), r[1]), P(p[0], y(p[1], .05), p[1])]; m.f(*(f if t > 0 else f[::-1]), mat='lipmetal')
        mirrored(m, g, s)
    for x in (X0, X1): tube('nozzle_wall', root, [(6.10, rect(x-.035, x+.035, 1.47, 2.335)), (6.45, rect(x-.035, x+.035, 1.50, 2.31)), (6.95, rect(x-.03, x+.03, 1.66, 2.15))], s, 'petal', cap1='lipmetal')
    m = Mesh('burner', root, 'burn', s); q = [P(s*x, y_, 6.13) for x, y_ in ((X0, 1.47), (X1, 1.47), (X1, 2.34), (X0, 2.34))]; m.f(*(q if s > 0 else q[::-1]))
    # boom that carries the stabilator, cut parallel to its trailing edge
    st = [[P(x, y_, z) for x, y_ in rect(1.30, 1.93, 1.88, 2.14)] for z in (4.5, 5.6)]+[[P(1.30, 2.10, 7.62), P(1.30, 1.92, 7.62), P(1.93, 1.94, 8.18), P(1.93, 2.09, 8.18)]]; mirrored(Mesh('boom', root, 'skin', 1).loft(st, cap0='skin', cap1='skin'), root, s)
# ---------------------------------------------------------------- wing
W = Wing(line((2.0, 8.375), (6.77, 12.65)), line((2.34, 9.27), (6.77, 13.12)), line((2.5, 14.45), (6.77, 13.74)), line((1.95, 15.0), (2.85, 15.50), (5.93, 14.60), (6.77, 13.84)), line((2.0, 2.19), (6.77, 1.99)), line((2.0, .125), (6.77, .035))); CUT = 5.55
for s, S in SIDES:
    flex = Bone('move_fb_flex_'+S); tip = Bone('move_fb_break_'+S, flex)
    W.box(flex, (1.94, 2.16), s, lead=True, trail=True); W.box(flex, (2.16, 3.0, 4.0), s); W.box(flex, (4.0, 4.8, CUT), s); W.box(tip, (CUT, 5.93, 6.77), s, lead=True, trail=True)
    W.surface('move_fb_slat_0_'+S, flex, 2.16, 3.9, s, rear=False); W.surface('move_fb_slat_1_'+S, flex, 3.9, CUT, s, rear=False); W.surface('move_fb_flap_'+S, flex, 2.165, 4.50, s); W.surface('move_fb_ail_'+S, flex, 4.51, CUT-.005, s)
    g = Bone('move_fb_tip_'+S, tip); lamp = 'green' if s > 0 else 'red'; box('nav_light', g, P(s*6.74, 1.965, 3.25), P(s*6.80, 2.012, 3.45), lamp, s); box('nav_lens', Bone('nav_lens_'+S, g), P(s*6.79, 1.972, 3.29), P(s*6.81, 2.005, 3.41), lamp, s)
    W.scars((flex, flex, tip), ((3.1, 12.0), (4.7, 12.6), (6.0, 13.0)), S, s); W.stump(CUT, flex, S, s)
    T = Wing(line((1.98, 14.97), (4.45, 17.16)), None, None, line((1.98, 18.04), (2.80, 18.91), (4.45, 18.40)), line((1.98, 2.02), (4.45, 1.98)), line((1.98, .062), (4.45, .022)), 'tail'); g = Bone('move_fb_tail_'+S, '', (s*1.96*20, 2.02*20, 16.65*20))
    zs = lambda x: [T.lead(x), T.lead(x)+(T.trail(x)-T.lead(x))*.12, T.lead(x)+(T.trail(x)-T.lead(x))*.5, T.trail(x)]; T._slab('stabilator', g, (1.935, 2.80, 4.45), zs, 'tail', side=s); T._slab('spigot', g, (1.90, 1.955), lambda x: [16.3, 16.65, 17.0], 'slot', side=s)
    # -- Fin canted 28 degrees with its rudder
    b = Bone('pilot_fin_'+S); X = lambda y: 1.44+(y-2.25)*.531; LE, TE, HI = line((2.2, 12.90), (5.08, 14.21)), line((2.2, 16.95), (5.08, 15.66)), line((2.35, 16.02), (4.86, 14.97)); tk = lambda y: .105-(y-2.2)*.022; fm = lambda y, z, h: (X(y)*20+h, y*20, z*20)
    def fin(ys, end, name='fin'): return mirrored(Mesh(name, b, 'fin', 1).slab([(y, [LE(y), LE(y)+min(.30, (end(y)-LE(y))*.25), LE(y)+(end(y)-LE(y))*.5, end(y)], [.012, tk(y)*.7, tk(y), tk(y)*.62 if end is HI else .012]) for y in ys], lambda y, z, h: fm(y, z, h*20)), b, s)
    fin((2.32, 2.46), TE); fin((2.46, 4.74), HI); fin((4.74, 5.08), TE)
    r = Bone('move_fb_rudder_'+S, b, (s*X(3.6)*20, 72, HI(3.6)*20)); mirrored(Mesh('rudder', r, 'fin', 1).slab([(y, [HI(y), (HI(y)+TE(y))/2, TE(y)], [tk(y)*.62, tk(y)*.4, .010]) for y in (2.463, 4.737)], lambda y, z, h: fm(y, z, h*20)), r, s)
    mirrored(Mesh('rudder_lip', r, 'slot', 1).slab([(y, [HI(y)-.10, HI(y)+.01], [tk(y)*.25, tk(y)*.5]) for y in (2.50, 4.70)], lambda y, z, h: fm(y, z, h*20)), r, s)
# ---------------------------------------------------------------- vents, lights
box('beacon', extra, P(-.035, 2.72, 1.2), P(.035, 2.80, 1.35), 'red')
for s in (1, -1):
    for i in range(3): tube('vent', extra, [(z, rect(.52, .78, 2.55-.012*i, 2.615-.012*i)) for z in (-3.05+i*.22, -2.90+i*.22)], s, 'grille', cap0='grille', cap1='grille')
    tube('gun_door' if s > 0 else 'relief_door', extra, [(-2.2, rect(1.40, 1.62, 2.30, 2.385)), (-1.7, rect(1.42, 1.62, 2.30, 2.385))], s, 'metal', cap0='metal', cap1='metal')
# ---------------------------------------------------------------- gear
NOSE_B = [P(x, 1.185, z) for x, z in ((-.225, -5.90), (.225, -5.90), (.225, -3.75), (-.225, -3.75))]; NOSE = (0, .215, -5.74, -3.93); Mesh('belly', root).cut(NOSE_B, [well(*NOSE)]); kit.bay(0, NOSE_B, NOSE, 1.935)
R_ = .345; ay = R_*.924; z = -4.13; h, x = (0, 1.50, z), (0, ay, z); g, st, bo = kit.leg_bones(0, h, x); w = Bone('move_fb_wheel_0', bo, bo.pivot); bar(st, (0, 1.52, z), (0, .84, z), .12, .13); bar(st, (0, .86, z), (0, .76, z), .15, .16, 'metal'); bar(st, (0, 1.42, z+.13), (0, .98, z+.07), .05, .05, 'strut')
bar(st, (-.142, .74, z), (.142, .74, z), .06, .08, 'strut')
for q in (1, -1): bar(st, (q*.147, .76, z), (q*.147, ay-.04, z), .04, .08, 'strut')
bar(bo, (-.150, ay, z), (.150, ay, z), .06, .06, 'strut'); kit.wheel(w, -.115, .115, ay, z, R_)
L = Bone('move_fb_lenses', st); box('lamp', st, P(-.10, 1.0, z-.13), P(.10, 1.12, z-.06), 'metal', skip='N')
for q in (1, -1): box('lens', L, P(q*.01, 1.01, z-.134), P(q*.09, 1.11, z-.128), 'lamp', q, skip='SEWUD')
R_ = .44; ay = R_*.924; z = 1.96
for s in (1, -1):
    h, e, a = (s*1.275, 1.612, z), (s*1.381, ay, z), (s*1.6175, ay, z); g, st, bo = kit.leg_bones(s, h, e); bo.pivot = V(*P(*a)); w = Bone(f'move_fb_wheel_{s}', bo, bo.pivot); t = lambda f, dz=0: tuple(V(*h)+(V(*e)-V(*h))*f+V(0, 0, dz))
    bar(st, t(-.02), t(.55), .13, .14); bar(st, t(.55), t(1.0), .10, .11, 'strut'); bar(st, t(.50), t(.58), .16, .17, 'metal'); bar(st, t(.05, .07), t(.50, .085), .05, .05, 'strut'); bar(st, t(.94), t(1.05), .13, .14, 'gear')
    bar(bo, tuple(V(*e)-V(s*.02, 0, 0)), tuple(V(*a)-V(s*.10, 0, 0)), .09, .09, 'strut'); kit.wheel(w, a[0]-.16, a[0]+.16, ay, z, R_)
for q in ('move_fb_canopy', 'glass', 'seal_glass', 'move_boarding_0'): old.take(q)

# ================================================================ paint
EDGE = C(198, 199, 194)
coat = scheme(C(163, 163, 158), belly=C(134, 136, 136), patches=((64, .46, 31, C(124, 125, 123)),), nose=C(150, 151, 149), radome=px(-8.6))
def tones(c, Q, n, live):
    r = coat(c, Q, n, live); X, y, z = np.abs(Q[..., 0]), Q[..., 1], Q[..., 2]; mt = c['mat']
    if mt in ('wing', 'le'): r[(z < 167.5+(X-40)*.896+6) | (z > np.interp(X, (39, 57, 118.6, 135.4), (300, 310, 292, 276.8))-5) | (X > 130)] = EDGE
    if mt == 'tail': r[(z < 299.4+(X-39.6)*.8866+5) | (z > np.interp(X, (39.6, 56, 89), (360.8, 378.2, 368))-5) | (X > 85)] = EDGE
    if mt == 'fin': r[(z < 258+(y-44)*.455+5) | (y > 97)] = EDGE
    if mt == 'skin': r[(z > px(-5)) & (z < px(-3.95)) & (X > 17) & (X > 17.4+(z-96.6)*1.148-5) & (y > 40)] = EDGE
    return r
def marks(c, img, em): pass
class Paint(Livery):
    def __call__(s, c):
        if c['mat'] == 'petal':          # graphite plates split along the airflow
            k = np.floor(c['P'][..., 2]); v = np.floor(np.abs(c['P'][..., 0])); img = np.empty(k.shape+(4,)); img[..., 3] = 255; img[..., :3] = C(74, 70, 70); img[k > px(6.45), :3] = C(62, 59, 62); img[k > px(6.75), :3] = C(86, 78, 73)
            img[v % 5 == 0, :3] *= .74; img[v % 5 == 1, :3] *= 1.12; img[(k == np.floor(px(6.45))) | (k == np.floor(px(6.75))), :3] *= .7; return np.clip(img, 0, 255)
        if c['mat'] == 'burn':
            y, x = c['P'][..., 1], np.abs(c['P'][..., 0])-14.76; img = np.empty(x.shape+(4,)); img[..., 3] = 255; img[..., :3] = C(24, 21, 21); d = np.hypot(x, y-38.1); img[(d > 3) & (d < 4.4), :3] = C(92, 60, 40); img[d < 1.4, :3] = C(74, 66, 60); return img
        return super().__call__(c)
paint = Paint(tones, marks, duct=(104, 150), fan=(21.0, 34.2), nacelle=((999, EDGE),), petal=((0, EDGE),), burner=(0, 38, 8))
if __name__ == '__main__': save('f22', ('f22',), paint, OFFSET)
