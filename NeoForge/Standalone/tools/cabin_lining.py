"""Interior fit in baked coordinates. A station is x, deck, aft edge,
width, height and cushion depth. No seat geometry is shared across stations."""
from PIL import Image, ImageDraw
from airframe import A, part, face, root
from cabin_trim import shade, paint, CHARCOAL, SLATE, EDGE, KEY, INK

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
ALLOY=0x859195
BRASS=0xc49b44

def atlas():
    # 32px swatches with a one-pixel gutter. Material colours multiply
    # the fabric tiles, while the equipment plates carry their own paint.
    image=Image.new('RGB',(384,32))
    for i in range(12):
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
        if i==8: # service chart, two columns of stencilled limits
            rect(6,7,25,24,'1b242c')
            for j,width in enumerate((16,8,11,7,10)):
                y=9+3*j
                rect(8,y,7+width,y,'c29b54' if j==0 else '9ba9ac')
                if j:rect(21,y,23,y,'ccd0bc')
        if i==9: # stepped selector and position ticks
            for x,y in ((7,19),(7,13),(10,9),(15,7),(20,9),(23,13),(23,19)):
                rect(x,y,x+1,y+1,'c9cec6')
            rect(10,13,21,20,'101820')
            rect(12,11,19,22,'101820')
            rect(12,14,19,19,'56636b')
            rect(15,11,16,16,'e2bd73')
            rect(10,24,21,24,'97a6a8')
        if i==10: # grip plate with countersunk screws
            for y in range(7,26,4):
                for x in range(6+(y//4%2)*2,25,5):
                    rect(x,y,x+2,y+1,'222d33')
                    rect(x,y,x+1,y,'738086')
        if i==11: # quick release, enamel stripe and recessed pull tab
            rect(7,6,24,24,'19232a')
            rect(9,8,22,19,'973c32')
            rect(9,8,22,10,'cc6948')
            rect(12,13,19,15,'e0d7b6')
            rect(10,21,21,22,'818c8e')
        image.paste(tile,(32*i,0))
    image.save(root/'textures/cockpit/trim.png')

def block(x,y,z,w,h,d,c,tile=1,r=.009,front=None,top=None):
    """Watertight chamfered prism. Cap UVs use planar projection across
    triangles so that quilting does not restart at each bevel."""
    a,b=w/2,d/2
    r=min(r,a*.42,b*.42)
    edge=[(a-r,b),(a,b-r),(a,-b+r),(a-r,-b),(-a+r,-b),(-a,-b+r),(-a,b-r),(-a+r,b)]
    lower=A([(x+i,y-h/2,z+j) for i,j in edge])
    upper=lower+(0,h,0)
    def tex(u,v,index=tile):
        return ((index*32+1.5+29*u)/384,(1.5+29*v)/32)
    def flat(X,Y,Z):
        return tex(.5+(X-x)/w,.5+(Z-z)/d,top if top and Y>y else tile)
    for i in range(1,7):
        face(upper[[0,i,i+1]],0xffffff if top else c,flat)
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

def seat(index,station):
    x,y,z,w,h,d=station
    part('fine_trim_seat_'+str(index),mat=3)
    def pad(u,v,t,width,height,depth,color,tile=1):
        block(x+u*w,y+v*h,z-t*d,width*w,height*h,depth*d,color,tile)
    fabric=0x30363b
    shoulder,lap=0x616d74,0x59646b
    # Bucket, backplate, raised cheek pads and individual upholstered ribs.
    pad(0,.067,.5,1,.134,1,RUBBER)
    pad(0,.482,.065,.88,.696,.13,IRON)
    pad(0,.174,.565,.82,.080,.87,fabric)
    for i in range(4):
        pad(0,.29+i*.147,.19,.70,.142,.12,shade(fabric,.94 if i%2 else 1))
    pad(0,.915,.102,.724,.17,.204,RUBBER)
    pad(0,.911,.256,.61,.136,.104,shade(fabric,.81),1)
    for s in (-1,1):
        pad(s*.455,.183,.54,.09,.098,.78,IRON)
        pad(s*.400,.514,.195,.10,.55,.13,RUBBER)
        pad(s*.315,.860,.071,.061,.038,.03,ALLOY)
        pad(s*.226,.533,.266,.092,.606,.032,shoulder,2)
        block(x+s*.226*w,y+.621*h,z-.30*d,.123*w,.064*h,.036*d,ALLOY,front=(4,7))
        pad(s*.290,.227,.552,.111,.026,.55,lap,2)
        pad(s*.29,.249,.790,.134,.018,.128,ALLOY)
        block(x+s*.29*w,y+.266*h,z-.79*d,.073*w,.016*h,.075*d,RUBBER,top=11)
        # Webbing keepers and contrasting seams on the shoulder pads.
        for v in (.405,.773):
            pad(s*.226,v,.291,.104,.021,.018,IRON)
            pad(s*.226,v,.303,.065,.009,.006,ALLOY)
        pad(s*.40,.514,.264,.039,.47,.008,shade(fabric,.8),2)
        pad(s*.12,.167,1.018,.044,.071,.036,BRASS)
    for i in range(7):
        pad((i-3)*.04,.119,1.018,.040,.026,.036,BRASS if i%2==0 else RUBBER)

def build(model):
    base=model.replace('_ua','')
    for index,station in enumerate(stations[base]):
        seat(index,station)
    lining(model)
    kick_panels(base)
    if base in wells:
        fit_well(base)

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
            return_length=.15 if base in wells else 0
            block(sign*(x-.006),hi+.006,(a+b)/2,.022,.012,b-a-2*return_length,RUBBER)
            for i in range(n):
                z=a+(i+.5)*step
                block(sign*(x-.011),(lo+hi)/2,z,.012,hi-lo-.012,step-.007,
                      shade(paint[model],.72),0)
                # Recess the service plate into the upholstery. Its rim
                # stays within the depth of the existing sill fasteners.
                plate=(5 if sign<0 else 6) if i==0 else 4 if i==n-1 else (8 if sign<0 else 9) if i==1 else None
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
            # Continuous console plinth and inner sill hide the light outer
            # skin behind the switches. Leave room for the original levers.
            block(s*.317,3.415,-5.24,.112,.020,.472,dark)
            for z in (-5.409,-5.052):
                block(s*.317,3.336,z,.110,.138,.096,dark)
            if s>0:
                block(s*.317,3.336,-5.2305,.110,.138,.261,dark)
            block(s*.382,3.377,-5.245,.016,.274,.626,RUBBER)
            block(s*.382,3.518,-5.245,.018,.008,.626,IRON)
            block(s*.344,3.1875,-4.732,.013,.165,.188,RUBBER)
            block(s*.356,3.295,-4.728,.018,.050,.408,dark)
            block(s*.322,3.430,-4.728,.008,.012,.408,IRON)
            block(s*.352,3.490,-4.735,.014,.108,.394,RUBBER)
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
            block(x,3.405,z,.128,.012,.201,SLATE)
            if i==0 or i==4:
                # Vent grille and a pair of projecting selector knobs.
                block(x,3.415,z-.044,.101,.008,.088,RUBBER,3)
                for side in (-1,1):
                    xx=x+side*.029
                    block(xx,3.421,z+.046,.044,.020,.046,IRON)
                    block(xx,3.441,z+.046,.029,.020,.030,RUBBER)
                    block(xx,3.452,z+.046,.006,.002,.023,INK)
                continue
            if i==2 and sign>0:
                block(x,3.416,z,.102,.010,.168,RUBBER)
                for row in range(6):
                    for col in (-1,1):
                        color=KEY if row<2 else EDGE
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
                    color=KEY if row==0 else EDGE
                    block(xx,3.432,zz,.021,.018,.013,color)
        block(sign*.215,3.347,-3.526,.072,.227,.017,SLATE,0)
        block(sign*.197,3.421,-3.510,.010,.047,.015,BRASS)

# Edge widths are measured inside the moving canopy, independently of
# console height. The forward and rear returns narrow the opening in steps.
wells={
    # console x, top, bank centres, pedal x, heel plate y, pedal z
    'f16c':(.309,2.917,(-4.035,-3.55,-3.32),.114,2.728,-4.04),
    'rafale_c':(.39,3.145,(-4.872,-4.44,-4.26),.114,2.918,-4.84),
    'f22':(.393,3.372,(),.139,3.252,-5.48),
    'su_33':(.317,3.453,(),.211,3.126,-5.445),
    'su_34':(.353,3.101,(-5.09,-4.91),.237,2.987,-5.10),
}

def fit_well(model):
    cx,level,banks,toe,deck,front=wells[model]
    base=0x36434f
    x,lo,hi,a,b=walls[model][0]
    part('fine_trim_coaming',mat=3)
    if model=='f16c':
        hi=2.911
    for s in (-1,1):
        taper={'su_34':.001,'f22':.003}.get(model,.009)
        for end,direction in ((a,1),(b,-1)):
            for step in range(3):
                z=end+direction*(.025+step*.05)
                inset=.008+(2-step)*taper
                block(s*(x-inset),hi+.006,z,.018,.012,.05,RUBBER)
                block(s*(x-inset),hi+.014,z,.012,.004,.046,base)
            block(s*(x-(.008+2*taper)),hi+.019,end+direction*.025,.008,.006,.008,BRASS)
        for t in (.26,.74):
            z=a+t*(b-a)
            block(s*(x-.007),hi+.015,z,.018,.006,.069,IRON)
            for dz in (-.023,.023):
                block(s*(x-.007),hi+.021,z+dz,.009,.006,.009,ALLOY)
    part('fine_trim_pedals',mat=3)
    for s in (-1,1):
        # The Fullback has two pairs of pedals, one per seat.
        for offset in ((-.068,.068) if model=='su_34' else (0,)):
            xx=s*toe+offset
            block(xx,deck+.004,front+.066,.102,.008,.216,IRON,3,top=10)
            block(xx,deck+.021,front,.064,.026,.037,RUBBER)
            block(xx,deck+.038,front,.098,.008,.068,ALLOY,3)
            for edge in (-1,1):
                block(xx+edge*.045,deck+.047,front,.008,.010,.066,IRON)
            for row in range(3):
                block(xx,deck+.044,front+(row-1)*.019,.075,.004,.008,RUBBER)
    if not banks:
        return
    part('fine_trim_switchbanks',mat=3)
    for s in (-1,1):
        for i,z in enumerate(banks):
            xx=s*cx
            # Channel section bolted beneath the selector panel.
            foot={'su_34':2.985,'rafale_c':3.133,'f16c':2.902}[model]
            if level-.012>foot+.001:
                post=xx+s*.028 if model=="su_34" else xx
                block(post,(level-.012+foot)/2,z,.026,level-.012-foot,.135,IRON,3)
            block(xx,level-.006,z,.093,.012,.154,base)
            block(xx,level+.002,z,.082,.004,.143,SLATE)
            block(xx,level+.005,z-.061,.062,.002,.003,KEY)
            for row in range(3):
                zz=z-.033+row*.044
                for col in (-1,1):
                    u=xx+col*.019
                    block(u,level+.008,zz,.032,.008,.033,CHARCOAL)
                    if i%2==0:
                        block(u,level+.017,zz,.021,.010,.012,KEY if row==0 else EDGE)
                    else:
                        block(u,level+.019,zz,.025,.014,.025,RUBBER)
                        block(u,level+.027,zz-.004,.005,.002,.013,INK)

def kick_panels(model):
    # Stepped kick panels bridge the space under the fascia. The service
    # hatches face aft, clear of the pedals and the console tops.
    layouts={
        'rafale_c':(.286,2.911,3.048,-4.978,.130),
        'f16c':(.233,2.721,2.855,-4.177,.136),
        'su_24m':(.380,2.904,3.019,-6.277,.614),
    }
    if model not in layouts:
        return
    x,lo,hi,z,width=layouts[model]
    part('fine_trim_knees',mat=3)
    for sign in (-1,1):
        block(sign*x,(lo+hi)/2,z,width,hi-lo,.030,RUBBER)
        w=min(.098,width-.028)
        block(sign*x,(lo+hi)/2,z+.020,w,hi-lo-.020,.010,IRON,
              front=(0,4 if sign<0 else 8))
        for side in (-1,1):
            u=sign*x+side*(width/2-.009)
            block(u,(lo+hi)/2,z+.019,.012,hi-lo-.008,.008,IRON)
            for y in (lo+.016,hi-.016):
                block(u,y,z+.025,.008,.008,.004,ALLOY)
            if model=='su_24m':
                block(sign*x+side*.152,(lo+hi)/2,z+.020,.177,.087,.010,IRON,3)
    if model=='su_24m':
        # Close the view of the exterior collar below the outboard dials.
        for s in (-1,1):
            block(s*.535,3.059,-6.299,.306,.080,.016,RUBBER)
            block(s*.535,3.110,-6.299,.306,.022,.016,RUBBER)
            block(s*.535,3.057,-6.288,.199,.048,.006,SLATE)
            for row in range(3):
                block(s*.535,3.045+row*.012,-6.284,.175,.006,.002,CHARCOAL)
        block(0,2.961,-6.277,.146,.114,.030,IRON)
        block(0,2.961,-6.257,.118,.098,.010,RUBBER,front=(0,6))
