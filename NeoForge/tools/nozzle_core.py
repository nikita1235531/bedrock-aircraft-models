"""Recessed exhaust liners for the animated Flight Blocks nozzle bones."""
import json
from pathlib import Path
import numpy as np
from PIL import Image

assets=Path(__file__).resolve().parents[1]/'resources/assets/flightblocks'


def metal(x,y):
    radius=np.hypot(x,y)
    phase=(np.arctan2(y,x)*10/np.pi+radius*1.5)%1
    value=np.select([radius<.16,radius<.21,radius<.31,radius<.35,radius<.68,
                     radius<.73,radius<.79,radius<.85,radius<.94],
                    [72-170*radius,24,86-95*radius,17,26+42*phase,21,84,38,28+22*phase],18)
    value+=y*10
    return np.stack((value*.92,value*.96,value+5),axis=-1).clip(0,255).astype('uint8')


def core(mesh,centre):
    # The original square backing stays behind the insert, including at full aperture.
    xyz=np.array(mesh['positions'])
    dz=xyz[:,2].max()-centre[2]
    radius=np.linalg.norm(xyz[:,:2]-centre[:2],axis=1).min()
    assert 5<radius<7
    # Taper matches the original sixteen-sided lining and follows its parent scale.
    def point(i,r,h):
        angle=i*np.pi/8
        u,v=r*np.cos(angle),r*np.sin(angle)
        pos=np.asarray(centre)+[radius*u,radius*v,h*dz]
        idx=len(mesh['positions'])
        mesh['positions'].append(pos.round(6).tolist())
        uv=len(mesh['uvs'])
        mesh['uvs'].append([(96+27*u)/1024,1-(560-27*v)/1024])
        return [idx,0,uv]
    profile=[(1.055,-.27),(.78,-.18),(.74,-.08),(.69,-.22),(.32,-.22),(.26,-.04),(.16,.06)]
    for i in range(16):
        for (r,h),(s,k) in zip(profile,profile[1:]):
            mesh['polys'].append([point(i,r,h),point(i,s,k),point(i+1,s,k),point(i+1,r,h)])
        mesh['polys'].append([point(i,.16,.06),point(i,0,.09),point(i+1,.16,.06)])


def main():
    for path in sorted((assets/'models/bedrock/vehicle').glob('*.geo.json')):
        model=json.loads(path.read_text())
        bones={b['name']:b for b in model['minecraft:geometry'][0]['bones']}
        if 'move_fb_nozzle_l' not in bones:
            continue
        for side in 'lr':
            mesh=bones['pilot_rim_'+side]['poly_mesh']
            if len(mesh['polys'])==86:
                core(mesh,bones['move_fb_nozzle_'+side]['pivot'])
            assert len(mesh['polys'])==198
        path.write_text(json.dumps(model,separators=(',',':')))
        name=path.name.split('.')[0]
        for skin in (assets/'textures/bedrock/vehicle').glob(name+'*.png'):
            image=Image.open(skin).convert('RGBA')
            scale=image.width//1024
            y,x=np.mgrid[:64*scale,:64*scale]
            patch=Image.fromarray(metal(((x+.5)/scale-32)/27,(32-(y+.5)/scale)/27))
            image.paste(patch,(64*scale,528*scale))
            image.save(skin)


if __name__=='__main__':
    main()
