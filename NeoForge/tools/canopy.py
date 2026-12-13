"""Fit an opaque, stationary dashboard cover under each moving windscreen."""
from pathlib import Path
import json
from PIL import Image
assets=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks'
def panel(x,y,z,w,h,d,u):
    uv={s:{'uv':[u,1001],'uv_size':[1,1]} for s in ('north','south','east','west','up','down')}
    return {'origin':[x-w/2,y-h,z],'size':[w,h,d],'uv':uv}
for name,end in [('mig_29',-82.6),('su_33',-92.3),('su_24m',-104.7)]:
    path=assets/'models/bedrock/vehicle'/(name+'.geo.json')
    g=json.loads(path.read_text())
    bones=g['minecraft:geometry'][0]['bones'];by={b['name']:b for b in bones}
    if 'move_fb_glass' in by:continue
    atlas=Image.open(assets/'textures/bedrock/vehicle'/(name+'.png'))
    glass=by['pilot_glass'];opaque=[];panes=[]
    for c in glass['cubes']:
        face=c['uv']['north']
        xy=tuple(int(a+b/2) for a,b in zip(face['uv'],face['uv_size']))
        (panes if atlas.getpixel(xy)[3]<255 else opaque).append(c)
    assert panes and opaque
    glass['cubes']=opaque
    bones.append(dict(name='move_fb_glass',pivot=glass['pivot'],parent='move_fb_canopy',cubes=panes))
    frame=by['pilot_collar']['cubes']
    half=frame[0]['origin'][0]
    _,y,z=frame[2]['origin'];y+=frame[2]['size'][1]
    # Tie the full dashboard width into both rails and the front bulkhead.
    start=z+.38;length=end-start
    pieces=[panel(0,y-.09,start,2*half+.55,2.4,length,981),
            panel(0,y+.045,start+1.18,2*half-.42,.48,length-1.42,985),
            panel(0,y-.18,end-1.5,2*half+.32,5.4,1.66,981)]
    for s in (-1,1):
        pieces.append(panel(s*(half+.08),y+.08,z+.12,1.06,2.05,length+.4,985))
        pieces.append(panel(s*(half-.68),y+.16,start+1.55,.56,.36,length-2.1,981))
        for i in range(5):
            pieces.append(panel(s*(half*.46),y+.11,start+length*.32+i*.56,half*.55,.18,.26,981))
    bones.append(dict(name='instrument_deck',parent=bones[0]['name'],pivot=[0,y,z],cubes=pieces))
    path.write_text(json.dumps(g,separators=(',',':')))
