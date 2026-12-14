import json,collections
from pathlib import Path
import numpy as np
root=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/models/bedrock/vehicle'
def triangles(v):
 return np.array(v).reshape(-1,4,3)[:,[0,1,2,0,2,3]].reshape(-1,3,3)
def intersects(a,b):
 # Segment/triangle intersections
 start=a[:,:,None,:];delta=np.roll(start,-1,axis=1)-start
 e,f=b[:,1]-b[:,0],b[:,2]-b[:,0]
 h=np.cross(delta,f);det=(e*h).sum(-1)
 off=start-b[:,0];q=np.cross(off,e)
 with np.errstate(divide='ignore',invalid='ignore'):
  u=(off*h).sum(-1)/det;v=(delta*q).sum(-1)/det;t=(f*q).sum(-1)/det
  return ((abs(det)>1e-8)&(u>=0)&(v>=0)&(u+v<=1)&(t>=0)&(t<=1)).any()
for n in ('mig_29','su_33','su_24m'):
 bones={b['name']:b['poly_mesh']['positions'] for b in json.loads((root/(n+'.geo.json')).read_text())['minecraft:geometry'][0]['bones'] if 'poly_mesh' in b}
 hull=triangles(bones['pilot_shell_body'])
 for side in 'lr':
  v=bones['pilot_intake_'+side]
  tris=triangles(v)
  assert np.linalg.norm(np.cross(tris[:,1]-tris[:,0],tris[:,2]-tris[:,0]),axis=1).min()>1e-5
  edges=collections.Counter(tuple(sorted((tuple(a),tuple(b)))) for face in tris for a,b in zip(face,np.roll(face,1,0)))
  assert all(count==2 for edge,count in edges.items() if min(x[2] for x in edge)<0)
  front=triangles(v[192:])
  print(n,side,intersects(front,hull),intersects(hull,front))
  assert not intersects(front,hull) and not intersects(hull,front)
