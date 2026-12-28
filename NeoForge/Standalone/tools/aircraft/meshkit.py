"""Shared kit for the aircraft generators: bones, lofts, slabs, painted islands and the .mesh writer.

Shapes are authored in pixels, 20 per metre, nose towards -Z, right wing towards +X.
Every face gets its own island in a 1024x1024 atlas. The same layout is painted once per livery.
"""
import gzip, io, math, struct, subprocess
from pathlib import Path
import numpy as np
from PIL import Image

MOD = Path(__file__).resolve().parents[2]
ASSETS = MOD / 'resources/assets/flightblocks'
SIZE = 1024
UNIT = 20           # pixels per metre
V = lambda *a: np.array(a, float)
BONES = []          # in file order
ISL = []


class Bone:
    """pivot in authored pixels. raw: ready vertices in blocks, uv in pixels of an island."""
    def __init__(s, name, parent='', pivot=(0, 0, 0), material=0, blocks=False):
        s.name, s.parent, s.material = name, parent.name if isinstance(parent, Bone) else parent, material
        s.pivot, s.blocks, s.ch, s.raw = V(*pivot), blocks, [], []
        BONES.append(s)


LIVERIES = 2
class Island:
    __slots__=('w','h','img','x','y','frame')
def frame(pts,side,axis=None):
    n=np.zeros(3)
    for i in range(len(pts)): n+=np.cross(pts[i]-pts[0],pts[(i+1)%len(pts)]-pts[0])
    n/=np.linalg.norm(n)+1e-9
    a=axis if axis is not None and abs(axis@n)<.9 else V(0,0,1) if abs(n[2])<.9 else V(1,0,0)
    u=a-n*(a@n);u/=np.linalg.norm(u);v=np.cross(n,u)
    # canonical v direction: downwards, or outwards for flat faces
    if abs(n[2])<.9:
        if abs(n[1])>.8: want=V(side or 1,0,0)
        else: want=V(0,-1,0)
        if v@want<0: v=-v
    else:
        if v[1]>0:v=-v
    return n,u,v
def make_island(pts,fn,mat_,side,uvframe=None,pad=1):
    pts=np.asarray(pts,float);n,u,v=uvframe or frame(pts,side)
    U=pts@u;W=pts@v;u0=math.floor(U.min()+1e-6);v0=math.floor(W.min()+1e-6)
    w=max(1,math.ceil(U.max()-u0-1e-6));h=max(1,math.ceil(W.max()-v0-1e-6))
    ii,jj=np.meshgrid(np.arange(-pad,w+pad),np.arange(-pad,h+pad));
    uu=u0+ii+.5;vv=v0+jj+.5;d=pts[0]@n
    P=uu[...,None]*u+vv[...,None]*v+d*n
    # signed distance to polygon edges (inside positive)
    q=np.stack([U,W],1);ar=sum(q[i][0]*q[(i+1)%len(q)][1]-q[(i+1)%len(q)][0]*q[i][1] for i in range(len(q)))
    E=[]
    for i in range(len(q)):
        e=q[(i+1)%len(q)]-q[i];L=np.linalg.norm(e)
        if L<1e-6:continue
        nn=np.array([-e[1],e[0]])/L*(1 if ar>0 else -1)
        E.append((uu-q[i][0])*nn[0]+(vv-q[i][1])*nn[1])
    c=dict(P=P,n=n,u=uu,v=vv,E=np.array(E),side=side,mat=mat_,w=w,h=h,q=q)
    img=np.concatenate([fn(dict(c,livery=k)) for k in range(LIVERIES)],-1)
    I=Island();I.w=w+2*pad;I.h=h+2*pad;I.img=np.clip(img,0,255).astype(np.uint8);I.x=I.y=0
    ISL.append(I);I.frame=(u,v,u0-pad,v0-pad);return I,np.stack([U-u0+pad,W-v0+pad],1)
class Mesh:
    def __init__(s,name,group,mat_='skin',side=0):
        s.name=name;s.g=group;s.mat=mat_;s.side=side;s.axis=None;s.F=[];s.src={};group.ch.append(s)
    def cut(s,poly,holes,mat=None):
        """Flat polygon in XZ (constant Y) with rectangular holes. All pieces share the paint of the whole."""
        poly=[V(*p) for p in poly];y=poly[0][1];x0,x1=min(p[0] for p in poly),max(p[0] for p in poly);z0,z1=min(p[2] for p in poly),max(p[2] for p in poly)
        xs=sorted({x0,x1,*[v for h in holes for v in h[:2]]});zs=sorted({z0,z1,*[v for h in holes for v in h[2:]]})
        for a,b in zip(xs,xs[1:]):
            for c,d in zip(zs,zs[1:]):
                if any(h[0]<=a and b<=h[1] and h[2]<=c and d<=h[3] for h in holes): continue
                q=[V(a,y,c),V(b,y,c),V(b,y,d),V(a,y,d)]
                s.F.append((q,mat or s.mat));s.src[len(s.F)-1]=poly
        return s
    def f(s,*pts,mat=None):
        P=[V(*p) for p in pts];Q=[]
        for p in P:
            if not any(np.linalg.norm(p-q)<1e-3 for q in Q):Q.append(p)
        if len(Q)<3:return s
        if len(Q)>4:
            for i in range(1,len(Q)-1,2):s.f(*([Q[0]]+Q[i:i+3]),mat=mat)
            return s
        if len(Q)==4:
            n=np.cross(Q[1]-Q[0],Q[2]-Q[0]);n/=np.linalg.norm(n)+1e-9
            if abs((Q[3]-Q[0])@n)>1.2: s.f(Q[0],Q[1],Q[2],mat=mat);s.f(Q[0],Q[2],Q[3],mat=mat);return s
        if np.linalg.norm(sum(np.cross(Q[i]-Q[0],Q[i+1]-Q[0]) for i in range(1,len(Q)-1)))<.02:return s
        s.F.append((Q,mat or s.mat));return s
    def loft(s,rings,cap0=None,cap1=None,closed=True,mats=None):
        """rings ordered along +Z, points counter-clockwise seen from +Z"""
        m=len(rings[0])
        for a,b in zip(rings,rings[1:]):
            for i in range(m if closed else m-1):
                j=(i+1)%m;s.f(a[i],a[j],b[j],b[i],mat=mats[i] if mats else None)
        if cap0:s.f(*rings[0][::-1],mat=cap0)
        if cap1:s.f(*rings[-1],mat=cap1)
        return s
    def orient(s):
        vol=sum(q[0]@np.cross(q[i],q[i+1]) for q,_ in s.F for i in range(1,len(q)-1))
        return s.flip() if vol<0 else s
    def slab(s,rows,mp,closed=True):
        """rows=[(span,[chord..],[half thickness..])]; mp(span,chord,offset)->xyz"""
        R=[[mp(t,c,h) for c,h in zip(C,H)]+[mp(t,c,-h) for c,h in list(zip(C,H))[::-1]] for t,C,H in rows]
        m=len(R[0])
        for a,b in zip(R,R[1:]):
            for i in range(m): j=(i+1)%m;s.f(a[i],a[j],b[j],b[i])
        k=m//2
        for r,fl in((R[0],1),(R[-1],0)):
            for i in range(k-1):
                q=[r[i],r[i+1],r[m-2-i],r[m-1-i]];s.f(*(q[::-1] if fl else q))
        return s.orient()
    def flip(s): s.F=[(q[::-1],m) for q,m in s.F];return s
    def mirror(s,group,name=None):
        m=Mesh(name or s.name,group,s.mat,-s.side);m.F=[([p*V(-1,1,1) for p in q][::-1],t) for q,t in s.F];return m


def box(name, bone, a, b, mat_='skin', side=0, rot=None, org=None, skip=''):
    """Cube as a mesh. skip: faces never seen, letters of NSEWUD."""
    a, b = np.minimum(V(*a), V(*b)), np.maximum(V(*a), V(*b))
    (x0, y0, z0), (x1, y1, z1) = a, b
    m = Mesh(name, bone, mat_, side)
    faces = dict(N=[(x1,y1,z0),(x1,y0,z0),(x0,y0,z0),(x0,y1,z0)], S=[(x0,y1,z1),(x0,y0,z1),(x1,y0,z1),(x1,y1,z1)],
                 E=[(x1,y1,z1),(x1,y0,z1),(x1,y0,z0),(x1,y1,z0)], W=[(x0,y1,z0),(x0,y0,z0),(x0,y0,z1),(x0,y1,z1)],
                 U=[(x0,y1,z0),(x0,y1,z1),(x1,y1,z1),(x1,y1,z0)], D=[(x0,y0,z1),(x0,y0,z0),(x1,y0,z0),(x1,y0,z1)])
    for k, q in faces.items():
        if k in skip: continue
        q = np.array(q, float)
        if rot:
            x, y, z = [math.radians(t) for t in rot]; c, s_ = math.cos, math.sin
            R = np.array([[c(z),-s_(z),0],[s_(z),c(z),0],[0,0,1]]) @ np.array([[c(y),0,s_(y)],[0,1,0],[-s_(y),0,c(y)]]) @ np.array([[1,0,0],[0,c(x),-s_(x)],[0,s_(x),c(x)]])
            o = V(*(org if org is not None else (a+b)/2)); q = (q-o)@R.T+o
        m.F.append((list(q), mat_))
    return m


def octo(cx, cy, r, z, n=8, ph=.5):
    return [(cx+r*math.cos(2*math.pi*(i+ph)/n), cy+r*math.sin(2*math.pi*(i+ph)/n), z) for i in range(n)]


def full(half, z):
    """Half profile listed top to bottom on +X. Counter-clockwise ring seen from +Z."""
    return [(-x, y, z) for x, y in half]+[(x, y, z) for x, y in half][::-1]


def read_mesh(data):
    d = io.BytesIO(gzip.decompress(data)); u = lambda f: struct.unpack(f, d.read(struct.calcsize(f)))
    name = lambda: d.read(u('>H')[0]).decode(); out = {}
    for _ in range(u('>i')[0]):
        n, p = name(), name(); *pv, m, c = u('>3fii')
        out[n] = [p, np.array(pv), m, np.frombuffer(d.read(36*c), '>f4').reshape(-1, 9).astype(float)]
    return out


def revision(path, rev):
    return subprocess.check_output(['git', 'show', f'{rev}:NeoForge/Standalone/{path}'], cwd=MOD)


class Donor:
    """Parts of an earlier airframe, repacked with the pixels that they use."""
    def __init__(s, model, liveries, rev):
        s.parts = read_mesh(revision(f'resources/assets/flightblocks/aircraft/{model}.mesh', rev))
        s.tex = [np.asarray(Image.open(io.BytesIO(revision(f'resources/assets/flightblocks/textures/bedrock/vehicle/{k}.png', rev))).convert('RGBA')) for k in liveries]
        s.cells = {}

    def island(s, uv):
        lo = np.clip(np.floor(uv.min(0)+1e-3), 0, SIZE-1).astype(int); hi = np.clip(np.ceil(uv.max(0)-1e-3), lo+1, SIZE).astype(int)
        key = (*lo, *hi)
        if key not in s.cells:
            I = Island(); I.w, I.h = hi-lo+2; X = np.clip(np.arange(lo[0]-1, hi[0]+1), lo[0], hi[0]-1); Y = np.clip(np.arange(lo[1]-1, hi[1]+1), lo[1], hi[1]-1)
            I.img = np.concatenate([t[np.ix_(Y, X)] for t in s.tex], -1); I.x = I.y = 0; ISL.append(I); s.cells[key] = I
        return s.cells[key], lo-1

    def take(s, name, move=(0, 0, 0), shape=None, parent=None, pivot=None, rename=None, keep=None):
        """shape: function on an array of points in blocks, applied before move."""
        p, pv, m, v = s.parts[name]; v = v.copy(); move = V(*move)
        if keep is not None and len(v): v = v.reshape(-1, 4, 9); v = v[[keep(q) for q in v]].reshape(-1, 9)
        f = shape or (lambda q: q)
        if len(v): v[:, :3] = f(v[:, :3])+move
        b = Bone(rename or name, p if parent is None else parent, f(pv[None])[0]+move if pivot is None else pivot, m, True)
        for q in v.reshape(-1, 4, 9):
            if m == 0:
                I, lo = s.island(q[:, 3:5]*SIZE); b.raw.append((q, I, q[:, 3:5]*SIZE-lo))
            else: b.raw.append((q, None, q[:, 3:5]))
        return b


def pack():
    seen, uniq = {}, []
    for I in ISL:
        k = (I.w, I.h, I.img.tobytes()); I.x = seen.get(k)
        if I.x is None: seen[k] = I; uniq.append(I)
    pos = {}; x = y = h = 0
    for I in sorted(uniq, key=lambda i: (-i.h, -i.w)):
        if x+I.w > SIZE: x, y, h = 0, y+h, 0
        h = h or I.h; pos[id(I)] = (x, y); x += I.w
    if y+h > SIZE: raise SystemExit(f'atlas overflow {y+h}')
    n = uniq[0].img.shape[2]//4; tex = np.zeros((SIZE, SIZE, 4*n), np.uint8)
    for I in uniq: X, Y = pos[id(I)]; tex[Y:Y+I.h, X:X+I.w] = I.img
    for I in ISL: I.x, I.y = pos[id(I)] if I.x is None else pos[id(I.x)]
    print(f'atlas rows {y+h}, islands {len(uniq)}'); return [tex[..., 4*k:4*k+4] for k in range(n)]


def hood_wall(mesh, offset, rows):
    """Wall behind the seat, cut to the rear bow of the hood. rows: (half width, y, z) in blocks, upwards."""
    P = lambda x, y, z: (V(x, y, z)-V(*offset))*20
    for (x0, y0, z0), (x1, y1, z1) in zip(rows, rows[1:]): mesh.f(P(-x0, y0, z0), P(x0, y0, z0), P(x1, y1, z1), P(-x1, y1, z1))


def close_joints(quads):
    """Frame bars are eight-sided tubes that stop at the corner point, which leaves a notch
    on the outside of every bend. Lengthen both tubes until their outer edges meet."""
    v = [q[0] for q in quads]; bars = [v[i:i+8] for i in range(0, len(v), 8)]; assert len(v) % 8 == 0
    ends = [(np.mean([q[0] for q in b], 0), np.mean([q[3] for q in b], 0)) for b in bars]; moved = []
    for i, b in enumerate(bars):
        r = np.linalg.norm(b[0][0]-ends[i][0])
        for e in (0, 1):
            d = ends[i][e]-ends[i][1-e]; d = d/np.linalg.norm(d); grow = 0
            for j in range(len(bars)):
                for k in (0, 1):
                    if j == i or np.linalg.norm(ends[j][k]-ends[i][e]) > r*.8: continue
                    o = ends[j][1-k]-ends[j][k]; c = np.clip(d@o/np.linalg.norm(o), -1, 1)      # 1 when the frame runs straight on
                    if c < .9998: grow = max(grow, r*min(.9, math.sqrt((1-c)/(1+c+1e-6))))
            moved.append((b, e, d*grow))
    for b, e, d in moved:
        for q in b: q[[0, 1] if e == 0 else [2, 3]] += d


def save(model, skins, paint, offset):
    """offset in blocks, added after the pixels are divided by 20."""
    offset = V(*offset); rows = {}; shared = {}
    for b in BONES:
        out = rows.setdefault(b, [])
        for m in b.ch:
            for i, (q, mt) in enumerate(m.F):
                if i in m.src:
                    k = np.array(m.src[i]).tobytes()+mt.encode()
                    if k not in shared: shared[k] = make_island(m.src[i], paint, mt, m.side, None if m.axis is None else frame(m.src[i], m.side, m.axis))[0]
                    I = shared[k]; u, w, u0, v0 = I.frame; uv = np.stack([np.array(q)@u-u0, np.array(q)@w-v0], 1)
                else: I, uv = make_island(q, paint, mt, m.side, None if m.axis is None else frame(q, m.side, m.axis))
                n = np.zeros(3)
                for j in range(1, len(q)-1): n += np.cross(q[j]-q[0], q[j+1]-q[0])
                n /= np.linalg.norm(n)
                if len(q) == 3: q, uv = [*q, q[2]], np.concatenate([uv, uv[2:]])
                out.append((np.array(q)/UNIT+offset, I, uv, np.repeat(n[None], 4, 0), np.full(4, 0xffffff)))
        if b.name.startswith('seal_') and 'glass' in b.name and b.raw:
            quads = [(q[:, :3].copy(), I, uv, q[:, 5:8], q[:, 8]) for q, I, uv in b.raw]; close_joints(quads); out += quads; continue
        for q, I, uv in b.raw: out.append((q[:, :3], I, uv, q[:, 5:8], q[:, 8]))
    for s, t in zip(skins, pack()): Image.fromarray(t).save(ASSETS/f'textures/bedrock/vehicle/{s}.png', optimize=True)
    d = io.BytesIO(); w = lambda f, *a: d.write(struct.pack(f, *a)); w('>i', len(BONES)); total = 0
    assert len({b.name for b in BONES}) == len(BONES)
    for b in BONES:
        for t in (b.name, b.parent): w('>H', len(t)); d.write(t.encode())
        pv = b.pivot if b.blocks else b.pivot/UNIT+offset
        w('>3fii', *pv, b.material, 4*len(rows[b])); total += len(rows[b])
        for p, I, uv, n, c in rows[b]:
            if I is not None: uv = (np.asarray(uv)+[I.x, I.y])/SIZE
            for k in range(4): w('>9f', *p[k], *uv[k], *n[k], c[k])
    (ASSETS/f'aircraft/{model}.mesh').write_bytes(gzip.compress(d.getvalue(), mtime=0)); print(model, 'bones', len(BONES), 'quads', total)


def shift_mesh(path, rev, move=(0, 0, 0), limit=None, fit=None):
    """Move a complete inset, always counted from the committed original. limit(y, z): greatest half width, or None. fit(x, y, z): new place."""
    d = gzip.decompress(revision('resources/assets/flightblocks/'+path, rev)); out = bytearray(d); o = 4
    def add(at):
        v = struct.unpack_from('>3f', d, at); struct.pack_into('>3f', out, at, *(a+b for a, b in zip(v, move)))
    for _ in range(struct.unpack_from('>i', d)[0]):
        for _ in range(2): o += 2+struct.unpack_from('>H', d, o)[0]
        add(o); n = struct.unpack_from('>i', d, o+16)[0]; o += 20
        for k in range(n):
            add(o+36*k)
            if fit: struct.pack_into('>3f', out, o+36*k, *fit(*struct.unpack_from('>3f', out, o+36*k)))
            if limit:
                x, y, z = struct.unpack_from('>3f', out, o+36*k); w = limit(y, z)
                if w is not None and abs(x) > w: struct.pack_into('>f', out, o+36*k, math.copysign(w, x))
        o += 36*n
    assert o == len(d); (ASSETS/path).write_bytes(gzip.compress(bytes(out), mtime=0))
