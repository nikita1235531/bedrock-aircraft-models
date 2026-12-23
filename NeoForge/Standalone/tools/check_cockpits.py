"""Check rendered cockpit inserts against the effective (overridden) hull."""
from cabin_lining import stations
from check_rafale import mesh, check, rotate, pierces
import numpy as np


# Jet.eye coordinates in baked space. Rafale gear settlement cancels out
# between the passenger transform and the hull transform.
eyes={
    'mig_29':[(0,3.478,-4.418)],
    'su_24m':[(x,3.572,-5.54) for x in (-.338,.338)],
    'su_30':[(0,3.91,-4.935),(0,4.035,-3.06)],
    'su_33':[(0,3.91,-4.935)],
    'f22':[(0,3.55,-5.22)],
    'rafale_c':[(0,3.54,-4.42)],
    'f16c':[(0,3.38,-3.56)],
    'su_34':[(x,3.47,-4.62) for x in (-.20,.20)],
}

def sightlines(model,hull,materials,screen):
    # A degenerate triangle supplies both directions of the same ray.
    # Sample every live triangle, including the analogue instrument fans.
    base=model.replace('_ua','')
    for index,eye in enumerate(eyes[base]):
        targets=hull[screen][1].mean(1)
        if base=='su_30':
            # The tandem seats have separate displays on the same mesh.
            targets=targets[(targets[:,2]>-4)==bool(index)]
        assert len(targets), (model,eye,'missing instruments')
        rays=np.array([[eye,p,p] for p in targets])
        low,high=rays.min(1),rays.max(1)
        for key,(_,tri) in hull.items():
            if materials[key] in (1,2) or not len(tri):
                continue
            lo,hi=tri.min(1),tri.max(1)
            near=((lo<=high.max(0))&(hi>=low.min(0))).all(1)
            t=tri[near]
            i,j=np.where(((low[:,None]<=hi[near])&(high[:,None]>=lo[near])).all(2))
            assert not pierces(rays[i],t[j]),(model,eye,key,'obstructed instrument')


def clearance(label, triangles, obstacles):
    assert np.isfinite(triangles).all(), label
    lo, hi = triangles.min((0, 1)), triangles.max((0, 1))
    for name, (_, b) in obstacles.items():
        if not len(b):
            continue
        low, high = b.min(1), b.max(1)
        mask = ((high >= lo) & (low <= hi)).all(1)
        b, low, high = b[mask], low[mask], high[mask]
        if not len(b):
            continue
        for i in range(0, len(triangles), 128):
            group = triangles[i:i+128]
            mask = ((high >= group.min((0, 1))) & (low <= group.max((0, 1)))).all(1)
            check(label, group, {name: b[mask]})


def closed(name,tri):
    # In the baked stream each 8-sided pad has 12 padded cap triangles
    # and eight side quads. Verify opposite edge windings per solid, even
    # where two adjacent pads touch.
    assert np.isfinite(tri).all(), name
    groups=tri.reshape(-1,40,3,3)
    for group in groups:
        real=group[(group[:,1]!=group[:,2]).any(1)]
        assert len(real)==28, name
        edges=set()
        for a,b,c in real:
            for u,v in ((a,b),(b,c),(c,a)):
                pair=(u.tobytes(),v.tobytes())
                assert pair not in edges, name
                edges.add(pair)
        assert all((v,u) in edges for u,v in edges), name


def footwells(model,hull):
    front_edges={'mig_29':-5.1,'su_24m':-6.4,'su_30':-5.68,'su_33':-5.68,
                 'su_34':-5.25,'rafale_c':-5.06,'f16c':-4.25,'f22':-5.8}
    tri=np.concatenate([q for k,(p,q) in hull.items() if not k.startswith(('gear_','move_fb_door_','move_fb_wheel_','move_fb_bogie_'))])
    for j,(cx,y,z,w,h,d) in enumerate(stations[model]):
        front=front_edges[model] if model!='su_30' or j==0 else -3.49
        # project into a rectangular grid between the inner footwell and the end of the seat
        xz=np.mgrid[cx-w*.49:cx+w*.49:37j,front+.045:z-.015:81j].reshape(2,-1).T
        low,high=tri.min(1),tri.max(1)
        mask=((high>=[cx-w/2,y-.30,front])&(low<=[cx+w/2,y+.46,z])).all(1)
        t=tri[mask]
        a,b,c=t[:,:,::2].transpose(1,0,2)
        def cross(u,v):return u[...,0]*v[...,1]-u[...,1]*v[...,0]
        det=cross(b-a,c-a)
        idx=np.abs(det)>1e-10
        a,b,c,det,t=[v[idx] for v in (a,b,c,det,t)]
        gaps=[]
        for samples in np.array_split(xz,35):
            q=samples[:,None,:]-a
            u=cross(q,c-a)/det
            v=cross(b-a,q)/det
            yy=t[:,0,1]+u*(t[:,1,1]-t[:,0,1])+v*(t[:,2,1]-t[:,0,1])
            cover=(u>=-1.e-6)&(v>=-1.e-6)&(u+v<=1.000001)&(yy>y-.30)&(yy<y+.46)
            gaps.extend(samples[~cover.any(1)])
        assert not gaps, (model,j,len(gaps),'uncovered floor samples')


for model in 'mig_29 mig_29_ua su_24m su_24m_ua su_30 su_33 su_34 rafale_c f16c f22'.split():
    materials, parents = {}, {}
    hull = mesh(model.replace('_ua', ''), materials, parents)
    cab = mesh('cab_'+model, materials)
    hull.update(cab)
    base=model.replace('_ua','')
    footwells(base,hull)
    lining={k:v for k,v in cab.items() if k.startswith('fine_trim_')}
    assert sum(k.startswith('fine_trim_seat_') for k in lining)==len(stations[base])
    for name,(_,tri) in lining.items():
        closed(name,tri)
        clearance(model+' '+name,tri,{k:v for k,v in hull.items() if name!=k})
    # A legacy screen may float in front of a replacement without ever
    # crossing its triangles (e.g. the Rafale's move_fb_dials).
    screens = [k for k in hull if materials[k]==2 and len(hull[k][1])]
    assert len(screens)==1 and screens[0] in cab, (model, screens)
    sightlines(model,hull,materials,screens[0])
    instruments = [hull.pop(k)[1] for k in ('fine_avionics', 'move_fb_dials', 'move_fb_displays') if k in cab]
    clearance(model, np.concatenate(instruments), hull)
    for key,(pivot,triangles) in cab.items():
        if key.startswith('move_fb_stick_'):
            angles = [(x,z) for x in (-.24,0,.24) for z in (-.24,0,.24)]
        elif key.startswith('move_fb_power_'):
            angles = [(x,0) for x in (0,-.26,-.572)]
        else:
            continue
        for x,z in angles:
            moved = rotate(rotate(triangles,pivot,2,z),pivot,0,x)
            clearance(f'{model} {key} {x} {z}', moved,
                      lining | {'panel': (None,np.concatenate(instruments))})
    hinge=hull['move_fb_canopy'][0]
    hood=np.concatenate([q for k,(_,q) in hull.items()
                         if k=='move_fb_canopy' or parents.get(k)=='move_fb_canopy'])
    axis=2 if base=='rafale_c' else 0
    maximum={'rafale_c':76,'f16c':43,'su_30':34,'su_33':48}.get(base,45)
    for angle in np.linspace(0,maximum,19):
        moved=rotate(hood,hinge,axis,np.radians(angle))
        clearance(f'{model} hood {angle}',moved,lining)
    print(model, 'clear')
