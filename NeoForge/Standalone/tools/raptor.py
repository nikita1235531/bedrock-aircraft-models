"""Run from Standalone with python -B tools/raptor.py. Includes the wheel wells."""
from math import sin,cos,pi,tau
from gear_doors import covers
from airframe import A,parts,part,face,bridge,cap,plate,box,ring,tube,beam,save,wheel,smooth_shell

paint=0xffffff
trim=0x9ca5af
edge=0x626e80
dark=0x27303d
black=0x11151e
steel=0x75818b
def uv(x,y,z):
    return ((16+70*abs(x))/1024,(490+48*z)/1024)
def door_uv(x,y,z):
    # Avoid mirroring the upper fuselage warning triangle onto the belly.
    return ((16+70*abs(x))/1024,(490+36*(z+2.35))/1024)
def fin(x,y,z):
    # Keep identification on the two outside faces only.
    if abs(x)<1.91+.48*(y-2.7):return ((540+75*(z-3))/1024,(590-48*(y-2.7))/1024)
    return ((550+85*((z-3) if x<0 else (7.9-z)))/1024,(626-89*y)/1024)
def glass(x,y,z):
    return ((780+x*310)/1024,(726+(z+7)*61)/1024)

# A continuous section down the spine, with a folded chine on either side.
# z, half width, chine height, crown, keel, half width of the belly.
sections=[
    (-9.46,.014,2.31,2.326,2.296,.006),(-9.03,.256,2.34,2.517,2.13,.098),
    (-8.38,.486,2.39,2.746,2.012,.21),(-7.85,.61,2.43,2.89,1.97,.25),
    (-7.29,.708,2.49,3.012,1.895,.32),(-6.86,.771,2.52,3.106,1.823,.368),
    (-6.35,.846,2.56,3.18,1.823,.384),(-5.4,.946,2.61,3.211,1.823,.45),
    (-4.65,1.014,2.65,3.232,1.823,.475),(-4.05,1.058,2.69,3.264,1.812,.55),
    (-3.46,1.15,2.71,3.422,1.765,.603),(-2.87,1.43,2.75,3.543,1.714,.80),
    (-2.35,1.84,2.77,3.59,1.68,1.37),(-1.1,2.14,2.78,3.533,1.68,1.37),
    (.3,2.20,2.76,3.424,1.68,1.37),(2.05,2.205,2.74,3.287,1.68,1.37),
    (2.14,2.202,2.74,3.28,1.755,1.37),(3.64,2.155,2.69,3.142,1.755,1.37),
    (4.76,2.1,2.63,3.008,1.755,1.37),(5.52,1.99,2.59,2.935,1.80,1.37),
    (6.31,1.70,2.55,2.846,1.89,1.37)]

# Half sections from the centre channel across one engine to the intake skin.
# The shared last vertex is also the inboard edge of the main gear surrounds.
stations=(0,.105,.245,.44,.68,.90,1.10,1.275,1.37)
underside={
    2.05: (1.68,)*9,
    2.14: (1.70,1.70,1.69,1.68,1.672,1.672,1.68,1.71,1.755),
    3.64: (2.05,2.01,1.85,1.64,1.515,1.48,1.52,1.646,1.755),
    4.76: (2.22,2.17,1.96,1.71,1.565,1.53,1.58,1.675,1.755),
    5.52: (2.25,2.18,1.935,1.779,1.69,1.67,1.70,1.765,1.80),
    6.31: (2.14,2.04,1.90,1.89,1.89,1.89,1.89,1.89,1.89)
}
def keel(z):
    half=[(x,y,z) for x,y in zip(stations,underside[z],strict=True)]
    return [(-x,y,z) for x,y,z in half[:0:-1]]+half

def fairings(front,rear):
    # Shade the recessed inner facets more deeply than the engine crowns.
    colors=(0x90979f,0xaab1bb,0xc3c9ce,0xdbe0e5,0xf6f7fa,0xeaedf0,0xdfe3e6,0xcbd1d7)
    a,b=keel(front),keel(rear)
    for i,shade in enumerate(colors[::-1]+colors):
        face([a[i],a[i+1],b[i+1],b[i]],shade,uv)

def chin(row):
    x,y,z=row[8]
    depth={-4.65:0,-4.05:.067,-3.46:.132,-2.87:.091,-2.35:0}[z]
    return [(x*t,y-depth*f,z) for t,f in
            [(-1,0),(-.46,.24),(-.14,.89),(0,1),(.14,.89),(.46,.24),(1,0)]]

def section(z,w,y,h,b,k):
    # Reduce the crown behind the cockpit, retain the belly opening.
    if z< -2.35:
        w=max(k+.01,w*(.88 if z<=-4.05 else .94))
    elif z<4.8:
        w*=.93
        h-=.145 if z<2.1 else .08
    side=[(0,h),(.24*w,h-.045*(h-y)),(.46*w,h-.18*(h-y)),(.66*w,h-.425*(h-y)),
          (.83*w,h-.745*(h-y)),(w,y),(.95*w,y-.16*(y-b)),((w+k)/2,b+.26*(y-b)),(k,b)]
    # Narrow the cheeks behind the nose so the belly cannot project into
    # either opening. The upper canopy stations keep their original width.
    if z in (-4.65,-4.05,-3.46,-2.87):
        cheek={-4.65:.845,-4.05:.824,-3.46:.805,-2.87:.93}[z]
        side[4:8]=[(min(u,cheek*f),v) for (u,v),f in
                   zip(side[4:8],(.96,1,.985,.94))]
    if z>=-2.35:
        # Keep the inner return inside the duct, clear of the lower fairing.
        side[-2]=(1.38,2.12)
    return [A([x,a,z]) for x,a in side]+[A([-x,a,z]) for x,a in side[:0:-1]]
part('airframe')
rows=[section(*q)[::-1] for q in sections]
for i,(a,b) in enumerate(zip(rows,rows[1:])):
    for j in range(len(a)):
        k=(j+1)%len(a)
        if j==7 and -4.65<=a[0][2]<-2.35:
            bridge(chin(a),chin(b),0xe2e4e6,uv,False)
            continue
        if j==7 and a[0][2]>=-2.35:
            # Leave the three moving door pairs free. Continue with a single
            # contoured surface behind them instead of overlapping the floor.
            if a[0][2]>=2.05:
                fairings(a[0][2],b[0][2])
            continue
        v=[a[j],a[k],b[k],b[j]]
        if i<3:face(v,0x939ca5)
        else:face(v,0xe2e4e6 if 4<=j<=10 else paint,uv)
cap(rows[0][::-1],trim)
# Close the tail along the same scalloped contour, including the centre valley.
tail=rows[-1][:7]+keel(rows[-1][0][2])+rows[-1][9:]
centre=(0,2.55,6.31)
for a,b in zip(tail,tail[1:]+tail[:1]):
    face([centre,a,b],edge)
parts['airframe'][3]=smooth_shell(parts['airframe'][3])
# Cockpit tub and the gold single-piece hood, with a raised sill.
part('pilot_seat')
box(0,3.21,-5.27,.83,.09,2.14,black)
box(0,3.46,-4.786,.50,.53,.18,dark)
box(0,3.735,-4.766,.357,.218,.204,black)
box(0,3.283,-5.21,.536,.119,.69,0x495348)
box(0,3.346,-5.81,.713,.228,.255,black)
for s in [-1,1]:
    box(s*.174,3.497,-4.888,.065,.415,.04,0x9c975f)
    box(s*.34,3.294,-5.21,.122,.16,.835,dark)
    beam((s*.139,3.44,-5.802),(s*.139,3.64,-5.879),.014,steel)
    for i in range(6):box(s*.34,3.388,-5.5+.081*i,.047,.021,.032,0xf6b356 if i==3 else trim)
part('move_fb_dials',mat=2)
for i in range(5):box((i-2)*.131,3.361,-5.676,.12,.136,.015,paint,i)
part('move_fb_ready')
box(0,3.57,-5.842,.081,.006,.008,0x4afcb8)
arcs=[]
for z,y,w,h in [(-6.91,3.063,.073,.043),(-6.58,3.098,.32,.222),(-6.15,3.125,.48,.474),
                 (-5.69,3.13,.56,.699),(-5.21,3.143,.587,.821),(-4.75,3.165,.567,.834),
                 (-4.32,3.196,.51,.73),(-3.951,3.239,.435,.521),(-3.59,3.31,.298,.26),(-3.39,3.414,.108,.056)]:
    arcs.append([A([w*cos(pi*i/20),y+h*sin(pi*i/20),z]) for i in range(21)])
hinge=(0,3.42,-3.39)
part('move_fb_canopy',hinge)
for a,b in zip(arcs,arcs[1:]):
    for i in (0,-1):
        beam(a[i],b[i],.046,trim)
        beam(a[i]+[0,.045,0],b[i]+[0,.045,0],.017,black)
        face([a[i],b[i],b[i]*[.68,1,1]-[0,.132,0],a[i]*[.68,1,1]-[0,.132,0]],steel)
for a in [arcs[0],arcs[-1]]:
    cap(a,edge)
    for v,w in zip(a,a[1:]):beam(v,w,.019,dark)
part('glass',hinge,'move_fb_canopy',1)
for a,b in zip(arcs,arcs[1:]):bridge(a,b,paint,glass,False)
parts['glass'][3]=smooth_shell(parts['glass'][3])
# Separate wells and door pivots. Slot order matches RaptorBay.center.
part('weapons_well')
box(0,2.38,-.15,2.74,.048,4.4,dark)
for z in [-2.345,2.045]:box(0,2.035,z,2.738,.69,.019,steel)
for x in [-1.359,-.455,.455,1.359]:
    box(x,2.065,-.15,.019,.65,4.36,edge)
for slot,cx in enumerate([0,-.91,.91]):
    for s,side in [(-1,'l'),(1,'r')]:
        part('weapons_well')
        x=cx+s*.22
        box(x,2.307,-.15,.093,.106,3.12,steel)
        for z in [-.81,.32]:box(x,2.193,z,.112,.128,.16,trim)
        part('move_bay_'+str(slot)+'_'+side,(cx+s*.449,1.68,-.15))
        x=cx+s*.226
        # Fold the lower skin toward the joint. The inner face remains
        # level for the stiffeners, with clearance along the hinge axis.
        a,b=cx+s*.005,cx+s*.444
        z0,z1=-2.33,2.03
        profile=[(a,1.644),(cx+s*.26,1.653),(b,1.68),(b,1.718),(a,1.718)]
        front=[(u,v,z0) for u,v in profile[::s]]
        rear=[(u,v,z1) for u,v in profile[::s]]
        bridge(front,rear,0xd4d8dc,door_uv)
        cap(front[::-1],edge)
        cap(rear,edge)
        box(x,1.731,-.15,.366,.026,4.21,edge)
        for z in [-1.96,-1.02,-.08,.86,1.64]:box(x,1.752,z,.333,.016,.051,trim)

def foil(s,profile,y,thick,c=paint,texture=uv):
    v=[(s*x,y,z) for x,z in profile]
    plate(v,(0,-thick,0),c,texture)
for s,side in [(-1,'l'),(1,'r')]:
    # Faceted intake lip with its own deep shadow, then two rising engine shoulders.
    part('duct_'+side)
    def inlet(scale,dz):
        pts=[(.87,2.896),(1.24,2.886),(2.044,2.729),(1.913,2.33),(1.65,1.836),(1.12,1.82),(.947,1.842),(.843,2.382)]
        row=[A([s*(1.45+scale*(x-1.45)),2.35+scale*(y-2.35),-3.605-.825*(y-2.35)+.14*(x-1.4)+dz]) for x,y in pts]
        return row if s<0 else row[::-1]
    lip=inlet(1,0);throat=inlet(.884,.05);inner=inlet(.68,.42)
    bridge(throat,lip,trim)
    part('intake_shadow_'+side)
    bridge(inner,throat,0x28313c)
    cap(inner[::-1],black)
    part('duct_'+side)
    # Keep a flat land only at each wheel opening. The outside cheek
    # rounds over into the shoulder and runs out into the nozzle bevel.
    def bevel(row,offset):
        # Split the existing edge at the lip so the extra shoulder facet
        # starts flush. Preserve the opposite winding on the right intake.
        a,b=row[3:5][::-s]
        corner=.32*a+.68*b+A([s*offset,-offset,0])
        return row[:4]+[corner]+row[4:]
    last=bevel(lip,0)
    for z,w,h,b in [(-2.61,2.36,3.092,1.704),(-2.35,2.41,3.115,1.68),
                    (-1.51,2.56,3.194,1.68),(.16,2.72,3.224,1.68),
                    (2.05,2.70,3.235,1.68),(2.14,2.695,3.235,1.755),
                    (4.76,2.45,3.20,1.755),(5.52,2.265,3.14,1.80),(6.31,1.834,3.042,1.89)]:
        w-=.26*min(1,(6.31-z)/1.8)
        h-=.115*min(1,(6.31-z)/1.8)
        if z in underside:
            b=underside[z][-1]
        outer=min(1.875,w*.87)
        pts=[(.735,h-.092),(1.166,h),(w,2.682),(w*.905,2.241),
             (outer,b if z>=2.14 else b+.115),(1.37,b),(1.38,1.98),(1.38,2.442)]
        if z==-2.61:
            pts[5:]=[(1.067,b),(.85,1.88),(.814,2.42)]
        row=[A([x*s,y,z]) for x,y in pts]
        if s>0:row.reverse()
        row=bevel(row,.073 if z<2.14 else .035)
        bridge(last,row,paint,uv)
        last=row
    cap(last,edge)
    # Blended faceted engine covers sweep down to rectangular outlets.
    cowl=[]
    for z,h,w in [(-.6,3.218,1.32),(.62,3.405,1.48),(2.4,3.408,1.4),(4.42,3.355,1.29),(5.85,3.208,1.065),(6.44,3.063,.92)]:
        w*=.9 if z<5 else 1
        h-=.124 if z<5 else 0
        cowl.append([(s*(1.01+t*w),2.68+(h-2.68)*f,z) for t,f in [(-.93,.36),(-.56,.84),(-.198,1),(.26,.961),(.61,.714),(1,0)]])
    for a,b in zip(cowl,cowl[1:]):
        bridge(a if s<0 else b,b if s<0 else a,paint,uv,False)
    cap(cowl[-1],edge)
    # Clipped diamond wings. Each movable panel shares the same projected livery.
    wing='move_fb_flex_'+side
    def lead(x):return .96*x-4
    for i,(l,r,name) in enumerate([(1.836,3.9,wing),(3.9,5.55,'move_fb_midwing_'+side),(5.55,6.85,'move_fb_break_'+side)]):
        part(name,(s*l,2.645,1.84),wing if i else '')
        rear=3.494
        foil(s,[(l,lead(l)+.228),(r,lead(r)+.228),(r,rear),(l,rear)],2.715,.146)
        foil(s,[(l,lead(l)),(r,lead(r)),(r,lead(r)+.228),(l,lead(l)+.228)],2.715,.146,trim,None)
        for stage in [1,2]:
            part('move_fb_scar%d_%d_%s'%(i,stage,side),parent=wing)
            for k in range(stage*3):
                x=(l+r)/2+.159*cos(k*4.2)
                box(s*x,2.72,(lead(x)+rear)*.5+.174*sin(k*4.2),.098,.011,.11+.025*k,black if k%2 else 0x41444a)
    part('move_fb_tip_'+side,parent=wing)
    foil(s,[(6.85,lead(6.85)),(6.93,lead(6.85)+.132),(6.93,3.479),(6.85,3.494)],2.711,.134,trim,None)
    box(s*6.936,2.65,3.138,.025,.048,.155,0xee4343 if s<0 else 0x50ffaa)
    part('move_fb_breakcap_'+side,parent=wing)
    box(s*5.55,2.644,2.419,.04,.143,2.17,dark)
    for key,l,r,end in [('flap',2.309,3.89,4.73),('ail',3.905,5.55,4.392),('ailbreak',5.55,6.85,3.544)]:
        part('move_fb_'+key+'_'+side,(s*l,2.637,3.524),'move_fb_ail_'+side if key=='ailbreak' else wing)
        start=4.75 if key=='flap' else 4.603 if key=='ail' else 4.392
        foil(s,[(l,3.513),(r,3.513),(r,end),(l,start)],2.703,.121)
        foil(s,[(l,start-.099),(r,end-.03),(r,end),(l,start)],2.709,.013,trim,None)
    part('move_fb_tail_'+side,(s*2.08,2.472,6.21))
    tail=[(1.727,4.755),(2.402,4.755),(4.223,6.561),(4.224,7.99),(3.45,8.925),(1.849,7.911)]
    foil(s,tail,2.542,.137,trim,None)
    foil(s,[(2.954+(x-2.954)*.892,6.86+(z-6.86)*.899) for x,z in tail],2.549,.15)
    # Both fins lean out. The rudder is a separate trailing panel.
    key='pilot_fin_'+side
    def blade(points,c,depth):
        plate([(s*(1.91+.48*(y-2.7)+depth),y,z) for z,y in points],(-2*s*depth,0,0),c,fin if c==paint else None)
    part(key)
    blade([(3.125,2.68),(5.921,5.833),(7.22,5.833),(6.238,2.68)],trim,.076)
    blade([(3.431,2.79),(5.999,5.66),(7.031,5.66),(6.159,2.79)],paint,.084)
    part('move_fb_rudder_'+side,(s*2.38,3.64,6.531),key)
    blade([(6.258,2.71),(7.227,5.797),(7.716,5.745),(7.162,2.721)],paint,.055)
    # Matched continuous outer petals, chamfered lip and a darker return sleeve.
    x=s*.899
    y=2.492
    part('move_fb_jet_'+side,(x,y,7.77))
    def outlet(z,w,h,ch,sweep=0):
        points=[(w,h-ch),(w-ch,h),(0,h),(-w+ch,h),(-w,h-ch),
                (-w,ch-h),(ch-w,-h),(0,-h),(w-ch,-h),(w,ch-h)]
        return [A([x+u,y+v,z-sweep*abs(u)/w]) for u,v in points]
    shell=[
        (6.191,.894,.611,.195,0,edge),
        (6.493,.887,.59,.185,.049,0x596573),
        (6.542,.876,.569,.173,.047,0x333e49),
        (6.562,.867,.564,.154,.047,0x171f29),
        (6.641,.863,.552,.148,.055,0x46505c),
        (7.468,.811,.407,.084,.144,0x515967),
        (7.498,.808,.399,.082,.149,0x313a46),
        (7.735,.791,.358,.068,.174,0x48515d),
        (7.770,.783,.349,.067,.176,0x88909b),
        (7.770,.703,.284,.056,.176,0x5e6671),
        (7.729,.691,.274,.051,.172,0x303743),
        (7.527,.704,.303,.063,.133,0x202530),
        (6.832,.745,.435,.101,0,0x171c26),
        (6.661,.743,.445,.113,0,0x0e1219)]
    last=None
    for z,w,h,ch,sweep,color in shell:
        row=outlet(z,w,h,ch,sweep)
        if last is not None:bridge(last,row,color)
        last=row
    cap(last,0x0b0e16)
    # Thin pressed joints on the two plates. Both ends land on the skin.
    for t in [-1,1]:
        for u in [-.58,-.292,0,.292,.58]:
            beam((x+u*.863,y+t*.551,6.642-.055*abs(u)),
                 (x+u*.811,y+t*.406,7.468-.144*abs(u)),.007,0x333b47)
    part('rim_'+side,parent='move_fb_jet_'+side,mat=3)
    for i in range(24):
        a,b=tau*i/24,tau*(i+1)/24
        face([(x+r*cos(t),y+.69*r*sin(t),6.704) for r,t in
              [(.166,a+.106),(.602,a),(.594,b-.053),(.166,b+.045)]],0x38414c)
    for r,col in [(.638,steel),(.589,edge),(.199,steel)]:
        bridge(ring(x,y,6.718,r,.69*r,36),ring(x,y,6.718,r-.021,.69*(r-.021),36),col)
    tube(x,y,6.673,.145,.102,dark)
    tube(x,y,6.776,.09,.019,black)
# Independent folding gear with exposed braces and recessed wheel hubs.
for s in [0,-1,1]:
    x=1.81*s;z=2.54 if s else -4.72;r=.357 if s else .257
    h=1.85 if s else 1.94
    key='move_gear_'+str(s)
    part(key,(s*1.581,h,z))
    beam((s*1.581,h,z),(x,r,z),.076,trim)
    beam((s*1.581,h,z+.615),(x,r+.464,z),.045,steel)
    beam((x,r,z),(x-s*.083,r+.524,z),.091,steel)
    for i in range(4):tube(x-s*.229*(.45+i*.087)/(h-r),r+.45+i*.087,z,.092,.032,dark,1)
    for t in [-1,1]:
        center=s*1.732
        hinge_y=2.153 if s and s==t else h
        part('move_fb_door_%s_%s'%(s,t),(center+t*.325,hinge_y,z+.422))
        box(center+t*.16,hinge_y,z+.422,.32,.033,1.34,edge)
    part('move_fb_wheel_'+str(s),(x,r,z),key,3)
    wheel(x,r,z,.221 if s else .167,steel)
save('f22')
covers('f22')
