"""Turn a block-style model from AI-Made into the mesh, skin and motion tables of the mod.

    python tools/aircraft/convert.py mig_29

The mesh keeps the bone names the game already moves. Every motion of the .bbmodel is sampled into
`<id>.rig`, so the client, the server collision and the tests all use the poses checked in Blockbench.
Damage marks, the ladder and the missile pylons come from the previous mesh of the same aircraft.
"""
import gzip, io, json, math, struct, subprocess, sys
from pathlib import Path
import numpy as np
from PIL import Image

MOD = Path(__file__).resolve().parents[2]; REPO = MOD.parents[1]; ASSETS = MOD/'resources/assets/flightblocks'
DONORS = '12f508d'                                                    # last commit with the previous meshes
STEPS = 24; GLASS, LIVE = 9, 2
from convert_data import AIRCRAFT, STATIONS


def mouth(bones, k):
    """The front of a launch tube comes off as a cover. Behind it is an open, dark tube."""
    Q = bones[f'tube_{k}'][3]; z = min(q[:, 2].min() for q in Q); front = [i for i, q in enumerate(Q) if np.ptp(q[:, 2]) < 1e-4 and abs(q[0, 2]-z) < 1e-4]; assert len(front) == 1, (k, front)
    cover = Q.pop(front[0]); bones[f'cover_{k}'] = [f'cap_{k}', np.zeros(3), 0, [cover]]; bones[f'bore_{k}'] = B = [f'cap_{k}', np.zeros(3), 0, []]
    lo, hi = cover[:, :2].min(0), cover[:, :2].max(0); u, v = cover[:, 3:5].min(0)+.5; rim, deep = .022, .55
    def face(P, n, dark):
        P = [np.array(p, float) for p in P]; P = P[::-1] if np.cross(P[1]-P[0], P[2]-P[0])@np.array(n) < 0 else P; B[3].append(np.array([[*p, u, v, *n, dark(p)] for p in P]))
    a, b = lo+rim, hi-rim; edge = lambda p: 0xd8d8d8; inside = lambda p: 0x4a4a4a if p[2] < z+.01 else 0x101010
    for x0, y0, x1, y1 in ((lo[0], lo[1], hi[0], a[1]), (lo[0], b[1], hi[0], hi[1]), (lo[0], a[1], a[0], b[1]), (b[0], a[1], hi[0], b[1])): face([(x0, y0, z), (x1, y0, z), (x1, y1, z), (x0, y1, z)], (0, 0, -1), edge)
    e = z+deep
    face([(a[0], a[1], z), (a[0], b[1], z), (a[0], b[1], e), (a[0], a[1], e)], (1, 0, 0), inside); face([(b[0], a[1], z), (b[0], b[1], z), (b[0], b[1], e), (b[0], a[1], e)], (-1, 0, 0), inside)
    face([(a[0], a[1], z), (b[0], a[1], z), (b[0], a[1], e), (a[0], a[1], e)], (0, 1, 0), inside); face([(a[0], b[1], z), (b[0], b[1], z), (b[0], b[1], e), (a[0], b[1], e)], (0, -1, 0), inside)
    face([(a[0], a[1], e), (b[0], a[1], e), (b[0], b[1], e), (a[0], b[1], e)], (0, 0, -1), lambda p: 0x0a0a0a)


def rotm(r):
    x, y, z = (math.radians(a) for a in r); c, s = math.cos, math.sin
    X = np.array([[1, 0, 0], [0, c(x), -s(x)], [0, s(x), c(x)]]); Y = np.array([[c(y), 0, s(y)], [0, 1, 0], [-s(y), 0, c(y)]]); Z = np.array([[c(z), -s(z), 0], [s(z), c(z), 0], [0, 0, 1]])
    return Z@Y@X


def quat(M):
    w = math.sqrt(max(0, 1+M[0, 0]+M[1, 1]+M[2, 2]))/2
    if w > 1e-3: return [(M[2, 1]-M[1, 2])/4/w, (M[0, 2]-M[2, 0])/4/w, (M[1, 0]-M[0, 1])/4/w, w]
    v, a = np.linalg.eigh((M+M.T)/2); q = a[:, 2]; return [*q, 0.]


def read_mesh(raw):
    d = gzip.decompress(raw); o = 4; n, = struct.unpack_from('>i', d); R = {}
    for _ in range(n):
        t = []
        for _ in range(2): l, = struct.unpack_from('>H', d, o); t.append(d[o+2:o+2+l].decode()); o += 2+l
        x, y, z, m, c = struct.unpack_from('>3fii', d, o); o += 20; v = np.frombuffer(d, '>f4', c*9, o).reshape(-1, 4, 9).astype(float); o += c*36
        R[t[0]] = [t[1], np.array([x, y, z]), m, v]
    return R


def donor(path): return subprocess.run(['git', '-C', str(REPO), 'show', f'{DONORS}:NeoForge/Standalone/resources/assets/flightblocks/{path}'], check=True, capture_output=True).stdout


def clip(P, axis, at, keep):
    """Cut a polygon of rows (xyz, uv) by the plane axis = at. keep is the side that stays."""
    out = []
    for a, b in zip(P, np.roll(P, -1, 0)):
        da, db = keep*(a[axis]-at), keep*(b[axis]-at)
        if da >= -1e-7: out.append(a)
        if da*db < -1e-14: t = da/(da-db); out.append(a+(b-a)*t)
    return np.array(out) if len(out) > 2 else None


def tread(src, bones, spec):
    """One link of the track and its places around the wheels. The game slides the links from place to place."""
    sys.path.insert(0, str(src/'tools')); import hull, parts                                      # sizes of the running gear live with the model
    T = parts.Track(hull.TXC, front=hull.IDLER, rear=hull.SPROCKET, road=hull.ROAD, width=hull.TW, link=5); spots = [(p[1]/16, -p[0]/16, p[2]) for p in T.spots]; Q = bones.pop('belt_r')[3]; bones.pop('belt_l'); mid = min(range(len(spots)), key=lambda i: (round(spots[i][0], 3), abs(spots[i][1])))
    y, z, a = spots[mid]; near = [q for q in Q if abs(q[:, 2].mean()-z) < T.pitch/32-.004 and abs(q[:, 1].mean()-y) < .12]; bones['link'] = ['', np.zeros(3), 0, []]; c, s = math.cos(-a), math.sin(-a)
    for q in near:
        q = np.array(q, float); q[:, 0] -= T.x/16; q[:, 1] -= y; q[:, 2] -= z
        for k in (1, 6): q[:, k], q[:, k+1] = q[:, k]*c-q[:, k+1]*s, q[:, k]*s+q[:, k+1]*c
        bones['link'][3].append(q)
    skin = np.asarray(Image.open(src/f"{spec['model']}.png").convert('RGBA'))[..., 3]
    for q in bones['link'][3]:                                                                    # close the notch in the edge of a link, else daylight shows between the links
        if abs(q[0, 5]) < .9: continue
        u, v = q[:, 3]*skin.shape[1], q[:, 4]*skin.shape[0]; row, a, b = int(v.min()+.5), int(round(u.min())), int(round(u.max()))
        solid = [i for i in range(a, b) if skin[row, i]]; q[:, 3] = np.where(u < (a+b)/2, solid[0], solid[-1]+1)/skin.shape[1]
    assert 4 <= len(near) <= 14, len(near); return dict(x=round(T.x/16, 4), pitch=round(T.pitch/16, 5), links=[[round(float(v), 4) for v in p] for p in spots])


def gauges(bones, sheet, spec, axis):
    """Needles and warning lamps of the driver's panel. The painted ones are wiped off the skin and come back as small parts the game can move."""
    c = spec['cluster']; H, W = sheet.shape[:2]; Q = [np.asarray(q) for q in bones[c['mesh']][3]]
    q = max((q for q in Q if q[0, 7] > .9 and np.linalg.norm(q[:, :3].mean(0)*16-c['at']) < 1.2), key=lambda q: np.ptp(q[:, 0])*np.ptp(q[:, 1])); n = q[0, 5:8]
    uv = np.round(q[:, 3:5]*(W, H)); u0, v0 = uv.min(0).astype(int); w, h = np.ptp(uv, 0).astype(int); A = np.linalg.lstsq(np.c_[uv-(u0, v0), np.ones(4)], q[:, :3], rcond=None)[0]; right, down, at = A
    assert right[0] > 0 and down[1] < 0 and abs(np.linalg.norm(right)-np.linalg.norm(down)) < .1*np.linalg.norm(right), (right, down)
    art = sheet[v0:v0+h, u0:u0+w]; INK, RIM, DARK, RED, WHITE = (16, 18, 20), (111, 120, 123), (43, 47, 50), (184, 48, 42), (223, 227, 224); y, x = np.argwhere((art[..., :3] == WHITE).all(-1))[0]; white = ((u0+x+.5)/W, (v0+y+.5)/H)
    def part(name, P, colour, pivot): bones[name] = ['', pivot, 0, []]; [bones[name][3].append(np.array([[*p, *white, *n, colour] for p in p4])) for p4 in P]
    for k, (fx, y, r) in enumerate(c['dials']):
        x = w*fx if fx < 1 else fx if fx < 100 else w-(fx-100)
        for j in range(h):
            for i in range(w):
                dx, dy = i+.5-x, j+.5-y; d = math.hypot(dx, dy)
                if r > 4:
                    if d < r-1 and (art[j, i, :3] == (217, 128, 31)).all(): art[j, i, :3] = INK
                elif d <= r: art[j, i, :3] = INK if d < 2.2 else RIM if dx+dy < 0 else DARK
        if r < 4: art[int(y+1.6), int(x+1.6), :3] = RED
        o = at+right*x+down*y+n*(.0035+.0005*(k % 2)); a = math.tau*.375; along = right*math.cos(a)+down*math.sin(a); side = np.cross(n, along); tip, back, half = (r-2.0, 1.2, .5) if r > 4 else (1.9, .3, .32)
        part(f'needle_{k}', [[o-along*back+side*half, o-along*back-side*half, o+along*tip-side*half, o+along*tip+side*half]], 0xf08a24, o); axis[f'needle_{k}'] = [round(float(v), 4) for v in n]
        if r > 4: p = o+n*.001; bones[f'needle_{k}'][3].append(np.array([[*(p+right*a_+down*b_), *white, *n, 0x9aa2a4] for a_, b_ in ((-.9, .9), (.9, .9), (.9, -.9), (-.9, -.9))]))
    a, b = c['row']; g = art[a:b, 2:w-2, :3]; lit = np.ptp(g.astype(int), axis=-1) > 60; lit |= (g == INK).all(-1); lit[:, c.get('keep', w):] = False; g[lit] = (74, 82, 86)      # wipe the painted row of lamps
    for k, (x, y, colour) in enumerate(c['lamps']):
        art[y:y+2, x:x+2, :3] = [int((colour >> s_ & 255)*.26) for s_ in (16, 8, 0)]; o = at+n*.004; part(f'lamp_{k}', [[o+right*(x+a_)+down*(y+b_) for a_, b_ in ((0, 2), (2, 2), (2, 0), (0, 0))]], colour, np.zeros(3))
    for q4 in (bones[k][3] for k in bones if k.startswith(('needle_', 'lamp_'))):
        for i, q in enumerate(q4): q4[i] = q if np.cross(q[1, :3]-q[0, :3], q[2, :3]-q[0, :3])@n > 0 else q[::-1]


def convert(ident):
    spec = (AIRCRAFT|STATIONS)[ident]; src = REPO/'AI-Made'/spec['model']; d = json.loads((src/f"{spec['model']}.bbmodel").read_text())
    skin = np.array(Image.open(src/f"{spec['model']}.png").convert('RGBA')); H, W = skin.shape[:2]; scale = W/d['resolution']['width']
    E = {e['uuid']: e for e in d['elements']}; G = {g['uuid']: g for g in d['groups']}; bones = {}; origin = {}; used = set(); shift = np.array([0, 0, spec.get('shift', 0)])
    def bone(name, parent='', pivot=(0, 0, 0), material=0):
        if name in bones and name in spec.get('shared', ()): return
        assert name not in bones, name; bones[name] = [parent, np.array(pivot, float), material, []]
    def quad(P, n): P = [*P, P[-1]] if len(P) == 3 else P; return np.array([[*q, *n, 0xffffff] for q in P])
    def faces(e):
        o = np.array(e.get('origin') or (0, 0, 0), float); turn = rotm(e.get('rotation') or (0, 0, 0)); V = {k: (turn@np.array(v, float)+o)/16+shift for k, v in e['vertices'].items()}
        for f in e['faces'].values():
            P = np.array([[*V[k], f['uv'][k][0]*scale, f['uv'][k][1]*scale] for k in f['vertices']]); n = np.zeros(3)
            for a, b in zip(P[1:], P[2:]): n += np.cross(a[:3]-P[0, :3], b[:3]-P[0, :3])
            if np.linalg.norm(n) < 1e-9: continue
            a, b = np.floor(P[:, 3:].min(0)+.01).astype(int), np.ceil(P[:, 3:].max(0)-.01).astype(int); A = skin[a[1]:max(b[1], a[1]+1), a[0]:max(b[0], a[0]+1), 3]; C = skin[a[1]:max(b[1], a[1]+1), a[0]:max(b[0], a[0]+1), :3]; glint = e['name'].split('_')[0] in ('windscreen', 'canopy', 'glazing', 'rear') and C.min(-1).mean() > 185; yield P, n/np.linalg.norm(n), bool(((A > 8) & (A < 250)).any()) or bool(glint)
    def split(P, n):
        for i in range(1, len(P)-1, 2): yield quad([P[0], P[i], P[i+1], P[min(i+2, len(P)-1)]] if i+2 < len(P) else [P[0], P[i], P[i+1]], n)
    def put(name, e, parent, cut=None, hub=(0, 0, 0)):
        """One mesh of the model. Tinted panes and the glints on them go to a twin that is drawn from the front only, a wing is cut where it can break off."""
        for P, n, pane in faces(e):
            for part, keep in ((name, None),) if cut is None else ((name, -1), (cut[1], 1)):
                Q = P if keep is None else clip(P, 0, cut[0], keep*np.sign(cut[0]))
                if Q is None: continue
                t = part+'_pane' if pane else part
                if t not in bones: q = parent if part == name else cut[2]; bone(t, q, hub if t.startswith('move_fb_wheel_') else (0, 0, 0), GLASS if pane else 0)
                bones[t][3] += list(split(Q, n))
    def walk(L, parent, inside=False, hub=(0, 0, 0)):
        for x in L:
            if isinstance(x, str):
                e = E[x]; n = e['name']; used.add(n); w = spec['meshes'].get(n, 'inner_'+n if inside else n)
                if w is None or 'vertices' not in e: continue
                if w == '@': w = parent+'_skin'
                if n in spec['screens']:
                    u0, v0, u1, v1 = spec['screens'][n]; P, n_, _ = next(faces(e)); lo, hi = P[:, :3].min(0), P[:, :3].max(0); t = 'live_'+n; bone(t, parent, material=LIVE)
                    Q = np.array([[*q[:3], (u0+(u1-u0)*(q[0]-lo[0])/(hi[0]-lo[0]))/512, (v0+(v1-v0)*(hi[1]-q[1])/(hi[1]-lo[1]))/512] for q in P]); bones[t][3] += list(split(Q, n_)); continue
                put(w, e, parent, spec['cuts'].get(n), hub); continue
            g = G[x['uuid']]; n = g['name']; o = np.array(g['origin'], float)/16+shift; t = spec['bones'].get(n)
            if t: bone(t, parent, o); origin[g['uuid']] = t
            walk(x['children'], t or parent, inside or n == 'interior', o)
    # bones that only carry others come first
    for n, p, o in spec['extra']: bone(n, p, o)
    walk(d['outliner'], ''); missing = {*spec['cuts'], *spec['screens']}-used; assert not missing, missing
    for k in range(spec.get('mouths', 0)): mouth(bones, k)
    # ---- parts of the previous mesh: their pixels move into a strip under the new skin
    old = read_mesh(donor(f'aircraft/{ident}.mesh')) if spec['donors'] else {}; oldskin = np.array(Image.open(io.BytesIO(donor(f'textures/bedrock/vehicle/{ident}.png')) if spec['donors'] else src/f"{spec['model']}.png").convert('RGBA')); oh, ow = oldskin.shape[:2]; tiles = {}
    for n, tint in spec['donors'].items():
        for k in [k for k in old if k == n or (n.endswith('*') and k.startswith(n[:-1]))]:
            p, o, m, v = old[k]; assert m in (0, 3), (k, m); b = spec['donor_parents'].get(p, p); bone(k, b, o)
            for q in v:
                uv = q[:, 3:5]*(ow, oh); a, c = np.floor(uv.min(0)+.01).astype(int), np.ceil(uv.max(0)-.01).astype(int); c = np.maximum(c, a+1); key = (*a, *c, tint); tiles.setdefault(key, None); r = q.copy(); r[:, 3:5] = uv-a; r[:, 8] = q[:, 8]; g = np.cross(q[1, :3]-q[0, :3], q[2, :3]-q[0, :3]); g = g if np.linalg.norm(g) > 1e-9 else np.cross(q[2, :3]-q[0, :3], q[3, :3]-q[0, :3])
                bones[k][3].append((key, r[::-1] if g@q[0, 5:8] < 0 else r))
    x = y = h = 0; strip = []
    for key in sorted(tiles, key=lambda k: -(k[3]-k[1])):
        w_, h_ = key[2]-key[0], key[3]-key[1]
        if x+w_ > W: x, y, h = 0, y+h, 0
        tiles[key] = (x, H+y); strip.append(key); x += w_; h = max(h, h_)
    total = H+(math.ceil((y+h)/64)*64 if strip else 0); sheet = np.zeros((total, W, 4), np.uint8); sheet[:H] = skin
    for key in strip:
        a, b, c, e, tint = key; u, w = tiles[key]; q = oldskin[b:e, a:c].copy()
        if tint: q[..., :3] = np.clip(q[..., :3].astype(float).mean(-1, keepdims=True)/tint[0]*np.array(tint[1:]), 0, 255)
        sheet[w:w+q.shape[0], u:u+q.shape[1]] = q
    for b in bones.values():
        for i, q in enumerate(b[3]):
            if isinstance(q, tuple): key, q = q; q[:, 3:5] += tiles[key]
            if b[2] != LIVE: q[:, 3:5] /= (W, total)
            b[3][i] = q
    for n, p in spec['parents'].items():
        if n in bones: assert p in bones or not p, p; bones[n][0] = p
    for n, p in spec.get('pivots', {}).items(): bones[n][1] = np.array(p, float)
    for n, (low, up) in spec.get('raise', {}).items():                                            # a longer rod, so it still reaches its case when extended
        for q in bones[n][3]: q = q[1] if isinstance(q, tuple) else q; q[np.abs(q[:, 1]-low) < .01, 1] = up
    belt = tread(src, bones, spec) if spec.get('belt') else None
    axis = {}
    if spec.get('cluster'): gauges(bones, sheet, spec, axis)
    # ---- order parents before children, then write
    done, order = set(), []
    def visit(n):
        if n in done: return
        if bones[n][0]: visit(bones[n][0])
        done.add(n); order.append(n)
    for n in bones: visit(n)
    f = io.BytesIO(); w = lambda t, *a: f.write(struct.pack(t, *a)); w('>i', len(order))
    for n in order:
        p, o, m, Q = bones[n]
        for t in (n, p): w('>H', len(t)); f.write(t.encode())
        w('>3fii', *o, m, 4*len(Q)); [f.write(np.asarray(q, '>f4').tobytes()) for q in Q]
    (ASSETS/f'aircraft/{ident}.mesh').write_bytes(gzip.compress(f.getvalue(), mtime=0)); Image.fromarray(sheet).save(ASSETS/f'textures/bedrock/vehicle/{ident}.png', optimize=True)
    for skin_, recolour in spec.get('liveries', {}).items(): s = sheet.copy(); s[:H] = recolour(sheet[:H].copy()); Image.fromarray(s).save(ASSETS/f'textures/bedrock/vehicle/{skin_}.png', optimize=True)
    # ---- motion: rotation and shift of every bone at equal steps
    rig = {}
    for an in d['animations']:
        name = spec['motions'].get(an['name'])
        if not name: continue
        for u, a in an['animators'].items():
            b = origin.get(u); K = lambda c: sorted((k['time'], [float(k['data_points'][0][i]) for i in 'xyz']) for k in a['keyframes'] if k['channel'] == c)
            if b is None or not a['keyframes']: continue
            row = []
            for i in range(STEPS+1):
                t = an['length']*i/STEPS; v = [np.array([np.interp(t, [k[0] for k in q], [k[1][j] for k in q]) for j in range(3)]) if (q := K(c)) else np.zeros(3) for c in ('rotation', 'position')]; q = quat(rotm(v[0]))
                if row and np.dot(q, row[-1][:4]) < 0: q = [-c for c in q]
                row.append([round(float(c), 5) for c in (*q, *v[1]/16)])
            rig.setdefault(name, {})[b] = row
    for s in json.loads((src/'pjm-vehicles.json').read_text()).get('surfaces', []):
        b = spec['bones'].get(s['bone'])
        if b in bones: a = np.array([-s['axis'][0], s['axis'][1], -s['axis'][2]]); axis[b] = [round(float(c), 4) for c in a*(1 if a[0] >= 0 or abs(a[1]) > .7 else -1)]
    (ASSETS/f'aircraft/{ident}.rig').write_text(json.dumps(dict(motion=rig, axis=axis)|(dict(belt=belt) if belt else {}), separators=(',', ':'))+'\n')
    print(ident, 'bones', len(order), 'quads', sum(len(b[3]) for b in bones.values()), 'atlas', (W, total), {k: len(v) for k, v in rig.items()}, 'axes', len(axis))


if __name__ == '__main__': [convert(i) for i in sys.argv[1:] or [*AIRCRAFT, *STATIONS]]
