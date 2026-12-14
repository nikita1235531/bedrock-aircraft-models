"""Generate raised switch banks beneath the four small cabin displays."""
import json
from pathlib import Path
for file in (Path(__file__).resolve().parents[1]/'resources/assets/flightblocks/models/bedrock/vehicle').glob('*.geo.json'):
    data=json.loads(file.read_text())
    bones=data['minecraft:geometry'][0]['bones']
    by={b['name']:b for b in bones}
    if 'move_fb_displays' not in by:continue
    group=dict(name='move_fb_switches',parent=by['move_fb_displays']['parent'],pivot=[0,0,0],cubes=[])
    for face in by['move_fb_displays']['cubes'][:4]:
        x,y,z=face['origin']
        w=face['size'][0]
        def part(dx,dy,dz,width,height,depth,uv):
            group['cubes'].append(dict(origin=[round(x+dx*w,5),round(y+dy*w,5),round(z+dz*w,5)],
                pivot=face['pivot'],rotation=face['rotation'],size=[round(v*w,5) for v in (width,height,depth)],
                uv={side:dict(uv=uv,uv_size=[2,2]) for side in ['up','down','north','south','east','west']}))
        for i in range(3):
            off=.17+.33*i
            part(off-.065,-.145,.042,.13,.115,.092,[642,968])
            part(off-.025,-.116,.13,.05,.06,.085,[866,489])
            part(off-.04,-.136+.055*(i%2),.202,.08,.05,.044,[866,489])
    bones[:]=[b for b in bones if b['name']!=group['name']]+[group]
    file.write_text(json.dumps(data,separators=(',',':'),ensure_ascii=False))
