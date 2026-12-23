"""Fit the original MiG-29 consoles and seat to shorter cockpit wells."""
from functools import lru_cache
import gzip
import struct
import numpy as np
from airframe import A, emit, part, root
from cabin_trim import pad, paint, shade

# Forward extent, floor height and rear seat edge.
layouts = {
    'rafale_c':(-5.056,2.910,-3.96),
    'f16c':    (-4.253,2.720,-2.91),
    'su_30':   (-3.57,3.171,-2.16),
}

@lru_cache(None)
def original():
    result={}
    with gzip.open(root/'aircraft/mig_29.mesh') as f:
        def read(fmt):
            return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
        for _ in range(read('>i')[0]):
            name,parent=[f.read(read('>H')[0]).decode() for i in range(2)]
            *_,count=read('>fffii')
            raw=f.read(count*36)
            if name in ('seat_center','console_center'):
                result[name]=np.frombuffer(raw,'>f4').reshape(-1,4,9).astype(float)
    return result

def transform(q,anchor,scale,target):
    q=q.copy()
    q[:,:,:3]=(q[:,:,:3]-anchor)*scale+target
    n=q[:,:,5:8]
    n/=scale
    n/=np.maximum(np.linalg.norm(n,axis=2,keepdims=True),1e-8)
    return q

def floor(id,y,start,end,width):
    part('fine_avionics',mat=3)
    c=paint[id]
    length=end-start
    split=id=='su_30' and start < -5
    if not split:
        thickness=.002 if id=="f22" else .006
        pad(0,y-thickness/2,(start+end)/2,width,thickness,length,shade(c,.42))
    for sign in (-1,1):
        x=sign*width*(.32 if split else .221)
        if split:
            pad(x,y-.003,(start+end)/2,.155,.006,length,shade(c,.42))
        pad(x,y+.003,start+.185,width*.29,.006,.326,shade(c,.29))
        for i in range(7):
            pad(x,y+.007,start+.055+i*.042,width*.235,.002,.009,shade(c,.66))

def interior(id):
    z,y,end=layouts[id]
    if id=='su_30':
        # The front seat and both K-36 meshes are already present.
        floor(id,3.131,-5.344,-4.56,.471)
        floor(id,y,-3.50,-2.665,.515)
    else:
        height={'rafale_c':.765,'f16c':.705}[id]
        part('fine_legacy_seat')
        seat=transform(original()['seat_center'],(0,2.671,-3.803),
                       (.96,height/.832,1.),(0,y+.001,end))
        for v in seat.reshape(-1,9):
            emit(v)
        floor(id,y,z+.126,end+.012,.515)
    if id=='su_30':
        rise=.72
        scale=(1.,rise, (end-z-.16)/.512)
        console=original()['console_center']
        # Reserve the outer indicator lanes for the new switches.
        sides=transform(np.concatenate((console[6:48],console[54:102],console[108:114])),(0,2.687,-4.412),scale,(0,y,z+.15))
        switch_base=y+.167*rise/.72
        for sign in (-1,1):
            part("fine_avionics",mat=3)
            for i in range(6):
                zz=z+.20+(end-z-.27)*i/5
                xx=sign*(.353 if sign<0 else .293)
                pad(xx,switch_base+.004,zz,.029,.008,.038,0x222c34)
                pad(xx,switch_base+.011,zz,.017,.006,.023,(0x8db6bc,0xc0c9c5,0xd39847)[i%3])
        part('fine_legacy_sides')
        for v in sides.reshape(-1,9):
            emit(v)

def retain(id,name,q):
    # Drop the old seat blocks, keeping separate HUD supports and hand controls.
    if id=='su_30':
        if name=='pilot_seat':return q[:30]
        if name=='instrument_hardware':return q[q[:,:,2].mean(1)<-4]
    if name=='pilot_seat':
        if id=='rafale_c':return np.concatenate((q[24:84],q[90:]))
        if id=='f16c':return q[:0]
    if name=='console':
        if id=='rafale_c':return q[:0]
        if id=='f16c':return q[72:]
    return q
