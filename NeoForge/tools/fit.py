"""Run after effects.py and stations.py to fit the game models."""
from pathlib import Path
import json,copy
from PIL import Image
base=Path(__file__).resolve().parents[1]
assets=base/'resources/assets/flightblocks'
repo=base.parent
def put(p,d):p.write_text(json.dumps(d,separators=(',',':'),ensure_ascii=False))
def box(p,size,u):
    return dict(origin=[a-b/2 for a,b in zip(p,size)],size=size,uv={key:dict(uv=[u,1001],uv_size=[1,1]) for key in ('north','south','east','west','up','down')})
def shift(c,dy):
    for k in ['pivot','origin']:
        if k in c:c[k][1]=round(c[k][1]+dy,6)
def transform(c,factor,offset):
    for k in ['pivot','origin','size']:
        if k in c:c[k]=[round(factor*t+(0 if k=='size' else d),6) for t,d in zip(c[k],offset)]

airborne=json.loads((repo/'storm_shadow.geo.json').read_text())
raw=[c for b in airborne['minecraft:geometry'][0]['bones'] for c in b['cubes']]
folded=next(b['cubes'] for b in json.loads((repo/'Flight-Blocks/su_24m/su_24m.geo.json').read_text())['minecraft:geometry'][0]['bones'] if b['name']=='pilot_decor_storm_shadow_left')
assert len(folded)==len(raw)==291
scale=1.32
for name,seatZ in [('mig_29',66.6),('su_33',70.4),('su_24m',86.8)]:
    geo=assets/'models/bedrock/vehicle'/(name+'.geo.json')
    data=base/'resources/data/flightblocks/sbw/vehicles'/(name+'.json')
    g=json.loads(geo.read_text());d=json.loads(data.read_text())
    bones=g['minecraft:geometry'][0]['bones'];by={b['name']:b for b in bones}
    seats=d['Seats'] if isinstance(d['Seats'],list) else [d['Seats']]
    d['PassengerRenderScale']=.57
    for seat in seats:
        cushion=by['seat_center' if len(seats)==1 else 'seat_left' if seat['Position'][0]<0 else 'seat_right']['cubes'][2]
        seat['Position'][1]=round((cushion['origin'][1]+cushion['size'][1]-7)/16,5)
        seat['Position'][2]=seatZ/16
    if name=='su_24m':
        mount=dict(name='gear_mounts',parent=bones[0]['name'],pivot=[0,0,0],cubes=[])
        bones.append(mount)
        for side in (-1,0,1):
            leg=by['move_gear_'+str(side)]
            for c in leg['cubes']:shift(c,-.11661 if side else -.084338)
            if not side:
                leg['pivot']=[0,34,-92.5]
                leg['cubes'].append(box([0,32.4,-92.5],[3.1,6.6,3.8],985))
                continue
            x=-side
            leg['pivot']=[x*22,27,33.6]
            leg['cubes']+=[
                box([x*22,26.8,33.6],[5.3,5.1,5.6],981),
                box([x*25,22.4,34.4],[7,2.1,2.6],985),
                box([x*26.6,16.3,35.1],[4.4,1.9,2.4],985),
                box([x*26.7,12.1,35.6],[1.94,5,1.94],985),
                box([x*28.3,5.75,36.4],[6.5,2.2,2.2],981)]
            mount['cubes'].append(box([x*22,26.6,33.6],[6.8,3.5,7.4],985))
    # Reuse the folded display mesh with the original projectile UVs in a free atlas tile.
    texture=assets/'textures/bedrock/vehicle'/(name+'.png')
    atlas=Image.open(texture).convert('RGBA')
    atlas.paste(Image.open(assets/'textures/bedrock/projectile/storm_shadow.png').convert('RGBA').resize((256,256),Image.Resampling.NEAREST),(0,640))
    atlas.save(texture)
    d['Weapons']['Storm'].pop('ProjectileDummyInfo',None)
    for slot in (1,2):
        dummy=by['dummy_0_2_'+str(slot)]
        dummy['name']='move_fb_store_'+str(slot)
        dummy['pivot'][1]-=.82
        dummy['cubes']=copy.deepcopy(folded)
        origin=[52.96,-10.624,47.68]
        fac=scale/1.184
        delta=[p-fac*a for p,a in zip(dummy['pivot'],origin)]
        for c,src in zip(dummy['cubes'],raw):
            transform(c,fac,delta)
            c['uv']=copy.deepcopy(src['uv'])
            for face in c['uv'].values():face['uv'][1]+=640
    put(geo,g);put(data,d)
for b in airborne['minecraft:geometry'][0]['bones']:
    transform(b,scale,[0]*3)
    for c in b['cubes']:transform(c,scale,[0]*3)
airborne['minecraft:geometry'][0]['description']['visible_bounds_width']=8
put(assets/'models/bedrock/projectile/storm_shadow.geo.json',airborne)
