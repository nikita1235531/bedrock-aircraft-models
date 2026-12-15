"""Compare the canopy update with the preceding release, including all three airframes."""
import json, sys, zipfile
from collections import Counter
from pathlib import Path
import numpy as np

root=Path(__file__).resolve().parents[1]
with zipfile.ZipFile(root/'FlightBlocks-0.4.57-AMW.jar') as old, zipfile.ZipFile(sys.argv[1]) as new:
    for name in ('mig_29','su_33','su_24m'):
        key=f'assets/flightblocks/models/bedrock/vehicle/{name}.geo.json'
        before,after=[{b['name']:b for b in json.loads(z.read(key))['minecraft:geometry'][0]['bones']}
                      for z in (old,new)]
        assert before.keys()==after.keys()
        changed={k for k in before if before[k]!=after[k]}
        assert changed=={'pilot_glass','pilot_glass_frame','move_fb_canopy','move_fb_glass'}
        for key in changed-{'move_fb_canopy'}:
            part=after[key]
            assert part['parent']=='move_fb_canopy' and not part.get('cubes')
            mesh=part['poly_mesh']
            uv=np.array(mesh['uvs'])
            assert np.all((uv>=0)&(uv<=1))
            triangles=np.array(mesh['polys'])[:,:,0]
            points=np.array(mesh['positions'])[triangles]
            area=np.linalg.norm(np.cross(points[:,1]-points[:,0],points[:,2]-points[:,0]),axis=1)
            assert np.all(area>1e-8)
            edges=Counter((a,b) for face in triangles for a,b in zip(face,np.roll(face,-1)))
            assert max(edges.values())==1
            if key=='move_fb_glass':
                # Only the lower sill and open aft rim may have unpaired edges.
                coords=np.array(mesh['positions'])
                for a,b in edges:
                    if (b,a) not in edges:
                        assert (coords[[a,b],1]==coords[:,1].min()).all() or (coords[[a,b],2]==coords[:,2].max()).all()
        print(name,'OK')
