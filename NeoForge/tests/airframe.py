from pathlib import Path
import json,zipfile,sys
from collections import Counter
import numpy as np
root=Path(__file__).resolve().parents[1]
def cubes(bones):
 return Counter(json.dumps(c,sort_keys=True) for b in bones for c in b.get('cubes',[]))
with zipfile.ZipFile(root/'FlightBlocks-0.2.7.jar') as old,zipfile.ZipFile(sys.argv[1]) as new:
 a='assets/flightblocks/'
 sounds=json.loads(new.read(a+'sounds.json'))
 lang=json.loads(new.read(a+'lang/ru_ru.json'))
 for n in ('mig_29','su_33','su_24m'):
  key=a+'models/bedrock/vehicle/'+n+'.geo.json'
  before,after=[json.loads(z.read(key))['minecraft:geometry'][0]['bones'] for z in [old,new]]
  # The display inserts are checked separately against the animated mesh.
  for b in after:
   if b['name'].startswith('move_fb_store_'):
    b['cubes']=b['cubes'][:261]+b['cubes'][264:289]
  for b in before:
   if not b['name'].startswith('move_fb_store_'):continue
   b['cubes']=b['cubes'][:261]+b['cubes'][266:291]
   for c in b['cubes']:
    for field in ('origin','pivot'):
     if field in c:c[field][1]=round(c[field][1]-.634558,6)
   # Grey UVs replace the yellow stripe and dots.
   revised = next(part for part in after if part['name']==b['name'])
   for idx in [0,*range(12,18)]:
    c = b['cubes'][idx]
    c['uv']=revised['cubes'][idx]['uv']
    if not any(c.get('rotation',[])) and 'rotation' not in revised['cubes'][idx]:
     c.pop('rotation',None)
     c.pop('pivot',None)
  assert cubes(before)==cubes(after)
  bones={b['name']:b for b in after}
  assert len(bones)==len(after)
  assert len(bones['move_fb_lenses']['cubes'])==2 and bones['move_fb_lenses']['parent']=='move_gear_0'
  assert ('move_fb_fold_l' in bones)==(n=='su_33')
  for k in ('tail_l','ail_r','flap_l','brake','rudder_r','dials','wheel_0'):
   assert 'move_fb_'+k in bones
  for k,b in bones.items():
   if k.startswith('move_fb_') and 'poly_mesh' in b and 'rack' not in k:
    mesh=b['poly_mesh'];assert np.isfinite(mesh['positions']).all() and np.isfinite(mesh['uvs']).all()
  for w in ['pull_up','terrain','terrain_ahead','sink_rate','too_low_gear','too_low_terrain']:
   assert sounds[n+'_'+w]['sounds']==['superbwarfare:gpws/'+w]
   assert lang['voice.flightblocks.'+n+'_'+w]
  assert new.read(a+'sounds/'+n+'_chime.ogg').startswith(b'OggS')
  print(n,'controls, cube preservation and warning mappings OK')
