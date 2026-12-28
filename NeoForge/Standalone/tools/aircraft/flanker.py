"""Parts shared by the Su-30, Su-33 and Su-34, after the drawings of the Su-27 family.

Metres: x from the axis, y above the ground of an Su-27, s from the radome tip. A type may lift or shift the whole
airframe with its offset, so gear is authored in blocks and everything else in stations.
"""
import math
from meshkit import *
from gearkit import Kit
from wingkit import Wing, line
from livery import *

SIDES = ((1, 'r'), (-1, 'l'))
EX, EY, NS = 24.4, 39.6, 8
rect = lambda x0, x1, y0, y1: [(x0, y1), (x0, y0), (x1, y0), (x1, y1)]
def loft(name, bone, st, mat='skin', side=0, **k): return Mesh(name, bone, mat, side).loft([full([(x*20, y*20) for x, y in h], s*20) for s, h in st], **k)
def tube(name, bone, st, mat='skin', side=0, **k): return Mesh(name, bone, mat, side).loft([[(x*20, y*20, s*20) for x, y in h] for s, h in st], **k)
def hexa(w, y0, y1):
    c, e = (y0+y1)/2, (y1-y0)*.22; return [(-w, c+e), (-w, c-e), (-w*.5, y0), (w*.5, y0), (w, c-e), (w, c+e), (w*.5, y1), (-w*.5, y1)]
def mirrored(m, bone, s):
    if s < 0: m.g.ch.remove(m); return m.mirror(bone)
    return m
def side_tube(name, bone, st, s, mat='skin', **k): return mirrored(tube(name, bone, st, mat, 1, **k), bone, s)

# Centre section behind the cabin. T U V top, W X edge, Y Z underside.
REAR = [(8.97, [(.42, 3.17), (.68, 2.93), (1.10, 2.74), (1.76, 2.55), (1.76, 2.47), (1.05, 2.28), (.34, 2.18)]),
        (10.13, [(.40, 3.00), (.66, 2.85), (1.20, 2.73), (2.08, 2.60), (2.08, 2.48), (1.45, 2.32), (.34, 2.20)]),
        (10.62, [(.39, 2.94), (.65, 2.82), (1.20, 2.725), (2.10, 2.60), (2.10, 2.48), (1.45, 2.31), (.34, 2.20)]),
        (13.42, [(.32, 2.74), (.58, 2.715), (1.20, 2.695), (2.10, 2.59), (2.10, 2.45), (1.50, 2.26), (.34, 2.18)]),
        (15.2, [(.29, 2.68), (.54, 2.67), (1.20, 2.68), (2.05, 2.56), (2.05, 2.42), (1.50, 2.20), (.34, 2.12)]),
        (16.6, [(.28, 2.63), (.50, 2.60), (1.05, 2.58), (1.80, 2.48), (1.80, 2.36), (1.40, 2.16), (.32, 2.06)]),
        (17.4, [(.27, 2.56), (.34, 2.51), (.48, 2.43), (.62, 2.34), (.62, 2.22), (.48, 2.08), (.28, 2.02)]),
        (18.1, [(.22, 2.47), (.29, 2.42), (.33, 2.35), (.335, 2.30), (.335, 2.22), (.31, 2.12), (.20, 2.05)])]


class Flanker:
    MAIN = (2.1125, .4875, .89, 3.55)           # bay under the wing root: the wheel lies flat, as on the real aircraft

    def __init__(s, offset, donor, wheel=.475, track=0):
        s.offset, s.kit, s.old = offset, Kit('', offset), donor; s.P, s.bar = s.kit.P, s.kit.bar
        s.root, s.spine, s.extra, s.mast = Bone('airframe'), Bone('pilot_spine'), Bone('detail_access'), Bone('pitot_mast')

    def hull(s, front, cabin, belly, rear=REAR, bay=(10.6, 13.4), nose=0):
        """cabin: stations of the opening on top. belly: (s0, s1, half, y) of the flat strip around the nose bay."""
        H = front+rear; F = [full([(x*20, y*20) for x, y in h], q*20) for q, h in H]; m = Mesh('hull', s.root); N = len(F[0])
        for k, (a, b) in enumerate(zip(F, F[1:])):
            q = H[k][0]
            for i in range(N):
                if i == N-1 and cabin[0]-.01 < q < cabin[1]-.01 or i == 6 and belly[0]-.01 < q < belly[1]-.01 or i in (4, 8) and bay[0] < q < bay[1]: continue
                j = (i+1) % N; m.f(a[i], a[j], b[j], b[i])
        m.f(*F[0][::-1], mat='white'); h, y = belly[2]*20, belly[3]*20; s.nose_belly = [(-h, y, belly[0]*20), (h, y, belly[0]*20), (h, y, belly[1]*20), (-h, y, belly[1]*20)]

    def well(s, x, w, a, b): return s.P(x-w, 0, 0)[0], s.P(x+w, 0, 0)[0], s.P(0, 0, a)[2], s.P(0, 0, b)[2]

    # ------------------------------------------------------------ engines
    def engines(s):
        for q, S in SIDES:
            d = Bone('pilot_intake_'+S)
            o = [(.57, 2.27), (.66, 1.30), (.76, 1.20), (1.46, 1.20), (1.60, 1.34), (1.60, 1.98), (1.56, 2.27)]
            ST = [(10.4, [(.56, 2.32), (.66, 1.30), (.76, 1.20), (1.46, 1.20), (1.60, 1.34), (1.60, 2.0), (1.56, 2.38)]), (13.4, [(.54, 2.32), (.62, 1.36), (.76, 1.22), (1.46, 1.22), (1.60, 1.38), (1.60, 2.0), (1.58, 2.42)]),
                  (15.4, [(.54, 2.36), (.56, 1.72), (.86, 1.28), (1.54, 1.28), (1.80, 1.60), (1.80, 2.10), (1.66, 2.48)]), (16.9, [(.66, 2.38), (.66, 1.74), (.97, 1.42), (1.47, 1.42), (1.78, 1.74), (1.78, 2.18), (1.47, 2.50)])]
            lip = lambda y: 8.22+(2.24-y)*1.42; cx, cy = sum(p[0] for p in o)/7, sum(p[1] for p in o)/7; inn = lambda t: [(x+(cx-x)*t, y+(cy-y)*t) for x, y in o]
            R = [[(x*20, y*20, lip(y)*20) for x, y in o]]+[[(x*20, y*20, z*20) for x, y in h] for z, h in ST]; m = Mesh('nacelle_box', d, 'skin', 1)
            for a, b in zip(R, R[1:]):
                for i in range(7): j = (i+1) % 7; m.f(a[i], a[j], b[j], b[i])
            n0, n1, n2 = [(x*20, y*20, lip(y)*20) for x, y in inn(.08)], [(x*20, y*20, 10.4*20) for x, y in inn(.10)], [(x*20, y*20, 12.4*20) for x, y in inn(.16)]
            for i in range(7):
                j = (i+1) % 7; m.f(R[0][j], R[0][i], n0[i], n0[j], mat='intake'); m.f(n0[j], n0[i], n1[i], n1[j], mat='duct'); m.f(n1[j], n1[i], n2[i], n2[j], mat='duct')
            m.f(*n2[::-1], mat='fan'); mirrored(m, d, q)
            m = Mesh('ramp', d, 'intake', 1); m.f((12.2, 44.6, 168), (30.6, 44.6, 168), (31, 36.5, 196), (12.8, 36.5, 196)); m.f((12.8, 36.5, 196), (31, 36.5, 196), (31, 43, 222), (12.2, 43, 222)); mirrored(m, d, q)
            for i in range(5): z = 182+i*4; Mesh('louvre', s.extra, 'grille', q).F.append(([V(q*x, y, w) for x, y, w in ((32.12, 38.6, z), (32.12, 35, z), (32.12, 35, z+3), (32.12, 38.6, z+3))][::q], 'grille'))
            A = [octo(q*EX, EY, r, z, NS) for r, z in ((11.0, 330), (12.1, 338), (12.1, 349), (11.4, 354), (10.8, 354.4), (10.8, 350))]
            m = Mesh('nacelle', s.root, 'nacelle', q); m.loft(A[:4]); m.loft(A[3:], mats=['lip']*NS)
            n = Bone('move_fb_nozzle_'+S, '', (q*EX, EY, 352)); Bone('move_fb_jet_'+S, '', (q*EX, EY, 379)); g = Bone('pilot_rim_'+S, n, (0, 0, 0)); c = lambda r, z: octo(q*EX, EY, r, z, NS)
            Mesh('collar', g, 'petal', q).loft([c(10.9, 351), c(11.3, 356)]); Mesh('petals', g, 'petal', q).loft([c(11.3, 356), c(10.9, 356.4), c(11.0, 364), c(8.8, 382.6)])
            Mesh('lip', g, 'lipmetal', q).loft([c(8.8, 382.6), c(8.0, 382.8)]); Mesh('throat', g, 'nozin', q).loft([c(8.0, 382.8), c(8.4, 366)]); k = Bone('rim_back_'+S, g, (0, 0, 0)); Mesh('burner', k, 'burn', q).f(*c(8.4, 366))
            k = Bone('detail_pilot_rim_'+S, g, (0, 0, 0))
            for i in range(NS):
                t_ = math.tau*(i+.5)/NS; ca, sa = math.cos(t_), math.sin(t_); t, u = V(-sa, ca, 0)*.5, V(ca, sa, 0)*.45; c0, c1 = V(q*EX+ca*11.2, EY+sa*11.2, 356.8), V(q*EX+ca*8.9, EY+sa*8.9, 381.8); m = Mesh('link', k, 'lipmetal', q)
                m.f(c0-t+u, c0+t+u, c1+t+u, c1-t+u); m.f(c0-t+u, c1-t+u, c1-t-u, c0-t-u); m.f(c0+t+u, c0+t-u, c1+t-u, c1+t+u); m.f(c1-t+u, c1+t+u, c1+t-u, c1-t-u)

    # ------------------------------------------------------------ wing, 14.7 m over the launchers
    def wing(s, cut=5.875, fold=0, flaps=False, tip_from=12.2):
        W = s.W = Wing(line((2.08, 10.13), (6.96, 14.40)), line((2.08, 10.75), (6.96, 14.75)), line((2.08, 13.97), (6.96, 15.66)), line((2.08, 15.27), (6.96, 16.10)), line((2.08, 2.585), (6.96, 2.465)), line((2.08, .105), (6.96, .042)))
        s.flex = {}; s.panel = {}
        for q, S in SIDES:
            flex = Bone('move_fb_flex_'+S); s.flex[S] = flex; outer = flex
            if fold: outer = Bone('move_fb_fold_'+S, flex, W.at(q*fold, 0)[:2]+((10.13+16.1)/2*20,))
            s.panel[S] = outer; tip = Bone('move_fb_break_'+S, outer); f = fold or 4.0
            W.box(flex, (2.02, 2.68), q, lead=True); W.box(flex, (2.68, 3.3, f), q); W.box(outer, (f, 4.8, cut), q)
            W.surface('move_fb_slat_0_'+S, flex, 2.68, f, q, rear=False); W.surface('move_fb_slat_1_'+S, outer, f, cut, q, rear=False)
            if flaps:          # inner flap, drooping outer flap past the fold
                W.surface('move_fb_flap_0_'+S, flex, 2.14, f, q); W.surface('move_fb_flap_1_'+S, outer, f, 5.05, q); W.surface('move_fb_ail_'+S, outer, 5.05, cut, q); W.box(tip, (cut, 6.4, 6.96), q, lead=True); W.surface('move_fb_ail_outer_'+S, tip, cut, 6.93, q)
            else:
                W.surface('move_fb_ail_'+S, flex, 2.14, 5.10, q); x = W._slab('panel', outer, (5.10, cut), lambda x: [W.rear(x), (W.rear(x)+W.trail(x))/2, W.trail(x)], 'wing', side=q); W.box(tip, (cut, 6.4, 6.96), q, lead=True, trail=True)
            g = Bone('move_fb_tip_'+S, tip); lamp = 'green' if q > 0 else 'red'
            side_tube('launcher', g, [(tip_from, rect(7.08, 7.16, 2.44, 2.49)), (tip_from+.45, rect(6.97, 7.27, 2.37, 2.56)), (15.9, rect(6.97, 7.27, 2.37, 2.56)), (16.1, rect(7.0, 7.24, 2.40, 2.53))], q, 'pod', cap0='pod', cap1='pod')
            box('nav_light', g, (q*7.27*20-.01, 48.4, 262), (q*7.32*20, 50.2, 268), lamp, q); box('nav_lens', Bone('nav_lens_'+S, g), (q*7.32*20-.01, 48.7, 263), (q*7.335*20, 49.9, 267), lamp, q)
            W.scars((flex, outer, tip), ((3.2, 13.0), (4.7, 13.9), (6.3, 14.8)), S, q); W.stump(cut, outer, S, q)
        return W

    def canards(s):
        C = Wing(line((1.79, 7.42), (3.14, 9.17)), None, None, line((1.79, 8.96), (3.14, 9.67)), line((1.79, 2.52), (3.14, 2.49)), line((1.79, .055), (3.14, .020)), 'canard')
        for q, S in SIDES:
            g = Bone('move_fb_canard_'+S, '', (q*1.79*20, 2.52*20, 8.45*20)); zs = lambda x: [C.lead(x), C.lead(x)+(C.trail(x)-C.lead(x))*.15, C.lead(x)+(C.trail(x)-C.lead(x))*.5, C.trail(x)]
            C._slab('canard', g, (1.80, 2.6, 3.14), zs, 'canard', side=q); C._slab('spigot', g, (1.66, 1.81), lambda x: [8.25, 8.45, 8.65], 'slot', side=q)

    # ------------------------------------------------------------ fins on their booms, ventral fins, stabilators
    def tail(s, ventral=True, rudder=(3.10, 5.04)):
        LE, TE = line((2.60, 13.80), (2.90, 14.10), (6.20, 16.90)), line((2.60, 17.52), (5.95, 17.70), (6.20, 16.98)); HI = line((3.04, 16.47), (5.04, 17.16)); X = 1.97; r0, r1 = rudder
        tk = lambda y: .085-(y-2.6)*.014; fmap = lambda y, z, h: (X*20+h, y*20, z*20)
        for q, S in SIDES:
            b = Bone('pilot_fin_'+S)
            def fin(ys, end, name='fin'): return mirrored(Mesh(name, b, 'fin', 1).slab([(y, [LE(y), LE(y)+min(.35, (end(y)-LE(y))*.25), LE(y)+(end(y)-LE(y))*.5, end(y)], [.012, tk(y)*.7, tk(y), tk(y)*.62 if end is HI else .014]) for y in ys], lambda y, z, h: fmap(y, z, h*20)), b, q)
            fin((2.60, 2.90, r0), TE); fin((r0, r1), HI); fin((r1, 5.62), TE); fin((5.62, 5.95, 6.20), TE, 'fin_tip'); m_ = (r0+r1)/2
            r = Bone('move_fb_rudder_'+S, b, (q*X*20, m_*20, HI(m_)*20)); BE = lambda y: TE(y)+.07
            mirrored(Mesh('rudder', r, 'fin', 1).slab([(y, [HI(y), (HI(y)+BE(y))/2, BE(y)], [tk(y)*.62, tk(y)*.4, .012]) for y in (r0+.01, r1-.01)], lambda y, z, h: fmap(y, z, h*20)), r, q)
            mirrored(Mesh('rudder_lip', r, 'slot', 1).slab([(y, [HI(y)-.12, HI(y)+.01], [tk(y)*.25, tk(y)*.5]) for y in (r0+.03, r1-.03)], lambda y, z, h: fmap(y, z, h*20)), r, q)
            side_tube('boom', b, [(13.45, rect(1.76, 2.06, 2.40, 2.58)), (13.92, rect(1.75, 2.13, 2.18, 2.64)), (14.5, rect(1.74, 2.13, 1.90, 2.66)), (17.2, rect(1.83, 2.13, 1.88, 2.64)), (18.6, rect(1.90, 2.12, 1.94, 2.40)), (19.15, rect(1.98, 2.07, 2.08, 2.22))], q, cap0='skin', cap1='skin')
            for y in (5.22, 5.42): side_tube('aerial', b, [(17.5, rect(1.93, 2.01, y-.04, y+.04)), (17.95, rect(1.95, 1.99, y-.02, y+.02))], q, 'white', cap0='white', cap1='dark')
            if ventral:
                VL, VT = line((.95, 15.85), (1.92, 15.18)), line((.95, 17.0), (1.92, 17.06)); mirrored(Mesh('ventral', b, 'fin', 1).slab([(y, [VL(y), VL(y)+.3, (VL(y)+VT(y))/2, VT(y)], [.012, .035, .045, .014]) for y in (.95, 1.92)], lambda y, z, h: fmap(y, z, h*20)), b, q)
            g = Bone('move_fb_tail_'+S, '', (q*43.4, 39.2, 340)); T = Wing(line((2.17, 15.77), (4.70, 18.25)), None, None, line((2.17, 18.86), (4.15, 19.10), (4.70, 18.62)), line((2.17, 1.97), (4.70, 1.93)), line((2.17, .065), (4.70, .025)), 'tail')
            zs = lambda x: [T.lead(x), T.lead(x)+(T.trail(x)-T.lead(x))*.14, T.lead(x)+(T.trail(x)-T.lead(x))*.5, T.trail(x)]; T._slab('stabilator', g, (2.145, 4.15, 4.70), zs, 'tail', side=q); T._slab('spigot', g, (2.10, 2.19), lambda x: [16.7, 17.0, 17.3], 'slot', side=q)

    def sting(s, st, tip='white'): tube('sting', s.root, [(z, [(0.0+x*20/20, y) for x, y in ring]) for z, ring in st], cap0='skin', cap1=tip)

    def dorsal_brake(s, s0, s1, top):
        """top(s): (half and height of the ridge, half and height of the shoulder)."""
        z0, z1 = s0, s1; g = Bone('move_fb_brake_upper', '', (0, (top(z0)[1]+.02)*20, z0*20)); ring = lambda z, e: (lambda a, b, c, d: [(-c, d+e), (-a, b+e), (a, b+e), (c, d+e)])(*top(z)); p = lambda z, e: [(x*20, y*20, z*20) for x, y in ring(z, e)]
        m = Mesh('brake', g, 'skin'); A, B, C_, D = p(z0, .05), p(z1, .05), p(z0, .014), p(z1, .014)
        for i in range(3): m.f(A[i+1], A[i], B[i], B[i+1]); m.f(C_[i], C_[i+1], D[i+1], D[i], mat='cover')
        for a, b in ((A, C_), (D, B)):
            for i in range(3): m.f(a[i], a[i+1], b[i+1], b[i], mat='cover')
        m.f(A[0], C_[0], D[0], B[0], mat='cover'); m.f(C_[3], A[3], B[3], D[3], mat='cover'); r = Bone('move_fb_recess'); m = Mesh('recess', r, 'bay'); E, F = p(z0+.06, .009), p(z1-.06, .009)
        for i in range(3): m.f(E[i+1], E[i], F[i], F[i+1])
        box('ram', g, (-1.2, top(z0)[1]*20-16, z0*20+20), (1.2, top(z0)[1]*20-4, z0*20+23), 'strut')

    # ------------------------------------------------------------ gear
    def fairing(s, st=(9.95, 10.55, 13.45, 13.95)):
        """Bay blisters between the intakes and the wing."""
        for q, S in SIDES:
            f = Bone('pilot_fairing_'+S); m = tube('blister', f, [(st[0], rect(1.52, 1.72 if st[0] < 9.9 else 2.10, 2.30, 2.50)), (st[1], rect(1.58, 2.62, 1.74, 2.50)), (st[2], rect(1.58, 2.62, 1.74, 2.50)), (st[3], rect(1.58, 2.10, 2.12, 2.46))], side=1, cap0='skin', cap1='skin')
            m.F = [k for k in m.F if not (all(abs(p[1]-34.8) < .01 for p in k[0]) or all(abs(p[1]-50) < .01 and st[1]*20-.1 < p[2] < st[2]*20+.1 and st[1] > 10.4 for p in k[0]))]; mirrored(m, f, q)
            lo, hi = sorted((q*31.6, q*52.4)); y = 34.8; s.main_belly = getattr(s, 'main_belly', {}); s.main_belly[q] = [(lo, y, st[1]*20), (hi, y, st[1]*20), (hi, y, st[2]*20), (lo, y, st[2]*20)]
            Mesh('belly', s.root, 'skin', q).cut(s.main_belly[q], [s.well(q*s.MAIN[0], *s.MAIN[1:])])

    def main_gear(s, roof=2.42):
        """The leg swings forward while it turns, so the wheel ends flat below it."""
        kit, bar = s.kit, s.bar
        for leg in (-1, 1): kit.bay(leg, s.main_belly[leg], (s.MAIN[0], *s.MAIN[1:]), roof, single=leg)
        for q in (1, -1):
            h, e = (q*2.11, 2.30, 3.30), (q*1.965, .44, 3.30); a = (q*2.215, .44, 3.30); g, st, bo = kit.leg_bones(q, h, a); w = Bone(f'move_fb_wheel_{q}', bo, bo.pivot); t = lambda f, dx=0, dz=0: tuple(V(*h)+(V(*e)-V(*h))*f+V(q*dx, 0, dz))
            bar(st, t(-.02), t(.52), .14, .15); bar(st, t(.52), t(1.0), .10, .11, 'strut'); bar(st, t(.47), t(.55), .17, .18, 'metal'); bar(st, t(.90), t(1.05), .13, .14, 'gear')
            bar(st, t(.60, 0, .07), t(.74, 0, .15), .05, .035, 'metal'); bar(st, t(.74, 0, .15), t(.90, 0, .06), .05, .035, 'metal'); bar(st, t(.02, 0, -.07), t(.44, 0, -.09), .05, .05, 'strut')
            bar(bo, tuple(V(*e)-V(q*.05, 0, 0)), tuple(V(*a)-V(q*.10, 0, 0)), .09, .09, 'strut'); kit.wheel(w, a[0]-.165, a[0]+.165, a[1], a[2], .475)

    def nose_gear(s, z, y, bay, roof, guard=True, r=.34, half=.13, single=-1, aft=False):
        """Leg with twin wheels, scissors and landing lights. aft: folds backwards, so the drag link leans forward."""
        kit, bar = s.kit, s.bar; kit.bay(0, s.nose_belly, bay, roof, single=single); R, r = r, r*.924; h, x = (0, y, z), (0, r, z); g, st, bo = kit.leg_bones(0, h, x); w = Bone('move_fb_wheel_0', bo, bo.pivot); L = Bone('move_fb_lenses', st)
        bar(st, (0, y+.02, z), (0, 1.02, z), .14, .15); bar(st, (0, 1.02, z), (0, r, z), .09, .10, 'strut'); bar(st, (0, 1.10, z), (0, .96, z), .18, .19, 'metal'); d = -1 if aft else 1; bar(st, (0, y-.12, z+d*(.10 if aft else .17)), (0, 1.16, z+d*.075), .06, .05, 'strut')
        bar(st, (0, .90, z+.06), (0, .74, z+.17), .06, .035, 'metal'); bar(st, (0, .74, z+.17), (0, .54, z+.06), .06, .035, 'metal')
        for q in (1, -1): box('lamp', st, s.P(q*.075, 1.16, z-.15), s.P(q*.20, 1.28, z-.05), 'metal', q, skip='N'); box('lens', L, s.P(q*.085, 1.17, z-.154), s.P(q*.19, 1.27, z-.148), 'lamp', q, skip='SEWUD')
        bar(bo, (-.05, r, z), (.05, r, z), .12, .12, 'strut')
        for q in (1, -1): kit.wheel(w, q*.045, q*(.045+half*1.6), r, z, R)
        if guard:
            Y = [(r+.38, z+.09), (r+.24, z+.31), (r, z+.365), (r-.17, z+.32)]; H = .045+half*1.6+.012
            for (y0, z0), (y1, z1) in zip(Y, Y[1:]): Mesh('guard', bo, 'gear').f(s.P(-H, y0, z0), s.P(H, y0, z0), s.P(H, y1, z1), s.P(-H, y1, z1)).f(s.P(-H, y1, z1+.012), s.P(H, y1, z1+.012), s.P(H, y0, z0+.012), s.P(-H, y0, z0+.012))

    def pylons(s, stations, rails, fold=0):
        for i, ((x, y, z), r) in enumerate(zip(stations, rails)):
            for q, S in SIDES: s.kit.pylon(Bone(f'move_fb_pylon_{i}_{S}', ('move_fb_fold_' if fold and x > fold else 'move_fb_flex_')+S, (q*x, y, z), blocks=True), q, x, y, z, *r)

    def pitot(s, y, r=1.0, z=0): Mesh('pitot', s.mast, 'metal').loft([octo(0, y*20, k, z*20+q, 4) for k, q in ((.3, -15), (.55, -7), (r, 1))], cap0='dark')


# Leading edges of the common surfaces, pixels
LEAD = dict(wing=lambda X, y: 202.6+(X-41.6)*.875, tail=lambda X, y: 315.4+(X-43.4)*.980, canard=lambda X, y: 148.4+(X-35.8)*1.296, fin=lambda X, y: np.where(y > 58, 282+(y-58)*.8485, np.where(y > 52, 276+(y-52), 295+(38.4-y)*.69)))
METAL = (C(118, 114, 112), C(100, 95, 93))
def bare_metal(img, x, y, z, top=46):
    """Unpainted engine bays behind the wheel bays."""
    X = np.abs(x); m = (z > 300+np.floor(np.abs(X-24.4)/4)*4) & (y < top) & (X < 36.2) & (X > 11); k = np.floor(z)
    img[m, :3] = METAL[0]; img[m & (np.floor(z/14) % 2 == 0), :3] = METAL[1]; img[m & (k % 14 == 0), :3] = METAL[1]*.72; return m
NACELLE = ((331, METAL[0]), (345, C(86, 81, 80))); PETAL = ((350, C(66, 64, 68)), (356, C(56, 55, 61)), (364, C(74, 69, 70)), (374, C(92, 84, 79)))
