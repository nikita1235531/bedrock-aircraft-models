from pathlib import Path
import json,io,zipfile,sys
from PIL import Image
with zipfile.ZipFile(sys.argv[1]) as z:
 def read(p):return json.loads(z.read(p))
 a='assets/flightblocks/'
 for item in ('mig_29','su_33','su_24m','storm_shadow'):
  path=read(a+'models/item/'+item+'.json')['textures']['layer0'].split(':')[1]
  icon=Image.open(io.BytesIO(z.read(a+'textures/'+path+'.png')))
  assert icon.size==(64,64) and icon.getbbox()
  for lang in ('ru_ru','en_us'):assert read(a+'lang/'+lang+'.json')['item.flightblocks.'+item]
 stages=read(a+'models/bedrock/projectile/storm_shadow.geo.json')['minecraft:geometry'][0]['bones']
 for n,count in [('mig_29',27),('su_33',29),('su_24m',27)]:
  d=read('data/flightblocks/sbw/vehicles/'+n+'.json')
  assert len(d['OBB'])==count and all(min(b['Size'])>0 for b in d['OBB'])
  seats=d['Seats'] if isinstance(d['Seats'],list) else [d['Seats']]
  slots=['Rocket','Missile']+(['Storm'] if n=='su_24m' else [])
  assert list(d['Weapons'])==slots and seats[0]['Weapons']==slots
  if n!='su_24m':
   assert 'storm' not in json.dumps(d).lower()
   assert 'move_fb_store_' not in z.read(a+'models/bedrock/vehicle/'+n+'.geo.json').decode()
   print(n,slots,'no Storm')
   continue
  w=d['Weapons']['Storm']
  assert all(t['Ammo']=='flightblocks:storm_shadow' for t in w['AmmoType'])
  assert Image.open(io.BytesIO(z.read(a+w['Icon'].split(':')[1]))).size==(300,64)
  g=read(a+'models/bedrock/vehicle/'+n+'.geo.json')['minecraft:geometry'][0]['bones']
  stores=[b for b in g if b['name'].startswith('move_fb_store_')]
  assert len(stores)==2
  for store in stores:
   for idx,side in enumerate((-1,1),264):
    cube=store['cubes'][idx]
    panel=next(b['cubes'][0] for b in stages if b['name']=='move_panel_'+str(side))
    for k in ('origin','pivot'):
     assert all(abs(x-y-offset)<1e-5 for x,y,offset in zip(cube[k],panel[k],store['pivot']))
    assert panel['rotation']==cube['rotation'] and panel['size']==cube['size']
  print(n,count,'OBBs + both folded models OK')
