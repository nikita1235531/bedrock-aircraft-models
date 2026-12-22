"""Original, symmetrical GeckoLib display replacement for the bundled AMW skin."""
import json
from pathlib import Path
from math import atan2, cos, sin, hypot, degrees
from PIL import ImageDraw
from store_pixels import skin

root = Path('resources/assets/cruisemissiles')
# StoreRenderer translates by -0.55. The front lug ends at y=2.21.
# Keep the dorsal contact plane 0.32 blocks above the Su-24M station.
axis = 10.96
cubes = []
# Atlas origin, panel width, swept cut, model centre and length.
vanes = [(36,58,20,43/72,-23,5.6),(2,58,30,103/160,21,12.6)]


def uv(x,y,w=1,h=1):
    return {'uv':[x,y],'uv_size':[w,h]}


def block(y,z,w,h,d,paint,roll=0,side=None,end=None):
    faces = dict.fromkeys(('north','south','up','down','west','east'),paint)
    if side:
        faces['east'],faces['west'] = side
    if end:
        faces['north'],faces['south'] = end
    cubes.append(dict(origin=[round(-w/2,5),round(y-h/2,5),round(z-d/2,5)],
                      size=[round(w,5),round(h,5),round(d,5)],
                      pivot=[0,axis,z], rotation=[0,0,roll], uv=faces))


def build():
    cubes.clear()
    light,grey,dark,glass = [uv(x,82) for x in (4,16,28,10)]
    main = uv(104.25,2.25,15.5,95.5)
    blockside = (uv(97.75,38.25,-95.5,15.5),uv(2.25,2.25,95.5,15.5))
    block(axis,0,5.1,5.1,59,main,side=blockside)
    cubes[-1]['uv'].update(north=grey,south=grey,down=uv(104.25,97.75,15.5,-95.5))
    # A short, dark cap and a stepped tail collar.
    for z,r,d,colour in [(-30.1,2.46,1.2,grey),(-31.45,2.22,1.5,light),
                         (-32.77,1.96,1.14,glass),(-33.68,1.53,.68,glass),
                         (30.55,2.31,2.1,grey),(32.4,2.15,1.6,light),
                         (33.57,1.87,.74,dark)]:
        block(axis,z,2*r,2*r,d,colour)
        # Keep the exposed shoulder. The inner end of the narrower box is hidden.
        del cubes[-1]['uv']['south' if z<0 else 'north']
    # Cut the swept outlines from the two broad faces. Close the leading
    # edge with a rotated strip so the vane also reads from straight ahead.
    for angle in (45,135,225,315):
        for x,y,w,cut,z,d in vanes:
            shift = d*cut
            block(axis+5.1,z,.26,5.5,d,light,angle)
            # Inset the masked faces by half an output pixel to prevent opaque
            # neighbouring texels from outlining the transparent corners.
            cubes[-1]['uv'] = dict(east=uv(x+w-.5,y+.5,1-w,15),
                                    west=uv(x+.5,y+.5,w-1,15),south=grey)
            block(axis+7.82,z+shift/2,.27,.12,d-shift,grey,angle)
            tilt = atan2(shift,5.5)
            offset = 5.1*sin(tilt)
            block(axis+5.1*cos(tilt),z-(d-shift)/2-offset,.27,hypot(shift,5.5),.11,grey,angle)
            cubes[-1]['pivot'][2] += offset
            cubes[-1]['rotation'][0] = -degrees(tilt)
    block(axis-3.1,9.3,1.74,2.35,12.7,grey)
    block(axis-6,9,4,4,12,light,0,(uv(25.75,90.25,-23.5,7.5),uv(2.25,90.25,23.5,7.5)),(dark,dark))
    block(axis+2.61,0,1.9,.12,16,grey)
    # The upper contact pads sit flush with the rack on both sides.
    for z,h in ((-6.56,.48),(6.56,.87)):
        block(axis+2.48+h/2,z,1.85,h,1.9,dark)
    model = {'description':{'identifier':'geometry.flightblocks.kh59m',
             'texture_width':128,'texture_height':128,'visible_bounds_width':6,
             'visible_bounds_height':3,'visible_bounds_offset':[0,.6,0]},
             'bones':[dict(name='kh_59m',pivot=[0,axis,0],cubes=cubes)]}
    path = root/'geo/missile_kh59m.geo.json'
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps({'format_version':'1.12.0','minecraft:geometry':[model]},
                               separators=(',',':'))+'\n')


def paint():
    image=skin('kh59m').convert('RGBA')
    d=ImageDraw.Draw(image)
    for x,y,w,cut,_,_ in vanes:
        for j in range(16):
            n=round((w-1)*cut*(15-j)/15)
            if n:
                d.line((x,y+j,x+n-1,y+j),(0,0,0,0))
            d.point((x+n,y+j),'#859ba7')
    d.rectangle((2,90,25,97),'#c3d0d5')
    d.rectangle((2,96,25,97),'#a6b8bf')
    for x in (5,20):
        d.rectangle((x,90,x+1,97),'#859ba7')
        d.line((x+2,90,x+2,97),'#e1ebec')
    image.save(root/'textures/entity/missile/kh59m.png')


if __name__ == '__main__':
    build()
    paint()
