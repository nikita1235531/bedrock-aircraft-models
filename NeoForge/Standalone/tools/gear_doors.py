"""Fit paired landing gear covers after baking the airframes and airbrakes."""
import numpy as np
from airframe import parts, part, face, root, save, gzip, struct

# Half width, outer height and longitudinal limits of each bay in baked space.
# The main bays are mirrored. Each width includes the wheel and its fork.
bays = {
    'mig_29': ((0,.30,1.81,-4.73,-2.62),(1.255,.455,1.40,-1.16,1.12)),
    'su_24m': ((0,.31,2.04,-6.12,-3.52),(1.46,.65,1.67,.25,2.72)),
    'su_30':  ((0,.39,2.18,-5.61,-2.78),(2.12,.48,2.74,.48,3.24)),
    'su_33':  ((0,.39,2.30,-5.46,-2.02),(2.12,.48,2.74,.42,3.19)),
    'su_34':  ((0,.32,2.31,-5.17,-2.97),(1.76,.59,1.50,-.54,2.22)),
    'rafale_c': ((0,.32,1.92,-4.31,-2.51),(1.115,.36,1.75,.65,2.59)),
    'f22':    ((0,.31,1.94,-6.74,-4.46),(1.73,.34,1.79,2.26,4.52)),
}


def read(model):
    with gzip.open(root/'aircraft'/(model+'.mesh')) as stream:
        def unpack(fmt):
            return struct.unpack(fmt,stream.read(struct.calcsize(fmt)))

        def string():
            return stream.read(unpack('>H')[0]).decode()

        for _ in range(unpack('>i')[0]):
            name,parent = string(),string()
            *pivot,mat,count = unpack('>fffii')
            points = np.frombuffer(stream.read(count*36),'>f4').reshape(-1,9)
            if name=="gear_mounts" and model=="su_24m":
                points=points.copy()
                points[:,1] += 1.72-points[:,1].min()
            if not name.startswith(('move_fb_door_', 'move_fb_hatch_')):
                parts[name] = [parent,pivot,mat,points]


def underside(x,z):
    # Copy the local paint from a downward facing facet, also for UA liveries.
    samples = np.vstack([v for n,(_,_,m,v) in parts.items()
                         if n.startswith(('airframe','pilot_shell_body','pilot_intake_','duct_')) and m==0])
    q = samples.reshape(-1,4,9).astype(float)
    centers = q[:,:,:3].mean(1)
    dist = (centers[:,0]-x)**2+(centers[:,2]-z)**2
    i = np.argmin(dist + 20*(q[:,0,6]>-.45) + .25*centers[:,1])
    return int(q[i,0,8]),q[i,:,3:5].mean(0)


def covers(model):
    read(model)
    for leg in (0,-1,1):
        cx,w,y,z0,z1 = bays[model][abs(leg)]
        for side in (-1,1):
            # Limit the cover to a supported hinge on narrow nacelles.
            if leg and ((model in ('su_24m','su_34') and leg==side) or
                        (model in ('su_30','su_33') and leg!=side)):
                continue
            x = leg*cx+side*w
            if leg and leg==side:
                y = {'mig_29':1.64,'f22':2.22,'rafale_c':2.065}.get(model,y)
            if leg and model in ('su_30','su_33'):
                w = .71
            paint,uv = underside(leg*cx+side*w*.5,(z0+z1)/2)
            if leg and model=='su_33':
                paint,uv = underside(.39,-4.1)
            part(f'move_fb_door_{leg}_{side}',(x,y,(z0+z1)/2))
            # Small clipped corners at the free edge and a recessed inner liner.
            outline = [(0,z0),(w-.072,z0),(w-.004,z0+.105),
                       (w-.004,z1-.105),(w-.072,z1),(0,z1)]
            def loop(h):
                return [np.array([x-side*u,y+h,z]) for u,z in outline[::side]]
            a,b = loop(-.012),loop(.015)
            for i in range(1,len(a)-1):
                face([a[0],a[i],a[i+1]],paint,lambda *_: uv)
                face([b[0],b[i+1],b[i]],0x818b93,lambda *_: uv)
            for i in range(len(a)):
                face([a[i-1],b[i-1],b[i],a[i]],0xbac0c6,lambda *_: uv)
            # Shallow inner ribs and two small hinge fittings.
            for f in (.16,.5,.84):
                z = z0+(z1-z0)*f
                for lo,hi,h,c in [(.08,.90,.017,0x9ca5ae),(.06,.17,-.014,0x808995)]:
                    if f==.5 and h<0:
                        continue
                    face([(x-side*w*u,y+h,z+offset) for u,offset in
                          [(lo,-.032),(hi,-.032),(hi,.032),(lo,.032)]],c,lambda *_: uv)
    save(model)


if __name__ == '__main__':
    for model in bays:
        covers(model)
