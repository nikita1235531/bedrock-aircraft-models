"""Shared Flight Blocks mesh primitives. Coordinates are in baked model space."""
from pathlib import Path
import struct,gzip
import numpy as np
from math import sin,cos,tau

root=Path('resources/assets/flightblocks')
A=np.array
parts={}
def part(key,center=(0,0,0),parent='',mat=0):
    global current
    current=parts.setdefault(key,[parent,center,mat,[]])
def face(points,c=0xffffff,uv=None):
    v=A(points,float)
    n=np.cross(v[1]-v[0],v[2]-v[0])
    if np.linalg.norm(n)<1e-10:return
    n/=np.linalg.norm(n)
    if uv is None:
        uv=(.001,.001,.003,.003) if current[2]==0 else (.02,.02,.98,.98)
    if isinstance(uv,int):
        u=(uv%8)/8;w=(uv//8)/8
        uv=(u+.001,w+.001,u+.124,w+.124)
    if callable(uv):
        coords=[uv(*q) for q in v]
    else:
        a,b,d,e=uv
        coords=[(a,b),(d,b),(d,e),(a,e)]
    if len(v)==3 and len(coords)==3:coords.append(coords[-1])
    for p,t in zip([*v,v[-1]] if len(v)==3 else v,coords):
        current[3].append((*p,*t,*n,c))
def bridge(a,b,c,uv=None,close=True):
    for i in range(len(a) if close else len(a)-1):
        j=(i+1)%len(a)
        face([a[i],a[j],b[j],b[i]],c,uv)
def cap(r,c,uv=None):
    for i in range(1,len(r)-1):face([r[0],r[i],r[i+1]],c,uv)
def plate(r,delta,c,uv=None):
    b=A(r)+A(delta)
    # Both mirrored halves need outward normals.
    if np.dot(np.cross(A(r[1])-r[0],A(r[2])-r[0]),delta)>0:
        r=r[::-1];b=b[::-1]
    bridge(b,r,c)
    if len(r)==4:
        face(r,c,uv);face(b[::-1],c,uv)
    else:cap(r,c,uv);cap(b[::-1],c,uv)
def box(x,y,z,w,h,d,c,uv=None):
    plate([(x+i*w/2,y-h/2,z+j*d/2) for i,j in [(-1,-1),(-1,1),(1,1),(1,-1)]],(0,h,0),c,uv)
def ring(x,y,z,w,h,n=20,axis=2):
    return [A([x,y,z])+np.roll([w*cos(tau*i/n),h*sin(tau*i/n),0],axis-2) for i in range(n)]
def tube(x,y,z,r,l,c,axis=2,n=16):
    v=ring(x,y,z,r,r,n,axis)
    plate(v,np.eye(3)[axis]*l,c)
def beam(a,b,w,c):
    v=A(b)-a;u=np.cross(v,[0,1,0] if abs(v[1])<.9*np.linalg.norm(v) else [1,0,0])
    u=w*u/np.linalg.norm(u);t=np.cross(v,u)/np.linalg.norm(v)
    plate([A(a)+u*cos(i*tau/8)+t*sin(i*tau/8) for i in range(8)],v,c)
def loft(x,stations,col,uv=None,n=20):
    rings=[ring(x,y,z,w,h,n) for z,y,w,h in stations]
    for a,b in zip(rings,rings[1:]):bridge(a,b,col,uv)
    cap(rings[0][::-1],col);cap(rings[-1],col)
def save(id, folder='aircraft'):
    path = root/folder/(id+'.mesh')
    with path.open('wb') as file, gzip.GzipFile(filename='',fileobj=file,mode='wb',mtime=0) as f:
        f.write(struct.pack('>i',len(parts)))
        for name,(parent,center,mat,verts) in parts.items():
            for s in [name,parent]:f.write(struct.pack('>H',len(s))+s.encode())
            f.write(struct.pack('>3fii',*center,mat,len(verts)))
            f.write(A(verts,dtype='>f4').tobytes())
    parts.clear()
def emit(vertex):
    current[3].append(vertex)

def wheel(cx,r,z,width,steel):
    # Rounded tyre shoulders, separate bright rim and inset holes.
    profile=[(-.50,.62),(-.49,.87),(-.36,.975),(-.22,1),(.22,1),(.36,.975),(.49,.87),(.50,.62)]
    rows=[ring(cx+width*u,r,z,r*v,r*v,24,0) for u,v in profile]
    for j,(a,b) in enumerate(zip(rows,rows[1:])):
        bridge(a,b,0x1d2126 if j in (2,4) else 0x26292f)
    for t in [-1,1]:
        for rad,dist,col in [(.65,.502,0x596068),(.582,.525,0xc0c6c7),(.476,.533,0x848d94),(.25,.554,0xc3c9c7),(.123,.591,steel)]:
            tube(cx+t*width*(dist-.026),r,z,r*rad,t*.026*width,col,0,20)
        for i in range(8):
            a=tau*i/8
            tube(cx+t*width*.528,r+r*.364*cos(a),z+r*.364*sin(a),r*.069,t*.009*width,0x292f33,0,7)

def smooth_shell(verts):
    # Average normals only where adjacent skin panels meet at a shallow angle.
    v=A(verts)
    _,idx=np.unique(np.round(v[:,:3],5),axis=0,return_inverse=True)
    idx=idx.ravel()
    total=np.zeros((idx.max()+1,3))
    np.add.at(total,idx,v[:,5:8])
    mean=total[idx]
    mean/=np.maximum(np.linalg.norm(mean,axis=1,keepdims=True),1e-8)
    keep=np.sum(mean*v[:,5:8],axis=1)>.91
    v[keep,5:8]=mean[keep]
    return v
