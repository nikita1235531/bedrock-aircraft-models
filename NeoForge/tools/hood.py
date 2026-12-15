"""Generate individual cockpit shells, trim and ribs on the original moving bones."""
import json
from pathlib import Path
import numpy as np
from scipy.interpolate import PchipInterpolator
from finish import loft, mesh

root=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/models/bedrock/vehicle'
# Front and rear limits, sill, half width, crown heights, section exponent and bow layout.
styles={
    'mig_29':(-97.8,-56.6,48.76,7.44,[.42,5.3,9.3,11.44,11.7,11.17,10.05],2.16,[.325,.955]),
    'su_33':(-111.25,-60.12,54.2,9.02,[.45,5.05,10.9,14.05,14.55,13.2,11.28],2.0,[.36,.91]),
    'su_24m':(-120.68,-83.24,50.35,13.05,[.44,5.92,10.7,11.55,11.67,11.52,10.98],3.7,[.31,.84])
}

def tube(target,path,width,height,uv,axis):
    # Round off each edge of the frame. Use a fixed guide to avoid twisting.
    tangent=np.gradient(path,axis=0)
    side=np.cross(tangent,axis)
    side/=np.linalg.norm(side,axis=1)[:,None]
    normal=np.cross(side,tangent)
    normal/=np.linalg.norm(normal,axis=1)[:,None]
    angles=np.arange(8)*np.pi/4+np.pi/8
    rings=[p+side[i]*width*np.cos(angles[:,None])+normal[i]*height*np.sin(angles[:,None])
           for i,p in enumerate(path)]
    loft(target,rings,[(uv/4,1001.5/4)]*(8*len(path)))

def build(name):
    z0,z1,y,w,h,power,bows=styles[name]
    height=PchipInterpolator([0,.15,.31,.49,.64,.82,1],h)
    width=PchipInterpolator([0,.19,.4,.7,1],[.78,.93,1,1,.985])
    # Intersect radial lines with a superellipse. Even spacing at the crown.
    def section(t):
        theta=np.linspace(0,np.pi,33)
        c,s=np.cos(theta),np.sin(theta)
        r=(abs(c)**power+abs(s)**power)**(-1/power)
        return np.stack((w*width(t)*r*c,y+height(t)*r*s,np.full_like(c,z0+(z1-z0)*t)),axis=1)
    ts=np.unique(np.round(np.r_[np.linspace(0,1,33),bows],7))
    grid=np.array([section(t) for t in ts])
    glass,trim,rails=mesh(),mesh(),mesh()
    normals=np.cross(np.gradient(grid,axis=1),np.gradient(grid,axis=0))
    normals/=np.linalg.norm(normals,axis=2)[:,:,None]
    glass['positions']=grid.reshape(-1,3).round(6).tolist()
    glass['normals']=normals.reshape(-1,3).round(6).tolist()
    glass['uvs']=[[.01+.98*j/32,.99-.98*t] for t in ts for j in range(33)]
    for i in range(len(ts)-1):
        for j in range(32):
            a=33*i+j
            for tri in [(a,a+33,a+1),(a+1,a+33,a+34)]:
                glass['polys'].append([[v,v,v] for v in tri])
    # End faces under the edging, with independent normals.
    for row,sign in [(0,-1)]:
        n=len(glass['normals'])
        glass['normals'].append([0,0,sign])
        center=len(glass['positions'])
        glass['positions'].append([0,y,grid[row,0,2]])
        glass['uvs'].append([.5,.5])
        for j in range(32):
            a=row*33+j
            tri=[center,a,a+1][::-sign]
            glass['polys'].append([[v,n,v] for v in tri])
    for edge in [0,-1]:
        path=grid[:,edge,:].copy()
        path[:,1]-=.12
        tube(rails,path,.59,.56,981.5,[0,1,0])
        tube(rails,path+[0,.36,0],.35,.2,985.5,[0,1,0])
    for t in [0,*bows,1]:
        radius=.5 if t in (0,1) else .34
        tube(trim,section(t),radius,radius,981.5,[0,0,1])
    if name=='su_24m':
        tube(trim,grid[:,16,:],.42,.4,981.5,[0,1,0])
        for j in [7,25]:
            tube(trim,grid[ts<=bows[0],j,:],.31,.31,981.5,[0,1,0])
    elif name=='mig_29':
        for j in [9,23]:
            tube(trim,grid[ts<=bows[0],j,:],.235,.235,981.5,[0,1,0])
    path=root/(name+'.geo.json')
    model=json.loads(path.read_text())
    bones={b['name']:b for b in model['minecraft:geometry'][0]['bones']}
    bones['move_fb_canopy']['pivot']=[0,round(y+h[-1],4),z1]
    for key,surface in [('pilot_glass',rails),('pilot_glass_frame',trim),('move_fb_glass',glass)]:
        bone=bones[key]
        assert bone['parent']=='move_fb_canopy'
        bone.pop('cubes',None)
        bone['poly_mesh']=surface
    path.write_text(json.dumps(model,separators=(',',':'),allow_nan=False))

if __name__=='__main__':
    for name in styles:build(name)
