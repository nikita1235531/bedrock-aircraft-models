"""Original, symmetrical GeckoLib display replacement for the bundled AMW skin."""
import json
from pathlib import Path
from math import sqrt, atan2, cos, sin, hypot, degrees
import numpy as np
from PIL import Image, ImageDraw, ImageFont

root = Path('resources/assets/cruisemissiles')
# StoreRenderer translates by -0.55. The front lug ends at y=2.21.
# Keep the dorsal contact plane 0.32 blocks above the Su-24M station.
axis = 10.96
cubes = []
# Atlas origin, panel width, swept cut, model centre and length.
vanes = [(8,148,72,43,-23,5.6),(104,148,160,103,21,12.6)]


def uv(x,y,w=4,h=4):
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


def barrel(y,z,r,d,paint,markings=None,end=None):
    # Four rectangles share the same centre. Each supplies two opposite
    # flats of the octagon. Only the vertical pair carries the name.
    for angle in (0,45,90,135):
        block(y,z,2*r,2*r*(sqrt(2)-1),d,paint,angle,
              markings if angle==0 else None,end)
        cubes[-1]['pivot'][1] = y
        # Hide interior faces. End caps are coplanar and share solid paint.
        for f in ('up','down'):
            del cubes[-1]['uv'][f]


def build():
    cubes.clear()
    light,grey,dark,glass = [uv(x,232) for x in (4,16,28,40)]
    main = uv(8,8,480,22)
    blockside = (uv(8,40,480,22),uv(8,72,480,22))
    barrel(axis,0,2.55,59,light,blockside,(grey,grey))
    for cube in cubes[1:]:
        cube['uv']['west'] = main
        cube['uv']['east'] = uv(488,8,-480,22)
    # A short, dark cap and a stepped tail collar.
    for z,r,d,colour in [(-30.1,2.46,1.2,grey),(-31.45,2.22,1.5,light),
                         (-32.77,1.96,1.14,glass),(-33.68,1.53,.68,glass),
                         (30.55,2.31,2.1,grey),(32.4,2.15,1.6,light),
                         (33.57,1.87,.74,dark)]:
        barrel(axis,z,r,d,colour)
    # Cut the swept outlines from the two broad faces. Close the leading
    # edge with a rotated strip so the vane also reads from straight ahead.
    for angle in (45,135,225,315):
        for x,y,w,cut,z,d in vanes:
            shift = d*cut/w
            block(axis+5.1,z,.26,5.5,d,light,angle)
            cubes[-1]['uv'] = dict(east=uv(x+w,y,-w,64),west=uv(x,y,w,64),south=grey)
            block(axis+7.82,z+shift/2,.27,.12,d-shift,grey,angle)
            tilt = atan2(shift,5.5)
            offset = 5.1*sin(tilt)
            block(axis+5.1*cos(tilt),z-(d-shift)/2-offset,.27,hypot(shift,5.5),.11,grey,angle)
            cubes[-1]['pivot'][2] += offset
            cubes[-1]['rotation'][0] = -degrees(tilt)
    block(axis-3.1,9.3,1.74,2.35,12.7,grey)
    barrel(axis-6,9,2,12,light,(uv(8,112,96,16),uv(8,112,96,16)),(dark,dark))
    block(axis,0,1.9,5.34,16,grey)
    # The upper contact pads sit flush with the rack on both sides.
    for z,h in ((-6.56,.48),(6.56,.87)):
        block(axis+2.48+h/2,z,1.85,h,1.9,dark)
    model = {'description':{'identifier':'geometry.flightblocks.kh59m',
             'texture_width':512,'texture_height':256,'visible_bounds_width':6,
             'visible_bounds_height':3,'visible_bounds_offset':[0,.6,0]},
             'bones':[dict(name='kh_59m',pivot=[0,axis,0],cubes=cubes)]}
    path = root/'geo/missile_kh59m.geo.json'
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps({'format_version':'1.12.0','minecraft:geometry':[model]},
                               separators=(',',':'))+'\n')


def paint():
    skin = Image.new('RGB',(512,256),'#b2c2cb')
    d = ImageDraw.Draw(skin)
    for y in (8,40,72,112):
        w,h = (96,16) if y==112 else (480,22)
        d.rectangle((8,y,7+w,y+h-1),'#c3d0d5')
        d.line((8,y,7+w,y),'#e1ebec')
        d.line((8,y+h-1,7+w,y+h-1),'#9eafb8')
        for x in ([18,76] if w==96 else [19,78,87,157,191,305,347,355,464,478]):
            d.line((x,y,x,y+h-1),'#677985')
            d.line((x+1,y,x+1,y+h-1),'#eaf0ef')
            for j in range(3,h,5):
                d.point((x+4,y+j),'#465764')
                d.point((x+4,y+j+1),'#f2f6f8')
        if y in (40,72):
            font = ImageFont.truetype('DejaVuSans-Bold.ttf',14)
            d.text((247,y+11),'Х-59М',font=font,fill='#254568',anchor='mm')
            for j in range(3):
                d.line((106,y+7+3*j,130-4*j,y+7+3*j),'#566675')
            d.rectangle((376,y+6,396,y+15),outline='#728691')
            d.line((381,y+10,389,y+10),'#3a5262')
    for x,c in zip((4,16,28,40),('#bbcbd1','#859ba7','#384350','#162737')):
        d.rectangle((x-1,231,x+5,237),c)
    alpha = Image.new('L',skin.size,255)
    mask = ImageDraw.Draw(alpha)
    for x,y,w,cut,_,_ in vanes:
        mask.rectangle((x,y,x+w-1,y+63),0)
        mask.polygon([(x,y+63),(x+cut,y),(x+w-1,y),(x+w-1,y+63)],255)
        d.rectangle((x,y,x+w-1,y+63),'#c4d2d7')
        d.line((x,y+63,x+cut,y),'#8394a2',3)
        d.line((x+w-7,y,x+w-7,y+63),'#687f8c',2)
        d.line((x,y+55,x+w-1,y+55),'#708493')
        for i in range(10,w-8,7):
            d.rectangle((x+i,y+58,x+i+1,y+59),'#566878')
    path = root/'textures/entity/missile/kh59m.png'
    path.parent.mkdir(parents=True,exist_ok=True)
    noise = np.random.default_rng(59).integers(-4,5,(128,256)).repeat(2,0).repeat(2,1)
    noise[220:] = 0
    image = Image.fromarray((np.asarray(skin)+noise[:,:,None]).astype('uint8'))
    image.putalpha(alpha)
    image.save(path)


if __name__ == '__main__':
    build()
    paint()
