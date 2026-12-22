"""Rebake the KAB-500S, including the rack and both inventory views."""
from math import cos, sin, tau
from PIL import Image, ImageDraw
from airframe import A, part, box, bridge, cap, plate, root, save, face
from block_missiles import section
from store_pixels import skin, wrap, chip

WHITE = 0xffffff
SKIN = root/'textures'


def atlas():
    im=skin('kab500')
    d=ImageDraw.Draw(im)
    # Square, stepped highlights on a dark glass insert and a nested aft cover.
    for x,colours in [(2,('#213242','#405a6b','#142635','#0f1926','#08111c')),
                      (38,('#657584','#a4b2be','#82909b','#566673','#364755'))]:
        for n,c in zip((0,3,5,9,12),colours):
            d.rectangle((x+n,92+n,x+31-n,123-n),c)
    d.rectangle((8,98,15,101),'#7599b1')
    d.rectangle((8,102,11,106),'#7599b1')
    d.rectangle((9,99,12,101),'#c4d6e0')
    d.rectangle((22,114,26,116),'#304e62')
    return im


def mesh():
    def loop(z,r):
        return section(z,r,bevel=.37)
    def end_uv(x,r):
        return lambda u,v,z: ((x+u*15.5/r)/128,(108-v*15.5/r)/128)

    # Reuse the same ring at each material boundary. No overlapping caps.
    part('glass')
    lens=loop(-1.5,.098)
    rim=loop(-1.448,.135)
    cap(lens[::-1],WHITE,end_uv(18,.135))
    bridge(lens,rim,WHITE,end_uv(18,.135))
    part('case')
    collar=loop(-1.448,.151)
    bridge(rim,collar,WHITE,chip(2))
    stations=[(-1.448,.151),(-1.32,.2),(.66,.2),(.83,.183),(1.43,.183),(1.5,.151)]
    def u(z):
        return 2.25+123.5*(z+1.448)/2.948
    for (z,r),(end,r2) in zip(stations,stations[1:]):
        wrap(loop(z,r),loop(end,r2),u(z),u(end),kab=True)
    back=loop(1.5,.151)
    inset=loop(1.5,.124)
    lid=loop(1.473,.114)
    bridge(back,inset,WHITE,chip(7))
    bridge(inset,lid,WHITE,chip(2))
    cap(lid,WHITE,end_uv(54,.114))

    part('planes')
    for k in range(4):
        angle=tau*(k+.5)/4
        radial=A([cos(angle),sin(angle),0])
        normal=A([-sin(angle),cos(angle),0])
        for aft in (False,True):
            # Roots sit inside the chamfer, with the original span and station.
            if aft:
                profile=[(.747,.203),(1.054,.392),(1.475,.392),(1.407,.203)]
                start,end=2.25,31.75
            else:
                profile=[(-.95,.221),(-.86,.305),(-.69,.305),(-.65,.221)]
                start,end=36.25,55.75
            half=normal*(.014 if aft else .012)
            edge=A([radial*r+[0,0,z] for z,r in profile])
            left,right=edge-half,edge+half
            face(left[[1,2,3,0]],WHITE,(start/128,58.25/128,end/128,73.75/128))
            face(right[[2,1,0,3]],WHITE,(end/128,58.25/128,start/128,73.75/128))
            for i in range(4):
                j=(i+1)%4
                face([right[i],right[j],left[j],left[i]],WHITE,
                     chip(4 if aft and i==2 else 6))
    part('fittings')
    box(0,.204,-.55,.074,.012,.075,0x9b3735)
    for z in (-.34,.12):
        box(0,.206,z,.125,.016,.08,0x778490)
        box(0,.2195,z,.112,.011,.056,0xc0c6c6)
    # StoreRenderer hides this part on the released model.
    part('carrier_rack')
    plate([(-.075,.26,-.46),(-.075,.26,.24),(-.075,.74,.34),(-.075,.74,-.69)],
          (.15,0,0),0x6a8c9a)
    box(0,.243,-.11,.22,.036,.87,0x405668)
    for side in (-1,1):
        for z in (-.34,.12):
            box(side*.077,.315,z,.012,.093,.121,0x4c6475)
            box(side*.085,.324,z,.009,.034,.057,0x99aeba)
    save('kab500')


def icons(tex):
    icon=Image.new('RGBA',(160,48))
    d=ImageDraw.Draw(icon)
    for sign in (-1,1):
        for shape in [[(29,9),(33,14),(43,14),(45,9)],[(119,8),(137,20),(156,20),(153,8)]]:
            d.polygon([(x,24+sign*y) for x,y in shape],'#afc0cd','#667987')
        d.line((155,24+sign*19,153,24+sign*10),'#aa4b41',2)
    d.polygon([(0,18),(10,14),(151,14),(157,17),(157,30),(151,33),(10,33),(0,29)],'#889ca9')
    icon.paste(tex.crop((2,2,126,23)).resize((141,20),Image.Resampling.NEAREST),(10,14))
    d.polygon([(0,18),(6,16),(6,31),(0,29)],'#213345')
    d.rectangle((1,19,3,21),'#88b2d0')
    d.rectangle((48,12,52,13),'#a04e44')
    hud=Image.new('RGBA',(300,64))
    hud.paste(icon,(27,9))
    hud.save(SKIN/'overlay/kab500.png')
    tile=Image.new('RGBA',(96,96))
    tile.paste(icon.resize((96,29),Image.Resampling.NEAREST),(0,34))
    tile.rotate(45).save(SKIN/'item/kab500.png')


if __name__ == '__main__':
    tex=atlas()
    tex.save(SKIN/'bedrock/projectile/kab500.png')
    icons(tex)
    mesh()
