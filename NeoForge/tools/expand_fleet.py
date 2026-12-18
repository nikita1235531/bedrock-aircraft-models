"""Rebuild the Su-30SM variant and the extra pairs of stores. Run after base aircraft tools."""
from loadouts import a, root, make, put
from PIL import Image,ImageDraw
from copy import deepcopy
import json

data=root/'data/flightblocks/sbw/vehicles'
def read(p):return json.loads(p.read_text())
def save(p,obj):p.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n')

def tandem():
 for folder,suffix in [('models/item','.json'),('animations/bedrock/vehicle','.animation.json'),('sbw/vehicles','.json')]:
  (a/folder/('su_30'+suffix)).write_text((a/folder/('su_33'+suffix)).read_text().replace('su_33','su_30'))
 for folder in ('item','vehicle_icon','vehicle_icon/container','bedrock/vehicle'):
  path=a/'textures'/folder
  skin=Image.open(path/'su_33.png').convert('RGBA')
  # Blue-grey camouflage, retaining the shared cockpit and stores atlas.
  for y in range(min(512,skin.height)):
   for x in range(skin.width):
    r,g,b,alpha=skin.getpixel((x,y))
    if b>r+24 and g>r+12 and b>80:
     skin.putpixel((x,y),(min(222,int(r*.9+39)),int(g*.91+22),int(b*.9+10),alpha))
  skin.save(path/'su_30.png')
 geo=a/'models/bedrock/vehicle/su_30.geo.json'
 model=json.loads((geo.parent/'su_33.geo.json').read_text().replace('su_33','su_30'))
 bones=model['minecraft:geometry'][0]['bones']
 for bone in bones[:]:
  if bone.get('parent')=='move_fb_canopy':
   for v in bone['poly_mesh']['positions']:
    t=max(0,min(1,(v[2]+86)/26))
    v[2]+=18*t
    v[1]+=2*t
  if bone['name']=='move_fb_canopy':bone['pivot'][2]+=18
  if bone['name'] in ('pilot_seat','seat_center'):
   rear=deepcopy(bone)
   rear['name']+='_rear'
   for cube in rear['cubes']:
    for k in ('origin','pivot'):
     if k in cube:
      cube[k][2]+=18
      cube[k][1]+=2
   bones.append(rear)
 put(geo,model)
 d=json.loads((data/'su_33.json').read_text().replace('su_33.png','su_30.png'))
 pilot=d['Seats']
 rear=deepcopy(pilot)
 rear['Weapons']=[]
 for pos in (rear['Position'],rear['CameraPos']['Position'],rear['DismountInfo']['EjectPosition']):
  pos[2]-=18/16
  pos[1]+=2/16
 d['Seats']=[pilot,rear]
 save(data/'su_30.json',d)

def icons(key,mesh):
 for folder,w,h in [('overlay',300,64),('item',64,64)]:
  image=Image.new('RGBA',(w*4,h*4))
  draw=ImageDraw.Draw(image)
  scale=(w-8)/max(v[2]*2 for v in mesh['positions'])
  for face in mesh['polys']:
   pts=[]
   for i,_,_ in face:
    x,y,z=mesh['positions'][i]
    pts.append(((w/2+z*scale)*4,(h/2-y*scale)*4))
   draw.polygon(pts,fill='#768895' if abs(y)>1.75 else '#dae1df')
  if folder=='item':image=image.rotate(40,resample=Image.Resampling.BICUBIC)
  image.resize((w,h),Image.Resampling.LANCZOS).save(a/f'textures/{folder}/{key}.png')

def install(name,key,mesh,tex,mount):
 geo=a/f'models/bedrock/vehicle/{name}.geo.json'
 model=read(geo)
 bones=model['minecraft:geometry'][0]['bones']
 base='r27' if key=='r60' else 'r73'
 weapon=json.loads(json.dumps(read(data/'su_33.json')['Weapons'][base]).replace(base,key))
 positions=weapon['ShootPos']['Positions']=[]
 slot=1 if name=='mig_29' else 2
 prefix=f'move_fb_rack_{slot}_'
 bones[:]=[b for b in bones if not b['name'].startswith((prefix,'move_fb_extra_pylon_'))]
 uv=[[u/8,v/8] for u,v in mesh['uvs']]
 for j,side in enumerate((1,-1),1):
  x,y,z=mount
  x*=side
  positions.append([x/16,y/16,-z/16])
  parent=next(b['parent'] for b in bones if b['name']==f'move_fb_rack_{slot-1}_{j}')
  suffix='l' if side==1 else 'r'
  if name=='su_24m':
   parent='move_fb_mid_'+suffix
   cubes=next(b['cubes'] for b in bones if b['name']=='move_fb_outer_'+suffix)
  else:
   decor='pilot_decor_'+('left' if side==1 else 'right')
   cubes=next(b['cubes'] for b in bones if b['name']==decor)[4:8]
  rail=deepcopy(cubes)
  delta=[a-b for a,b in zip([x,y+(2.52 if key=='r77' else 2.2),z],rail[1]['pivot'])]
  for c in rail:
   for prop in ('origin','pivot'):
    c[prop]=[round(v+d,6) for v,d in zip(c[prop],delta)]
  bones.append(dict(name='move_fb_extra_pylon_'+suffix,parent=parent,pivot=[x,y,z],cubes=rail))
  moved=dict(mesh,uvs=uv,positions=[[round(X+x,5),round(Y+y,5),round(Z+z,5)] for X,Y,Z in mesh['positions']])
  bones.append(dict(name=prefix+str(j),parent=parent,pivot=[x,y,z],poly_mesh=moved))
 put(geo,model)
 for path in data.glob(name+'*.json'):
  d=read(path)
  d['Weapons'][key]=weapon
  seats=d['Seats']
  (seats[0] if isinstance(seats,list) else seats)['Weapons']=list(d['Weapons'])
  save(path,d)
  skin=a/f'textures/bedrock/vehicle/{path.stem}.png'
  atlas=Image.open(skin).convert('RGBA')
  size=atlas.width//8
  tile=tex.resize((size,size),Image.Resampling.NEAREST)
  region=atlas.crop((0,7*size,size,8*size))
  assert not region.getbbox() or region.tobytes()==tile.tobytes(),path
  atlas.paste(tile,(0,7*size))
  atlas.save(skin)

if __name__=='__main__':
 tandem()
 for key,mounts in [('r77',{'su_33':(69,34,32),'su_30':(69,34,32)}),
                    ('r60',{'mig_29':(55.84,30.5,26),'su_24m':(73.92,34.8,55.92)})]:
  mesh,tex=make(key)
  icons(key,mesh)
  for name,mount in mounts.items():install(name,key,mesh,tex,mount)
