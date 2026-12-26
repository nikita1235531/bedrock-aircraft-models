"""Bake the 0.15.9 skin from the 0.15.7 aircraft and atlases."""
import numpy as np
from PIL import Image
from airframe import parts, root, save
from airbrakes import load, split, triangles


def panel(model, x, y, width, height):
    path = root / 'textures/bedrock/vehicle' / (model+'.png')
    atlas = np.array(Image.open(path).convert('RGBA'))
    tile = atlas[y:y+height, x:x+width]
    assert not tile[:,:,3].any(), 'Panel requires an unused part of the original atlas'
    v, u = np.indices(tile.shape[:2])
    if model == 'su_33':
        # Wind-swept patches shared across the port and starboard cheek panels.
        a = (u+v//2)//4*4
        b = (v-u//3)//4*4
        zone = np.sin(a*.074+b*.079)+.8*np.cos(b*.153)+.65*np.sin((a-b)*.121)
        palette = np.array([[79,139,166],[102,164,193],[132,190,214],[160,208,225]])
        base = palette[np.digitize(zone, [-1.25,-.36,1.22])]
    else:
        base = np.array([139,192,215])
    # Paired highlights and shadows suggest flush fasteners at pixel scale.
    seam = (u+4)%37
    row = (v+8)%28
    relief = np.random.default_rng(33).integers(-3,4,u.shape)
    relief[(seam==0)|(row==0)] -= 20
    relief[(seam==1)|(row==1)] += 8
    for d,light in [(0,-36),(1,17)]:
        relief[((seam==3)&(row%5==3+d))|((row==25+d)&(seam%5==2))] += light
    tile[:,:,:3] = np.clip(base+relief[:,:,None],0,255)
    tile[:,:,3] = 255
    Image.fromarray(atlas).save(path)


def radome():
    load('su_34',None)
    panel('su_34',100,852,176,96)
    out = []
    # All facets meet a single sloped paint boundary, including the underside.
    axis = np.array([0,.17,1])
    for q in parts['airframe'][3].reshape(-1,4,9):
        if not (-10.25 < q[:,2].min() < -7.5 and q[:,2].max() < -6.52):
            out.append(q)
            continue
        for tri in triangles(q):
            blue, white = split(tri[:3],axis,-8.73)
            for f in triangles(blue):
                f[:,3]=(110+(-f[:,2]-6.52)*56)/1024
                f[:,4]=(861+(3.2-f[:,1])*47)/1024
                f[:,8]=0xffffff
                out.append(f)
            for f in triangles(white):
                f[:,3:5]=[359.5/1024,19.5/1024]
                f[:,8]=0xf5f6f7
                out.append(f)
    parts['airframe'][3]=np.concatenate(out)
    save('su_34')


def naval():
    load('su_33',None)
    panel('su_33',160,866,376,122)
    for i,f in enumerate(parts['airframe'][3].reshape(-1,4,9)):
        x,y,z=f[:,:3].T
        shoulder = 1899<=i<1943 or i in (294,324,832,1386,775,877)
        if not shoulder and i != 1449:  # Small blue closing triangle above the join
            if i in (68,920,1758,1807):  # Painted vents on the spine and intake shoulders
                continue
            # The sloped join with the white radome reaches z=-7.239 at the top.
            if z.min() < -7.25 or z.max()>7.7 or y.min()<1.45 or y.max()>3.58:
                continue
            if abs(x).max()>2.15 or np.ptp(z)<.32 or y.mean()<2.12:
                continue
            if (f[:,8]!=0xffffff).any():
                continue
        # Wrap seams over the top, leaving intakes, vents and markings intact.
        f[:,3]=(341+24*z)/1024
        f[:,4]=(928+30*(2.72-y)+12*(abs(x)-.85))/1024
        f[:,8]=0xffffff
        assert np.all((f[:,3:5]*1024 > [161,867]) & (f[:,3:5]*1024 < [535,987]))
    save('su_33')


if __name__ == '__main__':
    radome()
    naval()
