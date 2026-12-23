"""Interior fit in baked coordinates. A station is x, deck, aft edge,
width, height and cushion depth. No seat geometry is shared across stations."""
from PIL import Image, ImageDraw
from airframe import A, part, face, root
from cabin_trim import shade, paint

stations={
    'mig_29':[(0,2.799,-3.824,.454,.724,.452)],
    'su_24m':[(s*.35,2.896,-5.237,.412,.693,.404) for s in (-1,1)],
    'su_30':[(0,3.088,-4.045,.452,.773,.45),(0,3.172,-2.175,.45,.772,.44)],
    'su_33':[(0,3.088,-4.547,.452,.747,.392)],
    'su_34':[(s*.237,3.001,-4.1,.286,.413,.321) for s in (-1,1)],
    'rafale_c':[(0,2.911,-3.96,.46,.757,.483)],
    'f16c':[(0,2.721,-2.91,.46,.699,.483)],
    'f22':[(0,3.245,-4.68,.511,.565,.482)]
}
IRON=0x323d45
RUBBER=0x192129
ALLOY=0x929e9f
BRASS=0xdeb54b

def atlas():
    # 32px swatches with a one-pixel gutter. Material colours multiply
    # the fabric tiles, while the equipment plates carry their own paint.
    image=Image.new('RGB',(256,32))
    for i in range(8):
        tile=Image.new('RGB',(32,32))
        ink=ImageDraw.Draw(tile)
        def rect(x,y,r,b,c):
            ink.rectangle((x,y,r,b),fill='#'+c)
        for y in range(32):
            for x in range(32):
                grain=((x//2*17+y//2*31+x//2*(y//2))%5)*4
                if i==0:
                    val=230+grain-(46 if (x+y)%16<2 or (x-y)%16<2 else 0)
                elif i==1:
                    val=228+grain-(34 if y%10==0 else 0)
                elif i==2:
                    val=(242 if (x//2+y//3)%2 else 215)-(40 if x in (4,27) else 0)
                elif i==3:
                    val=(146,183,224,247)[y%4]
                else:
                    val=52+grain
                tile.putpixel((x,y),(val,)*3)
        if i<4:
            ink.rectangle((1,1,30,30),outline='#888888')
            for a in range(3,29,4):
                for b in (3,28):
                    rect(b,a,b,a+1,'ffffff')
        else:
            rect(1,1,30,30,'151e26')
            rect(2,2,29,28,'667780')
            rect(3,4,29,28,'354450')
            for x in (4,26):
                for y in (5,25):
                    rect(x,y,x+1,y+1,'afbec0')
        if i==4: # louvres
            for y in range(7,26,4):
                rect(7,y,24,y+2,'101821')
                rect(8,y,23,y,'819197')
        if i==5: # guarded emergency release
            for x in range(7,24,6):
                for j in range(4):
                    rect(x+j,6+j,x+j+2,6+j,'ffc34e')
            rect(9,12,22,25,'171c24')
            rect(11,14,20,22,'a8352c')
            rect(12,14,19,16,'fa8051')
            rect(14,17,17,20,'ffc981')
        if i==6: # fused circuits, ivory stencil marks
            for x,c in zip((6,13,20),('72d4b8','f5b758','718590')):
                rect(x,8,x+4,10,c)
                rect(x,13,x+5,21,'15212b')
                rect(x+1,14,x+3,18,'a5b4b8')
                rect(x+1,14,x+3,15,'f2edd3')
                rect(x,23,x+4,23,'b5c5c8')
        if i==7: # harness latch
            rect(7,8,24,24,'a5afb0')
            rect(7,8,24,10,'e3e3d2')
            rect(10,12,21,21,'18262d')
            rect(13,13,18,19,'e3b448')
        image.paste(tile,(32*i,0))
    image.save(root/'textures/cockpit/trim.png')

def block(x,y,z,w,h,d,c,tile=1,r=.009,front=None):
    """Watertight chamfered prism. Cap UVs use planar projection across
    triangles so that quilting does not restart at each bevel."""
    a,b=w/2,d/2
    r=min(r,a*.42,b*.42)
    edge=[(a-r,b),(a,b-r),(a,-b+r),(a-r,-b),(-a+r,-b),(-a,-b+r),(-a,b-r),(-a+r,b)]
    lower=A([(x+i,y-h/2,z+j) for i,j in edge])
    upper=lower+(0,h,0)
    def tex(u,v,index=tile):
        return ((index*32+1.5+29*u)/256,(1.5+29*v)/32)
    def flat(X,Y,Z):
        return tex(.5+(X-x)/w,.5+(Z-z)/d)
    for i in range(1,7):
        face(upper[[0,i,i+1]],c,flat)
        face(lower[[0,i+1,i]],shade(c,.74),flat)
    uv=(*tex(0,1),*tex(1,0))
    for j in range(8):
        i=(j-1)%8
        if front and j==front[0]:
            # Apply markings only to the broad face, leaving bevels metallic.
            index=front[1]
            face([lower[i],lower[j],upper[j],upper[i]],0xffffff,
                 (*tex(0,1,index),*tex(1,0,index)))
            continue
        face([lower[i],lower[j],upper[j],upper[i]],c if j%2==0 else shade(c,1.12),uv)

def seat(model,index,station):
    x,y,z,w,h,d=station
    part('fine_trim_seat_'+str(index),mat=3)
    def pad(u,v,t,width,height,depth,color,tile=1):
        block(x+u*w,y+v*h,z-t*d,width*w,height*h,depth*d,color,tile)
    fabric={'rafale_c':0x8c816a,'f16c':0x616d66,'f22':0x505b5e,
            'su_34':0x48515a,'su_33':0x536672}.get(model,0x596556)
    # Bucket, backplate, raised cheek pads and individual upholstered ribs.
    pad(0,.067,.5,1,.134,1,RUBBER)
    pad(0,.482,.065,.88,.696,.13,IRON)
    pad(0,.174,.565,.82,.080,.87,fabric,0)
    for i in range(4):
        pad(0,.29+i*.147,.19,.70,.142,.12,shade(fabric,.94 if i%2 else 1),0)
    pad(0,.915,.102,.724,.17,.204,RUBBER)
    pad(0,.911,.256,.61,.136,.104,shade(fabric,.81),1)
    for s in (-1,1):
        pad(s*.455,.183,.54,.09,.098,.78,IRON)
        pad(s*.400,.514,.195,.10,.55,.13,RUBBER)
        pad(s*.315,.860,.071,.061,.038,.03,ALLOY)
        pad(s*.226,.533,.266,.092,.606,.032,0xb7ab8e,2)
        block(x+s*.226*w,y+.621*h,z-.30*d,.123*w,.064*h,.036*d,ALLOY,front=(4,7))
        pad(s*.290,.227,.552,.111,.026,.55,0xa69b82,2)
        pad(s*.29,.249,.790,.134,.018,.128,ALLOY)
        pad(s*.29,.266,.79,.073,.016,.075,0xb53f32)
        pad(s*.12,.167,1.018,.044,.071,.036,BRASS)
    for i in range(7):
        pad((i-3)*.04,.119,1.018,.040,.026,.036,BRASS if i%2==0 else RUBBER)

def build(model):
    base=model.replace('_ua','')
    for index,station in enumerate(stations[base]):
        seat(base,index,station)
    lining(model)

# Edge of inner sill, lower and upper edges, forward and aft stops.
walls={
    'mig_29':[(.386,2.953,3.015,-4.366,-3.88)],
    'su_24m':[(.654,3.064,3.127,-5.56,-5.265)],
    'su_30':[(.404,3.299,3.411,-5.152,-4.11),(.394,3.406,3.559,-3.46,-2.196)],
    'su_33':[(.362,3.32,3.412,-4.932,-4.56)],
    'su_34':[(.402,3.027,3.093,-4.825,-4.108)],
    'rafale_c':[(.498,2.989,3.104,-4.89,-4.034)],
    'f16c':[(.416,2.772,2.876,-3.959,-3.125)],
    'f22':[(.505,3.252,3.359,-5.57,-4.726)],
}

def lining(model):
    base=model.replace('_ua','')
    dark=shade(paint[model],.54)
    for j,(x,lo,hi,a,b) in enumerate(walls[base]):
        part('fine_trim_wall_'+str(j),mat=3)
        n=5 if b-a>1.1 else 4
        step=(b-a)/n
        for sign in (-1,1):
            # One continuous backing behind the quilted panels and fasteners.
            block(sign*x,(hi+lo)/2,(a+b)/2,.010,hi-lo,b-a,dark)
            block(sign*(x-.006),hi+.006,(a+b)/2,.022,.012,b-a,RUBBER)
            for i in range(n):
                z=a+(i+.5)*step
                block(sign*(x-.011),(lo+hi)/2,z,.012,hi-lo-.012,step-.007,
                      shade(paint[model],.72),0)
                # Recess the service plate into the upholstery. Its rim
                # stays within the depth of the existing sill fasteners.
                plate=(5 if sign<0 else 6) if i==0 else 4 if i==n-1 else None
                if plate:
                    size=min(hi-lo-.032,step-.015)
                    # Clear the raised selector knobs in the rear Su-30 station.
                    if base=="su_30" and j==1:
                        size=.075
                    block(sign*(x-.019),(lo+hi)/2+(.03 if base=="su_30" and j==1 else 0),z,.004,size,size,IRON,
                          front=(6 if sign>0 else 2,plate))
                for side in (-1,1):
                    block(sign*(x-.019),hi-.021,z+side*(step/2-.022),.004,.012,.012,ALLOY)
    if base=='su_30':
        operator_box()
    if base=='su_33':
        part('fine_trim_stands',mat=3)
        for s in (-1,1):
            for z in (-5.463,-5.008):
                block(s*.317,3.370,z,.099,.110,.08,dark)
            block(s*.317,3.415,-5.24,.099,.02,.34,dark)
    if base=='su_34':
        part('fine_trim_stands',mat=3)
        block(0,3.006,-4.80,.046,.049,.390,IRON)
    if base in ('su_24m','su_34'):
        part('fine_trim_mounts',mat=3)
        for x,y,z,w,h,d in stations[base]:
            for dx in (-.08,.08):
                depth=.023 if base=="su_24m" else .128
                block(x+dx*w,y-depth/2,z-d*.498,.035,depth,d*.60,RUBBER)

def operator_box():
    part('fine_trim_operator',mat=3)
    # Padded forward bulkhead and equipment hatch under the instrument brow.
    block(0,3.33,-3.558,.727,.326,.047,IRON)
    block(0,3.353,-3.528,.311,.195,.013,RUBBER,0)
    block(0,3.35,-3.515,.212,.092,.013,IRON,3)
    for sign in (-1,1):
        x=sign*.323
        block(x,3.277,-2.822,.140,.212,1.306,IRON)
        block(x,3.391,-2.822,.138,.016,1.302,RUBBER)
        for i in range(6):
            z=-3.361+i*.213
            block(x,3.405,z,.128,.012,.201,0x41616a)
            if i==0 or i==4:
                # Vent grille and a pair of projecting selector knobs.
                block(x,3.415,z-.044,.101,.008,.088,RUBBER,3)
                for side in (-1,1):
                    xx=x+side*.029
                    block(xx,3.421,z+.046,.044,.020,.046,IRON)
                    block(xx,3.441,z+.046,.029,.020,.030,RUBBER)
                    block(xx,3.452,z+.046,.006,.002,.023,BRASS if i==0 else ALLOY)
                continue
            if i==2 and sign>0:
                block(x,3.416,z,.102,.010,.168,RUBBER)
                for row in range(6):
                    for col in (-1,1):
                        color=0x75b3a5 if row<2 else BRASS if row==3 else IRON
                        block(x+col*.022,3.424,z+(row-2.5)*.026,.038,.006,.020,color)
                continue
            if i==2 and sign<0:
                for s in (-1,1):
                    block(x+s*.026,3.417,z,.013,.012,.171,RUBBER)
                    block(x+s*.026,3.447,z-.022,.016,.048,.025,IRON)
                block(x,3.485,z-.022,.108,.028,.052,RUBBER)
                block(x,3.501,z-.022,.064,.004,.014,BRASS)
                continue
            block(x,3.412,z-.080,.082,.002,.009,ALLOY)
            for row in range(3):
                for col in range(3):
                    xx=x+(col-1)*.037
                    zz=z+(row-1)*.052+.012
                    block(xx,3.417,zz,.032,.012,.038,RUBBER)
                    color=(0xcb5641,BRASS,0x84b9a3)[row] if col==1 and i%2 else ALLOY
                    block(xx,3.432,zz,.015,.018,.022,color)
        block(sign*.215,3.347,-3.526,.072,.227,.017,0x466671,0)
        block(sign*.197,3.421,-3.510,.010,.047,.015,BRASS)
