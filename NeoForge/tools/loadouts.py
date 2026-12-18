"""Generate two original game meshes and assign the user-selected inventory slots."""
import math,json,copy
from pathlib import Path
from PIL import Image
import numpy as np
root=Path(__file__).resolve().parents[1]/'resources'
a=root/'assets/flightblocks'
def put(path,obj):
 path.parent.mkdir(parents=True,exist_ok=True)
 path.write_text(json.dumps(obj,ensure_ascii=False,separators=(',',':')))
def make(name):
 big=name in ('r27','r77')
 palette=[(155,169,172),(139,154,158),(110,126,133),(70,81,89),(46,51,60),(208,220,218),(185,201,202),(161,70,65),(200,215,216),(94,111,118),(29,30,36),(119,134,145)]
 if name=='r77':
  palette[:5]=[(219,224,222),(185,193,194),(140,146,153),(83,88,98),(233,236,230)]
  palette[6]=(231,233,226)
  palette[7]=(190,112,37)
 if name=='r60':
  palette[:4]=[(215,218,206),(180,191,180),(131,149,146),(86,95,84)]
  palette[10]=(43,59,57)
 tex=Image.new('RGBA',(128,128))
 for y in range(128):
  for x in range(128):
   if y<82:
    j=y%20
    if big:
     c=4 if x<5 else 6 if x<21 else 0 if x<71 else 1 if x<81 else 0 if x<116 else 2 if x<125 else 3
     if 20<=x<=23 or 44<=x<46 or 67<=x<70 or 113<=x<116:c=8
     if 25<=x<28 or 52<=x<56 or 95<=x<98:c=1
     if 80<x<91 and 2<j<8:c=2 if x%5<3 else 1
     if 30<x<34 and 3<=j<6:c=7
    else:
     c=10 if x<6 else 3 if x<8 else 6 if x<16 else 0 if x<42 else 1 if x<46 else 0 if x<98 else 1 if x<120 else 3
     if x in (11,12,23,24,48,49,80,81,114,115):c=8
     if 59<x<72 and 3<=j<=7:c=1 if x%6<3 else 0
     if 18<x<22 and 4<=j<7:c=7
    if j in (0,1) and (28 if big else 15)<x<118:c=1
    if 12<=j<15 and 37<x<84:c=2 if j==12 else 1
    if j in (3,4) and x in [36,37,93,94]:c=2
   elif y<113:
    c=0 if y<102 else 6
    if y<87 or y in (100,101):c=1
    if x%19 in (0,1):c=6
    if (65<=x<=68 if big else 107<=x<111) and y>=102:c=7
   else:c=min(x//10,11)
   shade=0 if y>112 or c==10 else [-5,0,-2,4,0,6,-3,0][((x//7)*37+(y//5)*7)%8]
   tex.putpixel((x,y),tuple(v+shade for v in palette[c])+(255,))
 tex.save(a/f'textures/bedrock/projectile/{name}.png')
 points=[];polys=[];uv=[]
 def face(ps,c,coords=None):
  ids=[]
  for j,p in enumerate(ps):
   u,v=coords[j] if coords else (20*c+9,120)
   ids.append([len(points),0,len(uv)]);points.append([round(x,5) for x in p]);uv.append([u/256,1-v/128])
  polys.append(ids)
 L=54 if big else 43
 R=1.94 if big else 1.81
 if big:
  sections=[(0,.39),(.013,.48),(.038,.52),(.046,.63),(.079,.70),(.13,.82),(.168,.91),(.18,.95),(.19,.95),(.21,.88),(.24,.88),(.34,.88),(.485,.88),(.55,.89),(.60,.99),(.63,1.04),(.70,1.04),(.83,1.04),(.917,1.04),(.93,1.07),(.947,1.07),(.96,.96),(.99,.94),(1,.89),(1,.72),(.982,.68),(.977,.02)]
 else:
  sections=[(0,.57),(.012,.68),(.044,.69),(.057,.82),(.064,1.01),(.09,1.01),(.10,.945),(.143,.945),(.153,1.06),(.17,1.06),(.19,1.0),(.295,1.0),(.33,.96),(.345,.99),(.42,.99),(.47,.99),(.63,.99),(.67,.92),(.805,.92),(.87,.86),(.891,.86),(.9,.91),(.923,.91),(.935,.78),(.978,.78),(1,.72),(1,.56),(.98,.54),(.966,.02)]
 if name=='r77':
  L,R=51,1.58
  sections=[(0,.08),(.043,.46),(.10,.79),(.17,.98),(.19,1),(.72,1),(.9,1),(.98,.95),(1,.92),(1,.71),(.978,.67),(.976,.02)]
 if name=='r60':
  L,R=34,1.19
  sections=[(0,.31),(.016,.54),(.046,.64),(.11,.87),(.17,1),(.41,1),(.425,.96),(.9,.96),(.94,1),(1,.9),(1,.7),(.979,.65),(.978,.02)]
 def ring(t,r):
  h=.58 if big else .68
  shape=[(1,-h),(1,h),(h,1),(-h,1),(-1,h),(-1,-h),(-h,-1),(h,-1)]
  return [(R*r*x,R*r*y,L*(t-.5)) for x,y in shape]
 prev=None
 for t,r in sections:
  cur=ring(t,r)
  if prev:
   for j in range(8):
    k=(j+1)%8
    u0=.5+255*last;u1=.5+255*t
    v0=.5+j*80/8;v1=.5+(j+1)*80/8
    face([prev[j],prev[k],cur[k],cur[j]],10,[(u0,v0),(u0,v1),(u1,v1),(u1,v0)] if t>last else None)
  else:front=cur
  prev=cur;last=t
 for j in range(8):
  k=(j+1)%8
  face([front[k],front[j],(0,0,-L/2)],4);face([cur[j],cur[k],(0,0,cur[j][2])],10)
 groups=[0]
 def blade(theta,shape,colors):
  groups.append(len(polys))
  def pt(x,y,z):return (x*math.cos(theta)-y*math.sin(theta),x*math.sin(theta)+y*math.cos(theta),z*L-L/2)
  layers=[]
  for h,lo,hi in shape:
   layers.append([pt(h,y,z) for y,z in [(-.19,lo),(.19,lo),(.19,hi),(-.19,hi)]])
  for j,(u,v) in enumerate(zip(layers,layers[1:])):
   for i in range(4):
    k=(i+1)%4
    ps=[u[i],u[k],v[k],v[i]]
    coords=[(1+(zz/L+.5)*250,84+24*(math.hypot(xx,yy)-shape[0][0])/(shape[-1][0]-shape[0][0])) for xx,yy,zz in ps] if i%2 and colors[j] in [0,1] else None
    face(ps,colors[j] if i%2 else 1,coords)
  face(layers[-1],6);face(layers[0][::-1],2)
 for k in range(4):
  angle=math.pi*(.5*k)
  if name=='r77':
   blade(angle,[(1.36,.32,.82),(2.86,.50,.798)],[0])
   # Dark lattice on four tail frames. Leave actual holes between the bars.
   for r in (1.42,2.52,3.62,4.72):
    blade(angle,[(r,.88,.973),(r+.17,.88,.973)],[3])
   for z in (.88,.909,.938,.966):
    blade(angle,[(1.4,z,z+.007),(4.89,z,z+.007)],[3])
   continue
  if name=='r60':
   blade(angle,[(1,.16,.22),(1.83,.21,.218)],[2])
   blade(angle,[(1,.235,.355),(3.43,.30,.336)],[0])
   blade(angle,[(1,.60,.96),(3.73,.78,.946),(4.18,.81,.94)],[0,2])
   continue
  if big:
   blade(angle,[(1.6,.33,.61),(2.4,.345,.605),(5.5,.429,.579),(6,.44,.574)],[2,0,6])
   blade(angle,[(1.6,.755,.961),(4.5,.845,.954),(5,.86,.953)],[1,6])
  else:
   blade(angle,[(1.3,.185,.34),(3.1,.244,.308),(3.35,.253,.3)],[1,6])
   blade(angle,[(1.3,.60,.96),(3,.711,.955),(4.75,.838,.95),(5.08,.86,.947)],[1,0,6])
  blade(angle+.7854,([(1.42,.236,.67),(2.14,.258,.64)] if big else [(1.31,.214,.83),(2.32,.23,.79)]),[1])

 # Weld the seams and cut away all hidden intersections. Keep UV seams as vertex properties.
 import manifold3d as md
 solid=None
 for start,end in zip(groups,groups[1:]+[len(polys)]):
  verts=[];tri=[]
  for face in polys[start:end]:
   i=len(verts)
   for v,_,u in face:verts.append([*points[v],*uv[u]])
   tri.append([i,i+1,i+2])
   if len(face)==4:tri.append([i,i+2,i+3])
  part=md.Manifold(md.Mesh(np.array(verts,np.float32),np.array(tri,np.uint32)).merge())
  assert part.status()==md.Error.NoError and part.volume()>0
  solid=part if solid is None else solid+part
 assert solid.status()==md.Error.NoError and len(solid.decompose())==1 and (name=="r77" or solid.genus()==0)
 merged=solid.to_mesh()
 points=merged.vert_properties[:,:3].tolist()
 uv=merged.vert_properties[:,3:].tolist()
 # Bedrock converts the X axis to the opposite handedness at bake time.
 polys=[[[int(i),0,int(i)] for i in reversed(t)] for t in merged.tri_verts]
 print(name,len(polys),'exterior faces, single solid')
 mesh=dict(normalized_uvs=True,positions=points,uvs=uv,polys=polys)
 desc=dict(identifier='geometry.'+name,texture_width=128,texture_height=128,visible_bounds_width=6,visible_bounds_height=6,visible_bounds_offset=[0,0,0])
 put(a/f'models/bedrock/projectile/{name}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=[dict(name='body',pivot=[0,0,0],poly_mesh=mesh)])]})
 put(a/f'models/item/{name}.json',{'parent':'minecraft:item/generated','textures':{'layer0':'flightblocks:item/'+name}})
 return mesh,tex
if __name__=='__main__':
 models={k:make(k) for k in ['r27','r73']}
 for p in (a/'lang').glob('*.json'):
  d=json.loads(p.read_text())
  for k in models:
   for t in ['item','entity','weapon']:d[t+'.flightblocks.'+k]=('Р-' if p.stem=='ru_ru' else 'R-')+k[1:]
  p.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n')
 for n in ('mig_29','su_33'):
  path=root/f'data/flightblocks/sbw/vehicles/{n}.json'
  geo=a/f'models/bedrock/vehicle/{n}.geo.json'
  g=json.loads(geo.read_text());d=json.loads(path.read_text())
  template=next(v for k,v in d['Weapons'].items() if k in ['Missile','r27'])
  bones=g['minecraft:geometry'][0]['bones']
  bones[:]=[b for b in bones if not b['name'].startswith(('move_fb_round_','dummy_0_1_','move_fb_rack_'))]
  by={b['name']:b for b in bones}
  for side in ['left','right']:by['pilot_decor_'+side]['cubes']=by['pilot_decor_'+side]['cubes'][:8]
  texture=a/f'textures/bedrock/vehicle/{n}.png'
  atlas=Image.open(texture).convert('RGBA')
  slots={'r27':[1,5]} if n=='mig_29' else {'r27':[1],'r73':[5]}
  d['Weapons']={};d['Seats']['Weapons']=list(slots)
  for slot,(key,mounts) in enumerate(slots.items()):
   w=copy.deepcopy(template);w.pop('ProjectileDummyInfo',None)
   w.update(Projectile='flightblocks:'+key,Name='weapon.flightblocks.'+key,Icon='flightblocks:textures/overlay/'+key+'.png',Magazine=2*len(mounts))
   for ammo in w['AmmoType']:ammo['Ammo']='flightblocks:'+key
   pos=w['ShootPos']['Positions']=[]
   mesh,skin=models[key];row=640+128*slot
   atlas.paste(skin,(0,row))
   uv=[[u/8,1-(row+(1-v)*128)/1024] for u,v in mesh['uvs']]
   for mount in mounts:
    for side in ['left','right']:
     holder=by['pilot_decor_'+side];x,y,z=holder['cubes'][mount]['pivot'];y-=3.35
     pos.append([x/16,y/16,-z/16])
     moved=dict(mesh,uvs=uv,positions=[[round(X+x,5),round(Y+y,5),round(Z+z,5)] for X,Y,Z in mesh['positions']])
     bones.append(dict(name=f'move_fb_rack_{slot}_{len(pos)}',parent=holder['parent'],pivot=[x,y,z],poly_mesh=moved))
   d['Weapons'][key]=w
  atlas.save(texture)
  put(geo,g);path.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n')
