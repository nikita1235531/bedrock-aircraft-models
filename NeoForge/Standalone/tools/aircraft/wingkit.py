"""Wings with real hinge lines. Everything is given in metres: x from the axis, z from the nose, y above the ground."""
import math
import numpy as np
from meshkit import Bone, Mesh, V

PROFILE = ([0, .03, .14, .40, .74, 1], [.10, .34, .70, 1, .66, .08])


class Wing:
    """lead, slat, rear, trail: chord lines as functions of x. y: mean line, half: greatest half thickness."""
    def __init__(s, lead, slat, rear, trail, y, half, mat='wing'):
        s.lead, s.slat, s.rear, s.trail, s.y, s.half, s.mat = lead, slat, rear, trail, y, half, mat

    def h(s, x, z):
        a, b = s.lead(x), s.trail(x); return s.half(x)*float(np.interp((z-a)/(b-a), *PROFILE))

    def at(s, x, z, dy=0): return x*20, (s.y(x)+dy)*20, z*20

    def _slab(s, name, bone, xs, zs, mat, k=1., side=1):
        """zs(x): chord stations. Built on the right, mirrored for side -1."""
        m = Mesh(name, bone, mat, 1); m.slab([(x, zs(x), [s.h(x, z)*k if not hasattr(k, '__len__') else s.h(x, z)*q for z, q in zip(zs(x), k if hasattr(k, '__len__') else [0]*9)]) for x in xs], lambda x, z, h: s.at(x, z, h))
        if side < 0: bone.ch.remove(m); m = m.mirror(bone)
        return m

    def box(s, bone, xs, side, lead=False, trail=False, mat=None):
        """Fixed panel between the slat and flap hinges, optionally out to the edges."""
        def zs(x):
            a, b = s.slat(x), s.rear(x); r = [a, a+(b-a)*.38, a+(b-a)*.72, b]
            if lead: r = [s.lead(x), s.lead(x)+(a-s.lead(x))*.3]+r
            if trail: r = r+[s.trail(x)]
            return r
        return s._slab('panel', bone, xs, zs, mat or s.mat, side=side)

    def surface(s, name, parent, x0, x1, side, rear=True, pivot=None):
        """Flap, aileron or slat on its hinge line with a buried lip that closes the slot."""
        f = s.rear if rear else s.slat; a, b = V(*s.at(x0, f(x0))), V(*s.at(x1, f(x1))); g = Bone(name, parent, (a+b)/2*V(side, 1, 1) if pivot is None else pivot)
        zs = (lambda x: [f(x), f(x)+(s.trail(x)-f(x))*.5, s.trail(x)]) if rear else (lambda x: [s.lead(x), s.lead(x)+(f(x)-s.lead(x))*.3, f(x)])
        s._slab('surface', g, (x0, x1), zs, s.mat if rear else 'le', side=side); d = (lambda x: (s.trail(x)-f(x))*.22) if rear else (lambda x: (f(x)-s.lead(x))*.45)
        lip = (lambda x: [f(x)-d(x), f(x)+.01]) if rear else (lambda x: [f(x)-.01, f(x)+d(x)])
        s._slab('lip', g, (x0+.02, x1-.02), lip, 'slot', (.42, .80) if rear else (.80, .42), side); return g

    def scars(s, bones, places, S, side):
        for n, (b, (x, z)) in enumerate(zip(bones, places)):
            for level, r in ((1, .24), (2, .42)):
                k = Bone(f'move_fb_scar{n}_{level}_{S}', b)
                for t in (1, -1):
                    q = [s.at(x+i*r, z+j*r, t*(s.h(x+i*r, z+j*r)+.018)) for i, j in ((-1, -1), (-1, 1), (1, 1), (1, -1))]; m = Mesh('scar', k, f'scar{level}', 1); m.F.append(([V(*p) for p in (q if t > 0 else q[::-1])], m.mat))
                    if side < 0: k.ch.remove(m); m.mirror(k)

    def stump(s, x, parent, S, side, trail=True):
        """Open wing box behind a lost tip."""
        k = Bone('move_fb_breakcap_'+S, parent); m = Mesh('cap', k, 'torn', 1); a, b = s.lead(x), s.trail(x) if trail else s.rear(x); Z = [a+(b-a)*c for c in (0, .14, .4, .74, 1)]
        up = [s.at(x+.004, z, s.h(x, z)) for z in Z]; lo = [s.at(x+.004, z, -s.h(x, z)) for z in Z]
        for i in range(4): m.f(up[i], up[i+1], lo[i+1], lo[i])
        if side < 0: k.ch.remove(m); m.mirror(k)
        k = Bone('move_fb_breakcap_torn_'+S, parent); m = Mesh('shards', k, 'torn', 1)
        for c, l in ((.2, .22), (.45, .3), (.72, .16)):
            z = a+(b-a)*c; p, q, e = s.at(x, z), s.at(x, z+(b-a)*.07), s.at(x+l, z+(b-a)*.03, .01); m.f(p, q, e); m.f(e, q, p)
        if side < 0: k.ch.remove(m); m.mirror(k)


def line(*pts):
    """Piecewise linear function through (x, value) pairs, extended beyond the ends."""
    X, Y = [p[0] for p in pts], [p[1] for p in pts]
    def f(x):
        i = min(max(int(np.searchsorted(X, x))-1, 0), len(X)-2); return Y[i]+(Y[i+1]-Y[i])*(x-X[i])/(X[i+1]-X[i])
    return f
