from pathlib import Path
import json,io,zipfile,sys
from PIL import Image
with zipfile.ZipFile(sys.argv[1]) as z:
 def read(p):return json.loads(z.read(p))
 a='assets/flightblocks/'
 for item in ('mig_29','su_33','su_24m','storm_shadow','r27','r73'):
  path=read(a+'models/item/'+item+'.json')['textures']['layer0'].split(':')[1]
  icon=Image.open(io.BytesIO(z.read(a+'textures/'+path+'.png')))
  assert icon.size==(64,64) and icon.getbbox()
  for lang in ('ru_ru','en_us'):assert read(a+'lang/'+lang+'.json')['item.flightblocks.'+item]
 stages=read(a+'models/bedrock/projectile/storm_shadow.geo.json')['minecraft:geometry'][0]['bones']
 for n,count in [('mig_29',27),('su_33',29),('su_24m',27)]:
  d=read('data/flightblocks/sbw/vehicles/'+n+'.json')
  assert len(d['OBB'])==count and all(min(b['Size'])>0 for b in d['OBB'])
  seats=d['Seats'] if isinstance(d['Seats'],list) else [d['Seats']]
  slots={'mig_29':['r27'],'su_33':['r27','r73'],'su_24m':['Rocket','Missile','Storm']}[n]
  assert d['VehicleIcon']=='flightblocks:textures/vehicle_icon/'+n+'.png'
  kill=Image.open(io.BytesIO(z.read(a+'textures/vehicle_icon/'+n+'.png')))
  assert kill.size==(256,64) and kill.getbbox()
  assert list(d['Weapons'])==slots and seats[0]['Weapons']==slots
  if n!='su_24m':
   assert 'storm' not in json.dumps(d).lower()
   assert 'move_fb_store_' not in z.read(a+'models/bedrock/vehicle/'+n+'.geo.json').decode()
   bones=read(a+'models/bedrock/vehicle/'+n+'.geo.json')['minecraft:geometry'][0]['bones']
   rack=[b for b in bones if b['name'].startswith('move_fb_rack_')]
   assert len(rack)==4
   for idx,key in enumerate(slots):
    w=d['Weapons'][key]
    assert w['Magazine']==len(w['ShootPos']['Positions'])==4//len(slots)
    assert w['Projectile']=='flightblocks:'+key and all(t['Ammo']==w['Projectile'] for t in w['AmmoType'])
    assert 'ProjectileDummyInfo' not in w
    assert Image.open(io.BytesIO(z.read(a+w['Icon'].split(':')[1]))).size==(300,64)
    assert Image.open(io.BytesIO(z.read(a+'textures/bedrock/projectile/'+key+'.png'))).size==(128,128)
    mesh=read(a+'models/bedrock/projectile/'+key+'.geo.json')['minecraft:geometry'][0]['bones'][0]['poly_mesh']
    for num in range(w['Magazine']):
     b=next(b for b in rack if b['name']==f'move_fb_rack_{idx}_{num+1}')
     assert b['poly_mesh']['polys']==mesh['polys']
     assert all(abs(q+origin-m)<1e-4 for v,mounted in zip(mesh['positions'],b['poly_mesh']['positions']) for q,origin,m in zip(v,b['pivot'],mounted))
   print(n,slots,'OK')
   continue
  w=d['Weapons']['Storm']
  assert all(t['Ammo']=='flightblocks:storm_shadow' for t in w['AmmoType'])
  assert Image.open(io.BytesIO(z.read(a+w['Icon'].split(':')[1]))).size==(300,64)
  g=read(a+'models/bedrock/vehicle/'+n+'.geo.json')['minecraft:geometry'][0]['bones']
  stores=[b for b in g if b['name'].startswith('move_fb_store_')]
  assert len(stores)==2
  import copy
  from collections import Counter
  import numpy as np
  seq=Image.open(io.BytesIO(z.read(a+'textures/gui/storm_sequence.png')))
  assert seq.size==(1536,552) and seq.crop((0,0,384,138)).tobytes()!=seq.crop((1152,414,1536,552)).tobytes()
  cubes=[c for b in stages for c in b.get('cubes',[])]
  meshes={b['name']:b['poly_mesh'] for b in stages if 'poly_mesh' in b}
  assert set(meshes)=={'prow','tail','move_panel_1','move_panel_-1'}
  for part,mesh in meshes.items():
   xyz=np.asarray(mesh['positions'])
   faces=np.asarray(mesh['polys'])[:,:,0]
   assert np.allclose(np.linalg.norm(mesh['normals'],axis=1),1,atol=1e-5)
   edges=Counter((i,j) for f in faces for i,j in zip(f,np.roll(f,-1)))
   assert all(n==1 and edges[j,i]==1 for (i,j),n in edges.items()),part
   v0,v1,v2=xyz[faces].transpose(1,0,2)
   assert np.sum(np.cross(v1-v0,v2-v0)*v0)<0,part
  for store in stores:
   expected=copy.deepcopy(cubes)
   for c in expected:
    for key in ('origin','pivot'):
     if key in c:c[key]=[round(q+d,6) for q,d in zip(c[key],store['pivot'])]
    for face in c['uv'].values():face['uv'][1]+=640
   assert expected==store['cubes']
   mounted=store['poly_mesh']
   shifts=np.zeros(3,dtype=int)
   faces=[]
   for mesh in meshes.values():
    faces.extend((np.array(mesh['polys'])+shifts).tolist())
    shifts+=[len(mesh[k]) for k in ('positions','normals','uvs')]
   assert faces==mounted['polys']
   for key in ('positions','normals','uvs'):
    vectors=np.concatenate([m[key] for m in meshes.values()])
    if key=='positions':vectors+=store['pivot']
    if key=='uvs':vectors=vectors/4+[0,.125]
    assert np.allclose(vectors,mounted[key],rtol=0,atol=1e-5)
  print(n,count,'OBBs, closed meshes, both mounted models and preview OK')
