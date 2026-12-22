"""Rebake the nine .mesh missiles and their pixel skins. Run from Standalone."""
from math import cos, sin, pi
from PIL import Image, ImageDraw
from store_pixels import skin, chip, wrap
from airframe import A, root, part, face, cap, bridge, save
from kh59m import build as build_kh59, paint as paint_kh59

WHITE, STEEL, DARK = 0xffffff, 0x8798a4, 0x1e2934
SKINS = root / 'textures/bedrock/projectile'


def section(z, r, x=0, y=0, bevel=.17):
    """Four broad flats with narrow, hard bevels."""
    b = 1-bevel
    return [A([x+r*i,y+r*j,z]) for i,j in
            [(1,-b),(1,b),(b,1),(-b,1),(-1,b),(-1,-b),(-b,-1),(b,-1)]]


def exhaust(row, r, inside, metal=STEEL, shade=DARK, uv=None, black=None):
    z = row[0][2]
    lip = section(z,r)
    back = section(z-inside,r*.84)
    bridge(row,lip,metal,uv)
    bridge(lip,back,shade,black)
    cap(back,shade,black)


def fins(angle, outline, width, colour, grid=False):
    radial = A([cos(angle),sin(angle),0])
    normal = A([-sin(angle),cos(angle),0])*width
    left = A([radial*r-normal/2+[0,0,z] for z,r in outline])
    right = left+normal
    if grid:
        bridge(right,left,colour,chip(2))
        face(left,colour,chip(2))
        face(right[::-1],colour,chip(2))
        return
    # Match the leading and trailing edges on both faces.
    bridge(right,left,colour,chip(6))
    face(left[[1,2,3,0]],colour,(2.25/128,58.25/128,31.75/128,73.75/128))
    face(right[[2,1,0,3]],colour,(31.75/128,58.25/128,2.25/128,73.75/128))


# Profiles use the original baked coordinates, keeping the mount origin and
# the first/last stations. Each fin lists its two roots and swept outboard edge.
RUSSIAN = {
    'r27': ([(-1.6875,.053),(-1.55,.078),(-1.12,.126),(-.98,.119),
             (.17,.119),(.44,.143),(1.41,.143),(1.51,.149),(1.56,.133),(1.6875,.125)],
            [(-.84,-.81,-.52,-.49,.166),(-.46,-.20,.27,.34,.375),(.90,1.16,1.53,1.55,.302)]),
    'r60': ([(-1.0625,.03),(-1.025,.052),(-.96,.057),(-.70,.088),(-.19,.088),
             (-.16,.085),(.85,.085),(.94,.09),(1.0625,.081)],
            [(-.70,-.65,-.61,-.59,.131),(-.55,-.425,-.35,-.31,.215),(.23,.66,.95,.98,.261)]),
    'r73': ([(-1.34375,.069),(-1.30,.092),(-1.22,.092),(-1.17,.136),(-.96,.128),
             (-.93,.143),(-.83,.133),(.35,.133),(.46,.124),(1.05,.116),(1.10,.123),
             (1.17,.106),(1.34375,.098)],
            [(-1.10,-1.03,-.99,-.96,.173),(-.80,-.69,-.52,-.45,.207),
             (.46,.56,.63,.82,.188),(.81,.96,1.20,1.23,.317)]),
    'r77': ([(-1.59375,.033),(-1.47,.056),(-1.27,.09),(-1.05,.113),
             (1.27,.113),(1.53,.106),(1.59375,.104)],
            [(-.49,0,.95,1.01,.18)]),
}


def russian(name, profile, vanes):
    part('body')
    length = profile[-1][0]
    rows = [section(z,r) for z,r in profile]
    cap(rows[0][::-1],WHITE,chip(1))
    def u(z):
        return 2.25+95.5*(z+length)/(2*length)
    for a,b in zip(rows,rows[1:]):
        wrap(a,b,u(a[0][2]),u(b[0][2]))
    exhaust(rows[-1],profile[-1][1]*.77,.045,WHITE,WHITE,chip(2),chip(1 if name=='r60' else 5))
    for k in range(4):
        angle = k*pi/2
        for start,lead,trail,end,height in vanes:
            outline = [(start,.073 if name=='r60' else .095),(lead,height),
                       (trail,height),(end,.073 if name=='r60' else .095)]
            fins(angle,outline,.024,WHITE)
        if name=='r77':
            # Open lattice, with actual gaps between the bars.
            def bar(a,b,c,d):
                fins(angle,[(a,c),(a,d),(b,d),(b,c)],.024,WHITE,grid=True)
            for z in (1.211,1.305,1.399,1.493):
                bar(z,z+.015,.10,.306)
            for z in (1.226,1.320,1.414):
                for h in (.151,.221,.291):
                    bar(z,z+.079,h,h+.015)
    skin(name).save(SKINS/(name+'.png'))
    save(name)


def western(name, length, radius, colour, nose, panels):
    part('body')
    french = name in ('meteor','mica_ir')
    meteor = name=='meteor'
    bevel = .35 if meteor else .17
    rows = [section(z-length,r,bevel=bevel) for z,r,_ in nose]
    cap(rows[0][::-1],nose[0][2] if meteor else DARK)
    for a,b,(_,_,tint) in zip(rows,rows[1:],nose[1:]):
        bridge(a,b,tint)
    tail = section(length-(.14 if french else .085),radius,bevel=bevel)
    wrap(rows[-1],tail,2.25,97.75,WHITE if french else colour)
    rim = section(length-.03,radius*.88,bevel=bevel)
    end = section(length,radius*.88,bevel=bevel)
    bridge(tail,rim,colour)
    bridge(rim,end,STEEL)
    exhaust(end,radius*.68,.052)
    for k in range(4):
        # The lower forward quadrants carry the two intake housings.
        for start,lead,trail,finish,span in (panels[1:] if meteor and k>=2 else panels):
            fins(pi/4+k*pi/2,[(start,radius),(lead,span),(trail,span),(finish,radius)],
                 .017 if meteor else .021,WHITE if meteor else colour)
    if meteor:
        meteor_intakes()
    skin(name).save(SKINS/(name+'.png'))
    save(name)


def meteor_intakes():
    # A separate chart keeps the two fuselage bands off the white fairings.
    def fairing_uv(x,y,z):
        return (2.25+95.5*(z+.23)/1.84)/128,(90.25+13.5*(-y)/.20)/128

    for side in (-1,1):
        x = side*.142
        outer = section(-.16,.061,x,-.13,bevel=.09)
        inner = section(-.16,.048,x,-.13,bevel=.09)
        for p in outer+inner:
            p[2]-=(p[1]+.13)*.69
        throat = section(-.032,.043,x,-.13,bevel=.09)
        bridge(inner,outer,WHITE,chip(0))
        bridge(throat,inner,0x141923)
        cap(throat[::-1],0x090d14)
        shoulder = section(.056,.074,side*.13,-.108)
        aft = section(1.13,.061,side*.098,-.076)
        tip = section(1.60,.022,side*.073,-.049)
        for a,b in [(outer,shoulder),(shoulder,aft),(aft,tip)]:
            bridge(a,b,WHITE,fairing_uv)
        cap(tip,WHITE,fairing_uv)


def meteor_icons():
    # Pixel silhouette with the same side chart as the in-world model.
    art = Image.new('RGBA',(156,36))
    pen = ImageDraw.Draw(art)
    for outline in [[(79,15),(95,6),(97,6),(92,15)],
                    [(135,14),(151,3),(154,3),(146,15)],
                    [(135,22),(151,33),(154,33),(146,22)]]:
        pen.polygon(outline,'#e1e6ec','#8999ab')
    pen.polygon([(0,18),(14,14),(30,13),(30,22),(14,21)],'#869ab7')
    pen.line([(2,18),(16,15),(30,14)],'#b2c5d8')
    art.paste(skin('meteor').crop((2,2,98,18)).resize((120,10),Image.Resampling.NEAREST),(30,13))
    pen.polygon([(150,13),(155,15),(155,20),(150,22)],'#afbcca')
    pen.polygon([(70,19),(145,19),(139,22),(74,25)],'#dce3eb','#afbdcc')
    pen.polygon([(70,19),(72,20),(75,25),(73,24)],'#141923')
    hud = Image.new('RGBA',(300,64))
    hud.paste(art,(29,8))
    hud.save(root/'textures/overlay/meteor.png')
    item = Image.new('RGBA',(64,64))
    item.paste(art.resize((62,14),Image.Resampling.NEAREST),(1,25))
    item.rotate(24).save(root/'textures/item/meteor.png')


def build():
    for name,(profile,vanes) in RUSSIAN.items():
        russian(name,profile,vanes)
    for name,l,r,c in [('aim120c',1.825,.107,0xc1cbd2),('aim9',1.47,.083,0xd1d8dd),
                       ('raven',1.67,.107,0x7d8d9e)]:
        if name=='aim9':
            nose=[(0,.044,DARK),(.026,.061,DARK),(.115,.061,DARK),(.18,r,DARK)]
            front=(-1.18,-1.02,-.90,-.86,.197)
        else:
            tip=DARK if name=='raven' else 0xd7e0e5
            nose=[(0,.033,tip),(.075,.061,tip),(.25,.087,tip),(.39,r,0xd7e0e5)]
            front=(-.65,-.16,.39,.43,.229) if name=='raven' else (-.29,-.01,.30,.34,.227)
        western(name,l,r,c,nose,[front,(l-.55,l-.36,l-.127,l-.087,.235)])
    tip=0x869ab7
    nose=[(0,.012,tip),(.16,.049,tip),(.42,.087,tip),(.63,.104,tip),(.71,.105,tip)]
    western('meteor',1.83,.105,0xe7e9ed,nose,[(.01,.385,.43,.285,.255),(1.34,1.72,1.795,1.56,.33)])
    meteor_icons()
    nose=[(-.002,.032,DARK),(.036,.073,DARK),(.15,.081,DARK),(.281,.105,STEEL)]
    nose.extend((.281+t,.105,col) for t,col in [(.028,STEEL),(.067,0xe0e4e6),(.091,0xd3ad4e),(.101,DARK)])
    western('mica_ir',1.54,.105,0xe0e4e6,nose,[(-.95,-.411,.65,.893,.178),
                                              (1.54-.51,1.54-.26,1.54-.089,1.54-.107,.297)])
    build_kh59()
    paint_kh59()


if __name__ == '__main__':
    build()
