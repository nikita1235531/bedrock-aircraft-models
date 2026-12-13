from pathlib import Path
import json
base=Path(__file__).resolve().parents[1]/'resources'
def put(p,d):p.write_text(json.dumps(d,ensure_ascii=False,separators=(',',':')))
def box(p,size,color):
    return dict(origin=[a-b/2 for a,b in zip(p,size)],size=size,uv={key:dict(uv=[965+4*color,1001],uv_size=[1,1]) for key in ('north','south','east','west','up','down')})
for n,height,dist in [('mig_29',5.1,17),('su_33',5.9,21),('su_24m',6.5,23)]:
    geo=base/('assets/flightblocks/models/bedrock/vehicle/'+n+'.geo.json')
    data=base/('data/flightblocks/sbw/vehicles/'+n+'.json')
    g=json.loads(geo.read_text());d=json.loads(data.read_text())
    d['ThirdPersonCameraPos']=[0,height,dist]
    for s in d['Seats'] if isinstance(d['Seats'],list) else [d['Seats']]:
        s['CameraPos']['AircraftCameraPos']=[0,height,-dist]
    weapons=d['Weapons']
    for name in ['Missile','Storm']:
        w=weapons[name];w['Magazine']=2
        w['ShootPos']['Positions']=[]
        if name=='Storm':
            w['ProjectileDummyInfo']={'Scale':[.68]*3,'Rotate':[0,0,0],'Offset':[0,0,0]}
    ro=weapons['Rocket']['ShootPos']
    ro['BoundUpWithAmmoAmount']=True;ro['Positions']=[None]*28
    ro['Directions']*=7
    bones=g['minecraft:geometry'][0]['bones']
    bones[:]=[b for b in bones if not b['name'].startswith('pilot_decor_storm_shadow')]
    for j,(sign,side) in enumerate([(1,'left'),(-1,'right')]):
        b=next(b for b in bones if b['name']=='pilot_decor_'+side)
        c=b['cubes'];outer=4 if n=='su_24m' else 18
        b['cubes']=c[:4]+c[outer:outer+4]
        inner=c[1]['pivot'];end=c[outer+1]['pivot']
        for k,key,p in [(1,'Missile',end),(2,'Storm',inner)]:
            x,y,z=p
            y-=3.9 if k==2 else 1.4
            bones.append(dict(name=f'dummy_0_{k}_{j+1}',parent=b['parent'],pivot=[x,y,z]))
            weapons[key]['ShootPos']['Positions'].append([x/16,(y-2)/16,-z/16])
        x,y,z=[(p+q)/2 for p,q in zip(inner,end)]
        y-=3
        b['cubes']+=[box([x,y+6,z],[2,8,11],5),box([x,y,z],[5.2,6.6,24],5),box([x,y,z],[6.6,5.2,23.96],5),box([x,y,z-12],[5.1,5.5,.4],4)]
        layout=[(u,v) for v in range(-2,3) for u in (-1.5,-.5,.5,1.5) if abs(v)<2 or abs(u)<1]
        layout=[p for p in layout if p not in [(-1.5,0),(1.5,0)]]
        assert len(layout)==14
        for r,(u,v) in enumerate(layout):
            i=r*2+j
            tip=[x+u*1.14,y+v*1.1,z-12.25]
            ro['Positions'][i]=[tip[0]/16,tip[1]/16,-tip[2]/16]
            bones.append(dict(name='move_fb_round_'+str(i),parent=b['parent'],pivot=tip,cubes=[box(tip,[.78,.78,.62],0)]))
    put(geo,g);put(data,d)
