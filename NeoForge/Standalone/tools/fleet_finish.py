"""Rebake the eight flight models and ten liveries from the 0.9.15 meshes."""
import io
import subprocess
from math import sin, cos, tau
import numpy as np
from PIL import Image
from airframe import A, parts, root, part, face, box, cap, bridge, ring, tube, beam, plate, save
from airbrakes import load
from fleet_detail import PROFILES, clean
from gear_doors import bays

SOURCE = 'da32b9e8b570366f0c4e1dc9ba9147f03fcd2ee8'
LIGHT, STEEL, DARK, BLACK = 0xbfcbd1, 0x7d8c99, 0x404d59, 0x18202a
# Duct centre, recessed compressor plane, compressor radius, nozzle lip offset
# and outer radius in the local coordinates of each baked model.
ENGINES = {
    'mig_29': (1.15, 2.03, -3.225, .343, .32, .58),
    'su_24m': (1.54, 2.34, -3.84, .292, .34, .53),
    'su_30': (1.11, 1.99, -.38, .346, .30, .64),
    'su_33': (1.11, 1.99, -.42, .346, .30, .64),
    'su_34': (1.22, 1.965, -.61, .325, .30, .64),
    'rafale_c': (1.31, 2.21, -2.71, .302, 0, .489),
    'f16c': (0, 1.693, -3.64, .273, .02, .66),
    'f22': (1.43, 2.32, -3.48, .323, 0, .62)
}


def detail(name, parent='', pivot=(0,0,0)):
    assert name not in parts and (not parent or parent in parts), (name, parent)
    part(name, pivot, parent, 3)


def sleeve(a,b,r,c,axis=2,n=10):
    """Both ends terminate inside solid mounts. No interior discs."""
    bridge(ring(*a,r,r,n,axis),ring(*b,r,r,n,axis),c)


def annulus(x,y,z,r,inner,c,n=16):
    bridge(ring(x,y,z,r,r,n), ring(x,y,z,inner,inner,n), c)


def fan(x,y,z,r,direction):
    # Open liner with a single end face. All blades sit ahead of that face.
    def row(scale, offset):
        return ring(x,y,z+offset*direction*r,r*scale,r*scale,16)
    a,b = row(1,.32),row(.945,0)
    bridge(a,b,0x26303b)
    cap(b,0x090e14)
    bridge(row(.97,.18),row(.86,.18),DARK)
    for i in range(16):
        def point(rad,turn,depth):
            t=tau*(i+turn)/16
            return (x+r*rad*cos(t),y+r*rad*sin(t),z+direction*r*depth)
        face([point(.18,0,.03),point(.87,.64,.04),point(.87,1.35,.13),
              point(.18,.75,.1)],0x515e69 if i%2 else 0x3e4b57)
    bridge(row(.225,.02),row(.145,.245),STEEL)
    cap(row(.145,.245),DARK)


def engines(model,s,side):
    cx,cy,cz,rad,offset,r=ENGINES[model]
    if model=='f16c' and s>0:
        return
    detail('fine_compressor_'+side)
    fan(s*cx,cy,cz,rad,-1)
    port='move_fb_jet_'+side
    x,y,z=parts[port][1]
    z+=offset
    detail('fine_exhaust_'+side,port)
    if model=='f22':
        fan(x,y,6.65,.325,1)
        for t in (-1,1):
            for i in range(-3,4):
                beam((x+i*.185,y+t*.38,7.10),(x+i*.185,y+t*.29,7.64),.018,STEEL)
        return
    fan(x,y,z-.32 if model!='f16c' else z-.48,r*.66,1)
    for i in range(3):
        annulus(x,y,z-.07-i*.068,r*(.91-.034*i),r*(.821-.034*i),[STEEL,DARK,STEEL][i])
    count=20 if model=='su_30' else 16
    for i in range(count):
        def point(t,k,d):
            a=tau*(i+t)/count
            return (x+r*k*cos(a),y+r*k*sin(a),z+d)
        # Face sheets, returns and lip. Omit the buried root of each petal.
        blade=[point(.02,.993,-.237),point(.968,.993,-.237),
               point(.919,.943,.052),point(.081,.943,.052)]
        lining=[point(.02,.93,-.237),point(.968,.93,-.237),
                point(.919,.889,.052),point(.081,.889,.052)]
        face(blade,0x818993 if i%2 else 0x6a737c)
        face(lining[::-1],DARK)
        bridge(blade[1:]+blade[:1],lining[1:]+lining[:1],LIGHT,close=False)
        if model=='su_30':
            face([point(.41,1.006,-.21),point(.59,1.006,-.21),
                  point(.59,.963,-.01),point(.41,.963,-.01)],LIGHT)


def gear(model,leg):
    key=str(leg)
    strut='move_fb_strut_'+key
    bogie='move_fb_bogie_'+key
    wheel='move_fb_wheel_'+key
    start,end=[A(parts[k][1]) for k in (strut,bogie)]
    detail('fine_hydraulic_'+key,strut)
    def rod(t,dz=0):
        return start+(end-start)*t+[0,0,dz]
    beam(rod(.19),rod(.405),.085,STEEL)
    beam(rod(.405),rod(.44),.092,DARK)
    beam(rod(.44),rod(.72),.074,LIGHT)
    for t in (.26,.68):
        beam(rod(t,.05),rod(.48,.16),.024,DARK)
    beam(rod(.17,-.067),rod(.58,-.095),.015,BLACK)
    beam(rod(.58,-.095),rod(.81,-.048),.015,STEEL)
    detail('fine_rotor_'+key,wheel)
    verts=parts[wheel][3][:,:3]
    lo,hi=verts.min(0),verts.max(0)
    sign=leg or 1
    hub=parts.get('detail_wheel_'+key,parts[wheel])[3][:,0]
    x=(hub.min() if leg<0 else hub.max())+sign*.0007
    y,z=parts[wheel][1][1:]
    r=(hi[1]-lo[1])*.25
    for f,g,c in ((1,.86,DARK),(.86,.46,LIGHT),(.46,.29,STEEL)):
        bridge(ring(x,y,z,r*f,r*f,16,0),ring(x,y,z,r*g,r*g,16,0),c)
    for i in range(8):
        a=tau*i/8
        # Dark drill recesses need just one face, not capped cylinders.
        cy,cz=y+cos(a)*r*.69,z+sin(a)*r*.69
        cap(ring(x+sign*.0008,cy,cz,r*.081,r*.081,6,0),DARK)
    detail('fine_caliper_'+key,bogie)
    inset=.028 if model=='rafale_c' and not leg else .014
    box(x-sign*inset,y+r*.72,z,.047,r*.46,r*.79,DARK)
    cx,w,front,aft,_,roof,_=bays[model][int(bool(leg))]
    detail('fine_gear_plumbing_'+key,'gear_well_'+key)
    for t in (-1,1):
        x=cx*leg+t*(w-.036)
        sleeve((x,roof-.032,front),(x,roof-.032,aft),.018,STEEL,n=6)


def fracture(model,s,side):
    name='move_fb_breakcap_'+side
    if name in parts and len(parts[name][3]):
        v=parts[name][3][:,:3]
        x,y,_=(v.max(0)+v.min(0))/2
        a,b=v[:,2].min(),v[:,2].max()
    else:
        if model=='f16c':
            x,y,a,b=s*3.8,2.397,.64,2.16
        else:
            x,y,a,b=s*5.875,parts['move_fb_fold_'+side][1][1],2.27,4.59
    detail('move_fb_breakcap_torn_'+side,'move_fb_flex_'+side if model!='su_24m' else 'move_fb_sweep_'+side)
    box(x+s*.014,y,(a+b)/2,.043,.107,b-a,BLACK)
    for i in range(12):
        z=a+i*(b-a)/12
        h=(b-a)/12
        u=.065+.19*((7*i+3)%11)/10
        for t in [-1,1]:
            face([(x,y+t*.053,z),(x+s*u,y+t*(.066+.023*(i%3)),z+.37*h),
                  (x,y+t*.053,z+h)],0x785746 if i%3 else STEEL)
        if i%3==1:
            box(x+s*.08,y,z,.174,.075,.039,STEEL)
    for i,c in enumerate([0x8e482f,0x21242a,0xb3996a]):
        p=(x+s*.033,y,a+(.32+.116*i)*(b-a))
        q=(x+s*(.185+i*.037),y-.045,p[2]+.06)
        beam(p,q,.012,c)
        beam(q,(q[0]+s*.03,y-.23-i*.058,q[2]-.047),.012,c)


def surfaces(model,s,side):
    tip='move_fb_tip_'+side
    p=parts[tip][3][:,:3]
    lo,hi=p.min(0),p.max(0)
    x,y,z=(lo+hi)/2
    z=lo[2]+(hi[2]-lo[2])*.27
    if model=="rafale_c": x-=s*.072
    detail('fine_socket_'+side,tip)
    box(x,hi[1]-.014,z,.104,.056,.205,DARK)
    detail('nav_lens_'+side,tip)
    a=ring(x,hi[1]+.014,z,.094,.047,8,1)
    b=ring(x,hi[1]+.064,z,.06,.03,8,1)
    col=0xff4240 if s<0 else 0x34f68b
    bridge(a,b,col)
    cap(b,col)
    a,b,_,_,_=PROFILES[model]
    parent=('move_fb_sweep_' if model=='su_24m' else 'move_fb_flex_')+side
    detail('fine_slat_'+side,parent)
    for t in (.21,.51,.81):
        x,y,z=A(a)*(1-t)+A(b)*t
        beam((s*x,y-.022,z+.027),(s*x,y-.085,z+.31),.029,STEEL)
        tube(s*x-.057,y-.062,z+.21,.038,.114,DARK,0,8)
    for stem in ('flap','ail'):
        joint='move_fb_'+stem+'_'+side
        if joint not in parts:continue
        v=parts[joint][3][:,:3]
        detail('fine_link_'+stem+'_'+side,joint)
        for t in (.21,.74):
            x=v[:,0].min()+np.ptp(v[:,0])*t
            # Interpolate the swept hinge line along the front hull.
            a=v[v[:,0].argmin()]
            b=v[v[:,0].argmax()]
            z=min(q[2] for q in v if q[0]==a[0])*(1-t)+min(q[2] for q in v if q[0]==b[0])*t
            y=v[:,1].min()
            tube(x-.073,y,z+.055,.038,.146,DARK,0,8)
            beam((x,y-.025,z+.054),(x,y+.01,z+.295),.035,STEEL)
    fracture(model,s,side)


def skin_height(k,x,z,upper=True):
    """Project a fitting onto the actual triangulated skin, even on a slope."""
    q=parts[k][3].reshape(-1,4,9)
    a,b,c=q[:,(0,1,2,0,2,3),:3].reshape(-1,3,3).transpose(1,0,2)
    b=b-a
    c=c-a
    u,v=x-a[:,0],z-a[:,2]
    d=b[:,0]*c[:,2]-b[:,2]*c[:,0]
    d[abs(d)<1e-10]=np.nan
    i=(u*c[:,2]-v*c[:,0])/d
    j=(v*b[:,0]-u*b[:,2])/d
    h=(a[:,1]+i*b[:,1]+j*c[:,1])[(i>=-1e-6)&(j>=-1e-6)&(i+j<=1.000001)]
    if not len(h):return None
    return h.max() if upper else h.min()


def redraw_normals(q):
    n=np.cross(q[:,1,:3]-q[:,0,:3],q[:,2,:3]-q[:,0,:3])
    n/=np.maximum(np.linalg.norm(n,axis=1,keepdims=True),1.e-9)
    q[:,:,5:8]=n[:,None,:]


def glazing(model):
    key='move_fb_glass' if 'move_fb_glass' in parts else 'glass'
    v=parts[key][3]
    q=v.reshape(-1,4,9)
    # Share coordinates at UV cuts. Leave the mounting flange in place.
    pts,idx=np.unique(v[:,:3],axis=0,return_inverse=True)
    ids=idx.reshape(-1,4)
    edges=np.stack((ids,np.roll(ids,-1,axis=1)),axis=2).reshape(-1,2)
    edges=edges[edges[:,0]!=edges[:,1]]
    pairs,n=np.unique(np.sort(edges,axis=1),axis=0,return_counts=True)
    fixed=np.unique(pairs[n==1])
    links=np.concatenate([pairs,pairs[:,::-1]])
    means=np.zeros_like(pts)
    np.add.at(means,links[:,0],pts[links[:,1]])
    means/=np.maximum(1,np.bincount(links[:,0],minlength=len(pts)))[:,None]
    offset=np.clip(.18*(means-pts),-.012,.012)
    if model=='f16c':
        offset[:,1]+=.092*np.clip((pts[:,1]-3.08)/.54,0,1)**2
    offset[fixed]=0
    v[:,:3]+=offset[idx.ravel()]
    redraw_normals(q)
    avg=np.zeros_like(pts)
    np.add.at(avg,idx.ravel(),v[:,5:8])
    avg/=np.maximum(np.linalg.norm(avg,axis=1,keepdims=True),1e-9)
    normal=avg[idx.ravel()]
    ok=(normal*v[:,5:8]).sum(axis=1)>.57
    v[ok,5:8]=normal[ok]
    # A thin bow following a real cross-section of the transparent shell.
    detail('fine_arch',key)
    z=pts[:,2].max()-.138*np.ptp(pts[:,2])
    a,b=(pts+offset)[pairs].transpose(1,0,2)
    use=(a[:,2]<z)!=(b[:,2]<z)
    a,b=a[use],b[use]
    arc=a+(b-a)*((z-a[:,2])/(b[:,2]-a[:,2]))[:,None]
    centre=arc[:,1].min()
    arc=arc[np.argsort(np.arctan2(arc[:,1]-centre,arc[:,0]))]
    prev=None
    for p in arc:
        if prev is not None and np.linalg.norm(p-prev)<.072:continue
        axis=p-[0,centre,z]
        axis*=.016/max(.01,np.linalg.norm(axis))
        section=[p+axis*i+[0,0,.014*j] for i,j in [(-1,-1),(-1,1),(1,1),(1,-1)]]
        if prev is not None and np.linalg.norm(p-prev)<.55:bridge(last,section,STEEL)
        prev,last=p,section


def fittings(model):
    hull='pilot_shell_body' if 'pilot_shell_body' in parts else 'airframe'
    z={'su_24m':-8.28,'su_30':-7.38,'su_33':-7.38,'su_34':-7.58,
       'mig_29':-6.64,'rafale_c':-6.08,'f16c':-5.31,'f22':-7.54}[model]
    detail('fine_service')
    def at(x,z):
        return (x,skin_height(hull,x,z)+.009,z)
    corners=[at(i*.132,z+j*.205) for i,j in [(-1,-1),(-1,1),(1,1),(1,-1)]]
    for a,b in zip(corners,corners[1:]+corners[:1]):
        beam(a,b,.008,DARK)
    for x in (-.11,.11):
        for d in (-.16,0,.16):
            tube(*at(x,z+d),.012,.006,STEEL,1,6)
    x,y,z=at(0,z+.31)
    box(x,y,z,.097,.038,.193,STEEL)
    plate([(-.016,y,z-.076),(-.016,y+.135,z+.027),
           (-.016,y+.135,z+.078),(-.016,y,z+.08)],(.032,0,0),DARK)
    tube(0,y+.045,z-.097,.026,.076,LIGHT,2,8)


def pylons(model,s,side):
    if model=='f22':
        return
    if model=='rafale_c':
        parent='pylons_'+side
        mounts=[(2.16,1.94,.97,.07),(3.5,2.025,1.87,.07)]
    elif model=='f16c':
        parent='move_fb_flex_'+side
        mounts=[(2.86,2.08,1.147,.071)]
    else:
        parent='move_fb_extra_pylon_'+side
        v=parts[parent][3][:,:3]
        mounts=[(abs((v[:,0].min()+v[:,0].max())*.5),v[:,1].min()+.065,parts[parent][1][2],.103)]
    detail(('pylon_' if model=='f16c' else 'fine_latches_')+side,parent)
    for x,y,z,w in mounts:
        x*=s
        if model=='f16c':
            plate([(x-w,2.35,z-.59),(x-w,2.35,z+.61),(x-w,y,z+.38),
                   (x-w,y,z-.313)],(2*w,0,0),STEEL)
        box(x,y,z,2*w+.027,.045,.838,DARK)
        for t in [-1,1]:
            box(x,y+.017,z+t*.307,2*w+.054,.093,.083,STEEL)
            tube(x-w-.034,y+.026,z+t*.307,.022,2*w+.068,LIGHT,0,6)


def reshape(model):
    if model=='su_34':
        for _,_,_,v in parts.values():
            if not len(v):continue
            x,y,z=v[:,:3].T
            f=np.clip((-z-7.15)/3.8,0,1)
            x*=1+.235*np.sin(f*np.pi*.85)
            y-=(y-(2.52-.623*f))*.245*f
            z-=.19*f
            tail=np.clip((z-9.78)/2.62,0,1)
            x*=1-.132*tail
            z+=.41*tail
    elif model=='rafale_c':
        # Re-contour the two intermediate rings without touching the common
        # edge at the wing or the sealing loop at the inlet.
        for side in 'lr':
            v=parts['duct_'+side][3]
            x,y,z=v[:,:3].T
            waist=np.isclose(z,-2.55)
            neck=np.isclose(z,-1.92)
            x+=np.sign(x)*np.clip(abs(x)-1.12,0,.8)*(.08*waist+.061*neck)
            y-=np.clip(y-2.45,0,.45)*(.095*waist+.045*neck)
            redraw_normals(v.reshape(-1,4,9))
    elif model=='f16c':
        # Drop and round the chin while keeping both edges of the lip together.
        v=parts['intake'][3]
        x,y,z=v[:,:3].T
        edge=np.clip((-z-3.39)/.56,0,1)
        y-=edge*np.clip(2-y,0,.7)*.127
        x*=1+.047*edge
        z-=edge*.116*np.clip(2.06-y,0,.72)
        redraw_normals(v.reshape(-1,4,9))


def specific(model,s,side):
    wing='move_fb_flex_'+side
    if model=='su_33':
        detail('fine_hinge_'+side,'move_fb_fold_'+side)
        for z in [2.78,3.54,4.27]:
            tube(s*5.875,2.868,z-.161,.064,.322,STEEL,2,10)
            for t in [-1,1]:
                point=(s*5.875,2.868,z+t*.117)
                sleeve(A(point)-[0,0,.019],A(point)+[0,0,.019],.069,DARK)
            box(s*5.991,2.886,z,.169,.026,.188,STEEL)
        if s<0:
            detail('move_fb_hook','',(0,2.2,7.42))
            tube(-.145,2.2,7.42,.09,.29,STEEL,0,10)
            beam((0,2.2,7.42),(0,2.087,9.54),.051,DARK)
            beam((0,2.087,9.54),(0,1.955,9.39),.057,STEEL)
            tube(-.1,1.95,9.386,.056,.2,DARK,0,8)
    elif model=='su_30':
        # Short separate foreplanes on transverse trunnions.
        detail('move_fb_canard_'+side,'',(s*1.215,2.904,-2.7))
        tube(s*1.025,2.904,-2.7,.126,s*.374,STEEL,0,10)
        plate([(s*1.245,2.904,-3.29),(s*2.9,2.92,-2.061),
               (s*2.76,2.92,-1.805),(s*1.245,2.904,-2.207)],(0,-.071,0),0x48515e)
        plate([(s*1.41,2.911,-3.12),(s*2.844,2.925,-2.047),
               (s*2.829,2.925,-2.006),(s*1.41,2.911,-3.07)],(0,-.015,0),0xc86a32)
        beam((s*1.59,2.906,-2.91),(s*1.59,2.906,-2.13),.008,0x2d3542)
        beam((s*1.296,2.849,-3.097),(s*1.296,2.849,-2.374),.047,DARK)
    elif model=='su_24m':
        p='move_fb_sweep_'+side
        detail('fine_sweep_'+side,p)
        # A low sector cover at the wing root. The telescoping link remains
        # on the rotating side of the joint, following the sweep deformation.
        x,z=s*2.854,2.143
        rows=[ring(x,y,z,r,r,16,1) for y,r in
              [(3.006,.25),(3.031,.235),(3.04,.205),(3.04,.116),(3.056,.109)]]
        for a,b,col in zip(rows,rows[1:],[DARK,STEEL,0x939fa9,DARK]):
            bridge(a,b,col)
        cap(rows[-1],LIGHT)
        for t in (-1,1):
            a=(x+s*.201,3.032,z+t*.073)
            b=(x+s*.505,3.031,z+.212+t*.088)
            c=(x+s*.699,3.012,z+.326+t*.095)
            beam(a,b,.026,STEEL)
            beam(b,c,.018,DARK)
            box(*c,.082,.041,.093,STEEL)
    elif model=='mig_29':
        for i in range(5):
            z=-2.95+.179*i
            def top(x):
                return max(skin_height('pilot_'+k+'_'+side,s*x,z) or 0
                           for k in ('fairing','wing','intake'))
            y=max(top(.93),top(1.34),2.795) + .008
            detail('fine_slot_'+side+str(i))
            box(s*1.135,y-.028,z,.494,.056,.16,DARK)
            detail('move_fb_louvre_'+str(i)+'_'+side,'',(s*1.135,y+.029,z-.073))
            box(s*1.135,y+.034,z,.465,.023,.144,0xa9bbc4)
    elif model=='f22':
        detail('fine_bay_rail_'+side,'weapons_well')
        for centre in (-.91,0,.91):
            x=centre+s*.216
            box(x,2.377,-.15,.095,.07,3.84,DARK)
            for z in (-1.35,.96):
                box(x,2.32,z,.155,.091,.149,STEEL)
            k='move_bay_'+str((0,-.91,.91).index(centre))+'_'+side
            # Bake the reinforcement into the leaf so the collision sweep and
            # the opening animation use precisely the same geometry.
            parts[k][3]=list(parts[k][3])
            part(k)
            for z in (-1.91,-.9,.45,1.64):
                box(x,1.638,z,.318,.023,.077,0x89969f, (.001,.001,.003,.003))
            parts[k][3]=A(parts[k][3])
            part('fine_bay_rail_'+side)


def paint(path):
    data=subprocess.check_output(['git','show',SOURCE+':NeoForge/Standalone/'+str(path)])
    tex=np.array(Image.open(io.BytesIO(data)).convert('RGBA'))
    # Only quantise paint. Preserve alpha cutouts, insignia, panel seams,
    # glass, stencils and UV boundaries. Match adjacent pixels in 4x4 cells.
    rgb=tex[:,:,:3].astype(np.int16)
    groups=rgb.reshape(257,4,257,4,3)
    mean=groups.mean((1,3)).round().astype(np.int16)
    def expand(v):
        return v.repeat(4,0).repeat(4,1)
    target=expand(mean)
    eligible=((abs(rgb-target).max(2)<16)&(rgb.min(2)>54)&(rgb.max(2)<231)
              &(np.ptp(rgb,axis=2)<113)&(tex[:,:,3]==255))
    # Two scales of pixel clusters, aligned to the same grid on all liveries.
    a,b=np.indices(mean.shape[:2])
    d=(np.sin(a*.243+b*.331)+np.sin(b*.53-a*.19)+np.cos(a*.88+b*.37))
    light=expand(np.rint(d*.85).astype(np.int16)*3)
    brightness=target.mean(2).astype(np.int16)
    step=target+(((brightness+4)//8)*8-brightness+light)[:,:,None]
    step=np.where((rgb.min(2)>165)[:,:,None],np.maximum(166,step),step)
    tex[eligible,:3]=np.clip(step[eligible],0,255)
    Image.fromarray(tex).save(path,compress_level=8)


def build(model):
    load(model,SOURCE)
    reshape(model)
    glazing(model)
    fittings(model)
    for leg in [-1,0,1]:
        gear(model,leg)
    for s,side in [(-1,'l'),(1,'r')]:
        engines(model,s,side)
        surfaces(model,s,side)
        pylons(model,s,side)
        specific(model,s,side)
    for name,p in parts.items():
        if isinstance(p[3],list) and p[3]:
            p[3]=clean(A(p[3]))
    save(model)


if __name__=='__main__':
    for model in PROFILES:
        build(model)
    for model in [*PROFILES,'mig_29_ua','su_24m_ua']:
        paint(root/'textures/bedrock/vehicle'/(model+'.png'))
