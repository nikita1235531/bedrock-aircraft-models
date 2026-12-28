"""Landing gear and pylon parts shared by the aircraft generators. Lengths are in blocks of the finished mesh."""
import math
import numpy as np
from meshkit import Bone, Mesh, V, box


class Kit:
    def __init__(s, root, offset):
        s.root, s.offset = root, offset

    def P(s, x, y, z):
        """Blocks to authored pixels."""
        return tuple((V(x, y, z)-s.offset)*20)

    def bay(s,leg,poly,row,roof,single=0):
        """Open box above the belly and two hinged covers, or one hinged on the given side. Closed covers carry the paint of the belly."""
        x,wd,z0,z1=row;y=poly[0][1]/20+s.offset[1];X=leg*x;a,b=X-wd,X+wd
        m=Mesh('bay',Bone(f'gear_well_{leg}'),'bay');q=lambda u,h,z:s.P(u,h,z)
        m.f(q(a,roof,z0),q(b,roof,z0),q(b,roof,z1),q(a,roof,z1))
        for (u,z),(v,w) in(((a,z0),(b,z0)),((b,z0),(b,z1)),((b,z1),(a,z1)),((a,z1),(a,z0))): m.f(q(u,y,z),q(v,y,w),q(v,roof,w),q(u,roof,z))
        for side in((single,) if single else(-1,1)):
            hx=X+side*wd;g=Bone(f'move_fb_door_{leg}_0_{side}','',s.P(hx,y,(z0+z1)/2));lo,hi=sorted((X+side*(.004-wd if single else .004),hx-side*.004));e=.006
            skin_=[s.P(lo,y,z0+e),s.P(hi,y,z0+e),s.P(hi,y,z1-e),s.P(lo,y,z1-e)];m=Mesh('cover',g,'skin');m.F.append(([V(*p) for p in skin_],'skin'));m.src[0]=[V(*p) for p in poly]
            box('cover_back',g,s.P(lo,y,z0+e),s.P(hi,y+.035,z1-e),'cover',skip='D')

    def bar(s,b,p,q,w,d,mat_='gear'):
        """Square bar between two points in blocks. w across, d along the airframe."""
        p,q=V(*p),V(*q);a=(q-p)/np.linalg.norm(q-p);r=V(0,1,0) if abs(a[2])>.98 else V(0,0,1);v=r-a*(a@r);v/=np.linalg.norm(v);u=np.cross(a,v)
        ring=lambda c:[s.P(*(c+u*w*i/2+v*d*j/2)) for i,j in((-1,-1),(1,-1),(1,1),(-1,1))]
        return Mesh('bar',b,mat_).loft([ring(p),ring(q)],cap0=mat_,cap1=mat_).orient()
    def wheel(s,b,x0,x1,y,z,r):
        """Eight-sided tyre with a flat tread and a recessed green hub."""
        x0,x1=sorted((x0,x1));k=.022
        ring=lambda x,q:[s.P(x,y+q*math.sin(2*math.pi*(i+.5)/8),z+q*math.cos(2*math.pi*(i+.5)/8)) for i in range(8)]
        A=[(x0+k,.56),(x0,.62),(x0,.86),(x0+.04,1),(x1-.04,1),(x1,.86),(x1,.62),(x1-k,.56)];m=Mesh('tyre',b,'tire')
        R=[ring(x,r*q) for x,q in A]
        for i,(p,q) in enumerate(zip(R,R[1:])): m.loft([p,q],mats=['strut' if i in(0,6) else 'tire']*8)
        m.f(*R[0][::-1],mat='hub');m.f(*R[-1],mat='hub');m.orient()
        for x,t in((x0+k,-1),(x1-k,1)): box('cap',b,s.P(x+t*.03,y-r*.17,z-r*.17),s.P(x,y+r*.17,z+r*.17),'strut',skip='EW'[t>0])
    def leg_bones(s,leg,hinge,axle):
        g=Bone(f'move_gear_{leg}',s.root,s.P(*hinge));return g,Bone(f'move_fb_strut_{leg}',g,g.pivot),Bone(f'move_fb_bogie_{leg}',g,s.P(*axle))

    def pylon(k,b,s,x,y,z,rail,depth,length):
        base=y+rail;q=lambda dx,h,dz:k.P(s*x+dx,h,z+dz);L=length
        def ring(h,w,a,e): return [q(-w,h,a+w*1.5),q(0,h,a),q(w,h,a+w*1.5),q(w,h,e-w),q(0,h,e),q(-w,h,e-w)]
        m=Mesh('pylon',b,'pylon',s);A=[ring(base+.05,.062,-L*.46,L*.36),ring(base+depth*.5,.075,-L*.40,L*.35),ring(base+depth,.082,-L*.33,L*.34)]
        for a,c in zip(A,A[1:]):
            for i in range(6): j=(i+1)%6;m.f(a[i],c[i],c[j],a[j])
        m.f(*A[0]);m.orient()
        box('shoe',b,q(-.075,base+.02,-L*.48),q(.075,base+.06,L*.42),'pylon',s);box('rail',b,q(-.05,base-.018,-L*.50),q(.05,base+.022,L*.50),'metal',s)
        for t in(-.27,.22): box('clamp',b,q(-.09,base-.018,L*t-.04),q(.09,base+.062,L*t+.04),'gear',s)
