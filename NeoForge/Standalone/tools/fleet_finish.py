"""Rebake the eight flight models and ten liveries from the 0.9.15 meshes."""
import io
import flanker_finish
import subprocess
import numpy as np
from PIL import Image
from raptor_cockpit import canopy
from airframe import A, parts, root, part, face, box, cap, bridge, ring, tube, beam, plate, save
from airbrakes import load
from fleet_detail import PROFILES, clean

SOURCE = 'da32b9e8b570366f0c4e1dc9ba9147f03fcd2ee8'
STEEL, DARK, BLACK = 0x7d8c99, 0x404d59, 0x18202a


def detail(name, parent='', pivot=(0,0,0)):
    assert name not in parts and (not parent or parent in parts), (name, parent)
    part(name, pivot, parent, 3)


def simplify_exhaust(model, side):
    """Keep the original animated nozzle shell and a single dark back wall.

    The section counts are specific to the pinned source mesh. Check them
    before slicing so a changed exporter cannot silently truncate a nozzle.
    """
    jet='move_fb_jet_'+side
    if jet not in parts:
        return
    if model=='f22':
        # The rectangular duct is sealed separately. Keep its outer cuff only.
        rim=parts['rim_'+side]
        assert len(rim[3])==120*4
        rim[3]=rim[3][:32*4]
    elif model=='rafale_c':
        # Three collars, the outer shell and a flat blank behind the rim.
        v=parts[jet][3].reshape(-1,4,9)
        assert len(v)==308 and np.allclose(v[196:220,:,2],6.558)
        parts[jet][3]=v[:196].reshape(-1,9)
    elif model=='f16c':
        # Discard the raised petal overlays and internal vanes.
        v=parts[jet][3].reshape(-1,4,9)
        assert len(v)==408 and np.allclose(v[288:360,:,2],6.439,atol=.002)
        parts[jet][3]=np.concatenate([v[:120],v[216:288]]).reshape(-1,9)
    else:
        # Legacy meshes have five shell bands made from pairs of triangles.
        # Seal the liner exactly at its own vertices, including tilted outlets.
        name='pilot_rim_'+side
        v=parts[name][3].reshape(-1,4,9)
        assert len(v)==380
        parts[name][3]=v[:160].reshape(-1,9)
        del parts['detail_'+name]
        liner=v[128:160,:,:3].reshape(-1,3)
        edge=np.unique(liner[liner[:,2]<liner[:,2].mean()],axis=0)
        assert len(edge)==16,(model,side,len(edge))
        x,y,_=edge.mean(0)
        angle=np.arctan2(edge[:,1]-y,edge[:,0]-x)
        detail('rim_back_'+side,name)
        cap(edge[np.argsort(angle)],0x151b22)


def simplify_hubs():
    # Keep the tyres and axles. Replace the bolt arrays by two-tone hubs.
    for name,(parent,_,_,v) in list(parts.items()):
        if not name.startswith(('detail_move_fb_wheel_', 'detail_move_fb_aft_wheel_')):
            continue
        lo,hi=v[:,:3].min(0),v[:,:3].max(0)
        _,y,z=(lo+hi)*.5
        r=(hi[1]-lo[1])*.264
        del parts[name]
        detail(name,parent)
        for x,sign in ((lo[0],-1),(hi[0],1)):
            # Cover the coloured edge of the old wheel UV with one tyre band.
            wall=ring(x-sign*.011,y,z,r*1.72,r*1.72,12,0)
            outer=ring(x-sign*.004,y,z,r,r,12,0)
            bridge(wall,outer,0x24272b)
            inner=ring(x,y,z,r*.58,r*.58,12,0)
            bridge(outer,inner,STEEL)
            cap(inner,DARK)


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
    for i in range(5):
        h=(b-a)/5
        z=a+i*h
        u=.085+.042*(i%3)
        for t in (-1,1):
            face([(x,y+t*.053,z),(x+s*u,y+t*.074,z+.37*h),
                  (x,y+t*.053,z+h)],0x785746 if i%2 else STEEL)


def surfaces(model,s,side):
    tip='move_fb_tip_'+side
    p=parts[tip][3][:,:3]
    lo,hi=p.min(0),p.max(0)
    x,y,z=(lo+hi)/2
    z=lo[2]+(hi[2]-lo[2])*.27
    if model=="rafale_c": x-=s*.072
    detail('nav_lens_'+side,tip)
    box(x,hi[1]+.012,z,.087,.048,.161,0xff4240 if s<0 else 0x34f68b)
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


def reshape(model):
    if model=='su_34':
        # The forward face of the well doubles as the intake back wall.
        for leg in ('-1','1'):
            well=parts['gear_well_'+leg][3].reshape(-1,4,9)
            front=well[:,:,2].max(1)==well[:,:,2].min()
            assert front.sum()==1
            well[front,:,8]=0x111820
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
    elif model=='f16c':
        x=s*2.86
        detail('pylon_'+side,wing)
        plate([(x-.071,2.35,.557),(x-.071,2.35,1.757),
               (x-.071,2.08,1.527),(x-.071,2.08,.834)],(.142,0,0),STEEL)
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
    if path.stem in ('su_30','su_33'):
        flanker_finish.paint(path.stem,tex)
    Image.fromarray(tex).save(path,compress_level=8)


def build(model):
    load(model,SOURCE)
    reshape(model)
    if model=='f22':
        canopy()
    else:
        glazing(model)
    simplify_hubs()
    for s,side in [(-1,'l'),(1,'r')]:
        simplify_exhaust(model,side)
        surfaces(model,s,side)
        specific(model,s,side)
    for name,p in parts.items():
        if isinstance(p[3],list) and p[3]:
            p[3]=clean(A(p[3]))
    if model in ('su_30','su_33'):
        flanker_finish.finish(model)
    paint(root/'textures/bedrock/vehicle'/(model+'.png'))
    save(model)


if __name__=='__main__':
    for model in PROFILES:
        build(model)
    for model in ['mig_29_ua','su_24m_ua']:
        paint(root/'textures/bedrock/vehicle'/(model+'.png'))
