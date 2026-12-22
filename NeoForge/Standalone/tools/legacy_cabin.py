"""Fit the original MiG-29 instruments and seat to shorter cockpit wells."""
from functools import lru_cache
import gzip
import struct
import numpy as np
from airframe import A, emit, part, root
from raptor_cockpit import WIDTH as RAPTOR_WIDTH, console_body, instrument_hood
from cabin_trim import pad, paint, shade

# Centre of instrument brow, width/height/depth factors, floor, rear seat edge.
layouts = {
    'f22':     ((0,3.434,-5.70), (1.05,.446,.51), 3.248,-4.68),
    'rafale_c':((0,3.302,-5.056), (.914,.79,.403),2.910,-3.96),
    'f16c':    ((0,3.120,-4.253), (.754,.79,.43), 2.720,-2.91),
    'su_30':   ((0,3.873,-3.57), (1.04,1.,.20), 3.171,-2.16),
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
            if name in ('pilot_panel','move_fb_panel_trim','move_fb_displays','seat_center','console_center'):
                result[name]=np.frombuffer(raw,'>f4').reshape(-1,4,9).astype(float)
    return result

def transform(q,anchor,scale,target):
    q=q.copy()
    q[:,:,:3]=(q[:,:,:3]-anchor)*scale+target
    n=q[:,:,5:8]
    n/=scale
    n/=np.maximum(np.linalg.norm(n,axis=2,keepdims=True),1e-8)
    return q

def panel(id):
    target,scale,_,_=layouts[id]
    def fit(q):
        return transform(q,(0,3.297,-5.13),scale,target)
    src=original()
    # Omit the side walls and the donor's long centre pedestal.
    q=src['pilot_panel']
    part('fine_legacy_panel')
    for section in (q[:492],q[498:636],q[744:768],src['move_fb_panel_trim'][:480]):
        for vertex in fit(section).reshape(-1,9):
            emit(vertex)
    return fit(src["move_fb_displays"])

def floor(id,y,start,end,width):
    part('fine_avionics',mat=3)
    c=paint[id]
    length=end-start
    split=id=='su_30' and start < -5
    if not split:
        pad(0,y-.003,(start+end)/2,width,.006,length,shade(c,.42))
    for sign in (-1,1):
        x=sign*width*(.32 if split else .221)
        if split:
            pad(x,y-.003,(start+end)/2,.155,.006,length,shade(c,.42))
        pad(x,y+.003,start+.185,width*.29,.006,.326,shade(c,.29))
        for i in range(7):
            pad(x,y+.007,start+.055+i*.042,width*.235,.002,.009,shade(c,.66))

def interior(id):
    (_,_,z),_,y,end=layouts[id]
    width=RAPTOR_WIDTH if id=='f22' else 1.
    if id=='su_30':
        # The front seat and both K-36 meshes are already present.
        floor(id,3.131,-5.344,-4.56,.471)
        floor(id,y,-3.50,-2.665,.515)
    else:
        height={'f22':.565,'rafale_c':.765,'f16c':.705}[id]
        part('fine_legacy_seat')
        seat=transform(original()['seat_center'],(0,2.671,-3.803),
                       (1.06 if id=='f22' else .96,height/.832,1.),(0,y+.001,end))
        for v in seat.reshape(-1,9):
            emit(v)
        floor(id,y,z+.126,end+.012,.515*width)
    if id in ('su_30','f22'):
        scale=(width,.72, (end-z-.16)/.512)
        console=original()['console_center']
        # Reserve the outer indicator lanes for the new switches.
        sides=transform(np.concatenate((console[6:48],console[54:102],console[108:114])),(0,2.687,-4.412),scale,(0,y,z+.15))
        for sign in (-1,1):
            part("fine_avionics",mat=3)
            for i in range(6):
                zz=z+.20+(end-z-.27)*i/5
                xx=sign*width*(.353 if sign<0 else .293)
                pad(xx,y+.171,zz,.029,.008,.038,0x222c34)
                pad(xx,y+.178,zz,.017,.006,.023,(0x8db6bc,0xc0c9c5,0xd39847)[i%3])
        part('fine_legacy_sides')
        if id=='f22':
            # Each console begins with six faces of its rectangular base.
            left,right=np.split(sides,2)
            for bank in (left,right):
                console_body(bank[:6])
            sides=np.concatenate((left[6:],right[6:]))
            instrument_hood()
            part('fine_legacy_sides')
        for v in sides.reshape(-1,9):
            emit(v)

def retain(id,name,q):
    # Drop the old seat blocks, keeping separate HUD supports and hand controls.
    if id=='su_30':
        if name=='pilot_seat':return q[:30]
        if name=='instrument_hardware':return q[q[:,:,2].mean(1)<-4]
    if name=='pilot_seat':
        if id=='f22':return np.concatenate((q[42:62],q[110:130]))
        if id=='rafale_c':return np.concatenate((q[24:84],q[90:]))
        if id=='f16c':return q[:0]
    if name=='console':
        if id=='rafale_c':return q[:0]
        if id=='f16c':return q[72:]
    return q
