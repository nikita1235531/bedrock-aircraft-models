from pathlib import Path
import json,io,zipfile,sys
from PIL import Image
with zipfile.ZipFile(sys.argv[1]) as z:
 def read(p):return json.loads(z.read(p))
 a='assets/flightblocks/'
 for item in ('mig_29','su_33','su_24m','storm_shadow','r27','r73','su_30','su_34','r60','r77'):
  path=read(a+'models/item/'+item+'.json')['textures']['layer0'].split(':')[1]
  icon=Image.open(io.BytesIO(z.read(a+'textures/'+path+'.png')))
  assert icon.size==(64,64) and icon.getbbox()
  for lang in ('ru_ru','en_us'):assert read(a+'lang/'+lang+'.json')['item.flightblocks.'+item]
 storm=read(a+'models/bedrock/projectile/storm_shadow.geo.json')['minecraft:geometry'][0]
 stages=storm['bones']
 for n,count in [('mig_29',27),('su_33',29),('su_30',29),('su_34',29),('su_24m',27)]:
  d=read('data/flightblocks/sbw/vehicles/'+n+'.json')
  assert len(d['OBB'])==count and all(min(b['Size'])>0 for b in d['OBB'])
  seats=d['Seats'] if isinstance(d['Seats'],list) else [d['Seats']]
  slots={'mig_29':['r27','r60'],'su_33':['r27','r73','r77'],'su_34':['r27','r73','r77'],'su_30':['r27','r73','r77'],'su_24m':['Storm','r27','r60']}[n]
  assert d['VehicleIcon']=='flightblocks:textures/vehicle_icon/'+n+'.png'
  kill=Image.open(io.BytesIO(z.read(a+'textures/vehicle_icon/'+n+'.png')))
  assert kill.size==(256,64) and kill.getbbox()
  assert list(d['Weapons'])==slots and seats[0]['Weapons']==slots
  if n=='su_30':
   assert len(seats)==2 and seats[0]['Position'][2]>seats[1]['Position'][2]
  extra=slots[-1]
  assert d['Weapons'][extra]['Magazine']==2
  mounted=read(a+'models/bedrock/vehicle/'+n+'.geo.json')['minecraft:geometry'][0]['bones']
  for index,position in enumerate(d['Weapons'][extra]['ShootPos']['Positions'],1):
   rack=next(b for b in mounted if b['name']==f'move_fb_rack_{len(slots)-1}_{index}')
   assert rack['pivot']==[16*position[0],16*position[1],-16*position[2]]
  if n!='su_24m':
   assert 'storm' not in json.dumps(d).lower()
   assert 'move_fb_store_' not in z.read(a+'models/bedrock/vehicle/'+n+'.geo.json').decode()
   bones=read(a+'models/bedrock/vehicle/'+n+'.geo.json')['minecraft:geometry'][0]['bones']
   rack=[b for b in bones if b['name'].startswith('move_fb_rack_')]
   assert len(rack)==6
   by_name={b['name']:b for b in bones}
   for side,suffix in [('left','l'),('right','r')]:
    parent='move_fb_flex_'+suffix
    assert by_name['pilot_decor_'+side]['parent']==parent
    assert by_name['move_fb_extra_pylon_'+suffix]['parent']==parent
    assert all(b['parent']==parent for b in rack if (b['pivot'][0]>0)==(side=='left'))
   if n=='su_34':
    assert len(seats)==2 and seats[0]['Position'][0]<0<seats[1]['Position'][0]
    assert seats[0]['Position'][2]==seats[1]['Position'][2]
   for idx,key in enumerate(slots):
    w=d['Weapons'][key]
    assert w['Magazine']==len(w['ShootPos']['Positions'])==(4 if n=='mig_29' and idx==0 else 2)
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
  r27=d['Weapons']['r27']
  assert r27['Magazine']==len(r27['ShootPos']['Positions'])==2
  assert r27['Projectile']=='flightblocks:r27' and all(t['Ammo']=='flightblocks:r27' for t in r27['AmmoType'])
  r27_mesh=read(a+'models/bedrock/projectile/r27.geo.json')['minecraft:geometry'][0]['bones'][0]['poly_mesh']
  for index,position in enumerate(r27['ShootPos']['Positions'],1):
   rack=next(b for b in g if b['name']==f'move_fb_rack_1_{index}')
   assert rack['pivot']==[16*position[0],16*position[1],-16*position[2]]
   assert rack['poly_mesh']['polys']==r27_mesh['polys']
  stores=[b for b in g if b['name'].startswith('move_fb_store_')]
  assert len(stores)==2
  import copy
  from collections import Counter
  import numpy as np
  seq=Image.open(io.BytesIO(z.read(a+'textures/gui/storm_sequence.png')))
  assert seq.size==(1536,552) and seq.crop((0,0,384,138)).tobytes()!=seq.crop((1152,414,1536,552)).tobytes()
  cubes=[c for b in stages for c in b.get('cubes',[])]
  meshes={b['name']:b['poly_mesh'] for b in stages if 'poly_mesh' in b}
  assert set(meshes)=={'shell','band','caps','wings','prow','tail','aft','lower_fairing',
                       'move_panel_1','move_panel_-1','move_tail_upper','move_tail_lower'}
  skin=Image.open(io.BytesIO(z.read(a+'textures/bedrock/projectile/storm_shadow.png')))
  assert skin.size==(128,128)
  assert skin.size==(storm['description']['texture_width'],storm['description']['texture_height'])
  band_colors={skin.getpixel((int(u*skin.width),int((1-v)*skin.height)))[:3] for u,v in meshes['band']['uvs']}
  assert {(229,188,85),(36,41,49)} <= band_colors
  assert skin.getpixel((1,101))[:3]==(128,141,147)
  for variant,scale in [('su_24m',1),('su_24m_ua',2)]:
   atlas=Image.open(io.BytesIO(z.read(a+'textures/bedrock/vehicle/'+variant+'.png')))
   tile=atlas.crop((0,640*scale,256*scale,896*scale)).convert('RGB')
   assert tile.tobytes()==skin.convert('RGB').resize(tile.size,Image.Resampling.NEAREST).tobytes()
  for part,mesh in meshes.items():
   uv=np.asarray(mesh['uvs'])
   assert ((0<=uv)&(uv<=1)).all(),part
   xyz=np.asarray(mesh['positions'])
   faces=np.asarray(mesh['polys'])[:,:,0]
   assert np.allclose(np.linalg.norm(mesh['normals'],axis=1),1,atol=1e-5)
   edges=Counter((i,j) for f in faces for i,j in zip(f,np.roll(f,-1)))
   assert all(n==1 and edges[j,i]==1 for (i,j),n in edges.items()),part
   v0,v1,v2=xyz[faces].transpose(1,0,2)
   assert np.sum(np.cross(v1-v0,v2-v0)*v0)<0,part
  mounted_reference=None
  for store in stores:
   expected=copy.deepcopy(cubes)
   for c in expected:
    for key in ('origin','pivot'):
     if key in c:c[key]=[round(q+d,6) for q,d in zip(c[key],store['pivot'])]
    for face in c['uv'].values():face['uv'][1]+=640
   assert expected==store['cubes']
   mounted=store['poly_mesh']
   assert len(mounted['polys'])==sum(len(mesh['polys']) for mesh in meshes.values())
   uv=np.asarray(mounted['uvs'])
   assert (uv[:,0]>=0).all() and (uv[:,0]<=.25).all()
   assert (uv[:,1]>=.125).all() and (uv[:,1]<=.375).all()
   local=np.asarray(mounted['positions'])-np.asarray(store['pivot'])
   if mounted_reference is None:
    mounted_reference=local, mounted['polys'], mounted['uvs']
   else:
    assert np.allclose(mounted_reference[0],local,rtol=0,atol=1e-5)
    assert mounted_reference[1:]==(mounted['polys'],mounted['uvs'])
  print(n,count,'OBBs, closed meshes, both mounted models and preview OK')
 # Check every variant directly from the distributable archive.
 lang=[read(a+'lang/'+locale+'.json') for locale in ('en_us','ru_ru')]
 assert lang[0].keys()==lang[1].keys()
 for key in ('mig_29','mig_29_ua','su_24m','su_24m_ua','su_33','su_30','su_34'):
  variant=key.removesuffix('_ua')
  data=read('data/flightblocks/sbw/vehicles/'+key+'.json')
  assert data['Weapons']==read('data/flightblocks/sbw/vehicles/'+variant+'.json')['Weapons']
  for slot in ('r27','r73','r60','r77'):
   if slot in data['Weapons']:
    assert len(data['Weapons'][slot]['AmmoType'])==1
  model=read(a+'sbw/vehicles/'+key+'.json')
  assert model['Models'][0]['Model'].endswith('/'+variant+'.geo.json')
  assert model['Models'][0]['Texture'].endswith('/'+key+'.png')
  for path in [model['Animation'],model['Models'][0]['Model'],model['Models'][0]['Texture']]:
   assert a+path.split(':')[1] in z.namelist()
  for path,size in [(data['ContainerIcon'],(128,128)),(data['VehicleIcon'],(256,64)),
      ('flightblocks:textures/'+read(a+'models/item/'+key+'.json')['textures']['layer0'].split(':')[1]+'.png',(64,64))]:
   icon=Image.open(io.BytesIO(z.read(a+path.split(':')[1])))
   assert icon.size==size and icon.getbbox() and icon.getbbox()[0]>0 and icon.getbbox()[2]<size[0]
  for loc in lang:
   assert loc['item.flightblocks.'+key]==loc['entity.flightblocks.'+key]
  if variant!=key:
   skin=Image.open(io.BytesIO(z.read(a+'textures/bedrock/vehicle/'+key+'.png')))
   for x,y in ([(201,148),(603,206)] if variant=='su_24m' else [(54,188),(777,314),(943,191),(1007,191),(178,406),(242,406)]):
    assert skin.getpixel((x*2,y*2))[:3]==(236,193,51)
    assert skin.getpixel((x*2+11,y*2))[:3]==(35,93,176)
 assert not any('ArcadeIntercept' in name for name in z.namelist())
 print('All 7 airframes, icons, liveries and language keys OK')
 # Release builds must load the same nested dependency they were compiled against.
 nested=read("META-INF/jarjar/metadata.json")["jars"]
 assert any(lib["path"].endswith("AcceleratedMcWarfare-1.0.5.jar") and z.getinfo(lib["path"]).file_size>0 for lib in nested)
 for store in stores:
  expected_pose=np.concatenate([np.asarray(mesh["positions"])*([.55,.55,1] if name.startswith("move_tail_") else [1,1,1])
                                for name,mesh in meshes.items()])
  assert np.allclose(np.asarray(store["poly_mesh"]["positions"])-store["pivot"],expected_pose,rtol=0,atol=1e-5)
 banks=set()
 for name in ('mig_29','su_33','su_30','su_34','su_24m'):
  bones={b['name']:b for b in read(a+'models/bedrock/vehicle/'+name+'.geo.json')['minecraft:geometry'][0]['bones']}
  if name=='su_34':
   points=[v for b in bones.values() for v in b.get('poly_mesh',{}).get('positions',[])]
   x,y,z_axis=zip(*points)
   assert abs((max(x)-min(x))/16-14.70)<.01
   assert abs((max(z_axis)-min(z_axis))/16-23.34)<.01
   assert abs(max(y)/16-6.09)<.01
   skin=Image.open(io.BytesIO(z.read(a+'textures/bedrock/vehicle/su_34.png')))
   for side in ('l','r'):
    for part in ('pilot_wing_', 'move_fb_tail_', 'move_fb_fold_', 'move_fb_tip_', 'move_fb_ail_', 'move_fb_flap_'):
     mesh=bones[part+side]['poly_mesh']
     for face in mesh['polys']:
      p,q,r=[mesh['positions'][i] for i,_,_ in face[:3]]
      up=(r[2]-p[2])*(q[0]-p[0])-(r[0]-p[0])*(q[2]-p[2])
      expected=(30,39,62) if up>0 else (69,157,188)
      for _,_,k in face:
       u,v=mesh['uvs'][k]
       pixel=skin.getpixel((int(u*1024),int((1-v)*1024)))
       delta=[pixel[j]-expected[j] for j in range(3)]
       assert pixel[3]==255 and max(delta)==min(delta) and abs(delta[0])<=18, part+side
   for x,base in [(232,(30,39,62)),(624,(69,157,188))]:
    colors=skin.crop((x,516,x+384,636)).getcolors()
    assert len(colors)>15 and max(colors)[1][:3]==base
  screens=bones['move_fb_displays']['cubes']
  assert len(screens)==(10 if name=='su_30' else 6)
  if name=='su_30':
   eye=read('data/flightblocks/sbw/vehicles/su_30.json')['Seats'][1]['CameraPos']['Position']
   eye_z=-16*eye[2]
   assert max(c['origin'][2]+c['size'][2] for c in screens[6:])+6<eye_z
   assert eye_z+6<min(c['origin'][2] for c in bones['pilot_rear_wall']['cubes'])
   assert eye_z+6<min(v[2] for v in bones['pilot_spine']['poly_mesh']['positions'])
   for a1,a2 in zip(screens[:4],screens[6:]):
    assert a1['uv']==a2['uv']
  controls=bones['move_fb_switches']['cubes']
  banks.add(len(controls))
  for variant in ([name] if name in ('su_33','su_30','su_34') else [name,name+'_ua']):
   skin=Image.open(io.BytesIO(z.read(a+'textures/bedrock/vehicle/'+variant+'.png'))).convert("RGBA")
   scale=skin.width//1024
   for c in controls:
    x,y=c["uv"]["south"]["uv"]
    assert skin.crop((x*scale,y*scale,(x+2)*scale,(y+2)*scale)).getextrema()[3]==(255,255)
 assert len(banks)==3
 print('AMW descriptor, folded tail, three cockpit banks and opaque controls on all seven skins OK')
