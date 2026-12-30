"""Stage the way into vehicles and aircraft: python3 tools/boarding.py [seconds] [ways] writes resources/flightblocks/boarding.json.

Every way is a list of keys: where the hips are, how the body leans, on what each foot stands and what each hand holds. The keys
below are the plan. A search then shifts hips, lean, elbows, knees and the free holds until no part of the body passes through the
model of the vehicle, whose mesh is tested triangle by triangle. Points are right, up and back from the middle of the hull.
"""
import gzip, json, os, struct, sys, time
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path
import numpy as np
ROOT = Path(__file__).resolve().parents[1]; AIR = ROOT/'resources/assets/flightblocks/aircraft'; OUT = Path(os.environ.get('BOARDING_OUT', ROOT/'resources/flightblocks/boarding.json'))
PX = .9375/16; LEG, ARM, TORSO = 12*PX, 10*PX, 12*PX
A = lambda *p: np.array(p, float)

# ---- the figure, the same as Mount.java and Body.java
def front(y): a = np.radians(y); return A(np.sin(a), 0, -np.cos(a))
def side(y): a = np.radians(y); return A(np.cos(a), 0, np.sin(a))
def spine(y, l): return A(0, np.cos(l), 0)+front(y)*np.sin(l)
smooth = lambda u: u*u*(3-2*u)
norm = lambda v: v/max(1e-9, np.linalg.norm(v))
def shoulder(h, y, l, s, i): return h+spine(y, l)*10*PX*s+side(y)*(-6 if i == 0 else 6)*PX*s
def hipjoint(h, y, s, i): return h+side(y)*(-2 if i == 0 else 2)*PX*s
def eyes(h, y, l, s): return h+spine(y, l)*TORSO*s+A(0, .21*s, 0)+front(y)*.10*s
def free(k, n):
    if n < 2: return hipjoint(k['hip'], k['yaw'], k['scale'], n)+A(0, -LEG*k['scale'], 0)
    return shoulder(k['hip'], k['yaw'], k['lean'], k['scale'], n-2)+A(0, -ARM*.96*k['scale'], 0)+front(k['yaw'])*.05+side(k['yaw'])*(-.03 if n == 2 else .03)
def wrap(d): return (d+180) % 360-180
def joint(a, b, l, pole):
    d = b-a; n = np.clip(np.linalg.norm(d), 1e-3, 2*l-1e-4); w = norm(d) if d@d > 1e-8 else A(0, -1, 0); al = n/2; off = np.sqrt(max(0, l*l-al*al)); o = pole-w*(pole@w); return a+w*al+norm(o)*off
def twisted(pole, a, b, t):
    if abs(t) < 1e-4: return pole
    w = norm(b-a); return pole*np.cos(t)+np.cross(w, pole)*np.sin(t)+w*(w@pole)*(1-np.cos(t))
def pose(a, b, u, last=False):
    s = u*.38+smooth(u)*.62; hip = a['hip']+(b['hip']-a['hip'])*s; yaw = a['yaw']+wrap(b['yaw']-a['yaw'])*s; lean = a['lean']+(b['lean']-a['lean'])*s; sc = a['scale']+(b['scale']-a['scale'])*s
    same = lambda p, q: (p is None and q is None) or (p is not None and q is not None and ((p-q)**2).sum() < 1e-6)
    l, r = not same(a['limbs'][0], b['limbs'][0]), not same(a['limbs'][1], b['limbs'][1]); hip = hip+side(yaw)*((0 if l == r else 1 if l else -1)*.035*np.sin(np.pi*u)); L = []
    for n in range(4):
        f = free(a, n) if a['limbs'][n] is None else a['limbs'][n]; t = free(b, n) if b['limbs'][n] is None else b['limbs'][n]; foot = n < 2; w = smooth(np.clip((u-(.08 if foot else 0))/((.92 if foot else 1) if last else .84 if foot else .72), 0, 1)); p = f+(t-f)*w; d = np.linalg.norm(t-f)
        if d > .01: c = np.sin(np.pi*w)*min(.16, d*.45); p = p-front(yaw)*c*b['back'][n]+A(0, c*b['lift'][n], 0)
        L.append(p)
    return dict(hip=hip, yaw=yaw, lean=lean, scale=sc, limbs=L, bend=a['bend']+(b['bend']-a['bend'])*s, held=[a['limbs'][n] is not None or b['limbs'][n] is not None for n in range(4)])
NAMES = ('body', 'head', 'upper left leg', 'lower left leg', 'upper left arm', 'lower left arm', 'upper right leg', 'lower right leg', 'upper right arm', 'lower right arm')
def parts(m):
    px = PX*m['scale']; S, F, U = side(m['yaw']), front(m['yaw']), spine(m['yaw'], m['lean']); C = -np.cross(S, U); C = C if C@F > 0 else -C; neck = m['hip']+U*12*px; out = [(neck, S, C, -U, 8*px, 12*px, 4*px)]
    nod = np.radians(np.clip(10-m['lean']*38, -24, 12)); look = F*np.cos(nod)-A(0, np.sin(nod), 0); crown = A(0, np.cos(nod), 0)+F*np.sin(nod); out.append((neck+crown*8*px+U*.2*px, S, look, -crown, 8*px, 8*px, 8*px))
    def piece(a, b, pole, w, arm, first):
        d = norm(b-a); x = S-d*(S@d); x = x if x@x > .05 else np.cross(pole-d*(pole@d), d); x = norm(x); before = ((2 if arm else 0) if first else .9)*px; out.append((a-d*before, x, norm(np.cross(x, d)), d, w, np.linalg.norm(b-a)+before+(.9*px if first else 0), 4*px))
    for i in range(2):
        k = -1 if i == 0 else 1
        for arm in (False, True):
            root = shoulder(m['hip'], m['yaw'], m['lean'], m['scale'], i) if arm else hipjoint(m['hip'], m['yaw'], m['scale'], i); goal = m['limbs'][i+(2 if arm else 0)]; bone = (5 if arm else 6)*px; pole = S*.75*k-F*.55-A(0, .8, 0) if arm else F+S*.22*k+A(0, .25, 0)
            pole = twisted(pole, root, goal, m['bend'][i+(2 if arm else 0)]); b = bone*np.clip(np.linalg.norm(goal-root)/(2*bone), 1, 1.06); knee = joint(root, goal, b, pole); end = knee+norm(goal-knee)*b; piece(root, knee, pole, 4*px, arm, True); piece(knee, end, pole, 4*px, arm, False)
    return out

# ---- the aircraft: eyes of the pilot, height of the cushion and of the floor, controls of the right and the left hand
EYE = dict(mig_29=(0, 2.94, -4.04), su_24m=(-.40, 3.469, -5.94), su_30=(0, 3.65, -4.85), su_33=(0, 3.638, -4.78), su_34=(-.3875, 3.438, -4.72), rafale_c=(0, 2.90, -3.75), f16c=(0, 2.70, -3.72), f22=(0, 2.981, -5.65))
def airframe(name):
    """Parked, hood and ladders open."""
    R = load(name); M = json.loads((AIR/f'{name}.rig').read_text())['motion'].get('hood', {}); T, N = [], []
    for n, (p, piv, v) in R.items():
        if not len(v) or n.startswith(('move_fb_scar', 'move_fb_breakcap', 'move_fb_pylon', 'move_fb_tip_rail', 'detail_drag_chute', 'move_fb_spoiler')): continue
        v = v.copy(); q = n
        while q:
            if q in M: x, y, z, w = M[q][-1][:4]; v = (v-R[q][1])@A([1-2*(y*y+z*z), 2*(x*y-z*w), 2*(x*z+y*w)], [2*(x*y+z*w), 1-2*(x*x+z*z), 2*(y*z-x*w)], [2*(x*z-y*w), 2*(y*z+x*w), 1-2*(x*x+y*y)]).T+R[q][1]+A(*M[q][-1][4:])
            q = R[q][0]
        Q = v.reshape(-1, 4, 3); T += [Q[:, [0, 1, 2]], Q[:, [0, 2, 3]]]; N += [n]*(2*len(Q))
    T = np.concatenate(T); N = np.array(N); z = EYE[name][2]; k = (T.max(1) > A(-2.6, .02, z-2)).all(1) & (T.min(1) < A(1.4, 4.9, z+4.4)).all(1); return T[k], N[k]

# ---- the vehicle
def load(name):
    d = gzip.open(AIR/f'{name}.mesh').read(); o = 4; R = {}
    for _ in range(struct.unpack_from('>i', d)[0]):
        s = []
        for _ in range(2): l, = struct.unpack_from('>H', d, o); o += 2; s.append(d[o:o+l].decode()); o += l
        *p, m, c = struct.unpack_from('>3fii', d, o); o += 20; R[s[0]] = (s[1], A(*p), np.frombuffer(d, '>f4', c*9, o).reshape(-1, 9)[:, :3].astype(float)); o += 36*c
    return R
def rot(ax, deg): a = np.radians(deg); c, s = np.cos(a), np.sin(a); return {'x': A([1, 0, 0], [0, c, -s], [0, s, c]), 'y': A([c, 0, s], [0, 1, 0], [-s, 0, c]), 'z': A([c, -s, 0], [s, c, 0], [0, 0, 1])}[ax]
OPEN = {'pantsir': {0: dict(door=('y', -106)), 1: dict(crew_l=('y', 102)), 2: dict(crew_r=('y', -102))}, 'tor': {0: dict(door=('x', 95)), 2: dict(hatch_r=('x', 95))}}
def triangles(craft, door):
    if craft in EYE: return airframe(craft)
    R = load('tor_m2' if craft == 'tor' else 'pantsir_s1'); J = dict(OPEN[craft][door]); T, N = [], []
    if craft == 'pantsir': J |= {f'steps_{q}': ('z', k*180) for q, k, n in (('l', -1, 1), ('r', 1, 2)) if n != door}
    for n, (p, piv, v) in R.items():
        if not len(v) or n == 'link' or n.startswith(('needle', 'lamp', 'whip')): continue
        v = v.copy(); q = n; root = n
        while q:
            if q in J: v = (v-R[q][1])@rot(*J[q]).T+R[q][1]
            root = q; q = R[q][0]
        if root == 'turret' and craft == 'pantsir': v = (v-R['turret'][1])@rot('y', 180).T+R['turret'][1]
        Q = v.reshape(-1, 4, 3); T += [Q[:, [0, 1, 2]], Q[:, [0, 2, 3]]]; N += [n]*(2*len(Q))
    T = np.concatenate(T); N = np.array(N); k = (T.max(1) > A(-3, .02, -5.2)).all(1) & (T.min(1) < A(3, 5, .6)).all(1); return T[k], N[k]
AXES = np.eye(3)
def touched(T, c, X, h):
    P = (T-c)@X.T; k = np.ones(len(P), bool)
    for a in range(3): k &= (P[:, :, a].min(1) <= h[a]) & (P[:, :, a].max(1) >= -h[a])
    i = np.where(k)[0]
    if not len(i): return i
    P = P[i]; E = np.stack([P[:, 1]-P[:, 0], P[:, 2]-P[:, 1], P[:, 0]-P[:, 2]], 1); N = np.cross(E[:, 0], E[:, 1]); ok = np.abs((N*P[:, 0]).sum(1)) <= (np.abs(N)*h).sum(1)
    for e in range(3):
        x, y, z = E[:, e].T; o = np.zeros_like(x)
        for L in (np.stack([o, -z, y], 1), np.stack([z, o, -x], 1), np.stack([-y, x, o], 1)): p = (P*L[:, None]).sum(2); r = (np.abs(L)*h).sum(1); ok &= (p.min(1) <= r) & (p.max(1) >= -r)
    return i[ok]
LEVELS = (.012, .035, .06, .09, .13)
def depths(m, T, names=None, held=None, q=None):
    """How deep every part of the body goes into the vehicle. What a hand holds may lie inside the hand."""
    k = (T.max(1) > m['hip']-1.15).all(1) & (T.min(1) < m['hip']+1.25).all(1); T = T[k]; held = None if held is None else held[k]; out = []
    for j, (top, S, F, D, w, h, d) in enumerate(q or parts(m)):
        c = top+D*h/2; X = np.stack([S, D, F]); H = A(w, h, d)/2; Q = T; hand = {5: 2, 9: 3}.get(j)
        if hand is not None and m['held'][hand]: g = m['limbs'][hand]; near = ((T > g-.15) & (T < g+.15)).all(2).all(1); Q = T[~(near if held is None else near | held)]
        foot = {3: 0, 7: 1}.get(j)
        if foot is not None and held is not None and m['held'][foot]: Q = T[~held]
        best = 0; who = None
        for L in LEVELS:
            hh = np.maximum(H-L, .004)
            if foot is not None: hh = np.maximum(H-A(L, max(L, .03), L), .004)
            i = touched(Q, c, X, hh)
            if not len(i): break
            best = L; who = i
        out.append((best, None if who is None or names is None else sorted(set(names[k][:len(T)][who])) if Q is T else ['?']))
    return out

# Parts that must not pass through each other: arms and head, arms and trunk, the shins, a shin and the trunk or the other thigh.
PAIRS = np.array([(5, 1), (9, 1), (4, 1), (8, 1), (5, 0), (9, 0), (5, 2), (5, 6), (9, 2), (9, 6), (5, 9), (3, 7), (2, 7), (6, 3), (3, 0), (7, 0)])
def crossed(m, q=None):
    """How deep the pairs overlap, by the axes that could separate two boxes."""
    q = q or parts(m); C = np.array([p[0]+p[3]*p[5]/2 for p in q]); X = np.array([[p[1], p[3], p[2]] for p in q]); H = np.array([p[4:7] for p in q])/2
    a, b = PAIRS.T; U, V = X[a], X[b]; D = C[b]-C[a]; L = np.concatenate([U, V, np.cross(U[:, :, None], V[:, None]).reshape(len(a), 9, 3)], 1); n = np.linalg.norm(L, axis=2); L = L/np.maximum(n, 1e-6)[..., None]
    o = (np.abs(np.einsum('pai,pki->pka', U, L))*H[a][:, None]).sum(2)+(np.abs(np.einsum('pai,pki->pka', V, L))*H[b][:, None]).sum(2)-np.abs(np.einsum('pi,pki->pk', D, L)); o[n < 1e-3] = 9; return np.maximum(0, o.min(1))

def strain(m, q=None):
    """What a real body refuses: thighs far to the side, across each other or behind the back, shins out of line, arms behind the back."""
    q = q or parts(m); S, F = side(m['yaw']), front(m['yaw']); e = max(0, m['lean']-1.05)**2
    for k, thigh, shin, arm in ((-1, 2, 3, 4), (1, 6, 7, 8)):
        t, u, a = q[thigh][3], q[shin][3], q[arm][3]; lat, sh = t@S*k, u@S*k; e += max(0, lat-.40)**2+max(0, -lat-.14)**2+max(0, -(t@F)-.38)**2+max(0, sh-.34)**2+max(0, -sh-.34)**2+max(0, u@F-.55)**2+max(0, u[1]+.05)**2+max(0, -(a@S*k)-.22)**2+max(0, -(a@F)-.70)**2
    return e

# ---- the plan
def key(ticks, hip, yaw, lean, scale, lf, rf, lh, rh):
    P = [None if q is None else A(*q[:3]) for q in (lf, rf, lh, rh)]; return dict(ticks=ticks, hip=A(*hip), yaw=float(yaw), lean=float(lean), scale=float(scale), limbs=P, room=[A(0, 0, 0) if q is None or len(q) < 4 else A(*q[3]) for q in (lf, rf, lh, rh)], bend=np.zeros(4), back=A(.75, .75, .6, .6), lift=A(.8, .8, .25, .25))
def mirrored(K):
    f = lambda p: None if p is None else p*A(-1, 1, 1); sw = lambda q: [q[1], q[0], q[3], q[2]]
    return [dict(k, hip=f(k['hip']), yaw=-k['yaw'], limbs=[f(p) for p in sw(k['limbs'])], room=sw(k['room']), bend=-A(*sw(list(k['bend']))), back=A(*sw(list(k['back']))), lift=A(*sw(list(k['lift'])))) for k in K]
EYES = {('pantsir', 0): (-.5625, 2.71875, -3.60), ('pantsir', 1): (-.7625, 2.58125, -1.0375), ('pantsir', 2): (0, 2.58125, -1.0375), ('pantsir', 3): (.7625, 2.58125, -1.0375), ('tor', 0): (-.625, 1.94, -3.375), ('tor', 1): (.1875, 1.94, -3.375), ('tor', 2): (-.275, 1.9125, -1.5875)}
def seat_hip(craft, seat, lean, s): return A(*EYES[craft, seat])-spine(0, lean)*TORSO*s+A(0, -.21*s-(.057 if craft == 'su_34' else .05 if craft in EYE else 0), .10*s)        # under the hood of an aircraft he sits a little lower than he looks
Y = (.05, 0, .10); G = (.10, 0, .08); WIDE = (.14, 0, .14)        # room of a foot on a step, on the ground, on a floor
def seated(craft, seat):
    tor = craft == 'tor'; e = EYES[craft, seat]; s = .80 if not tor and seat else .85; x = e[0]; h = seat_hip(craft, seat, .10, s)
    if (craft, seat) == ('pantsir', 0): L = ((-.72, 1.60, -3.92, WIDE), (-.42, 1.60, -3.92, WIDE), (-.77, 2.10, -4.04, (.03, .06, .04)), (-.36, 2.10, -4.04, (.03, .06, .04)))
    elif (craft, seat) == ('tor', 0): L = ((-.70, .70, -3.60, (.05, 0, .06)), (-.55, .70, -3.60, (.05, 0, .06)), (-.82, 1.32, -3.84, (.02, .04, .04)), (-.43, 1.32, -3.84, (.02, .04, .04)))
    else: fl, desk, far = (.70, 1.30, -3.82) if tor and seat == 1 else (.70, 1.35, -2.04) if tor else (1.61, 2.29, -1.50); L = ((x-.12, fl, e[2]-.30, WIDE), (x+.12, fl, e[2]-.30, WIDE), (x-.17, desk, far, (.10, .06, .10)), (x+.17, desk, far, (.10, .06, .10)))
    return key(11, h, 0, .10, s, *L)
def cab():
    rail = lambda y: (-1.25, y, -3.68, (.03, .12, .03)); gl, gr = (-1.62, 0, -4.40, G), (-1.62, 0, -4.14, G); low = (-1.12, .475, -4.40, (.05, 0, .06)); up = (-1.13, .96, -4.34, (.06, 0, .10))
    return [key(0, (-1.62, .70, -4.27), 90, 0, 1, gl[:3], gr[:3], None, None), key(7, (-1.60, .70, -4.27), 90, .14, 1, gl[:3], gr[:3], None, rail(1.82)), key(6, (-1.58, .69, -4.28), 90, .2, 1, gl[:3], gr[:3], (-1.14, 1.72, -4.60, (.10, .16, .16)), rail(1.82)),
        key(7, (-1.56, .72, -4.22), 90, .24, 1, low, gr[:3], (-1.14, 1.72, -4.60, (.10, .16, .16)), rail(1.82)), key(9, (-1.56, 1.14, -4.20), 90, .3, 1, low, up, (-1.14, 1.80, -4.60, (.12, .2, .2)), rail(2.0)),
        key(8, (-1.50, 1.58, -4.18), 90, .36, .97, (-1.00, 1.60, -4.40, (.08, 0, .10)), up, (-.86, 2.12, -4.36, (.12, .12, .12)), (-1.27, 2.20, -3.88, (.05, .20, .08))), key(9, (-1.12, 2.02, -4.16), 84, .8, .92, (-.90, 1.60, -4.30, WIDE), (-1.00, 1.60, -4.06, (.08, 0, .12)), (-.70, 2.28, -4.06, (.10, .06, .08)), (-.66, 1.98, -3.88, (.20, .10, .10))),
        key(9, (-.78, 2.08, -3.76), 42, .5, .87, (-.72, 1.60, -4.10, WIDE), (-.74, 1.60, -3.94, WIDE), (-.70, 2.28, -4.06, (.10, .06, .08)), (-.40, 2.24, -4.04, (.10, .08, .08))), seated('pantsir', 0)]
def ladder(seat):
    x = -1.38; rung = lambda y, z: (x, y, z+(-.03 if z < -1.54 else .03), (.03, 0, .07)); rail = lambda y: (-1.36, y, -2.02, (.03, .12, .03)); gl, gr = (-1.92, 0, -1.65, G), (-1.92, 0, -1.41, G); edge = (-1.40, 1.50, -1.27, (.03, .06, .03)); jamb = (-1.28, 2.0, -1.28, (.10, .2, .12))
    K = [key(0, (-1.92, .70, -1.53), 90, 0, 1, gl[:3], gr[:3], None, None), key(6, (-1.90, .70, -1.53), 90, .12, 1, gl[:3], gr[:3], rail(1.78), None), key(6, (-1.86, .70, -1.53), 90, .16, 1, gl[:3], gr[:3], rail(1.78), edge), key(6, (-1.82, .72, -1.55), 90, .16, 1, rung(.425, -1.64), gr[:3], rail(1.80), edge),
        key(7, (-1.76, 1.10, -1.56), 90, .14, 1, rung(.425, -1.64), rung(.76, -1.44), rail(2.1), edge), key(7, (-1.74, 1.43, -1.56), 90, .14, 1, rung(1.10, -1.64), rung(.76, -1.44), rail(2.2), jamb), key(7, (-1.70, 1.76, -1.55), 90, .3, .95, rung(1.10, -1.64), rung(1.44, -1.44), rail(2.5), jamb),
        key(8, (-1.40, 1.98, -1.42), 92, .9, .88, (-1.06, 1.61, -1.50, (.08, 0, .12)), rung(1.44, -1.44), (-.96, 2.26, -1.42, (.12, .04, .08)), jamb), key(8, (-1.02, 2.04, -1.18), 78, .8, .82, (-.92, 1.61, -1.34, WIDE), (-1.04, 1.61, -1.26, (.10, 0, .10)), (-.70, 2.27, -1.42, (.14, .03, .06)), (-.72, 1.94, -.92, (.2, .03, .15)))]
    if seat == 2: K += [key(8, (-.62, 2.08, -1.14), 60, .62, .80, (-.52, 1.61, -1.34, WIDE), (-.62, 1.61, -1.30, WIDE), (-.34, 2.27, -1.42, (.14, .03, .06)), (-.40, 2.27, -1.42, (.2, .03, .08))), key(8, (-.24, 2.08, -1.08), 35, .55, .80, (-.16, 1.61, -1.36, WIDE), (-.26, 1.61, -1.32, WIDE), (-.12, 2.27, -1.42, (.14, .03, .06)), (.10, 2.27, -1.42, (.14, .03, .06)))]
    return K+[seated('pantsir', seat)]
def deck(seat):
    right = seat > 0; hx = -.1875 if right else -.625; gl, gr = (-2.36, 0, -3.37, G), (-2.36, 0, -3.13, G); step = lambda z: (-1.74, 1.70, z, (.02, .03, .06)); rail = lambda z: (-1.45, 2.40, z, (.03, .02, .06)); loop = (-1.93, .59, -3.34, (.05, 0, .08)); shelf = lambda z: (-1.76, 1.15, z, (.03, 0, .10)); D = 2.19; F_ = (.10, 0, .10)
    K = [key(0, (-2.36, .70, -3.25), 90, 0, 1, gl[:3], gr[:3], None, None), key(6, (-2.32, .70, -3.25), 90, .16, 1, gl[:3], gr[:3], step(-3.50), step(-3.00)), key(7, (-2.26, .74, -3.25), 90, .18, 1, loop, gr[:3], step(-3.50), step(-3.00)), key(8, (-2.18, 1.24, -3.25), 90, .14, 1, loop, shelf(-3.10), step(-3.50), step(-3.00)),
        key(8, (-2.04, 1.80, -3.25), 90, .2, 1, shelf(-3.38), shelf(-3.10), rail(-3.42), rail(-3.10)), key(7, (-1.98, 1.86, -3.25), 90, .36, 1, shelf(-3.38), (-1.70, 1.66, -3.14, (.03, 0, .08)), rail(-3.42), rail(-3.10)), key(7, (-1.94, 2.20, -3.25), 90, .66, 1, (-1.80, 2.02, -3.50, (.12, .14, .12)), (-1.70, 1.66, -3.14, (.03, 0, .08)), rail(-3.42), rail(-3.10)), key(7, (-1.70, 2.46, -3.25), 90, .85, 1, (-1.22, D, -3.42, F_), (-1.70, 1.66, -3.14, (.03, 0, .08)), rail(-3.42), rail(-3.10)),
        key(8, (-1.24, 2.87, -3.29), 90, .22, 1, (-1.22, D, -3.42, F_), (-1.12, D, -3.12, F_), None, None)]
    at, left = -1.12, True
    while at < hx-.42: q = min(hx-.36, at+.36); L = K[-1]['limbs']; l = tuple(L[0]); r = tuple(L[1]); K.append(key(7, ((at+q)/2, 2.885, -3.33), 90, .06, 1, (q, D, -3.45, F_) if left else l+(F_,), r+(F_,) if left else (q, D, -3.20, F_), None, None)); at = q; left = not left
    r = tuple(K[-1]['limbs'][1])+(F_,); rim = lambda dx, z: (hx+dx, 2.26, z, (.05, .02, .08))
    K += [key(9, (hx-.42, 2.42, -3.25), 90, .85, .96, (hx-.02, 1.95, -3.32, (.10, .10, .10)), r, rim(-.36, -3.60), rim(-.36, -2.98)), key(8, (hx-.08, 2.20, -3.26), 74, .3, .86, (hx-.02, 1.52, -3.34, (.10, .10, .08)), (hx, 1.60, -3.20, (.10, .10, .08)), rim(-.34, -3.42), rim(-.10, -2.90)),
        key(9, (hx, 1.66, -3.27), 14, .04, .78, (hx-.08, 1.06, -3.30, (.06, 0, .08)), (hx+.08, 1.06, -3.30, (.06, 0, .08)), (hx-.24, 2.32, -3.34, (.06, .06, .12)), (hx+.24, 2.32, -3.34, (.06, .06, .12)))]
    K = mirrored(K) if right else K
    if seat == 2: K += [key(6, (.20, 1.24, -3.34), 30, .22, .77, (.10, .70, -3.66, WIDE), (.30, .70, -3.66, WIDE), None, None), key(6, (.46, 1.24, -3.42), 80, .30, .77, (.64, .70, -3.46, WIDE), (.36, .70, -3.62, WIDE), None, None), key(6, (.72, 1.26, -3.14), 150, .30, .80, (.80, .70, -3.10, WIDE), (.66, .70, -3.24, WIDE), None, None),
        key(6, (.75, 1.25, -2.74), 180, .45, .78, (.82, .70, -2.90, WIDE), (.70, .70, -2.56, WIDE), None, None), key(6, (.72, 1.25, -2.24), 195, .35, .78, (.78, .70, -2.10, WIDE), (.66, .70, -2.34, WIDE), None, None),
        key(6, (.34, 1.26, -1.94), 268, .30, .80, (.26, .70, -2.02, WIDE), (.38, .70, -1.86, WIDE), None, None), key(6, (-.12, 1.26, -1.80), 330, .30, .80, (-.22, .70, -1.98, WIDE), (-.06, .70, -1.96, WIDE), (-.34, 1.36, -2.04, (.1, .06, .08)), (-.02, 1.36, -2.04, (.1, .06, .08)))]
    return K+[dict(seated('tor', seat), ticks=6 if seat == 2 else 11)]
# ---- aircraft: up a ladder on the left side and over the sill, or through the bay of the nose wheel of the Su-34
STICK = dict(mig_29=((0, 2.42, -4.43), (-.40, 2.47, -3.98)), su_24m=((-.40, 2.98, -6.47), (-.765, 2.98, -5.77)), su_30=((0, 3.04, -5.33), (-.415, 3.17, -4.76)), su_33=((0, 2.99, -5.25), (-.42, 3.16, -4.69)), su_34=((-.385, 2.80, -5.16), (-.70, 2.90, -4.88)), rafale_c=((.45, 2.49, -3.98), (-.445, 2.43, -3.92)), f16c=((.405, 2.26, -3.95), (-.40, 2.19, -3.89)), f22=((.445, 2.54, -5.88), (-.44, 2.48, -5.82)))
CUSHION = dict(mig_29=(2.1775, 1.78), su_24m=(2.7062, 2.36), su_30=(2.8875, 2.48), su_33=(2.875, 2.48), su_34=(2.675, 2.33), rafale_c=(2.1375, 1.81), f16c=(1.9375, 1.78), f22=(2.2188, 2.08))
SIT = .68
def reach(root, goal, length):
    """The goal, or the place on the way to it where the limb is still bent a little."""
    d = A(*goal)-root; n = np.linalg.norm(d); return tuple(root+d*min(1, .93*length/n))
def jet_seat(craft, seat):
    SIT = .62 if craft == 'su_34' else .66; e = EYES[craft, seat]; up = .1375 if craft == 'su_30' and seat else 0; back = 1.41 if up else 0; C, F = [q+up for q in CUSHION[craft]]; (rx, ry, rz), (lx, ly, lz) = STICK[craft]; r = (.05, .05, .05); h = seat_hip(craft, seat, .05, SIT); foot = lambda k: (*reach(hipjoint(h, 0, SIT, k), (e[0]+(-.12 if k == 0 else .12), C-.20, e[2]-.42), LEG*SIT), (.03, .10, .10)); arm = lambda k, p: reach(shoulder(h, 0, .05, SIT, k), p, ARM*SIT)
    return key(9, h, 0, .05, SIT, foot(0), foot(1), (*arm(0, (lx, ly+up, lz+back)), (.06, .06, .06)), (*arm(1, (rx, ry+up, rz+back)), r))
def over(craft, seat):
    L = json.loads((ROOT/'resources/flightblocks/ladders.json').read_text())[craft][seat if craft == 'su_30' else 0]; R, top, z, xs = L['rungs'], L['top'], L['z'], L['hook']; line = lambda y: L['x']-L['lean']*(top-y); e = EYES[craft, seat]; C, F = CUSHION[craft]; rear = craft == 'su_30' and seat
    if rear: C += .1375; F += .1375
    step = lambda j: (line(R[j])-.02, R[j], z+(-.12 if j % 2 == 0 else .12), (.03, 0, .04)); rail = lambda y, q: (line(min(y, top-.10)), min(y, top-.10), z+q*.235, (.02, .10, .015)) if y < top+.04 else ((line(top)+xs)/2, top+.03, z+q*.21, (.10, .03, .05)); gx = line(0)-.38; G_ = (.06, 0, .05)
    gl, gr = (gx, 0, z-.12, G_), (gx, 0, z+.12, G_); K = [key(0, (gx, .70, z), 90, 0, 1, gl[:3], gr[:3], None, None), key(7, (gx+.02, .69, z), 90, .12, 1, gl[:3], gr[:3], rail(1.38, -1), rail(1.22, 1))]
    m = max(j for j in range(len(R)) if R[j] < top-.29); feet = [gl[:3], gr[:3]]; hands = [1.38, 1.22]
    for j in range(m+1):
        feet[j % 2] = step(j); low = R[j-1] if j else 0; y = low+(.55 if j else .68); w = (j+1) % 2; hands[w] = max(hands[w], y+.66); K.append(key(6, (line(y)-.42, y, z), 90, .10, 1, *feet, rail(hands[0], -1), rail(hands[1], 1)))
    ys = top if not rear else 3.55; xs = xs if not rear else -.50; ez = e[2]
    zc = z-(.36 if rear else dict(su_24m=.05, mig_29=.06, su_30=.03, su_33=.04).get(craft, 0)); ez -= .30 if rear else dict(su_24m=.13, mig_29=.18, su_30=.12, su_33=.18).get(craft, 0)        # where he crosses, clear of the open hood
    front = (xs+.02, ys+.08, ez-.40, (.08, .10, .14)); back = (e[0]-.18, C+.82, ez+.42, (.14, .16, .12)); edge = lambda dz: (xs+.01, ys+.03, z+dz, (.06, .05, .12)); low = m-1 if m % 2 else m        # the left foot stands on an even rung
    if rear:        # over the root of the wing first, the cockpit lies higher
        root = lambda dz: (-1.02, 2.76, z+dz, (.08, .05, .10)); K += [key(8, (-1.52, R[m]+.60, z), 90, .45, .98, *feet, edge(-.25), edge(.25)), key(9, (-1.32, 3.24, z), 90, .5, .95, *((root(-.13), feet[1]) if m % 2 else (feet[0], root(.13))), edge(-.25), edge(.25)), key(8, (-1.12, 3.40, z), 90, .5, .93, root(-.13), root(.13), edge(-.25), edge(.25))]; feet = [root(-.13), root(.13)]
    else: K += [key(8, (line(top)-.40, R[m]+.58, z), 90, .55, .98, *feet, edge(-.30), edge(.26))]
    sill = (xs+.01, ys+.03, zc+.30, (.06, .05, .12))
    up = [(xs-.03, ys+.02, zc-.13, (.05, .02, .08)), (xs-.03, ys+.02, zc+.13, (.05, .02, .08))]; first = 0 if m % 2 or rear else 1; one = [up[0], feet[1]] if first == 0 else [feet[0], up[1]]
    K += [key(9, ((xs+line(top))/2-(.12 if not rear else -.10), ys+.50, zc), 90, .75, .94, *one, front, sill), key(8, (xs-.18, ys+.52, zc-.08), 84, .78, .84, *up, front, sill),
        key(9, (xs+.04, ys+.42, ez-.12), 64, .75, .77, (e[0]-.10, C, ez-.14, (.10, 0, .10)), up[1], front, sill), key(9, (e[0]-.06, C+.48, ez-.06), 30, .65, .73, (e[0]-.12, C, ez-.16, (.08, 0, .10)), (e[0]+.12, C, ez-.06, (.08, 0, .12)), front, (e[0]+.38, ys+.02, ez-.10, (.10, .12, .15))),
        key(8, (e[0], C+.38, ez+.12), 6, .5, .71, (e[0]-.14, C-.10, ez-.42, (.06, .10, .10)), (e[0]+.14, C-.10, ez-.42, (.06, .10, .10)), (e[0]-.38, ys, ez-.22, (.08, .14, .15)), (e[0]+.38, ys, ez-.22, (.08, .14, .15))), jet_seat(craft, seat)]
    return K
def bay():
    R = [.45, .80, 1.12, 1.35, 1.69, 2.03, 2.37, 2.71]; rz = lambda y: -2.17+(y-.1)*.235; step = lambda j: (-.10 if j % 2 else .10, R[j], rz(R[j])-.03, (.03, 0, .02)); G_ = (.06, 0, .05); q = lambda y: .125 if y < 1.30 else .17; rail = lambda y, k: (k*q(min(y, 2.78)), min(y, 2.78), rz(min(y, 2.78)), (.01, .10, .02)) if y < 2.86 else (k*.24, 3.06, -1.44, (.06, .04, .05))
    gl, gr = (.12, 0, -2.62, G_), (-.12, 0, -2.62, G_); K = [key(0, (0, .70, -2.62), 180, 0, 1, gl[:3], gr[:3], None, None), key(7, (0, .69, -2.58), 180, .12, 1, gl[:3], gr[:3], rail(1.36, 1), rail(1.18, -1))]; feet = [gl[:3], gr[:3]]; hands = [1.36, 1.18]
    for j in range(8):
        feet[j % 2] = step(j); low = R[j-1] if j else 0; s = float(np.interp(j, (0, 2, 4), (.92, .70, .66))); y = low+(.62*s if j else .68); w = (j+1) % 2; hands[w] = max(hands[w], y+.70*s); K.append(key(6, (0, y, rz(y)-.34*s), 180, .14, s, *feet, rail(hands[0], 1), rail(hands[1], -1)))
    D = (.05, .02, .08); floor = lambda x, z: (x, 3.09, z, D); jamb = lambda k: (k*.31, 3.50, -3.97, (.02, .14, .03)); top = lambda k: (k*.20, 3.53, -4.36, (.08, .05, .06)); con = lambda x, z: (x, 2.62, z, (.06, .03, .08))
    rim = lambda x, z: (x, 3.08, z, (.08, .02, .06))
    K += [key(7, (0, 3.17, -1.90), 180, .20, .70, step(6), step(7), rim(.24, -1.47), rim(-.24, -1.47)), key(8, (0, 3.17, -1.96), 270, .30, .70, step(6), step(7), rim(-.20, -2.40), rim(-.24, -1.50)), key(8, (0, 3.22, -2.06), 335, .65, .70, floor(-.12, -2.42), None, rim(-.24, -2.44), rim(.24, -2.40)), key(8, (0, 3.42, -2.36), 360, .90, .70, floor(-.12, -2.42), floor(.12, -2.62), None, None),
        key(6, (0, 3.42, -2.72), 360, .95, .70, floor(-.12, -2.90), floor(.12, -2.62), None, None), key(6, (0, 3.42, -3.04), 360, .95, .70, floor(-.12, -2.90), floor(.12, -3.22), None, None), key(6, (0, 3.42, -3.36), 360, .95, .70, floor(-.12, -3.52), floor(.12, -3.22), jamb(-1), jamb(1)), key(7, (0, 3.40, -3.66), 360, .95, .70, floor(-.12, -3.52), floor(.12, -3.80), top(-1), jamb(1)),
        key(8, (0, 3.32, -4.02), 372, .50, .70, None, floor(.10, -3.80), top(-1), top(1)), key(8, (0, 2.82, -4.13), 400, .20, .70, (-.06, 2.34, -4.13, (.10, 0, .05)), (.10, 2.34, -4.13, (.10, 0, .05)), top(-1), top(1)), key(8, (0, 2.82, -4.38), 450, .10, .70, con(0, -4.60), (0, 2.34, -4.22, (.05, 0, .05)), None, None), key(8, (0, 3.04, -4.62), 450, .25, .70, con(0, -4.72), con(0, -4.50), None, None),
        key(8, (-.05, 3.02, -4.82), 405, .50, .70, con(-.08, -4.96), con(.04, -4.70), None, None), key(8, (-.30, 3.00, -4.76), 375, .55, .70, (-.48, 2.69, -4.92, (.08, .02, .08)), con(-.08, -4.84), None, None), jet_seat('su_34', 0)]
    for i, k in enumerate(K[11:]): k['ticks'] = 10 if i < 3 else 6
    k = K[-1]; k['yaw'] = 360.; return K
EYES |= {(c, 0): e for c, e in EYE.items()} | {('su_30', 1): (0, 3.788, -3.44)}
WAYS = {'pantsir 0 0': ('pantsir', 0, 0, cab), 'pantsir 1 1': ('pantsir', 1, 1, lambda: ladder(1)), 'pantsir 2 1': ('pantsir', 2, 1, lambda: ladder(2)), 'tor 0 0': ('tor', 0, 0, lambda: deck(0)), 'tor 1 2': ('tor', 1, 2, lambda: deck(1)), 'tor 2 2': ('tor', 2, 2, lambda: deck(2))} | {f'{c} {q} {q if c == "su_30" else 0}': (c, q, q if c == 'su_30' else 0, (lambda c=c, q=q: over(c, q)) if c != 'su_34' else bay) for c, q in [(c, 0) for c in EYE]+[('su_30', 1)]}

# ---- the search
TURN = A(.22, .22, .9, .9)        # as far as knees and elbows turn out of their plane
SAMPLES = (.11, .22, .33, .44, .55, .66, .77, .88, 1.)
def shifted(k, x, end):
    """A key with its hips, lean, turn, joints and free holds moved."""
    n = dict(k); n['lean'] = float(np.clip(k['lean']+x[3], -.1, 1.25)); n['yaw'] = k['yaw']+x[4]*60*(not end); n['bend'] = np.clip(x[5:9], -TURN, TURN); n['limbs'] = [None if p is None else p+r*np.clip(x[9+3*i:12+3*i]*4, -1, 1) for i, (p, r) in enumerate(zip(k['limbs'], k['room']))]
    n['back'] = np.clip(k['back']+x[21:25], 0, A(1.2, 1.2, 1.2, 1.2)); n['lift'] = np.clip(k['lift']+x[25:29], 0, 1.7); n['scale'] = float(np.clip(k['scale']+min(0, x[29]), min(.72, k['scale']), 1)) if k['scale'] < 1 else 1.
    n['hip'] = seat_hip(*end, n['lean'], n['scale']) if end else k['hip']+x[:3]; return n
def cost(a, b, T, last, held=None):
    c = 0
    for u in SAMPLES:
        m = pose(a, b, u, last)
        q = parts(m); c += (np.maximum(0, crossed(m, q)-.03)**2).sum()*700+strain(m, q)*160
        for j, (d, _) in enumerate(depths(m, T, None, held, q)): c += (d*30)**2*(1.5 if j == 1 else 1)
        for i in range(4):
            if a['limbs'][i] is None and b['limbs'][i] is None: continue
            root = hipjoint(m['hip'], m['yaw'], m['scale'], i) if i < 2 else shoulder(m['hip'], m['yaw'], m['lean'], m['scale'], i-2); c += max(0, np.linalg.norm(root-m['limbs'][i])-(LEG if i < 2 else ARM)*m['scale']-.02)**2*2600
    return c
STATE = Path(os.environ['BOARDING_STATE']) if 'BOARDING_STATE' in os.environ else None
def old(name, n):
    """Go on from the last search, if the plan still has as many keys."""
    f = STATE/f'{name}.npy' if STATE else None; X = np.load(f) if f and f.exists() else None; return X if X is not None and len(X) == n else np.zeros((n, 30))
def search(args):
    name, seconds = args; craft, seat, door, plan = WAYS[name]; T, N = triangles(craft, door); P = plan(); n = len(P); X = old(name, n); rng = np.random.default_rng(int(os.environ.get('BOARDING_SEED', 7))); end = (craft, seat); at = lambda i, x: shifted(P[i], x, end if i == n-1 else None); K = [at(i, X[i]) for i in range(n)]
    rungs = np.array([str(q).startswith(('move_boarding', 'ladder')) for q in N]); near = lambda i: (T.max(1) > np.minimum(P[i-1]['hip'], P[i]['hip'])-1.35).all(1) & (T.min(1) < np.maximum(P[i-1]['hip'], P[i]['hip'])+1.45).all(1)
    Q = [T]+[T[near(i)] for i in range(1, n)]; H = [rungs]+[rungs[near(i)] for i in range(1, n)]; H = H if rungs.any() else [None]*n
    keep = lambda x: 3*(x[:3]**2).sum()*4+.5*x[3]**2+2*x[4]**2+.4*(x[5:7]**2).sum()+.1*(x[7:9]**2).sum()+.03*(x[21:29]**2).sum()+4*x[29]**2; seg = [0]+[cost(K[i-1], K[i], Q[i], i == n-1, H[i]) for i in range(1, n)]; first = sum(seg); t0 = time.time(); step = .10
    while time.time()-t0 < seconds:
        done = (time.time()-t0)/seconds; w = np.array([0]+[seg[i]+(seg[i+1] if i+1 < n else 0)+.3 for i in range(1, n)]); i = rng.choice(n, p=w/w.sum()); x = X[i].copy(); s = step*(1-.75*done)*rng.choice((.4, 1, 2))
        if rng.random() < .12: q = 5+rng.integers(4); x[q] = rng.uniform(-1, 1)*TURN[q-5]
        mask = rng.random(30) < rng.choice((.12, .3, .6)); x += mask*rng.normal(size=30)*s*A(*[.7]*3, 2, .8, *[6]*4, *[1.2]*12, *[8]*8, .6); x[:3] = np.clip(x[:3], -.35, .35); x[5:9] = np.clip(x[5:9], -TURN, TURN); k = at(i, x); new = cost(K[i-1], k, Q[i], i == n-1, H[i]); more = cost(k, K[i+1], Q[i+1], i+1 == n-1, H[i+1]) if i+1 < n else 0
        if new+more+keep(x) < seg[i]+(seg[i+1] if i+1 < n else 0)+keep(X[i])-1e-9:
            X[i] = x; K[i] = k; seg[i] = new
            if i+1 < n: seg[i+1] = more
    if STATE: np.save(STATE/f'{name}.npy', X)
    return name, K, first, sum(seg)
def plain(K): r = lambda p: None if p is None else [round(float(v), 4) for v in p]; return [dict(ticks=k['ticks'], hip=r(k['hip']), yaw=round(k['yaw'], 2), lean=round(k['lean'], 4), scale=round(k['scale'], 3), limbs=[r(p) for p in k['limbs']], bend=r(k['bend']), back=r(k['back']), lift=r(k['lift'])) for k in K]
def report(name, K):
    craft, seat, door = name.split(); T, N = triangles(craft, int(door)); worst = {}; rungs = np.array([str(q).startswith(('move_boarding', 'ladder')) for q in N])
    for i in range(1, len(K)):
        for u in SAMPLES:
            for j, (d, who) in enumerate(depths(pose(K[i-1], K[i], u, i == len(K)-1), T, N, rungs if rungs.any() else None)):
                if d >= .06: q = worst.setdefault((i, NAMES[j]), [0, set()]); q[0] = max(q[0], d); q[1] |= set(who or ())
    for i in range(1, len(K)):
        for u in SAMPLES:
            for (a, b), d in zip(PAIRS, crossed(pose(K[i-1], K[i], u, i == len(K)-1))):
                if d >= .08: q = worst.setdefault((i, NAMES[a]), [0, set()]); q[0] = max(q[0], round(float(d), 2)); q[1].add(NAMES[b])
    return worst
if __name__ == '__main__':
    seconds = float(sys.argv[1]) if len(sys.argv) > 1 else 60; names = sys.argv[2].split(',') if len(sys.argv) > 2 else list(WAYS); data = json.loads(OUT.read_text()) if OUT.exists() else {}
    with ProcessPoolExecutor(4) as pool:
        for name, K, a, b in pool.map(search, [(n, seconds) for n in names]):
            print(f'{name}: {a:.1f} -> {b:.1f}'); data[name] = plain(K)
            for (i, part), (d, who) in sorted(report(name, K).items()): print(f'   key {i} {part} {d:.2f} {sorted(map(str, who))}')
    if 'pantsir 1 1' in data:
        back = lambda K: [dict(k, hip=A(*k['hip']), limbs=[None if p is None else A(*p) for p in k['limbs']], bend=A(*k['bend']), back=A(*k['back']), lift=A(*k['lift']), room=[None]*4) for k in K]
        data['pantsir 3 2'] = plain(mirrored(back(data['pantsir 1 1']))); data['pantsir 2 2'] = plain(mirrored(back(data['pantsir 2 1']))) if 'pantsir 2 1' in data else None
    back = lambda K: [dict(k, hip=A(*k['hip']), limbs=[None if p is None else A(*p) for p in k['limbs']], bend=A(*k['bend']), back=A(*k['back']), lift=A(*k['lift']), room=[None]*4) for k in K]
    for n, o in (('su_24m 1 1', 'su_24m 0 0'), ('su_34 1 0', 'su_34 0 0')):
        if o in data: data[n] = plain(mirrored(back(data[o])))
    OUT.parent.mkdir(parents=True, exist_ok=True); OUT.write_text(json.dumps(data, separators=(',', ':'))+'\n')
