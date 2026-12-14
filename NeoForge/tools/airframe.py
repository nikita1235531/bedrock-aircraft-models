"""Split existing skins at hinges, interpolate UVs and close cut faces."""
from pathlib import Path
import numpy as np,json
from PIL import Image
root=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks'
def unpack(b):
 m=b['poly_mesh']
 return [np.array([m['positions'][p]+m['uvs'][t] for p,_,t in f]) for f in m['polys']]
def pack(faces):
 p=[];u=[];polys=[]
 for f in faces:
  for i in range(1,len(f)-1):
   t=f[[0,i,i+1]]
   if np.linalg.norm(np.cross(t[1,:3]-t[0,:3],t[2,:3]-t[0,:3]))<1e-7:continue
   polys.append([[j,0,j] for j in range(len(p),len(p)+3)])
   p.extend(t[:,:3].round(6).tolist());u.extend(t[:,3:].tolist())
 assert polys
 return dict(normalized_uvs=True,positions=p,uvs=u,polys=polys)
def split(faces,plane):
 halves=[[],[]];edges=[]
 for f in faces:
  d=[plane(*v[:3]) for v in f]
  if max(d)<=0 or min(d)>=0:
   halves[int(max(d)>0)].append(f);continue
  out=[[],[]]
  for i,v in enumerate(f):
   if d[i]*d[i-1]<0:
    q=v+(f[i-1]-v)*(d[i]/(d[i]-d[i-1]))
    for h in out:h.append(q)
   for j in range(2):
    if (2*j-1)*d[i]>=0:out[j].append(v)
  for j in range(2):halves[j].append(np.array(out[j]))
  for i,v in enumerate(out[0]):
   w=out[0][i-1]
   if max(abs(plane(*a[:3])) for a in (v,w))<1e-6:edges.append((v,w))
 if edges:
  center=np.mean(edges,axis=(0,1))
  for i,h in enumerate(halves):
   for v,w in edges:
    t=np.array([v,w,center]);t[:,3:]=center[3:]*0+edges[0][0][3:]
    h.append(t[::-1] if i else t)
 return halves
def separate_tip(ail,sign,num):
 # Stop the aileron just inboard of the rigid end strip and its navigation light.
 limit=(90.5,116.4,141.05)[num]
 return split(ail,lambda x,y,z:sign*x-limit)

for num,n in enumerate(['mig_29','su_33','su_24m']):
 path=root/f'models/bedrock/vehicle/{n}.geo.json'
 g=json.loads(path.read_text());bones=g['minecraft:geometry'][0]['bones'];by={b['name']:b for b in bones}
 if 'move_fb_lenses' in by:continue
 def part(name,parent,pivot,faces=None,cubes=None):
  obj=dict(name='move_fb_'+name,parent=parent,pivot=pivot)
  if faces is not None:obj['poly_mesh']=pack(faces)
  if cubes is not None:obj['cubes']=cubes
  bones.append(obj);return obj['name']
 im=Image.open(root/f'textures/bedrock/vehicle/{n}.png')
 lights=[]
 for k,b in by.items():
  if k in ['pilot_panel','pilot_side_consoles'] or k.startswith('console_'):
   keep=[]
   for c in b['cubes']:
    rgb=im.getpixel(tuple(c['uv']['north']['uv']))[:3]
    (lights if (max(rgb)-min(rgb)>50 and rgb[2]<=max(rgb[0],rgb[1])) or min(rgb)>=185 else keep).append(c)
   b['cubes']=keep
 part('dials',by['pilot_panel']['parent'],[0,0,0],cubes=lights)
 for idx in [-1,0,1]:
  k='move_gear_'+str(idx);cs=by[k]['cubes'];start,end=(12,90) if idx==0 else (11,89 if num==2 else 50)
  pivot=list(cs[start]['pivot']);pivot[0]=0
  part('wheel_'+str(idx),k,pivot,cubes=cs[start:end]);del cs[start:end]
  if not idx:
   part('lenses',k,[0,0,0],cubes=cs[10:12]);del cs[10:12]
 for sign,side in [(1,'l'),(-1,'r')]:
  k='pilot_wing_'+side;b=by[k];parent=b['parent']
  wing=[];tail=[]
  for f in unpack(b):(tail if f[:,2].min()>[70,80,90][num] else wing).append(f)
  part('tail_'+side,parent,[sign*[21,25,26][num],[38,41,42][num],[95,111,125][num]],tail)
  if num==2:
   b['poly_mesh']=pack(wing);parent='move_fb_sweep_'+side;b=by[parent];wing=unpack(b)
  start,axis,breakX,height=[(33,41,61,42),(40,49,94,45),(48,66,95,46)][num]
  inner,outer=split(wing,lambda x,y,z:sign*x-start)
  mid,tip=split(outer,lambda x,y,z:sign*x-breakX)
  front,flap=split(mid,lambda x,y,z:z-axis)
  edge,ail=split(tip,lambda x,y,z:z-[46,55,78][num])
  ail,strip=separate_tip(ail,sign,num)
  part('flap_'+side,parent,[sign*start,height,axis],flap)
  if num==1:parent=part('fold_'+side,parent,[sign*breakX,45,43],edge)
  else:front+=edge
  part("tip_"+side,k if num==0 else parent,[0,0,0],strip)
  part('ail_'+side,parent,[sign*breakX,height-1,[46,55,78][num]],ail)
  b['poly_mesh']=pack(inner+front)
  fin=by.get('pilot_fin_'+side)
  if fin:
   z=[92,109,145][num]
   lead,rudder=split(unpack(fin),lambda x,y,q:q-z)
   fin['poly_mesh']=pack(lead)
   part('rudder_'+side,fin['parent'],[sign*[24,27,0][num],62,z],rudder)
 spine=by['pilot_spine'];z=[4,5,-12][num]
 front,rest=split(unpack(spine),lambda x,y,q:q-z)
 mid,rear=split(rest,lambda x,y,q:q-z-25)
 h=[52,58,56][num]
 low,brake=split(mid,lambda x,y,q:y-h+.076*(q-z))
 spine['poly_mesh']=pack(front+low+rear)
 part('brake',spine['parent'],[0,h,z],brake)
 print(n,len(lights),len(bones))
 path.write_text(json.dumps(g,ensure_ascii=False,separators=(',',':')))
