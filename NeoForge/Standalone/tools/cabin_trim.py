"""Close cockpit furniture. Texture coordinates and moving part pivots come from the base mesh."""
import gzip,struct
import numpy as np
from airframe import A,part,face,bridge,cap,emit,root
from collections import defaultdict

paint={'mig_29':0x82959e,'mig_29_ua':0x839fb9,'su_24m':0x8b99a0,'su_24m_ua':0x849ab1,
       'su_30':0x48515f,'su_33':0x6889a8,'su_34':0x325671,'rafale_c':0x738399,'f16c':0x62707d,'f22':0x515e6b}

def shade(c,f):
    return sum(min(255,round(((c>>s)&255)*f))<<s for s in (16,8,0))

def pad(x,y,z,w,h,d,c):
    # Octagonal footprint with chamfered shoulders. Dimensions are full extents.
    r=min(w,d)*.15
    def rim(dy,inset):
        a,b=w/2-inset,d/2-inset
        return A([(x+i,y+dy,z+j) for i,j in [(a-r,b),(a,b-r),(a,-b+r),(a-r,-b),(-a+r,-b),(-a,-b+r),(-a,b-r),(-a+r,b)]])
    f=min(r*.6,h*.24)
    a,b,u,v=rim(-h/2,f),rim(-h/2+f,0),rim(h/2-f,0),rim(h/2,f)
    cap(a[::-1],shade(c,.7));bridge(a,b,shade(c,.8));bridge(b,u,c)
    bridge(u,v,shade(c,1.18));cap(v,c)

def furniture(id):
    if id not in ('su_30','su_33','rafale_c','f16c','f22'):return
    part('fine_avionics',mat=3)
    c=paint[id];dark=shade(c,.36);belt=0xb6ab8e
    # Back face, seat pan, headrest, side rack height and switch stations.
    stations={
        'rafale_c':[(-4.22,3.036,3.61,.315,3.112,[-4.82,-4.41,-4.253])],
        'f16c':[(-3.26,2.796,3.35,.32,2.954,[-4.012,-3.577,-3.383])],
        'f22':[(-4.968,3.344,3.784,.34,3.399,[-5.48,-5.27,-5.05])],
        'su_30':[(-4.24,3.21,3.79,.317,3.425,[-5.445,-5.24,-5.035]),
                 (-2.365,3.335,3.915,.317,3.55,[-3.43,-3.225,-3.02])],
        'su_33':[(-4.56,3.21,3.79,.317,3.425,[-5.445,-5.24,-5.035])]}
    for back,floor,head,x,level,rows in stations[id]:
        height=head-floor-.093
        length=.28 if id.startswith('su') else .36
        for j in range(3):
            pad(0,floor+.015,back-(j+.5)*length/3,.343,.030,length/3-.004,shade(c,.64))
            pad(0,floor+.04+(j+.5)*height/3,back,.346,height/3-.006,.045,shade(c,.56))
        pad(0,head,back,.281,.103,.057,dark)
        pad(0,head,back-.032,.226,.083,.012,shade(c,.84))
        for sign in (-1,1):
            pad(sign*.107,floor+.04+height/2,back-.03,.041,height,.015,belt)
            pad(sign*.107,floor+.14,back-.044,.059,.046,.013,0x737e83)
            pad(sign*.107,floor+.14,back-.052,.033,.019,.004,dark)
            pad(sign*.14,floor+.04,back-length*.63,.049,.019,.12,belt)
            for i,z in enumerate(rows):
                w=.096 if id=='f22' else .112
                h=.022
                pad(sign*x,level+h/2,z,w,h,.142,shade(c,.58))
                pad(sign*x,level+h+.003,z,w-.009,.006,.128,dark)
                for k in range(3):
                    for j in range(2):
                        xx=sign*x+(j-.5)*.043;zz=z+(k-1)*.040
                        accent=0xc65b42 if i==0 and k==0 else 0xbecac8 if j else 0x7bb6a5
                        pad(xx,level+h+.013,zz,.026,.014,.026,shade(c,1.1))
                        pad(xx,level+h+.026,zz,.012,.012,.018,accent)
                pad(sign*x,level+h+.008,z+.056,.065,.004,.005,0xb4c5c6)

def bevel(q):
    # A cuboid is six consecutive quads sharing exactly eight corners.
    ids,inv,counts=np.unique(q[:,:,:3].reshape(-1,3),axis=0,return_inverse=True,return_counts=True)
    if len(ids)!=8 or not np.all(counts==3):return False
    inv=inv.reshape(6,4)
    d=np.roll(q[:,:,:3],-1,axis=1)-q[:,:,:3]
    lengths=np.linalg.norm(d,axis=2)
    if lengths.min()<.002 or not np.allclose(d[:,:2],-d[:,2:],atol=1.e-5):return False
    if np.max(abs((d[:,0]*d[:,1]).sum(1)))>1e-5:return False
    edge=defaultdict(list);corners=defaultdict(list)
    for i,verts in enumerate(inv):
        for j,a in enumerate(verts):
            b=verts[(j+1)%4]
            edge[tuple(sorted((a,b)))].append((i,j))
            corners[a].append((i,j))
    if len(edge)!=12 or any(len(e)!=2 for e in edge.values()):return False
    delta=d/lengths[:,:,None]*min(.012,lengths.min()*.19)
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

def trim(id):
    path=root/'aircraft'/(id.replace('_ua','')+'.mesh')
    with gzip.open(path) as f:
        def read(fmt):return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
        for _ in range(read('>i')[0]):
            name,parent=[f.read(read('>H')[0]).decode() for i in range(2)]
            x,y,z,mat,n=read('>fffii')
            q=np.frombuffer(f.read(n*36),'>f4').reshape(-1,4,9).astype(float)
            if not n or mat not in (0,3) or not name.startswith(('pilot_seat','pilot_panel','pilot_side_consoles','seat_','console','cockpit','instrument_','move_fb_stick','move_fb_power','move_fb_panel_trim','hud_frame')):continue
            part(name,(x,y,z),parent,mat)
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
