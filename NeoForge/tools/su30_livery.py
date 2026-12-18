"""Generate Su-30SM paint in model space so the fields cross UV seams."""
import json
import math
from PIL import Image

# Original material ramps are identified by channel differences. Retain panel
# shading and keep markings, canopy, metal, cockpit and weapons untouched.
RAMPS = {(63,46):76, (50,43):41, (42,20):151, (39,12):159}
PAINT = [(48,76,108),(79,117,149),(127,163,183),(165,192,203)]

def pattern(x,y,z):
    x=abs(x)
    if y<40 and x<36:
        return 3
    if y>95 or x>119:
        return 0
    field=(math.cos(.052*z+.034*x+.021*y)+.72*math.sin(.083*x-.031*z)
           +.32*math.sin(.13*z+.08*x)+.13*math.cos(.24*x-.19*z))
    if y>60:
        field+=.65*math.cos(.16*y+.04*z)
    return 0 if field<-.72 else 1 if field<.54 else 2

def project(mesh,paint,pattern=pattern):
    for face in mesh['polys']:
        for k in range(1,len(face)-1):
            tri=[face[0],face[k],face[k+1]]
            uv=[(u*1024,(1-v)*1024) for _,_,i in tri for u,v in [mesh['uvs'][i]]]
            (a,b),(c,d),(e,f)=uv
            det=(c-a)*(f-b)-(d-b)*(e-a)
            if abs(det)<1e-6:
                continue
            points=[mesh['positions'][i] for i,_,_ in tri]
            for j in range(max(0,int(min(b,d,f))),min(512,math.ceil(max(b,d,f)))):
                for i in range(max(0,int(min(a,c,e))),min(1024,math.ceil(max(a,c,e)))):
                    if (i,j) not in paint:
                        continue
                    u=((i+.5-a)*(f-b)-(j+.5-b)*(e-a))/det
                    v=((j+.5-b)*(c-a)-(i+.5-a)*(d-b))/det
                    if min(u,v,1-u-v)>=-1e-5:
                        paint[i,j]=pattern(*(p+(q-p)*u+(r-p)*v for p,q,r in zip(*points)))

def generate(assets):
    path=assets/'textures/bedrock/vehicle'
    atlas=Image.open(path/'su_33.png').convert('RGBA')
    pixels=atlas.load()
    paint={}
    for j in range(512):
        for i in range(1024):
            r,g,b,alpha=pixels[i,j]
            if alpha and (g-r,b-g) in RAMPS:
                paint[i,j]=None
    geo=json.loads((assets/'models/bedrock/vehicle/su_30.geo.json').read_text())
    for bone in geo['minecraft:geometry'][0]['bones']:
        if 'poly_mesh' in bone and 'scar' not in bone['name']:
            project(bone['poly_mesh'],paint)
    for (i,j),tone in paint.items():
        r,g,b,alpha=pixels[i,j]
        relief=r-RAMPS[g-r,b-g]
        if (g-r,b-g)==(42,20):
            tone=3
        if tone is None:
            tone=next((paint[p] for p in ((i-1,j),(i+1,j),(i,j-1),(i,j+1))
                       if paint.get(p) is not None),1)
        pixels[i,j]=tuple(c+relief for c in PAINT[tone])+(alpha,)
    atlas.save(path/'su_30.png')

if __name__=='__main__':
    from pathlib import Path
    generate(Path(__file__).resolve().parents[1]/'resources/assets/flightblocks')
