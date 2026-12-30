"""Hang the boarding ladders on the left side, where pilots get in: python3 tools/aircraft/ladders.py

The ladder of the older airframes is taken from a fixed revision, mirrored, set beside the seat and bent to the side of the hull.
Writes move_boarding_* into the meshes and the places of the rungs into resources/flightblocks/ladders.json.
"""
import gzip, io, json, struct, subprocess
from pathlib import Path
import numpy as np
MOD = Path(__file__).resolve().parents[2]; AIR = 'resources/assets/flightblocks/aircraft'; REV = 'e6fbc51'; LEAN = .14
# height of the upper end, distance along the hull, end of the hooks, how many of the old ladder it has. mirror: a second one on the right side
LADDERS = dict(mig_29=[(2.72, -4.24, -.44)], su_24m=[(3.12, -6.16, -.78), 'mirror'], su_30=[(3.44, -4.97, -.50), (2.74, -3.40, -.98)], su_33=[(3.31, -4.98, -.50)], rafale_c=[(2.46, -3.75, -.68)], f16c=[(2.46, -3.72, -.50)], f22=[(2.74, -5.65, -.54)])


def read(data):
    d = io.BytesIO(gzip.decompress(data)); u = lambda f: struct.unpack(f, d.read(struct.calcsize(f))); name = lambda: d.read(u('>H')[0]).decode(); out = {}
    for _ in range(u('>i')[0]): n, p = name(), name(); *pv, m, c = u('>3fii'); out[n] = [p, np.array(pv), m, np.frombuffer(d.read(36*c), '>f4').reshape(-1, 9).copy()]
    return out


def write(path, parts):
    o = [struct.pack('>i', len(parts))]; name = lambda s: struct.pack('>H', len(s.encode()))+s.encode()
    for n, (p, pv, m, v) in parts.items(): o += [name(n), name(p), struct.pack('>3fii', *pv, m, len(v)), v.astype('>f4').tobytes()]
    path.write_bytes(gzip.compress(b''.join(o), 9, mtime=0))


def hull(parts, z, top):
    """Outermost point of the left side at every height, over the width of the ladder."""
    T = []
    for n, (p, _, _, v) in parts.items():
        r = n
        while parts[r][0]: r = parts[r][0]
        if len(v) and not (n.startswith(('move_', 'inner', 'canopy')) or r.startswith('move_')): Q = v[:, :3].astype(float).reshape(-1, 4, 3); T += [Q[:, [0, 1, 2]], Q[:, [0, 2, 3]]]
    T = np.concatenate(T); T = T[(T[:, :, 2].max(1) > z-.3) & (T[:, :, 2].min(1) < z+.3)]; g = np.linspace(0, 1, 13); a, b = [q.ravel() for q in np.meshgrid(g, g)]; k = a+b <= 1; W = np.stack([1-a-b, a, b], 1)[k]
    P = np.einsum('kj,njc->nkc', W, T).reshape(-1, 3); P = P[(np.abs(P[:, 2]-z) < .29) & (P[:, 1] < top)]; return P[:, :2]


def build(old, parts, top, z, end):
    _, pv, m, v = old; v = v.astype(float).copy(); X, Y, Z = v[:, 0].copy(), v[:, 1].copy(), v[:, 2].copy(); a = np.sort(np.unique(np.round(X[Y < Y.min()+.08], 3))); foot = (a[0]+a[-1])/2; h = pv[1]; line = lambda y: foot+(pv[0]-foot)*(y/h)
    P = hull(parts, z, top); x = min(-.62, float((P[:, 0]-.085+LEAN*(top-P[:, 1])).min())); y = (Y-Y.min())*(top-.02)/(h-Y.min())+.02; new = x-LEAN*(top-y); d = X-line(Y); hook = d < -.075; reach = d.min()
    v[:, 1] = y; v[:, 0] = np.where(hook, new+.075+(d+.075)/(reach+.075)*(end-(new+.075)), new-d); v[:, 2] = Z-pv[2]+z; v[:, 5] *= -1; v = v.reshape(-1, 4, 9)[:, ::-1].reshape(-1, 9)
    Q = v[:, :3].reshape(-1, 4, 3); flat = sorted({round(float(q[:, 1].mean()), 3) for q in Q if np.ptp(q[:, 1]) < .004 and np.ptp(q[:, 2]) > .38 and np.ptp(q[:, 0]) < .3}); R = []
    for q in flat:
        if R and q-R[-1] < .1: R[-1] = q
        else: R.append(q)
    return ['', np.array([x, top, z]), m, v], dict(x=round(x, 4), top=top, z=z, lean=LEAN, hook=end, rungs=R)


def main():
    data = {}
    for name, L in LADDERS.items():
        path = MOD/AIR/f'{name}.mesh'; parts = read(path.read_bytes()); old = read(subprocess.check_output(['git', 'show', f'{REV}:NeoForge/Standalone/{AIR}/{name}.mesh'], cwd=MOD)); data[name] = []
        for i, q in enumerate(L):
            if q == 'mirror':
                p, pv, m, v = parts['move_boarding_0']; v = v.copy(); v[:, 0] *= -1; v[:, 5] *= -1; parts[f'move_boarding_{i}'] = [p, pv*[-1, 1, 1], m, v.reshape(-1, 4, 9)[:, ::-1].reshape(-1, 9)]; d = data[name][0]; data[name].append(dict(d, x=-d['x'], lean=-d['lean'], hook=-d['hook']))
            else: parts[f'move_boarding_{i}'], d = build(old['move_boarding_0'], parts, *q); data[name].append(d)
        write(path, parts); print(name, json.dumps(data[name]))
    (MOD/'resources/flightblocks/ladders.json').write_text(json.dumps(data, separators=(',', ':'))+'\n')


if __name__ == '__main__': main()
