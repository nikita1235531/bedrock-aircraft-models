"""Check actual exported geometry including the whole canopy perimeter."""
from collections import Counter
import json,sys,zipfile,math

with zipfile.ZipFile(sys.argv[1]) as jar:
    for jet in ('su_30','su_33'):
        geo=json.loads(jar.read('assets/flightblocks/models/bedrock/vehicle/'+jet+'.geo.json'))['minecraft:geometry'][0]
        bones={b['name']:b for b in geo['bones']}
        assert len(bones)==len(geo['bones'])
        assert all(b.get('parent',jet) in bones for b in bones.values())
        assert bones['pilot_canopy_seat']['parent']==jet
        for n in ('move_fb_glass','pilot_glass','pilot_glass_frame'):
            assert bones[n]['parent']=='move_fb_canopy'
        def edges(name):
            m=bones[name]['poly_mesh']
            c=Counter()
            for f in m['polys']:
                pts=[tuple(m['positions'][k]) for k,_,_ in f]
                for a,b in zip(pts,pts[1:]+pts[:1]):
                    c[tuple(sorted((a,b)))]+=1
            return c
        assert bones['move_fb_windscreen']['parent']==jet
        moving=edges('move_fb_glass')
        fixed=edges('move_fb_windscreen')
        assert len(moving.keys() & fixed.keys())==32
        rim={e for e,v in (moving+fixed).items() if v==1}
        assert len(rim)==102 and rim<=edges('pilot_canopy_seat').keys()
        for i in (-1,0,1):
            for part in ('move_fb_wheel_', 'move_gear_', 'move_fb_hatch_'):
                assert bones[part+str(i)]['poly_mesh']['polys']
        print(jet,'102/102 canopy edges match exactly')
