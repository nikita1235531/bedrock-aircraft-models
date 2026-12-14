"""Reshape only intake mesh vertices, retaining the original atlas and animation bones."""
import json
from pathlib import Path
import numpy as np
root=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/models/bedrock/vehicle'
# Cross sections from upper outside corner counterclockwise in model space.
profiles={
'mig_29':([(25,40.5),(13,40.5),(11.8,39),(11.8,34),(12,29),(12.4,25),(14,23),(24.8,23),(26.6,25),(26.8,29),(26.8,34),(26.3,39)],-57,7,0.3,4.2,17.4),
'su_33':([(30.8,44.4),(17.2,44.4),(16,43.2),(16.4,38),(16.8,33),(17.3,27.7),(18.2,26.8),(32,26.8),(32.9,27.7),(32.6,33),(32.2,38),(31.9,43.2)],-47,10,1.3,5.4,18.7),
'su_24m':([(29.5,50.4),(20.2,50.4),(19.3,49.5),(19.3,43),(19.3,36),(19.3,30),(20.1,29.3),(29.5,29.3),(30.4,30.2),(30.4,36),(30.4,43),(30.4,49.5)],-59,-6,-2.4,5,20.4)}
def update(name,mesh,side):
 profile,z,slant,sweep,depth,inside=profiles[name]
 outline=np.array(profile)
 lo,base=outline.min(0);hi,top=outline.max(0)
 def section(margin,d):
  pts=[]
  for x,y in outline:
   u=(x-lo)/(hi-lo);v=(y-base)/(top-base)
   pts.append([x+margin*(1-2*u)+max(0,inside-lo-margin)*(1-u)*d/depth,y+margin*(1-2*v),z+slant*(1-v)+sweep*u+d])
  return np.array(pts)
 def mirror(r):
  if side<0:r=r[(1-np.arange(12))%12]*[-1,1,1]
  return r.round(6).tolist()
 rings=[mirror(section(a,b)) for a,b in [(0,0),(.68,.18),(1.05,1.08),(1.6,depth)]]
 v=mesh['positions']
 assert len(v)==356
 if v[:1]==rings[0][:1]:
  return
 # Keep the samples inside the dark tiles even at a glancing angle.
 for start in range(240,356,4):
  tile=np.array(mesh['uvs'][start:start+4])
  center=tile.mean(0)
  mesh['uvs'][start:start+4]=(center+.60*(tile-center)).tolist()
 # Blend the shoulder into the unmodified aft mesh.
 shoulder=np.array(v[1:48:4])
 shoulder[:,:2]=.44*shoulder[:,:2]+.56*np.array(rings[0])[:,:2]
 shoulder=shoulder.round(6).tolist()
 for i in range(12):
  j=(i+1)%12
  v[4*i:4*i+4]=[rings[0][i],shoulder[i],shoulder[j],rings[0][j]]
  v[48+4*i]=shoulder[i];v[51+4*i]=shoulder[j]
  for k in range(3):
   a,b=rings[k:k+2];idx=192+k*48+i*4
   v[idx:idx+4]=[a[i],a[j],b[j],b[i]]
 for k in range(5):
  i=336+4*k
  v[i:i+4]=[rings[-1][j%12] for j in [-k,k+1,k+2,-k-1]]
for name in profiles:
 p=root/(name+'.geo.json')
 data=json.loads(p.read_text())
 for b in data['minecraft:geometry'][0]['bones']:
  if b['name'] in ('pilot_intake_l','pilot_intake_r'):
   update(name,b['poly_mesh'],1 if b['name'].endswith('_l') else -1)
 p.write_text(json.dumps(data,ensure_ascii=False,separators=(',',':')))
