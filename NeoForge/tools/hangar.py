from pathlib import Path
import json
base=Path(__file__).resolve().parents[1]/'resources'
assets=base/'assets/flightblocks'
def put(p,d):
 p.parent.mkdir(parents=True,exist_ok=True)
 p.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n')
for p in (assets/'lang').glob('*.json'):
 d=json.loads(p.read_text())
 d['itemGroup.flightblocks']='Flight Blocks'
 for k in ['mig_29','su_33','su_24m','storm_shadow']:
  d['item.flightblocks.'+k]=d['entity.flightblocks.'+k]
  put(assets/('models/item/'+k+'.json'),{'parent':'minecraft:item/generated','textures':{'layer0':'flightblocks:item/'+k}})
 put(p,d)
for p in (base/'data/flightblocks/sbw/vehicles').glob('*.json'):
 d=json.loads(p.read_text())
 w=d['Weapons']['Storm']
 for entry in w['AmmoType']:entry['Ammo']='flightblocks:storm_shadow'
 w['Icon']='flightblocks:textures/overlay/storm_shadow.png'
 put(p,d)
