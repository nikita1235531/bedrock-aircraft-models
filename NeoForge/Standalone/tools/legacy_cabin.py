"""Fit the floor and retain stock HUD supports in the shorter cockpit wells."""
import numpy as np
from airframe import part
from cabin_trim import pad, paint, shade

# Forward extent, floor height and rear seat edge.
layouts = {
    'rafale_c':(-5.056,2.910,-3.96),
    'f16c':    (-4.253,2.720,-2.91),
    'su_30':   (-3.57,3.171,-2.16),
}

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
        floor(id,3.131,-5.344,-4.56,.471)
        floor(id,y,-3.50,-2.159,.515)
    else:
        floor(id,y,z+.126,end+.012,.515)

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
