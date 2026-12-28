"""Find painted faces that fight for the same plane, and parts of the hull that pass through each other.

python tools/aircraft/check_mesh.py su_24m
Prints pairs of bones with coplanar overlapping faces. Faces that meet back to back are closed joints, not a fight.
"""
import sys
import numpy as np
from meshkit import read_mesh, ASSETS


def clip(poly, a, b, inside):
    out = []
    for p, q in zip(poly, np.roll(poly, -1, 0)):
        d = lambda t: (b[0]-a[0])*(t[1]-a[1])-(b[1]-a[1])*(t[0]-a[0])
        x, y = d(p)*inside, d(q)*inside
        if x >= 0: out.append(p)
        if x*y < 0: out.append(p+(q-p)*x/(x-y))
    return np.array(out)


def area(p): return 0 if len(p) < 3 else .5*abs(np.dot(p[:, 0], np.roll(p[:, 1], -1))-np.dot(p[:, 1], np.roll(p[:, 0], -1)))


def signed(p): return np.sign(np.dot(p[:, 0], np.roll(p[:, 1], -1))-np.dot(p[:, 1], np.roll(p[:, 0], -1)))


SKIP = ('scar', 'breakcap', 'drag_chute', 'boarding', 'move_fb_door_', 'move_fb_brake_lower', 'spoiler')


def fighting(model, gap=.003, least=.004):
    F = []
    for name, (_, _, mat, v) in read_mesh((ASSETS/f'aircraft/{model}.mesh').read_bytes()).items():
        if any(k in name for k in SKIP) or mat == 1: continue
        for q in v.reshape(-1, 4, 9):
            p = q[:3 if np.allclose(q[2, :3], q[3, :3]) else 4, :3]; n = np.cross(p[1]-p[0], p[2]-p[0]); s = np.linalg.norm(n)
            if s < 1e-5: continue
            F.append((name, n/s, p))
    lo = np.array([p.min(0) for _, _, p in F]); hi = np.array([p.max(0) for _, _, p in F]); N = np.array([n for _, n, _ in F]); found = {}
    for i, (a, n, p) in enumerate(F):
        near = np.where((lo[i+1:] <= hi[i]+gap).all(1) & (hi[i+1:] >= lo[i]-gap).all(1) & (N[i+1:]@n > .9995))[0]+i+1
        for j in near:
            b, _, q = F[j]
            if abs((q-p[0])@n).max() > gap: continue
            k = np.argmax(abs(n)); ax = [t for t in range(3) if t != k]; r, c = p[:, ax], q[:, ax]; w = signed(c)
            for e in range(len(c)):
                if len(r) < 3: break
                r = clip(r, c[e], c[(e+1) % len(c)], w)
            if area(r) > least: found.setdefault((a, b), []).append((round(float(area(r)), 3), np.round(p.mean(0), 2).tolist()))
    return found


if __name__ == '__main__':
    for m in sys.argv[1:]:
        r = fighting(m)
        for k, v in sorted(r.items(), key=lambda t: -sum(x[0] for x in t[1])): print(m, *k, len(v), v[0])
        print(m, 'pairs', len(r))
