"""Close cockpit furniture. Texture coordinates and moving part pivots come from the base mesh."""
import gzip,struct
import numpy as np
from airframe import A,part,face,bridge,cap,emit,root
from collections import defaultdict

# Shared graphite finish. Instrument faces use the live display atlas.
CHARCOAL, SLATE, EDGE = 0x14171b, 0x2b3137, 0x515b63
KEY, INK = 0x77848d, 0xb4bfc3
RED, AMBER = 0xad4236, 0xc48e38
BEZEL = 0x242a30

def key_size(w,h,edge,count):
    # Keep the short end on the rail, and leave space between adjacent keys.
    return min(.76*edge,.65*(min(w,h)-2*edge)/count),.44*edge

paint={'mig_29':0x495258,'mig_29_ua':0x47535d,'su_24m':0x465158,'su_24m_ua':0x45535e,
       'su_30':0x465259,'su_33':0x46535e,'su_34':0x45525a,'rafale_c':0x454e56,'f16c':0x454e56,'f22':0x454e56}

def shade(c,f):
    return sum(min(255,round(((c>>s)&255)*f))<<s for s in (16,8,0))

def rectangular_frame(rect,edge,depth,lip,ink):
    """Continuous straight rails with a light top and left edge."""
    front=rect(0,depth)
    bridge(rect(0,0),front,0x151b21)
    border=rect(edge*.18,depth)
    for i in range(4):
        j=(i+1)%4
        face([front[i],front[j],border[j],border[i]],
             shade(ink,1.85 if i<2 else .60))
    inside=rect(edge,depth)
    bridge(border,inside,ink)
    window=rect(edge*1.14,depth-lip)
    bridge(inside,window,0x10161c)
    return window


def pad(x,y,z,w,h,d,c):
    # Octagonal footprint with chamfered shoulders. Dimensions are full extents.
    r=min(w,d)*.08
    def rim(dy,inset):
        a,b=w/2-inset,d/2-inset
        return A([(x+i,y+dy,z+j) for i,j in [(a-r,b),(a,b-r),(a,-b+r),(a-r,-b),(-a+r,-b),(-a,-b+r),(-a,b-r),(-a+r,b)]])
    f=min(r*.6,h*.24)
    a,b,u,v=rim(-h/2,f),rim(-h/2+f,0),rim(h/2-f,0),rim(h/2,f)
    cap(a[::-1],shade(c,.7));bridge(a,b,shade(c,.8));bridge(b,u,c)
    bridge(u,v,shade(c,1.18));cap(v,c)

def furniture(id):
    if id!='su_33':return
    part('fine_avionics',mat=3)
    c=paint[id];dark=shade(c,.36)
    x,level=.317,3.425
    for sign in (-1,1):
        for i,z in enumerate((-5.405,-5.24,-5.035)):
            w=.112
            h=.022
            pad(sign*x,level+h/2,z,w,h,.142,shade(c,.58))
            pad(sign*x,level+h+.003,z,w-.009,.006,.128,dark)
            for k in range(3):
                for j in range(2):
                    xx=sign*x+(j-.5)*.043;zz=z+(k-1)*.040
                    accent=KEY if k==0 else EDGE
                    pad(xx,level+h+.013,zz,.028,.014,.026,SLATE)
                    pad(xx,level+h+.024,zz,.018,.008,.011,accent)
            pad(sign*x,level+h+.008,z+.057,.065,.004,.003,KEY)

def bevel(q):
    # A cuboid is six consecutive quads sharing exactly eight corners.
    ids,inv,counts=np.unique(q[:,:,:3].reshape(-1,3),axis=0,return_inverse=True,return_counts=True)
    if len(ids)!=8 or not np.all(counts==3):return False
    inv=inv.reshape(6,4)
    d=np.roll(q[:,:,:3],-1,axis=1)-q[:,:,:3]
    lengths=np.linalg.norm(d,axis=2)
    if lengths.min()<.014 or not np.allclose(d[:,:2],-d[:,2:],atol=1.e-5):return False
    if np.max(abs((d[:,0]*d[:,1]).sum(1)))>1e-5:return False
    edge=defaultdict(list);corners=defaultdict(list)
    for i,verts in enumerate(inv):
        for j,a in enumerate(verts):
            b=verts[(j+1)%4]
            edge[tuple(sorted((a,b)))].append((i,j))
            corners[a].append((i,j))
    if len(edge)!=12 or any(len(e)!=2 for e in edge.values()):return False
    delta=d/lengths[:,:,None]*min(.006,lengths.min()*.1)
    q=q.copy()
    q[:,:,:3]+=delta-np.roll(delta,1,axis=1)
    for vertex in q.reshape(-1,9):emit(vertex)
    def join(indices):
        points=A([q[i,j,:3] for i,j in indices])
        if np.dot(np.cross(points[1]-points[0],points[2]-points[0]),points.mean(0)-ids.mean(0))<0:
            points=points[::-1]
        i,j=indices[0]
        u,v=q[i,:,3:5].mean(0)
        face(points,int(q[i,j,8]),(u,v,u,v))
    for a,b in edge:
        join([next(p for p in corners[key] if p[0]==i) for i,order in zip([e[0] for e in edge[a,b]],[(a,b),(b,a)]) for key in order])
    for group in corners.values():join(group)
    return True

def trim(id,retain):
    path=root/'aircraft'/(id.replace('_ua','')+'.mesh')
    with gzip.open(path) as f:
        def read(fmt):return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
        for _ in range(read('>i')[0]):
            name,parent=[f.read(read('>H')[0]).decode() for i in range(2)]
            x,y,z,mat,n=read('>fffii')
            q=np.frombuffer(f.read(n*36),'>f4').reshape(-1,4,9).astype(float)
            if not n or mat not in (0,3) or not name.startswith(('pilot_seat','pilot_panel','pilot_side_consoles','seat_','console','cockpit','instrument_','move_fb_stick','move_fb_power','move_fb_panel_trim','hud_frame','move_fb_ready')):continue
            part(name,(x,y,z),parent,mat)
            q=retain(id,name,q)
            for a in q:
                for v in a:
                    color=int(v[8])
                    if max((color>>s)&255 for s in (0,8,16))-min((color>>s)&255 for s in (0,8,16))<55:
                        v[8]=shade(paint[id],.34+(color&255)/186)
            i=0
            while i<len(q):
                if i+6<=len(q) and bevel(q[i:i+6]):i+=6
                else:
                    for vertex in q[i]:emit(vertex)
                    i+=1
