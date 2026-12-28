from check_showroom import connected_parts
from pathlib import Path
import json,base64,io
from PIL import Image
import numpy as np
from math import sin,cos,radians

def validate(path):
 model=json.loads(path.read_text(encoding="utf-8-sig"))
 assets=Path("resources/assets/flightblocks")
 game=json.loads((assets/"models/item"/(path.stem+".json")).read_text())
 atlas=Image.open(assets/'textures/item/fleet.png')
 assert atlas.tobytes()==Image.open(io.BytesIO(base64.b64decode(model['textures'][0]['source'].split(',')[1]))).tobytes()
 hull=json.loads((assets/'models/item'/(path.stem+'_hull.json')).read_text())
 glass=json.loads((assets/'models/item'/(path.stem+'_glass.json')).read_text())
 assert len(glass['elements'])==(10 if path.stem=='helicopter' else 5)
 assert game['elements'][:len(hull['elements'])+len(glass['elements'])]==hull['elements']+glass['elements']
 assert len(model['elements'])==len(game['elements'])
 owners={child:g for node,g in zip(model['outliner'],model['groups']) for child in node['children']}
 centers=[];sizes=[];matrices=[];labels=[]
 for i,(cube,g) in enumerate(zip(model['elements'],game['elements'])):
  lo,hi=np.array(cube["from"]),np.array(cube["to"])
  assert np.all(hi>lo) and np.allclose(lo,g['from']) and np.allclose(hi,g['to'])
  assert len(cube['faces'])==6
  for side,face in cube['faces'].items():
   uv=face['uv']
   limits=atlas.crop(tuple(map(round,uv))).getextrema()[3]
   if owners[cube["uuid"]]["name"]=="glazing":
    assert 0<limits[0]<100 and limits[1]<255
   else:assert limits==(255,255)
   assert np.allclose(uv,np.array(g['faces'][side]['uv'])*[32,16,32,16],atol=.00051)
   assert 0<=uv[0]<uv[2]<=512 and 0<=uv[1]<uv[3]<=256


  name=owners[cube["uuid"]]["name"]
  labels.append(name+"_"+str(i))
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


if __name__=='__main__':
 results=[validate(Path('models/blockbench')/(name+'.bbmodel')) for name in ['buk_m2e','buk_fire_station','buk_radar','helicopter']]
 assert all(results)
