"""Use identical folded geometry on every rack and on frame zero of release."""
from pathlib import Path
import json,copy
base=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/models/bedrock'
def load(p):
    data=json.loads(p.read_text())
    return data,data['minecraft:geometry'][0]['bones']
def save(p,g):p.write_text(json.dumps(g,separators=(',',':')))
path=base/'projectile/storm_shadow.geo.json'
g,bones=load(path)
w=next(b for b in bones if b['name']=='wings')
if len(w['cubes'])==3:
    for side,c in zip((-1,1),w['cubes'][1:]):
        c['size']=[21.648,.594,3.8808]
        c['pivot']=[side*2.3496,3.982442,10.2432]
        c['origin']=[round(x-d/2,6) for x,d in zip(c['pivot'],c['size'])]
        c['rotation']=[0,-90*side,0]
        bones.append(dict(name='move_panel_'+str(side),parent='wings',
                          pivot=[side*2.3496,3.982442,.45],cubes=[c]))
    w['cubes']=w['cubes'][:1]
    save(path,g)
# Clear the raised detail on top of the skin, including at the first frame.
# Keep the mounted panel tops at the same height under the aircraft.
panel = next(b for b in bones if b['name'] == 'move_panel_1')
lift = round(4.32 - panel['cubes'][0]['origin'][1], 6)
if lift:
    for b in bones:
        if b['name'].startswith('move_panel_'):
            b['pivot'][1] = round(b['pivot'][1] + lift, 6)
            for key in ('origin', 'pivot'):
                c = b['cubes'][0]
                c[key][1] = round(c[key][1] + lift, 6)
    support = w['cubes'][0]
    support['size'][1] = round(4.32 - support['origin'][1], 6)
    save(path, g)

p = base/'vehicle/su_24m.geo.json'
data, parts = load(p)
for station in (b for b in parts if b['name'].startswith('move_fb_store_')):
    station['pivot'][1] = round(station['pivot'][1] - lift, 6)
    if lift:
        for cube in station['cubes']:
            for key in ('origin', 'pivot'):
                if key in cube:
                    cube[key][1] = round(cube[key][1] - lift, 6)
    station['cubes'][263]['size'] = w['cubes'][0]['size']
    for index, side in enumerate((-1, 1), 264):
        c = copy.deepcopy(next(b for b in bones if b['name']=='move_panel_'+str(side))['cubes'][0])
        for key in ('origin', 'pivot'):
            c[key] = [round(x+d, 6) for x,d in zip(c[key], station['pivot'])]
        for face in c['uv'].values():
            face['uv'][1] += 640
        station['cubes'][index] = c
save(p, data)
