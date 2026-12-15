"""Rebuild the decorative skin on the projectile and the two Su-24M displays."""
import copy
import json
from pathlib import Path
from math import sin, cos, tau
import numpy as np
from finish import mesh, loft, rounded, combine


def panel(side):
    rings, tex = [], []
    # Narrow the inner edge under the cover, then run straight to a flat tip.
    for z, low, high, thickness in [
        (-.58,-.91,1.21,.16),(-.28,-1.15,1.61,.24),(.2,-1.15,1.78,.27),
        (2.92,-1.15,1.78,.27),(3.06,-1.87,1.78,.27),
        (20.88,-1.87,1.78,.24),(21.02,-1.80,1.71,.19)]:
        row=[]
        for i in range(24):
            a=tau*i/24
            x=(low+high+(high-low)*rounded(cos(a),.58))/2
            row.append([side*(2.3496+x),4.097+thickness*rounded(sin(a),.52),z])
            tex.append((176+(z+.59)*2.1,110.5+x*1.95))
        rings.append(row)
    result=mesh()
    loft(result,rings,tex)
    return result


def aft():
    # Weld the eight edges at each cross section. Split lighting and UVs only.
    out=mesh()
    for z,w,h in [(23.75,4.356,3.696),(30.624,3.881,3.379),
                   (41.76,1.769,1.69),(42.24,1.769,1.69)]:
        a,b=w-.5016,h-.5016
        out['positions'] += [[x,y,z] for x,y in
            [(w,-b),(w,b),(a,h),(-a,h),(-w,b),(-w,-b),(-a,-h),(a,-h)]]

    def face(ids,uv):
        a,b,c=np.array([out['positions'][i] for i in ids[:3]])
        normal=np.cross(b-a,c-a)
        n=len(out['normals'])
        out['normals'].append((normal/np.linalg.norm(normal)).round(7).tolist())
        t=len(out['uvs'])
        out['uvs'].extend([[u/256,1-v/256] for u,v in uv])
        for i in range(1,len(ids)-1):
            out['polys'].append([[ids[j],n,t+j] for j in (0,i+1,i)])

    for r in range(3):
        for j in range(8):
            a=r*8+j
            b=r*8+(j+1)%8
            strip={0:0,4:0,2:1,6:2}.get(j,3)
            v=168+24*strip
            top,bottom=v+.15,v+(3.85 if strip==3 else 23.85)
            if j==4: top,bottom=bottom,top
            u,t=[.15,27.5,72,75.85][r:r+2]
            uv=[(u,bottom),(u,top),(t,top),(t,bottom)]
            face([a,b,b+8,a+8],uv)
    face(list(reversed(range(8))),[(240.5,55.5)]*8)
    face(list(range(24,32)),[(88+4.4*x,176-4.6*y) for x,y,z in out["positions"][-8:]])
    return out


def intake_trim():
    """Faceted belly silhouette with a recessed dark patch and light edge pixels."""
    out=mesh()
    def ring(width,top,bottom,z,slope=0,flush=False):
        points=[(-.86,0),(.86,0),(1,.24),(1,.8),(.9,1),(-.9,1),(-1,.8),(-1,.24)]
        # The two upper corners tuck into the painted bevel instead of leaving a shelf.
        if flush:
            points=[(-.86,0),(.86,0),(.98,.18),(1,.89),(.94,1),(-.94,1),(-1,.89),(-.98,.18)]
        out['positions'].extend([[round(x*width,6),round(bottom+(top-bottom)*y,6),
                                  round(z+y*slope,6)] for x,y in points])
    def face(ids,tone,uv=None):
        a,b,c=[np.array(out['positions'][i]) for i in ids[:3]]
        n=np.cross(b-a,c-a)
        idx=len(out['normals'])
        out['normals'].append((n/np.linalg.norm(n)).tolist())
        start=len(out['uvs'])
        if uv is None:
            uv=[(160.5+tone,168.5)]*len(ids)
        out['uvs'].extend([[u/256,1-v/256] for u,v in uv])
        for i in range(1,len(ids)-1):
            out['polys'].append([[ids[j],idx,start+j] for j in (0,i+1,i)])
    ring(4.20,-3.04,-5.88,-7.42,-1.45,True)
    ring(4.25,-3.04,-6.00,-7.17,-1.45,True)
    ring(4.25,-3.04,-6.00,-6.0,-1.45,True)
    ring(4.25,-3.04,-5.86,14.4,flush=True)
    ring(4.24,-3.04,-5.84,14.6,flush=True)
    ring(4.20,-3.04,-5.48,22.9,flush=True)
    ring(4.14,-3.04,-5.15,24.1,flush=True)
    ring(3.78,-2.91,-3.96,29.3,flush=True)
    ring(3.45,-2.8,-3.16,31.4,flush=True)
    for row in range(8):
        for j in range(8):
            a=row*8+j
            b=row*8+(j+1)%8
            tone=[8,7,8,7,7,7,8,7][j]
            if row==0: tone=6
            if row==3: tone=5
            # Shared pixel columns align seams on the mirrored side and underside tiles.
            u,v=[96.1,97,100,154,155,175,178,191,195.9][row:row+2]
            y,h=[(210,16),(227,2),(238,16),(235,2),(235,2),(235,2),(238,16),(227,2)][j]
            lo,hi=y+.1,y+h-.1
            if j>4: lo,hi=hi,lo
            face([a,b,b+8,a+8],tone,[(u,lo),(u,hi),(v,hi),(v,lo)])
    face(list(range(64,72)),7)
    ring(3.77,-3.77,-5.51,-7.75,-.91)
    ring(3.77,-3.77,-5.51,-7.14,-.91)
    for j in range(8):
        k=(j+1)%8
        face([j,72+j,72+k,k],[6,2,7,5,5,5,7,2][j])
        face([72+j,80+j,80+k,72+k],5)
    cap=list(reversed(range(80,88)))
    face(cap,3,[(226+out['positions'][i][0]*6.15,237-(out['positions'][i][1]+4.64)*8.8)
                for i in cap])
    return out


def paint(parts):
    def solid(cube,tone):
        for face in cube['uv'].values():
            face.update(uv=[160+tone,168],uv_size=[1,1])
    for i,cube in enumerate(parts['band']['cubes']):
        solid(cube,i//6)
    top=parts['wings']['cubes']
    top[2]['uv']['up']=dict(uv=[144,168],uv_size=[14,38])
    solid(top[3],7)
    top[4]['uv']['up']=dict(uv=[120,168],uv_size=[8,8])
    lower=parts['lower_fairing']
    lower['poly_mesh']=intake_trim()
    lower.pop('cubes',None)


def update(parts):
    parts['aft'].pop('cubes',None)
    parts['aft']['poly_mesh']=aft()
    caps=parts['caps']['cubes']
    if len(caps)==71:
        del caps[6:12]
    caps[6]['uv']['south']=dict(uv=[100,168],uv_size=[16,16])
    paint(parts)
    # Close the slit between the centre strip and its cover.
    for cube in caps:
        if cube['origin']==[-.1,3.756,-1.99]:
            cube['origin'][2]=-2.05
            cube['size'][2]=5.90
    for side in (-1,1):
        parts['move_panel_'+str(side)]['poly_mesh']=panel(side)


if __name__=='__main__':
    root=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/models/bedrock'
    model=root/'projectile/storm_shadow.geo.json'
    plane=root/'vehicle/su_24m.geo.json'
    data=json.loads(model.read_text())
    aircraft=json.loads(plane.read_text())
    parts={b['name']:b for b in data['minecraft:geometry'][0]['bones']}
    update(parts)
    for store in aircraft['minecraft:geometry'][0]['bones']:
        if not store['name'].startswith('move_fb_store_'): continue
        store['poly_mesh']=combine(parts.values(),store['pivot'])
        store['cubes']=[]
        for part in parts.values():
            for cube in copy.deepcopy(part.get('cubes',[])):
                for key in ('origin','pivot'):
                    if key in cube:
                        cube[key]=[round(x+d,6) for x,d in zip(cube[key],store['pivot'])]
                for face in cube['uv'].values(): face['uv'][1]+=640
                store['cubes'].append(cube)
    for path,obj in ((model,data),(plane,aircraft)):
        path.write_text(json.dumps(obj,separators=(',',':')))
