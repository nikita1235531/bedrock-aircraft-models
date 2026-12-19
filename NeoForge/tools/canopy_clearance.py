"""Refit moving canopies to the original 0.5.24 mesh and fixed cockpit."""
import sys,json,zipfile,math
from pathlib import Path
from collections import Counter

def fit(geo,jet):
    bones={b['name']:b for b in geo['bones']}
    hood=bones['move_fb_canopy']
    flanker=jet in ('su_30','su_33')
    ash=jet=='su_34'
    front,rear,low,top,raise_by,shorten={
        'mig_29':(-97.8,-56.6,48.76,58.81,1.30,1.77),
        'su_24m':(-120.68,-83.24,50.35,61.33,1.30,.72),
        'su_30':(-92.07625,-30.25846153846,55.1942983,67.47,1.05,1.86),
        'su_33':(-92.07625,-60.12,55.25,65.8125,1.05,1.86),
        'su_34':(-112,-61,48.65,64.42,2.1,3.95)
    }[jet]
    slope={'su_30':4.2/(111.25-30.25846153846),'su_33':2.8/(111.25-60.12)}.get(jet,0)
    def sill(z):return low+(z-front)*slope
    def shape(p,kind):
        x,y,z=p
        if flanker:
            # Rake the split so the bottom of the bow swings clear of the fixed screen.
            shift=(66.5-y)*.44*max(0,1-abs(z-front)/14)
            if kind=='pilot_windshield_rail':shift-=.8*max(0,1-abs(z-front)/5)
            if kind=='pilot_glass':shift+=.8*max(0,1-abs(z-front)/5)
            if kind=='pilot_glass_frame':shift+=.55*max(0,1-abs(z-front)/5)
            z+=shift
            if kind=='pilot_glass':y+=.19*max(0,1-abs(z-front-6)/8)
        if ash:
            # Remove the old aft rake where it would run inside the spine.
            fall=max(0,min(1,(z+87)/20))
            z-=(shorten+3.8*max(0,min(1,(64.42-y)/15.77)))*fall
        else:z-=shorten*max(0,1-abs(z-rear)/18)
        y+=raise_by*max(0,1-max(0,y-sill(z))/10)

        if ash:y+=1.69*min(1,max(0,(z+86)/20))*max(0,(61-y)/11)
        return [x,y,z]

    if flanker:wind=bones['move_fb_windscreen']['poly_mesh']['positions']
    old=bones['move_fb_glass']['poly_mesh']['positions']
    for name,b in bones.items():
        if b.get('parent')!='move_fb_canopy' and name not in ('move_fb_windscreen','pilot_windshield_frame','pilot_windshield_rail'):continue
        if 'poly_mesh' in b:
            m=b['poly_mesh']
            m['positions']=[shape(p,name) for p in m['positions']]
    hood['pivot']=[0,top+.5,rear-shorten+.6]

    # Separate the perimeter into a moving skirt and a matching fixed gasket.
    # Both pieces use exactly the same contact vertices at zero opening.
    uv=bones['pilot_glass_frame']['poly_mesh']['uvs'][0]
    def band(name,parent):
        mesh=dict(positions=[],uvs=[],normalized_uvs=True,polys=[])
        geo['bones'].append(dict(name=name,parent=parent,pivot=[0,0,0],poly_mesh=mesh))
        return mesh
    seal=band('pilot_hood_seal',hood['parent'])
    lip=band('pilot_hood_lip',hood['name'])
    def patch(m,a,b,c,d):
        for p,q,r in ((a,b,c),(c,d,a)):
            u=[x-y for x,y in zip(p,r)]
            v=[x-y for x,y in zip(q,r)]
            if math.sqrt(sum((u[i]*v[i-1]-u[i-1]*v[i])**2 for i in range(3)))<1e-8:continue
            k=len(m['positions'])
            m['positions'].extend([p,q,r])
            m['uvs'].extend([uv]*3)
            for order in ((0,1,2),(2,1,0)):
                m['polys'].append([[k+i,0,k+i] for i in order])
    def joint(p):
        x,y,z=p
        if z>rear-shorten-.15:
            z=rear-shorten+(.69 if flanker else .55)
        base=sill(z)+raise_by-(.94 if flanker else .73)
        if ash:base+=1.58*min(1,max(0,(z+86)/20))
        if y<sill(z)+raise_by+(.45 if not ash else 2.0):y=base
        return [x,y,z]
    def bridge(name,original,is_moving):
        m=bones[name]['poly_mesh']
        edges=Counter()
        for face in m['polys']:
            for a,b in zip(face,face[1:]+face[:1]):
                edges[tuple(sorted((a[0],b[0])))]+=1
        for (i,j),count in edges.items():
            if count!=1:continue
            if flanker and original[i][2]==original[j][2]==-92.07625:continue
            a,b=m['positions'][i],m['positions'][j]
            c,d=joint(b),joint(a)
            patch(lip if is_moving else seal,a,b,c,d)
            patch(seal,d,c,original[j],original[i])
    bridge('move_fb_glass',old,True)
    if flanker:bridge('move_fb_windscreen',wind,False)

if __name__=='__main__':
    with zipfile.ZipFile(sys.argv[1]) as archive:
        for name in archive.namelist():
            if not name.startswith('assets/flightblocks/models/bedrock/vehicle/') or not name.endswith('.geo.json'):continue
            data=json.loads(archive.read(name))
            fit(data['minecraft:geometry'][0],Path(name).name.split('.')[0])
            dest=Path(sys.argv[2])/name
            dest.parent.mkdir(parents=True,exist_ok=True)
            dest.write_text(json.dumps(data,separators=(',',':')))
