"""Original Flight Blocks low-poly art. Run in Standalone with numpy and Pillow."""
from pathlib import Path
import math,struct,gzip,json,sys
import numpy as np
from PIL import Image,ImageDraw,ImageFont
from math import sin,cos,pi,tau
from airframe import A,parts,root,part,face,bridge,cap,plate,box,ring,tube,beam,loft,save,emit

# Shared continuous UVs across the independently animated wing segments.
def delta_uv(x,y,z):
    return ((32+210*(abs(x)-1))/2048,(560+200*(z+2.8))/2048)
def fin_uv(x,y,z):
    return ((1024+(z-2.8)*102.5+(512 if x>0 else 0))/2048,(1250-(y-3)*220)/2048)
def rafale_skin():
    # Paint on a 256 grid, use the original 512 layout for rivet coordinates.
    # The mesh already tints each face, so these are light modulation colours.
    img=Image.new('RGB',(256,256),'#ffffff')
    d=ImageDraw.Draw(img)
    main='#f2f6fa'
    shade='#dce6ef'
    trim='#c1cfdc'
    blue,white,red='#264878','#ffffff','#cc3944'

    def roundel(x,y,fin=False):
        for r,c in [(8,'#efd28c'),(7,red),(5,white),(3,blue)]:
            # Fin UVs cover roughly twice as many pixels vertically as horizontally.
            rx,ry=(round(r*.625),round(r*1.35)) if fin else (r,r)
            d.ellipse((x-rx,y-ry,x+rx,y+ry),fill=c)

    # Squared lettering uses fixed pixels and does not depend on host fonts.
    glyph={'4':[2,6,10,18,31,2,2],'-':[0,0,0,31,0,0,0],
           'G':[15,16,16,23,17,17,15],'U':[17,17,17,17,17,17,14],
           '1':[4,12,4,4,4,4,14]}
    def code(x,y,text,colour,height=7):
        for letter in text:
            for j in range(height):
                row=glyph[letter][j*7//height]
                for i in range(5):
                    if row & (16>>i):d.point((x+i,y+j),colour)
            x+=6

    # Small islands shared by the external fittings, canards and exhaust.
    d.rectangle((32,32,63,34),fill=shade)
    d.line((32,35,63,35),trim)
    code(100,44,'4-GU','#354659')
    for x,c in enumerate((blue,white,red)):
        d.rectangle((160+10*x,32,169+10*x,63),fill=c)
    for x,w,c in [(192,3,trim),(195,23,main),(218,4,shade),(222,2,trim)]:
        d.rectangle((x,32,x+w-1,63),fill=c)
    d.polygon([(229,41),(235,38),(235,40),(249,40),(249,42),(235,42),(235,44)],'#f5cd55')

    # Large swept blocks run across the wing cuts without outlines or rivets.
    def wing(x,z):
        return tuple(round(t*256) for t in delta_uv(x,0,z))
    d.rectangle((0,65,123,255),fill=main)
    for colour,points in [
        (shade,[(1,-2.8),(2.18,-1.23),(2.18,.65),(1,1.55)]),
        ('#e7eef5',[(2.18,-1.23),(4.87,2.32),(4.1,2.32),(2.18,.65)]),
        (shade,[(1,3.54),(3.1,2.84),(4.35,3.54),(5.5,3.54),(5.5,4.5),(1,4.5)])]:
        d.polygon([wing(x,z) for x,z in points],fill=colour)
    d.line((wing(1.48,3.69),wing(5.24,3.69)),trim)
    roundel(*wing(3.76,2.14))

    # Mirrored UV islands on the fin need opposite lettering.
    for x in (128,192):
        d.rectangle((x,70,x+63,159),fill=main)
        d.rectangle((x,70,x+63,86),fill=trim)
        d.polygon([(x,156),(x+40,80),(x+46,80),(x+6,156)],fill=shade)
        for i,c in enumerate((blue,white,red)):
            d.rectangle((x+40+3*i,91,x+42+3*i,99),fill=c)
        code(x+30,106,'144','#445971',12)
        roundel(x+39,132,fin=True)
    digits=img.crop((222,106,239,118))
    img.paste(digits.transpose(Image.Transpose.FLIP_LEFT_RIGHT),(222,106))

    # Keep the upper and lower hull seams aligned across the intake shoulders.
    for y in (162,205):
        d.rectangle((125,y,255,y+39),fill=main if y==162 else '#eaf0f6')
        for u in (152,183,213,235):
            d.line((u,y,u,y+39),fill='#d4dfe8')
        d.rectangle((236,y,255,y+39),fill=shade)
    skin=img.resize((512,512),Image.Resampling.NEAREST)
    # Small hardware in the 512 grid stays crisp beside the larger paint fields.
    pen=ImageDraw.Draw(skin)
    seam='#becbd8'
    rim='#fbfcff'
    def joint(a,b):
        x,y=a
        u,v=b
        shift=(1,0) if abs(y-v)>abs(x-u) else (0,1)
        pen.line((x+shift[0],y+shift[1],u+shift[0],v+shift[1]),rim)
        pen.line((x,y,u,v),seam)
    def cover(x,y,w,h):
        pen.rounded_rectangle((x,y,x+w,y+h),2,fill='#e8eef5',outline=seam)
        pen.line((x+2,y+1,x+w-2,y+1),rim)
        for u in (x+2,x+w-2):
            for v in (y+3,y+h-2):
                pen.point((u,v),'#a2b3c2')
    def at(x,z):
        return tuple(round(t*512) for t in delta_uv(x,0,z))

    # Draw across the actual fold and elevon boundaries. Leave the roundel clear.
    joint(at(1.48,-1.92),at(5.33,3.16))
    joint(at(1.6,3.49),at(5.28,3.49))
    for x in (1.96,2.55,3.27,4.25,4.86):
        joint(at(x,1.32*x-3.85),at(x,3.49))
    for z,stop in ((.42,3.18),(1.38,3.91),(2.68,4.9)):
        joint(at(1.5,z),at(stop,z))
    for x,z in ((1.85,-.54),(2.82,1.05),(3.68,3.08),(4.5,2.36)):
        u,v=at(x,z)
        cover(u-6,v-6,12,12)
    for x in (1.75,2.63,3.27,4.13,4.91):
        u,v=at(x,3.68)
        pen.rectangle((u-2,v-3,u+2,v+6),fill=trim,outline='#b1c0cc')
        pen.line((u,v-1,u,v+5),rim)
    for x in (256,384):
        joint((x+8,302),(x+74,196))
        joint((x+13,294),(x+89,294))
        cover(x+43,261,8,15)
        for j in range(3):
            pen.line((x+49+j*4,246,x+47+j*4,253),'#94a9bb')
    for y in (325,410):
        for x in (304,335,366,397,426,454,470):
            joint((x,y),(x,y+76))
        for off in (17,62):
            joint((271,y+off),(503,y+off))
        for x in (315,376,440):
            cover(x,y+24,10,19)
        for x in (348,405):
            for j in range(4):
                pen.line((x+j*3,y+22,x+j*3-1,y+30),'#9aacbd')
    # Each clipped spine face samples cell 2. Narrow return seams and sparse
    # rivets fit even the small fairing facets sharing this tile.
    pen.rectangle((128,0,191,63),fill=main)
    for y in (1,62):
        pen.line((128,y,191,y),fill='#d1dae4')
    for x in range(5,63,12):
        pen.point((128+x,4),fill='#b0bdc9')
    # Canard leading strips, canopy-side access covers and a two-tone nozzle cuff.
    joint((64,73),(127,73))
    joint((81,73),(81,125))
    cover(87,82,9,20)
    cover(464,92,32,18)
    for j in range(3):
        pen.line((471,98+j*3,487,98+j*3),'#a2b4c5')
    for y,c in ((66,'#c7d2db'),(70,'#e1e8ed'),(108,'#ccd5de'),(118,'#acbac9'),(124,'#95a5b6')):
        pen.rectangle((384,y,447,y+3),c)
    for x in (390,439):
        pen.line((x,65,x,126),'#8495a5',2)

    # A few levels of wear in the paint, sampled in blocks, never over the insignia.
    pixels=np.array(skin,dtype=np.int16)
    rng=np.random.default_rng(96)
    tone=rng.integers(-4,5,size=(128,128)).repeat(4,0).repeat(4,1)
    tone+=rng.integers(-2,3,size=(256,256)).repeat(2,0).repeat(2,1)
    painted=(pixels[:,:,0]>=211)&(pixels[:,:,0]<250)
    pixels[painted]+=tone[painted,None]
    skin=Image.fromarray(pixels.clip(0,255).astype('uint8'))

    def fasteners(a,b,pitch=7):
        steps=round(math.dist(a,b)/pitch)
        for i in range(1,steps):
            xy=tuple(round(u+(v-u)*i/steps) for u,v in zip(a,b))
            skin.putpixel(xy,tuple(round(c*.71) for c in skin.getpixel(xy)))
    def panel(x,z):
        return tuple(v*512 for v in delta_uv(x,0,z))
    # Stay inboard of the leading edge and clear of both roundels.
    fasteners(panel(1.69,-1.56),panel(5.28,3.18))
    fasteners(panel(1.5,3.58),panel(5.21,3.58))
    for x in (2.5,4.2):
        fasteners(panel(x,1.32*x-3.72),panel(x,3.51))
    for y in (324,410):
        for u in (302,364,424,468):
            fasteners((u,y+4),(u,y+75),6)
    for x in (256,384):
        fasteners((x+15,303),(x+75,200))
    skin.resize((1028,1028),Image.Resampling.NEAREST).save(root/'textures/bedrock/vehicle/rafale_c.png')

if '--skin-only' in sys.argv or '--source-atlas' in sys.argv:
    rafale_skin()
    if '--skin-only' in sys.argv:sys.exit(0)

white=0xffffff;skin=0x93a4b7;edge=0x788b9f;dark=0x293340;black=0x111921;steel=0x647180
def panel_uv(x,y,z):
    return ((1016+66*(z+7.65))/2048,((1640 if y<2.35 else 1300)+min(306,max(3,151+(2.6-y)*155)))/2048)
def duct_uv(x,y,z):
    return ((1016+66*(z+7.65))/2048,(1640+min(306,max(3,151+(2.41-y)*172)))/2048)
part('airframe')
# Station loops stop at cockpit sills, leaving a clear opening around the seat.
# Broad side panels and clipped shoulders like the Flanker meshes.
# The same sill vertices carry the canopy rails and the forward bulkhead.
def section(x,z,y,w,h,top=.52,side=.48):
    return [A([x+w*i,y+h*j,z]) for i,j in
            [(top,1),(1,side),(1,-side),(top,-1),(-top,-1),(-1,-side),(-1,side),(-top,1)]]
body=[(-7.65,2.46,.032,.029),(-7.03,2.50,.245,.224),(-6.24,2.55,.47,.45),(-5.65,2.58,.59,.56),(-5,2.56,.68,.62),(-4.2,2.57,.72,.69),(-3.35,2.59,.77,.71),(-2.8,2.61,.8,.76),(-1.6,2.65,.91,.81),(.25,2.65,1.08,.76),(2.6,2.59,1.04,.68),(4.5,2.59,.93,.58),(5.73,2.6,.244,.33),(5.986,2.62,.083,.194),(6.86,2.64,.078,.152)]
loops=[section(0,*st,.415 if k<=3 else .57,.415 if k<=3 else .52) for k,st in enumerate(body)]
for k in range(3,8):
    for i in [1,6]:loops[k][i][1]=2.93
for k,(a,b) in enumerate(zip(loops,loops[1:])):
    for i in range(8):
        if 3<=k<7 and i in (0,6,7):continue
        j=(i+1)%8
        side=i in (1,5)
        uv=(.499,.126,.376,.249) if k==4 and side else panel_uv if side and k>2 else None if k<3 else 2
        if k==3 and side:uv=(.999,.126,.876,.249)
        color=0x758190 if k<3 else 0x9caec0 if i in (2,3,4) else skin
        f=[a[i],b[i],b[j],a[j]]
        if side:
            f=[a[1],b[1],b[2],a[2]] if i==1 else [b[6],a[6],a[5],b[5]]
        face(f,color,uv)
cap(loops[0],dark);cap(loops[-1][::-1],steel)
# Radome seam is a narrow inset strip at the colour boundary.
bridge([p*[1.005,1,1]+[0,(p[1]-2.58)*.006,0] for p in loops[3]],
       [p*.962+q*.038 for p,q in zip(loops[3],loops[2])],steel)
for k in [3,7]:
    cap([loops[k][i] for i in [6,7,0,1]],dark)
def fairing(x,stations,uv):
    rings=[section(x,*st) for st in stations]
    for a,b in zip(rings,rings[1:]):bridge(b,a,skin,uv)
    cap(rings[0],skin);cap(rings[-1][::-1],skin)
# coaming, seat tub and the spine
box(0,2.84,-4.21,1.04,.1,2.78,dark)
fairing(0,[(-2.80,3.06,.54,.38),(-2.68,3.08,.61,.504),(-2.12,3.17,.57,.42),(-.74,3.21,.49,.30),(1.6,3.17,.39,.245),(4.7,3.05,.26,.12)],2)
# Optical fairings and the blended base of the single fin.
for x,r in [(-.16,.104),(.143,.079)]:
    loft(x,[(-5.91,3.081,r*.64,r*.67),(-5.79,3.09,r,r),(-5.677,3.08,r*1.12,r*.74)],edge,2,10)
    tube(x,3.081,-5.924,r*.59,.018,0x263843,2,10)
part('pilot_fin_r')
fairing(0,[(1.97,3.27,.125,.076),(3.36,3.224,.28,.218),(5.15,3.062,.232,.264),(6.1,2.97,.115,.15)],2)
plate([(-.085,3,2.86),(-.085,5.75,6.12),(-.085,5.85,7.18),(-.085,3,6.29)],(.17,0,0),skin,fin_uv)
beam((0,5.76,6.02),(0,5.86,7.27),.106,steel)
loft(0,[(5.73,5.63,.036,.038),(6.08,5.69,.13,.135),(6.91,5.74,.139,.137),(7.41,5.76,.083,.086)],edge,2,10)
tube(0,5.76,7.41,.079,.03,dark,2,10)
part('move_fb_rudder_r',(0,3.1,6.32),'pilot_fin_r')
plate([(-.058,3.13,6.38),(-.058,5.551,7.153),(-.058,5.544,7.54),(-.058,3.21,7.12)],(.116,0,0),edge,2)
def inlet(s,shoulder):
    # Right-hand outline, clockwise from the high outboard corner. Each third
    # sample flows into a corner of the original eight-sided engine housing.
    contour=[
        (1.550,2.795),(1.652,2.829),(1.728,2.810),
        (1.779,2.737),(1.806,2.620),(1.810,2.478),
        (1.793,2.330),(1.752,2.188),(1.686,2.054),
        (1.593,1.937),(1.476,1.843),(1.340,1.774),
        (1.183,1.734),(1.019,1.719),(.862,1.729),
        (.742,1.761),(.680,1.824),(.694,1.927),
        (.761,2.055),(.831,2.201),(.906,2.348),
        (1.020,2.496),(1.170,2.607),(1.365,2.704)]
    center=A([1.267,2.22])
    if s<0:shoulder=shoulder[::-1]
    def loop(scale,depth,shift=0):
        vertices=[]
        for r,h in contour:
            u,v=center+(A([r,h])-center)*scale
            z=-3.43+.22*(r-center[0])-.39*(h-center[1])
            vertices.append(A([s*(u+shift),v,z+depth]))
        return vertices
    def connect(a,b,c,uv=None):
        # Reflect the winding as well as X. The normals must point into the
        # opening on the liner, and away from the hull on the outside.
        for i in range(len(a)):
            j=(i+1)%len(a)
            quad=[a[i],a[j],b[j],b[i]]
            # Keep the same quad diagonal in the mirrored half.
            face(quad if s>0 else [quad[0],*quad[:0:-1]],c,uv)
    lip=loop(1,0)
    rolled=loop(1.026,.041)
    collar=loop(1.045,.153)
    throat=loop(.935,.019)
    shade=loop(.907,.108)
    deep=loop(.79,.34,.026)
    back=loop(.68,0,.048)
    for p in back:p[2]=-2.61
    connect(rolled,lip,0x899cae)
    connect(lip,throat,0x677a8b)
    connect(throat,shade,0x202c38)
    connect(shade,deep,0x101822)
    connect(deep,back,0x090e15)
    cap(back if s>0 else [back[0],*back[:0:-1]],0x05090e)
    connect(collar,rolled,skin,duct_uv)
    # Blend back into the existing wing root without an internal front cap.
    belt=loop(1.043,0,.012)
    for p in belt:p[2]=-2.55
    connect(belt,collar,skin,duct_uv)
    # Tuck the shoulder beneath the canard's trailing edge, then widen
    # towards the fuselage. Leave the existing wing and canard pivots alone.
    # Line up the rounded sides with the vertical faces of the aft section.
    belt=belt[2:]+belt[:2]
    neck=[]
    for i,p in enumerate(belt):
        a,b=[shoulder[(i//3+j)%8] for j in (0,1)]
        q=p*.62+(a+(b-a)*(i%3)/3)*.38
        q[1]-=max(0,q[1]-2.46)*.32
        q[2]=-1.92
        neck.append(q)
    connect(neck,belt,skin,duct_uv)
    # Join three segments to one, keeping a single shared edge at the seam.
    for i in range(8):
        a,b=[shoulder[(i+j)%8] for j in (0,1)]
        u,v,w,t=[neck[(3*i+j)%24] for j in range(4)]
        for patch in ([a,u,v],[a,v,b],[v,w,b],[b,w,t]):
            face(patch if s<0 else patch[::-1],skin,duct_uv)

for s in [-1,1]:
    side='l' if s<0 else 'r'
    part('duct_'+side)
    x=s*.703
    # Recessed intake. Keep the entire back wall behind the swept lip.
    duct=[(-1.1,2.31,.75,.66),(1.5,2.38,.8,.69),(4.8,2.5,.72,.64),(5.76,2.53,.633,.606)]
    # Leave the mouth open and keep the two independent ducts on their own sides.
    outer=[section(x,*st) for st in duct]
    for ring8 in outer:
        for p in ring8:p[0]=s*max(.036,s*p[0])
    for a,b in zip(outer,outer[1:]):bridge(b,a,skin,duct_uv)
    aft=ring(x,2.53,5.99,.613,.613,16)
    shoulders=outer[-1]
    for i,a in enumerate(shoulders):
        b=shoulders[(i+1)%8]
        u,v,w=[aft[(3-i*2-j)%16] for j in range(3)]
        face([a,u,v],steel);face([a,v,b],steel);face([b,v,w],steel)
    inlet(s,outer[0])
    # Narrow swept shoulders stop at the wing skin.
    chine=[]
    for z,a,b,h in [(-2.27,.875,1.28,2.827),(-1.72,.87,1.65,2.778),(-.74,.94,1.98,2.67),(.19,1.06,2.16,2.58),(1.68,1.10,2.25,2.503)]:
        chine.append([(s*a,h+.08,z),(s*b,h,z),(s*b,2.5,z),(s*a,2.5,z)])
    for a,b in zip(chine,chine[1:]):
        # No bottom face buried coplanar with the wing skin.
        bridge((b if s>0 else a)[:3],(a if s>0 else b)[:3],skin,duct_uv,close=False)
    cap(chine[0],edge);cap(chine[-1],edge)
    part('move_fb_jet_' +side,(x,2.53,7.04))
    for z,r,l,c in [(5.99,.613,.25,steel),(6.24,.594,.13,dark),(6.37,.58,.15,steel)]:
        tube(x,2.53,z,r,l,c)
    r1=ring(x,2.53,6.52,.582,.582);r2=ring(x,2.53,7.04,.489,.489)
    for i in range(20):
        j=(i+1)%20
        face([r1[i],r1[j],r2[j],r2[i]],0x586371 if i%2 else 0x788291,14)
    tube(x,2.53,6.53,.47,.02,black)
    # The in-game exhaust glow appears over a detailed cold engine disc.
    for i in range(24):
        a=tau*i/24
        def blade(rad,angle):
            return [x+rad*cos(angle),2.53+rad*sin(angle),6.558]
        face([blade(.134,a),blade(.453,a+.103),blade(.453,a+.31),blade(.134,a+.213)],0x3c4650)
    tube(x,2.53,6.552,.14,.037,steel)
    tube(x,2.53,6.589,.116,.016,0x263344)
    part('rim_'+side,(x,2.53,7.04),mat=3)
    bridge(r2,ring(x,2.53,7.04,.438,.438),0xadb7bf)
    bridge(ring(x,2.53,7.04,.438,.438),ring(x,2.53,6.55,.47,.47),dark)
    part('canard_pivot_'+side)
    tube(s*.704,3.081,-2.67,.096,.264*s,steel,axis=0,n=12)
    part('move_fb_canard_'+side,(s*.968,3.081,-2.67))
    plate([(s*r,3.044,z) for r,z in [(.968,-3.23),(2.54,-1.98),(2.43,-1.55),(.968,-2.43)]],(0,.075,0),skin,9)
    wing='move_fb_flex_'+side
    def front(r):return max(-2.49,1.32*r-4.1)
    def rib(r):
        # The bevel, skin and trailing edge share the same vertices at each span cut.
        lead=front(r)
        return [(s*r,y,z) for z,y in [(lead,2.38),(lead,2.436),(lead+.088,2.50),
                   (3.60,2.50),(3.666,2.454),(3.666,2.366),(3.60,2.32),(lead+.102,2.32)]]
    for i,(l,r) in enumerate([(1,2.5),(2.5,4.2),(4.2,5.34)]):
        part(wing if not i else 'move_fb_'+('break_' if i==2 else 'midwing_')+side,parent=wing if i else '')
        stations=[l,r] if i else [l,1.22,r]
        for a,b in zip(stations,stations[1:]):
            rings=rib(a),rib(b)
            for k,colour in enumerate([edge,0xa7b7c8,skin,skin,edge,edge,0xb1bdc8,0x98a9ba]):
                j=(k+1)%8
                corners=[rings[0][k],rings[0][j],rings[1][j],rings[1][k]]
                face(corners if s>0 else corners[::-1],colour,delta_uv)
        if i==0:cap(rib(l),edge)
        if i==2:cap(rib(r),edge)
        for stage in [1,2]:
            part('move_fb_scar%d_%d_%s'%(i,stage,side),parent=wing)
            for j in range(stage*4):
                tube(s*((l+r)/2+.24*cos(j*2.7)),2.502,2.99+.22*sin(j*2.7),.056 if stage==1 else .098,.008,0x423e3e,1,7)
    part('move_fb_breakcap_'+side,parent=wing)
    cap(rib(4.2),dark)
    part('move_fb_tip_'+side,parent=wing)
    # A thin launch rail and two shoes meet the MICA casing, clear of the fins.
    box(5.383*s,2.41,3.30,.086,.146,1.13,edge)
    for z in [2.91,3.48]:box(s*5.4415,2.41,z,.031,.068,.136,steel)
    for a,b,tag in [(1.52,2.72,'flap'),(2.747,4.20,'ail'),(4.20,5.21,'ailbreak')]:
        pivot=2.747 if tag=='ailbreak' else a
        parent='move_fb_ail_'+side if tag=='ailbreak' else wing
        part('move_fb_'+tag+'_'+side,(s*pivot,2.41,3.715),parent)
        def vane(r):
            rear=4.42-r*.076
            return [(s*r,y,z) for z,y in [(3.692,2.372),(3.692,2.448),(3.753,2.485),
                                          (rear,2.435),(rear,2.385),(3.753,2.335)]]
        a0,b0=vane(a),vane(b)
        bridge(a0 if s>0 else b0,b0 if s>0 else a0,skin,delta_uv)
        if tag!='ailbreak':cap(a0,edge)
        if tag!='ail':cap(b0,edge)
    part('move_fb_ailbreakcap_'+side,parent='move_fb_ail_'+side)
    cap(vane(4.2),edge)
    part('pylons_'+side,parent=wing)
    # Face-to-face joints with the actual folded SCALP roof and Meteor tube.
    for r,y,z in [(2.16,1.862,.97),(3.5,1.949,1.87)]:
        w=.064
        plate([(s*r-w,yy,zz) for yy,zz in [(2.32,z-.86),(2.32,z+.83),(y,z+.67),(y,z-.51)]],(2*w,0,0),edge,2)
        if r==2.16:
            box(s*r,1.8526,.888,.133,.0188,.442,steel)
        else:
            box(s*r,1.937,1.82,.129,.024,1.10,steel)
    part('rails_'+side)
    idx=1 if s>0 else 6
    for a,b in zip(loops[3:7],loops[4:8]):
        u,v=a[idx],b[idx]
        plate([u+[0,-.106,0],v+[0,-.106,0],v,u],(.046*s,0,0),edge,2)
    # Formation lights.
    part('winglamp_'+side,parent='move_fb_tip_'+side)
    box(5.295*s,2.512,3.24,.083,.024,.295,0xb44142 if s<0 else 0x46b591)
    part('sill_'+side)
    for k in range(3,7):
        a,b=loops[k][idx],loops[k+1][idx]
        face([a,b,(b[0]*.78,2.9,b[2]),(a[0]*.78,2.9,a[2])],dark)
    for i in range(5):
        box(s*.4,3.11,-4.87+i*.137,.024,.045,.02,0xc3cfda)
part('probe')
beam((.407,2.835,-5.80),(.87,3.28,-5.73),.061,edge)
beam((.87,3.28,-5.73),(.87,3.45,-6.27),.051,steel)
tube(.87,3.45,-6.39,.072,.16,dark)
tube(.87,3.45,-6.43,.054,.04,steel)
tube(.87,3.45,-6.36,.075,.025,0xb7bdc2)
for z in [-6.19,-5.81]:tube(.87,3.45-(z+6.27)*.17/.54,z,.059,.033,edge)
# Cockpit glazing and separate side hinges.
hinge=(-.799,2.93,-4.2)
part('move_fb_canopy',hinge)
arches=[]
for z,h in [(-5.65,.21),(-5.37,.455),(-5,.707),(-4.67,.864),(-4.2,.945),(-3.72,.91),(-3.35,.839),(-3.04,.74),(-2.80,.66)]:
    w=np.interp(z,[st[0] for st in body],[st[2] for st in body])
    arches.append([(w*i,2.93+h*j,z) for i,j in
                   [(cos(i*pi/12),sin(i*pi/12)) for i in range(13)]])
# Fixed windscreen and rear quarter prevent the moving hood sweeping through
# the refuelling probe and the canards. Both edges share exact arc samples.
for i,arc in enumerate(arches):
    if i in (0,2,6,8):
        part('windscreen_frame')
        for a,b in zip(arc,arc[1:]):beam(a,b,.032,dark)
# As on the Su-33, map the canopy atlas once from sill to sill and nose to tail.
# Sample the continuous arch before the moving panel is trimmed at the seals.
def glazing(i,a,b):
    for j in range(len(a)-1):
        for row,col,point in [(i,j,a[j]),(i,j+1,a[j+1]),(i+1,j+1,b[j+1]),(i+1,j,b[j])]:
            ring=arches[row]
            u=.99-.98*col/(len(ring)-1)
            v=.01+.98*(ring[col][2]-arches[0][0][2])/(arches[-1][0][2]-arches[0][0][2])
            across=A(ring[min(col+1,len(ring)-1)])-ring[max(col-1,0)]
            along=A(arches[min(row+1,len(arches)-1)][col])-arches[max(row-1,0)][col]
            normal=np.cross(across,along)
            normal/=np.linalg.norm(normal)
            emit((*point,u,v,*normal,white))

for i,(a,b) in enumerate(zip(arches,arches[1:])):
    moving=2<=i<6
    # Keep the moving panel just inside the two fixed arch seals.
    if i==2:a=[(x,y,z+.032) for x,y,z in a]
    if i==5:b=[(x,y,z-.032) for x,y,z in b]
    part('move_fb_canopy' if moving else 'windscreen_frame',hinge)
    for j in [0,-1]:
        if moving:
            # Keep the moving seal above the fixed rail throughout the arc.
            beam(A(a[j])+[0,.031,.004 if i==2 else 0],A(b[j])+[0,.031,-.004 if i==5 else 0],.024,dark)
        else:beam(a[j],b[j],.03,dark)
    if moving:part('glass',hinge,'move_fb_canopy',1)
    else:part('fixed_glass',mat=1)
    glazing(i,a,b)
part('windscreen_frame')
cap(arches[0],edge)
cap(arches[-1],edge)
part('pilot_seat')
box(0,3.18,-4.05,.58,.7,.18,black)
box(0,3.57,-4.02,.37,.31,.23,dark)
box(0,2.97,-4.33,.58,.13,.56,0x444c41)
for s in [-1,1]:
    box(s*.174,3.14,-4.152,.061,.48,.034,0x827252)
    box(s*.39,3,-4.56,.16,.17,.76,dark)
    for i in range(9):box(s*.4,3.099,-4.9+i*.073,.061,.024,.021,steel if i%3 else 0xebba62)
part('move_fb_stick_r',(.37,3.07,-4.62))
beam((.37,3.07,-4.62),(.37,3.25,-4.58),.032,black)
box(.37,3.256,-4.58,.046,.026,.032,0xcd563d)
part('move_fb_power_l',(-.4,3.05,-4.68))
box(-.4,3.145,-4.68,.112,.156,.085,black)
part('console')
box(0,3.068,-5.102,.968,.386,.21,black)
for i,x in enumerate([-.31,0,.31]):
    y=3.12 if i!=1 else 3.2
    box(x,y,-4.982,.302,.288,.053,dark)
    for j in range(6):box(x-.106+j*.043,y-.124,-4.949,.024,.013,.012,0x8faeaa)
    part('move_fb_dials',mat=2)
    face([(x+u*.129,y+v*.108,-4.951) for u,v in [(-1,1),(1,1),(1,-1),(-1,-1)]],white,(i*.25,0,(i+1)*.25,.25))
    part('console')
part('move_fb_dials',mat=2)
for i in [0,1]:
    face([(u*.106,3.019-i*.056+v*.024,-4.95) for u,v in [(-1,1),(1,1),(1,-1),(-1,-1)]],white,(.75,i*.12,1,(i+1)*.12))
part('combiner',mat=1)
face([(-.17,3.505,-5.10),(.17,3.505,-5.10),(.17,3.36,-5.02),(-.17,3.36,-5.02)])
part('hud_frame')
for s in [-1,1]:
    beam((s*.17,3.34,-5.015),(s*.17,3.505,-5.10),.008,dark)
    for j in range(5):box(s*(.19+j*.032),3.314,-5.045,.019,.016,.026,steel)
part('move_fb_ready')
for s in [-1,1]:box(s*.078,3.438,-5.062,.081,.005,.006,0x74ffcb)
box(0,3.438,-5.062,.006,.034,.006,0x74ffcb)
for s in [0,-1,1]:
    x=s*1.32;z=.84 if s else -4.12;r=.357 if s else .257
    key='move_gear_'+str(s)
    part(key,(s*.87,1.94,z))
    beam((s*.87,1.94,z),(x,r,z),.075,edge)
    beam((s*.87,1.94,z+.41),(x,.74,z),.041,steel)
    beam((x,r,z),(x-(s*.15),r+.51,z),.082,steel)
    for i in range(4):tube(x-s*.45*(.46+i*.07)/(1.94-r),r+.46+i*.07,z,.092,.03,dark,1)
    beam((x,r+.18,z+.08),(x-s*.18,r+.41,z+.26),.029,dark)
    beam((x-s*.18,r+.41,z+.26),(x-s*.19,r+.68,z),.029,steel)
    for t in [-1,1]:
        # Doors use their own hinges. A deployed leg has room between them.
        bottom=1.927 if s==0 else 1.77
        center=s*1.135
        part('move_fb_door_%s_%s'%(s,t),(center+t*.335,bottom,z+.29))
        box(center+t*.17,bottom,z+.29,.33,.033,1.17,skin)
    part('move_fb_wheel_'+str(s),(x,r,z),key,3)
    for cx in ([x] if s else [-.124,.124]):
        width=.216 if s else .138
        for radius,overhang,paint in [(1,0,0x202327),(.7,.003,0x393e43),(.58,.006,0xc0c7ca),(.35,.009,steel),(.19,.012,edge)]:
            tube(cx-width/2-overhang,r,z,r*radius,width+2*overhang,paint,0,20)
    if not s:tube(-.124,r,z,.064,.248,steel,0)
save('rafale_c')
if '--airframe-only' in sys.argv:sys.exit(0)

# SCALP shares Storm's animation pivots and folded silhouette.
import subprocess
# Preserve the original StoreRenderer bones. The livery has its own fin flash.
with gzip.open(root/'aircraft/storm_shadow.mesh') as f:
    def unpack(fmt):return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
    for _ in range(unpack('>i')[0]):
        name,parent=[f.read(unpack('>H')[0]).decode() for i in range(2)]
        x,y,z,mat,n=unpack('>3fii')
        parts[name]=[parent,(x,y,z),mat,list(np.frombuffer(f.read(n*36),'>f4').reshape(-1,9).copy())]
proj=root/'textures/bedrock/projectile'
font_path='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def stencil(draw,x,y,label,size):
    draw.text((x,y),label,font=ImageFont.truetype(font_path,size),anchor='lm',fill='#354759')
def flag(draw,x,y,w,h):
    for i,c in enumerate(['#204d90','#f7f8fa','#d34247']):
        draw.rectangle((x+w*i,y,x+w*(i+1)-1,y+h),c)
# Preserve the existing Storm UV detail. Set aside two mirrored strips in this atlas
# so the French artwork is on the skin itself and cannot flicker at distance.
im=Image.new('RGB',(512,512),'white')
base=Image.open(proj/'storm_shadow.png').convert('RGB').resize((256,256),Image.Resampling.NEAREST)
# Reduce the contrast of bright grey trim on fins, fairings and wing roots.
# Keep the intake, dark seals, nose ring and warning stencils unchanged.
pixels=np.array(base,dtype=np.int16)
gray=(np.ptp(pixels,axis=2)<24)&(pixels[:,:,0]>=85)
tone=pixels[:,:,0]
paint=np.minimum(tone,104)+np.maximum(tone-104,0)//3
pixels[gray]=paint[gray,None]+[0,8,13]
base=Image.fromarray(pixels.astype(np.uint8))
im.paste(base)
for bone in parts.values():
    for v in bone[3]:v[3:5]*=.5
vertices=parts['shell'][3]
for side in [-1,1]:
    # Sample a clean vertical slice of the existing body at the same model
    # height. Storm uses v=6-22.75*y, the lettering strip uses v=45-156*y.
    strip=Image.new('RGB',(504,88))
    d=ImageDraw.Draw(strip)
    for row in range(strip.height):
        y=(45-row-.5)/156
        rgb=base.getpixel((94,int(2*(6-22.75*y))))
        d.line((0,row,503,row),rgb)
        for u in [42,177,362,466]:
            d.point((u,row),tuple(c-13 for c in rgb))
            d.point((u+1,row),tuple(c+6 for c in rgb))
            if row%17==9:d.point((u+4,row),tuple(c-22 for c in rgb))
    flag(d,213,34,8,19)
    d.text((245,44),'SCALP EG',font=ImageFont.truetype(font_path,16),anchor='lm',fill='#e5edf1')
    d.rectangle((71,33,78,40),'#dfb758')
    d.rectangle((82,52,89,59),'#d0a64f')
    y0=278 if side<0 else 394
    im.paste(strip,(4,y0))
    for k in range(0,len(vertices),4):
        quad=vertices[k:k+4]
        if all(side*v[0]>.271 for v in quad):
            for v in quad:
                v[3]=(256-side*float(v[2])*166)/512
                v[4]=(y0+45-float(v[1])*156)/512
im.save(proj/'scalp_eg.png')
save('scalp_eg')

def store_skin(id,mica):
    im=Image.new('RGB',(512,512),'white')
    d=ImageDraw.Draw(im)
    d.rectangle((0,32,511,191),'#e1e6e9' if mica else '#c1cbd3')
    for u in [9,157,338,487]:
        d.line((u,32,u,191),'#798796',2)
        d.line((u+2,32,u+2,191),'#eff2f5')
        for y in range(39,191,16):d.rectangle((u+6,y,u+7,y+1),'#778490')
    # Circumferential bands printed on the cylinder, no second concentric skin.
    for u,width,col in [(220,3,'#58758b'),(433,6,'#a58264'),(443,2,'#536479')]:
        d.rectangle((u,32,u+width,191),fill=col)
    for i in range(7):
        d.rectangle((172+i*8,104,175+i*8,118),fill='#8995a0')
    for u in [111,274,476]:
        d.ellipse((u,70,u+9,79),outline='#8693a1',width=2)
    flag(d,29,79,10,18)
    stencil(d,67,87,'MICA IR' if mica else 'METEOR',18)
    d.rounded_rectangle((350,81,431,143),7,outline='#8494a2',width=2)
    for i in range(4):d.line((362,98+i*8,413-i*5,98+i*8),'#647786',3)
    d.rectangle((0,225,255,480),'#eef1f3')
    d.line([(6,472),(6,232),(244,232),(244,472)],'#8d9ba4',5)
    d.line((33,232,33,475),'#b2bcc3',3)
    for x in range(46,235,21):d.rectangle((x,246,x+4,250),'#7a8796')
    im.save(proj/(id+'.png'))

for id,mica in [('meteor',False),('mica_ir',True)]:
    store_skin(id,mica)
    part('body')
    length=1.54 if mica else 1.83
    paint=0xe0e4e6 if mica else 0xc3cdd5
    tip=[(0,.026),(.019,.053),(.053,.074),(.105,.081),(.15,.081)] if mica else [(0,.011),(.087,.045),(.219,.081),(.34,.101),(.46,.105)]
    loft(0,[(-length+t,0,r,r) for t,r in tip],0x202e3b if mica else 0xb9c0c6)
    z=-length+tip[-1][0]
    if mica:
        tube(0,0,-length-.002,.022,.004,0x537283)
        loft(0,[(z,0,.082,.082),(z+.044,0,.09,.09),(z+.131,0,.105,.105)],steel)
        z+=.131
    for end,color in [(z+.028,steel),(z+.067,paint),(z+.091,0xd3ad4e),(z+.101,dark)]:
        bridge(ring(0,0,z,.105,.105),ring(0,0,end,.105,.105),color);z=end
    # Map the markings directly to both sides, with no floating decal planes.
    end=length-.14
    for i in range(20):
        def row(j,t):
            angle=tau*(j+(10 if forward else 0))/20
            return [.105*cos(angle),.105*sin(angle),t]
        u=i if i<5 else i-10 if i<15 else i-20
        forward=5<=i<15
        a,b=(z,end) if forward else (end,z)
        top,bottom=(u,u+1) if forward else (u+1,u)
        v=lambda j:(112+(1 if forward else -1)*j*15.8)/512
        face([row(top,b),row(top,a),row(bottom,a),row(bottom,b)],white,(.999,v(top),.001,v(bottom)))

    # Tapered rear housing, bright metal rim and inset dark exhaust.
    bridge(ring(0,0,end,.105,.105),ring(0,0,length-.03,.091,.091),paint)
    bridge(ring(0,0,length-.03,.091,.091),ring(0,0,length,.09,.09),steel)
    bridge(ring(0,0,length,.09,.09),ring(0,0,length,.074,.074),0xaeb8be)
    bridge(ring(0,0,length,.074,.074),ring(0,0,length-.07,.059,.059),dark)
    cap(ring(0,0,length-.07,.059,.059),black)
    for i in range(4):
        a=i*pi/2+pi/4
        x=A([cos(a),sin(a),0]);y=A([-sin(a),cos(a),0])
        def fin(outline,thick,c,uv=None):
            plate([x*t-y*thick/2+[0,0,f] for t,f in outline],y*thick,c,uv)
        fin([(.097,length-.51),(.297 if mica else .335,length-.26),(.282 if mica else .318,length-.089),(.096,length-.107)],.019,paint,(.002,.443,.493,.935))
        fin([(.105,length-.45),(.122,length-.392),(.122,length-.15),(.105,length-.114)],.032,steel)
        if mica:
            fin([(.104,-.95),(.178,-.411),(.178,.65),(.104,.893)],.014,paint,(.002,.443,.493,.935))
        else:
            fin([(.104,.367),(.172,.556),(.158,.836),(.104,.916)],.018,paint)
    if not mica:
        for x in [-.101,.101]:
            duct=[ring(x,y,z,w,h,8) for z,y,w,h in [(-.61,-.08,.063,.071),(-.39,-.08,.087,.089),(.85,-.075,.068,.071),(1.29,-.044,.03,.033)]]
            for a,b in zip(duct,duct[1:]):bridge(a,b,paint)
            cap(duct[-1],paint)
            front=ring(x,-.08,-.668,.072,.077,8)
            for p in front:p[2]+=(p[1]+.08)*.47
            bridge(front,ring(x,-.08,-.61,.063,.071,8),paint)
            mouth=[(p-[x,-.08,0])*[.8,.8,1]+[x,-.08,0] for p in front]
            throat=ring(x,-.08,-.596,.052,.054,8)
            bridge(front,mouth,steel);bridge(mouth,throat,dark)
            cap(throat,black)
    save(id)

# Project the actual mesh for inventory and tablet sprites.
def sprite(id,vehicle):
    quads=[]
    with gzip.open(root/'aircraft'/(id+'.mesh')) as f:
        def read(fmt):return struct.unpack(fmt,f.read(struct.calcsize(fmt)))
        for _ in range(read('>i')[0]):
            name,parent=[f.read(read('>H')[0]).decode() for i in range(2)]
            x,y,z,mat,n=read('>3fii')
            points=np.frombuffer(f.read(n*36),'>f4').reshape((-1,4,9))
            if name.startswith(('move_fb_scar','move_gear','move_fb_wheel','move_fb_door')):continue
            for q in points:
                pts=q[:,:3]
                if vehicle:pts=pts@A([[.32,-.82,-.5], [0,-.55,.83],[.95,.275,.17]])
                else:pts=pts@A([[0,.37,-.93],[0,-.93,-.37],[1,0,0]])
                c=int(q[0,8]);c=0x508dac if mat==1 else 0x6c7479 if id=='scalp_eg' else c
                shade=.76+.24*abs(q[0,6])
                quads.append((pts[:,2].mean(),pts[:,:2],tuple(int((c>>i&255)*shade) for i in [16,8,0])))
    pts=np.vstack([q[1] for q in quads])
    for overlay in ([False] if vehicle else [False,True]):
        img=Image.new('RGBA',(300,64) if overlay else (64,64))
        ctx=ImageDraw.Draw(img)
        scale=min(A([156,54] if overlay else [61,61])/np.ptp(pts,axis=0))
        for _,q,c in sorted(quads,key=lambda t:t[0]):
            q=(q-(pts.min(0)+pts.max(0))/2)*scale
            if not vehicle and not overlay:q=q@A([[.93,-.37],[.37,.93]])
            ctx.polygon(list(map(tuple,q+([107,32] if overlay else [32,32]))),fill=c)
        img.save(root/'textures'/('overlay' if overlay else 'item')/(id+'.png'))
    (root/'models/item'/(id+'.json')).write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'flightblocks:item/'+id}},indent=2)+'\n')
for id in ['rafale_c','scalp_eg','meteor','mica_ir']:sprite(id,id=='rafale_c')

# Procedural engine mix. Integral frequencies keep the looping turbine phase continuous.
if '--models-only' in sys.argv:sys.exit(0)
for event,duration in [('engine',4),('start',3),('flyby',3)]:
    rate=44100
    t=np.arange(rate*duration)/rate
    u=t/duration
    phase=t if event=='engine' else t*(.14+.5*u) if event=='start' else t*(1.21-.25*u)
    noise=np.random.default_rng(88).normal(0,1,len(t))
    air=np.convolve(noise,np.ones(19)/19,'same')
    mix=.62*air+.06*noise+.104*np.sin(tau*86*phase)+.055*np.sin(tau*172*phase)+.036*np.sin(tau*486*phase)+.028*np.sin(tau*976*phase)
    if event=='start':mix*=np.minimum(1,u*2)*np.minimum(1,(1-u)*7)
    if event=='flyby':mix*=np.sin(pi*u)**4
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),'-ac','1','-i','-','-c:a','libvorbis','-q:a','5',root/'sounds'/('rafale_c_'+event+'.ogg')],input=mix.astype('<f4').tobytes(),check=True)
