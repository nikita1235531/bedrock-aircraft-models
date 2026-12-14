import json,numpy as np,collections
for n in ('r27','r73','mig_29','su_33'):
 for key,v,q in json.load(open(n+'.geo.json.baked')):
  if not n.startswith('r') and 'rack' not in key:continue
  t=np.array(v['positions']).reshape(-1,3,3)
  normal=np.cross(t[:,1]-t[:,0],t[:,2]-t[:,0])
  edges=collections.Counter((tuple(face[k]),tuple(face[(k+1)%3])) for face in t for k in range(3))
  bad=sum(1 for (a,b),c in edges.items() if c!=1 or edges[b,a]!=1 or a==b)
  area=np.linalg.norm(normal,axis=1)
  vol=np.sum(normal*t[:,0])/6
  print(n,key,len(t),area.min(),bad,vol)
  assert bad==0 and area.min()>0 and vol>0 and np.isfinite(t).all()
  assert len({tuple(sorted(map(tuple,face))) for face in t})==len(t)
