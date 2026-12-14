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
  for store in stores:
   parts={b['name']:b.get('cubes',[]) for b in stages}
   inserts=parts['caps'][13:15]+parts['wings']
   mounted=store['cubes'][261:264]+store['cubes'][289:]
   assert len(inserts)==len(mounted)
   for a1,b1 in zip(inserts,mounted):
    assert a1['size']==b1['size']
    assert all(abs(q+origin-m)<1e-5 for q,origin,m in zip(a1['origin'],store['pivot'],b1['origin']))
   points=[v for part in stages if part['name'].startswith('move_panel_') for v in part['poly_mesh']['positions']]
   mounted=store['poly_mesh']['positions']
   assert len(points)==len(mounted)>0
   for v,p in zip(points,mounted):
    assert all(abs(q+origin-m)<1e-5 for q,origin,m in zip(v,store['pivot'],p))
  print(n,count,'OBBs + both folded models OK')
