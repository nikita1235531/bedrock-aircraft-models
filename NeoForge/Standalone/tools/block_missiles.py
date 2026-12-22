"""Rebake the nine .mesh missiles with the original atlas layouts. Run from Standalone."""
from math import cos, sin, pi
from PIL import Image
from airframe import A, root, part, face, cap, bridge, save
from kh59m import build as build_kh59, root as amw

WHITE, STEEL, DARK = 0xffffff, 0x8798a4, 0x1e2934
SKINS = root / 'textures/bedrock/projectile'


def reduce_skin(path):
    # Box-filter the existing livery in normalised coordinates, including alpha.
    with Image.open(path) as src:
        if src.size == (128,128):
            return
        assert src.size in ((512,512),(512,256)), path
        small = src.resize((128,128), Image.Resampling.BOX)
    small.save(path)


def section(z, r, x=0, y=0, bevel=.17):
    """Four broad flats with narrow, hard bevels."""
    b = 1-bevel
    return [A([x+r*i,y+r*j,z]) for i,j in
            [(1,-b),(1,b),(b,1),(-b,1),(-1,b),(-1,-b),(-b,-1),(b,-1)]]


def wrap(a, b, u0, u1, top, bottom, tint=WHITE):
    # Both sides read nose to tail. Top and bottom sample clear edges of the
    # same strip, keeping all longitudinal rings continuous across the bevel.
    for i in range(8):
        j = (i+1)%8
        if i in (0,4):
            v,w = (bottom,top) if i==0 else (top,bottom)
        else:
            v = w = top if i<4 else bottom
        # face() expects the first UV axis along the first edge.
        face([a[j],b[j],b[i],a[i]],tint,(u0/128,w/128,u1/128,v/128))


def exhaust(row, r, inside, metal=STEEL, shade=DARK, uv=None, black=None):
    z = row[0][2]
    lip = section(z,r)
    back = section(z-inside,r*.84)
    bridge(row,lip,metal,uv)
    bridge(lip,back,shade,black)
    cap(back,shade,black)


def fins(angle, outline, width, colour, uv):
    radial = A([cos(angle),sin(angle),0])
    normal = A([-sin(angle),cos(angle),0])*width
    left = A([radial*r-normal/2+[0,0,z] for z,r in outline])
    right = left+normal
    # The Russian skins have a dark nose at UV zero. Take the edge colour
    # from the matching fin instead of the default white corner.
    edge = (uv[0],uv[1],uv[0],uv[1])
    bridge(right,left,colour,edge)
    face(left,colour,uv)
    face(right[::-1],colour,uv)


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
    def chip(u):
        return (u/128,120/128,u/128,120/128)
    cap(rows[0][::-1],WHITE,chip(44.5))
    def u(z):
        return .25+127.5*(z+length)/(2*length)
    for a,b in zip(rows,rows[1:]):
        wrap(a,b,u(a[0][2]),u(b[0][2]),.5,20.5)
    exhaust(rows[-1],profile[-1][1]*.77,.045,WHITE,WHITE,chip(34.5),chip(104.5))
    for k in range(4):
        angle = k*pi/2
        for start,lead,trail,end,height in vanes:
            outline = [(start,.073 if name=='r60' else .095),(lead,height),
                       (trail,height),(end,.073 if name=='r60' else .095)]
            fins(angle,outline,.024,WHITE,(.006,.647,.194,.805))
        if name=='r77':
            # Open lattice, with actual gaps between the bars.
            def bar(a,b,c,d):
                fins(angle,[(a,c),(a,d),(b,d),(b,c)],.024,WHITE,chip(34.5))
            for z in (1.211,1.305,1.399,1.493):
                bar(z,z+.015,.10,.306)
            for z in (1.226,1.320,1.414):
                for h in (.151,.221,.291):
                    bar(z,z+.079,h,h+.015)
    save(name)


def western(name, length, radius, colour, nose, panels):
    part('body')
    french = name in ('meteor','mica_ir')
    rows = [section(z-length,r) for z,r,_ in nose]
    cap(rows[0][::-1],DARK)
    for a,b,(_,_,tint) in zip(rows,rows[1:],nose[1:]):
        bridge(a,b,tint)
    tail = section(length-(.14 if french else .085),radius)
    if french:
        wrap(rows[-1],tail,.1,127.9,8.25,47.75)
        fin_skin = (.002,.443,.493,.935)
    else:
        wrap(rows[-1],tail,.25,127.75,8.2,31.8,colour)
        fin_skin = (.002,.316,.985,.61)
    rim = section(length-.03,radius*.88)
    end = section(length,radius*.88)
    bridge(tail,rim,colour)
    bridge(rim,end,STEEL)
    exhaust(end,radius*.68,.052)
    for k in range(4):
        for start,lead,trail,finish,span in panels:
            fins(pi/4+k*pi/2,[(start,radius),(lead,span),(trail,span),(finish,radius)],
                 .021,colour,fin_skin)
    if name=='meteor':
        for side in (-1,1):
            # Paired box fairings, sloping lips and recessed dark openings.
            x = side*.101
            outer = section(-.668,.073,x,-.08)
            inner = section(-.668,.056,x,-.08)
            for p in outer+inner:
                p[2]+=(p[1]+.08)*.47
            throat = section(-.56,.052,x,-.08)
            bridge(inner,outer,STEEL)
            bridge(throat,inner,DARK)
            cap(throat[::-1],DARK)
            shoulder = section(-.39,.085,x,-.08)
            aft = section(.85,.068,x,-.075)
            tip = section(1.29,.029,x,-.044)
            bridge(outer,shoulder,colour)
            bridge(shoulder,aft,colour)
            bridge(aft,tip,colour)
            cap(tip,colour)
    save(name)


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
    for name,l,c in [('meteor',1.83,0xc3cdd5),('mica_ir',1.54,0xe0e4e6)]:
        reduce_skin(SKINS/(name+'.png'))
        if name=='meteor':
            tip=0xb9c0c6
            nose=[(0,.032,tip),(.105,.058,tip),(.34,.101,tip),(.46,.105,tip)]
            front=(.367,.556,.836,.916,.172)
            span=.335
        else:
            nose=[(-.002,.032,DARK),(.036,.073,DARK),(.15,.081,DARK),(.281,.105,STEEL)]
            front=(-.95,-.411,.65,.893,.178)
            span=.297
        z=nose[-1][0]
        nose.extend((z+t,.105,col) for t,col in [(.028,STEEL),(.067,c),(.091,0xd3ad4e),(.101,DARK)])
        western(name,l,.105,c,nose,[front,(l-.51,l-.26,l-.089,l-.107,span)])
    build_kh59()
    reduce_skin(amw/'textures/entity/missile/kh59m.png')


if __name__ == '__main__':
    build()
