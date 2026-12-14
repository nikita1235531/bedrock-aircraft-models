from pathlib import Path
import json,zipfile,sys
from collections import Counter
import numpy as np
root=Path(__file__).resolve().parents[1]
def cubes(bones):
 return Counter(json.dumps(c,sort_keys=True) for b in bones if not b["name"].startswith("move_fb_store_") for c in b.get('cubes',[]))
with zipfile.ZipFile(root/'FlightBlocks-0.2.7.jar') as old,zipfile.ZipFile(root/'FlightBlocks-0.3.1-AMW.jar') as prev,zipfile.ZipFile(sys.argv[1]) as new:
 a='assets/flightblocks/'
 sounds=json.loads(new.read(a+'sounds.json'))
 lang=json.loads(new.read(a+'lang/ru_ru.json'))
 for n in ('mig_29','su_33','su_24m'):
  key=a+'models/bedrock/vehicle/'+n+'.geo.json'
  before,after=[json.loads(z.read(key))['minecraft:geometry'][0]['bones'] for z in [old,new]]
  # Mounted models are checked against every animated part in resources.py.
  expected=cubes(before)
  if n=='su_24m':
   last=json.loads(prev.read(key))['minecraft:geometry'][0]['bones']
   def grey_blocks(parts):
    return [b for b in parts if b['name'].startswith(('move_fb_mid_', 'move_fb_round_'))]
   removed=cubes(grey_blocks(last))
   assert sum(removed.values())==36 and not cubes(grey_blocks(after))
   assert removed<=expected
   expected-=removed
  assert expected==cubes(after)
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
