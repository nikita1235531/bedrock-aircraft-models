from pathlib import Path
import json,base64,io,re
from PIL import Image,ImageChops
import numpy as np
from math import sin,cos,radians

def validate(path):
 model=json.loads(path.read_text(encoding="utf-8-sig"))
 assets=Path("resources/assets/flightblocks")
 game=json.loads((assets/"models/item"/(path.stem+".json")).read_text())
 atlas=Image.open(assets/"textures/item"/(path.stem+".png")).convert("RGBA")
 embed=Image.open(io.BytesIO(base64.b64decode(model["textures"][0]["source"].split(",")[1]))).convert("RGBA")
 assert atlas.tobytes()==embed.tobytes()
 assert len(model["elements"])==len(game["elements"])
 assert len({g["uuid"] for g in model['groups']})==len(model['groups'])
 groups={g["uuid"]:g for g in model['groups']}
 owners={child:groups[node['uuid']] for node in model['outliner'] for child in node['children']}
 wheels=[g for g in model['groups'] if re.match('Wheel [RL][1-4]',g['name'])]
 if 'decor' not in path.name:
  assert game.get("render_type")=="minecraft:translucent"
  assert sum(g['name']=='Glazing' for g in owners.values())==6
  assert any(g['name']=='Cab interior' for g in owners.values())
  assert len(wheels)==8 and len({tuple(g["origin"]) for g in wheels})==8
  assert len({g["origin"][2] for g in wheels})==4
 centers=[];sizes=[];matrices=[];labels=[]
 for i,(cube,g) in enumerate(zip(model['elements'],game['elements'])):
  lo,hi=np.array(cube["from"]),np.array(cube["to"])
  assert np.all(hi>lo) and np.allclose(lo,g['from']) and np.allclose(hi,g['to'])
  assert len(cube['faces'])==6
  for side,face in cube['faces'].items():
   uv=face['uv']
   limits=atlas.crop(uv).getextrema()[3]
   if owners[cube["uuid"]]["name"]=="Glazing":
    assert 0<limits[0]<100 and limits[1]<255
   else:assert limits==(255,255)
   assert np.allclose(uv,np.array(g['faces'][side]['uv'])*64)
   assert 0<=uv[0]<uv[2]<=1024 and 0<=uv[1]<uv[3]<=1024
   dims=(hi-lo)[[0,2] if side in ('up','down') else [2,1] if side in ('east','west') else [0,1]]
   assert np.max(abs(np.array(uv[2:])-uv[:2]-np.maximum(1,dims*10)))<.501
  name=owners[cube["uuid"]]["name"]
  labels.append(name+"_"+str(i+1))
  center=(lo+hi)*.5
  mat=np.eye(3)
  for axis,a in enumerate(cube.get('rotation',[0,0,0])):
   if not a:continue
   assert g['rotation']['angle']==a
   ax=(axis+1)%3;ay=(axis+2)%3
   angle=radians(a)
   mat[ax,ax]=mat[ay,ay]=cos(angle)
   mat[ax,ay]=-sin(angle);mat[ay,ax]=sin(angle)
  centers.append(center);sizes.append(.5*(hi-lo));matrices.append(mat)
 return connected_parts(path,centers,sizes,matrices,labels)

def connected_parts(path,centers,sizes,matrices,labels):
 centers=np.array(centers);sizes=np.array(sizes);matrices=np.array(matrices)
 extent=np.einsum("ijk,ik->ij",abs(matrices),sizes)
 connected=[{i} for i in range(len(centers))]
 for i,j in zip(*np.where(np.triu(np.all(abs(centers[:,None]-centers[None,:])<=extent[:,None]+extent[None,:]+.0001,axis=2),1))):
  axes=np.vstack([matrices[i].T,matrices[j].T,np.cross(matrices[i].T[:,None,:],matrices[j].T).reshape(9,3)])
  dist=abs(axes@(centers[i]-centers[j]))
  radii=abs(axes@matrices[i])@sizes[i]+abs(axes@matrices[j])@sizes[j]
  if np.all(dist<=radii+.0001):
   connected[i].add(j);connected[j].add(i)
 open_set={0};linked=set()
 while open_set:
  i=open_set.pop();linked.add(i)
  open_set.update(connected[i]-linked)
 loose=[labels[i] for i in range(len(labels)) if i not in linked]
 print(path.stem,len(labels),'detached',len(loose),loose[:22])
 return not loose

if __name__=="__main__":
 checks=[validate(p) for p in Path("models/blockbench").glob("iskander*.bbmodel")]
 assert len(checks)==7 and all(checks)
