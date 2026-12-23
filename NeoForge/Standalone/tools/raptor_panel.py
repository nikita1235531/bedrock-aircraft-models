"""F-22 front office. Coordinates in airframe space, +Z towards the pilot."""
from math import sin, cos, pi
from airframe import A, part, face, bridge, plate, tube, beam
from cabin_trim import (pad, rectangular_frame, key_size, BEZEL, CHARCOAL, SLATE,
                        EDGE, KEY, INK, RED, AMBER)
from legacy_cabin import floor


def trim():
    part('fine_avionics', mat=3)


def front(x,y,depth=0.):
    return A((x,y,-5.748-.26*(y-3.36)+depth))


def block(x,y,z,w,h,d,c):
    """Raised keys and housings, parallel to the sloping panel face."""
    a=A([front(x+i*w/2,y+j*h/2,z) for i,j in [(1,1),(-1,1),(-1,-1),(1,-1)]])
    b=a+(0,0,d)
    bridge(a,b,CHARCOAL)
    face(b,c)


def screen(x,y,w,h,uv,n):
    # Continuous bevel with a recessed display and individual perimeter keys.
    def rim(inset,z):
        return A([front(x+i*(w/2-inset),y+j*(h/2-inset),z)
                  for i,j in [(1,1),(-1,1),(-1,-1),(1,-1)]])
    trim()
    edge=min(w,h)*.132
    ring=rectangular_frame(rim,edge,.013,.003,BEZEL)
    for side in (-1,1):
        for sign in (-1,1):
            u=x+sign*(w-edge)/2
            v=y+side*(h-edge)/2
            block(u,v,.013,.30*edge,.30*edge,.001,EDGE)
        for i in range(n):
            t=(i+.5)/n-.5
            # Short rectangular keys follow the orientation of their rail.
            length,thickness=key_size(w,h,edge,n)
            block(x+t*(w-2*edge),y+side*(h-edge)/2,.013,length,thickness,.003,KEY)
            block(x+side*(w-edge)/2,y+t*(h-2*edge),.013,thickness,length,.003,KEY)
    part('move_fb_dials',mat=2)
    u,v,r,b=uv
    face(ring,0xffffff,(r/512,v/512,u/512,b/512))


def dashboard():
    trim()
    # Broad shoulders taper to the keypad. An independent drop panel leaves
    # both pedal wells open. The rear surface ends inside the cockpit liner.
    outline=[(.298,3.305),(.303,3.39),(.212,3.514),(.195,3.520),
             (-.195,3.520),(-.212,3.514),(-.303,3.39),(-.298,3.305)]
    # Split the upper shroud into a centre pod and two sloping wings.
    plate([front(x,y,-.009) for x,y in outline],(0,0,-.107),CHARCOAL)
    for side in (-1,1):
        wing=[(.099,3.307),(.263,3.307),(.298,3.332),(.298,3.389),
              (.208,3.511),(.098,3.515)]
        plate([front(side*x,y) for x,y in wing],(0,0,-.009),SLATE)
    centre=[(-.096,3.306),(.096,3.306),(.096,3.503),(.080,3.519),
            (-.080,3.519),(-.096,3.503)]
    plate([front(x,y) for x,y in centre],(0,0,-.009),0x363e45)
    plate([front(x,y) for x,y in [(.069,3.215),(.085,3.241),(.088,3.305),(-.088,3.305),(-.085,3.241),(-.069,3.215)]],
          (0,0,-.115),SLATE)
    for side in (-1,1):
        # Follow the same straight runs as the shroud, from brow to side.
        for a,b in zip(reversed(outline[1:4]),reversed(outline[:3])):
            start=front(side*a[0],a[1],-.009)
            end=front(side*b[0],b[1],-.009)
            plate([start,end,end+[0,0,.030],start+[0,0,.030]],
                  (side*.007,.002,0),CHARCOAL)
        block(side*.070,3.266,0,.009,.054,.005,EDGE)
        # Recessed footwell liners hide the lighter sill beneath both MFDs.
        # The liners sit behind the lower centre display.
        x=side*.19
        block(x,3.257,-.049,.242,.096,.018,0x1d2227)
        block(x,3.277,-.031,.154,.038,.003,SLATE)
        for row in range(3):
            block(x,3.267+row*.010,-.028,.138,.006,.001,0x0d1115)
    # Live map, power, fuel, flight data, attitude, gear and heading.
    screen(0,3.379,.184,.146,(1,1,127,127),6)
    screen(-.180,3.379,.164,.126,(129,1,255,127),5)
    screen(.180,3.379,.164,.126,(257,1,383,127),5)
    screen(-.139,3.479,.091,.070,(385,129,511,255),4)
    screen(.139,3.479,.091,.070,(77,158,179,231),4)
    screen(0,3.260,.117,.084,(385,1,511,127),5)
    trim()
    block(0,3.486,0,.174,.064,.008,CHARCOAL)
    for s in (-1,1):
        for j in range(4):
            block(s*.282,3.328+j*.018,0,.014,.006,.003,KEY if j==2 else EDGE)
    for i in range(10):
        block((i-4.5)*.016,3.510,.008,.011,.006,.004,KEY)
    for row in range(4):
        for col in range(4):
            block(-.069+.018*col,3.498-.0115*row,.008,.013,.008,.004,KEY)
    for row in range(3):
        block(.038,3.463+.008*row,.008,.072,.003,.002,EDGE)
    part('move_fb_dials',mat=2)
    face([front(x,y,.010) for x,y in [(.075,3.501),(.001,3.501),(.001,3.482),(.075,3.482)]],
         0xffffff,(167/512,130/512,90/512,156/512))
    trim()
    # Straight HUD uprights with a single bevel at the top.
    curve=[(-.094,3.519),(-.094,3.648),(-.068,3.675)]
    curve.extend([(-x,y) for x,y in reversed(curve[:])])
    rim=[(x,y,-5.827-(y-3.52)*.28) for x,y in curve]
    for a,b in zip(rim,rim[1:]):
        beam(a,b,.006,CHARCOAL)
    for s in (-1,1):
        pad(s*.094,3.524,-5.827,.028,.008,.052,CHARCOAL)


def joint(x,y,z,r):
    # A moving rounded knuckle rests tangent to the fixed base even at full throw.
    for i in range(-4,4):
        def row(j):
            a=pi*j/8
            return [(x+r*cos(a)*sin(t*pi/4),y+r*sin(a),z+r*cos(a)*cos(t*pi/4)) for t in range(8)]
        bridge(row(i),row(i+1),CHARCOAL)


def controls(side):
    x=side*.393
    trim()
    # Angled transition between the forward bulkhead and each switch deck.
    cheek=[(side*u,v,-5.629) for u,v in ((.285,3.236),(.476,3.236),(.476,3.355),(.285,3.405))]
    plate(cheek,(0,0,-.099),0x20262b)
    # A chamfered switch pod fills the inboard corner of each side console.
    pad(x,3.388,-5.583,.127,.046,.089,SLATE)
    for i in (-1,0,1):
        xx=x+.035*i
        tube(xx,3.388,-5.538,.012,.007,CHARCOAL,2,8)
        tube(xx,3.388,-5.531,.008,.006,RED if side<0 and i==0 else KEY,2,8)
    if side==-1:
        for xx in (x-.028,x+.028):
            beam((xx,3.411,-5.597),(xx,3.442,-5.597),.004,AMBER)
        beam((x-.028,3.442,-5.597),(x+.028,3.442,-5.597),.005,AMBER)
    else:
        for xx in (x-.025,x+.025):
            tube(xx,3.411,-5.588,.013,.012,CHARCOAL,1,8)
            tube(xx,3.423,-5.588,.008,.002,INK,1,8)
    pad(x,3.301,-5.163,.169,.114,.932,0x20262b)
    pad(x,3.361,-5.163,.154,.006,.914,EDGE)
    for z,d in [(-5.502,.076),(-5.312,.286),(-5.067,.181),(-4.846,.238)]:
        pad(x,3.368,z,.148,.008,d,SLATE)
    # Repeated positions mark the same switch type on both consoles.
    # Keep the lever travel area free between the first and second banks.
    for z,rows in ((-5.502,2),(-5.067,3),(-4.846,4)):
        pitch=.028 if rows==2 else .050
        first=z-(rows-1)*pitch/2
        for col in range(4):
            xx=x+(col-1.5)*.033
            if rows>2:
                pad(xx,3.373,first-.022,.020,.002,.003,KEY)
            for row in range(rows):
                zz=first+row*pitch
                if rows==3 and col in (0,3):
                    tube(xx,3.372,zz,.012,.013,CHARCOAL,1,8)
                    pad(xx,3.386,zz-.004,.003,.002,.010,INK)
                else:
                    pad(xx,3.376,zz,.022,.008,.022,CHARCOAL)
                    pad(xx,3.383,zz,.014,.006,.009,KEY if row==0 else EDGE)
        if rows>2:
            pad(x,3.373,z+rows*pitch/2,.122,.002,.004,CHARCOAL)
    if side==1:
        for i in range(4):
            tube(x,3.372+.008*i,-5.312,.061-.009*i,.008,CHARCOAL if i%2 else SLATE,1,8)
        part('move_fb_stick_raptor_controls',(x,3.424,-5.312),mat=3)
        joint(x,3.424,-5.312,.020)
        beam((x,3.424,-5.312),(x,3.515,-5.294),.020,CHARCOAL)
        pad(x,3.516,-5.299,.065,.057,.058,SLATE)
        for i,(dx,dy) in enumerate([(-.017,0),(.002,.014),(.017,-.008)]):
            tube(x+dx,3.516+dy,-5.270,.008,.006,(RED,INK,EDGE)[i],2,8)
    else:
        for q in (-1,1):
            pad(x+q*.029,3.376,-5.31,.048,.008,.227,CHARCOAL)
            pad(x+q*.029,3.382,-5.31,.015,.004,.208,EDGE)
        part('move_fb_power_raptor_controls',(x,3.396,-5.297),mat=3)
        for q in (-1,1):
            xx=x+q*.029
            beam((xx,3.396,-5.297),(xx,3.462,-5.297),.012,CHARCOAL)
            tube(xx-.027,3.465,-5.297,.033,.054,SLATE,0,8)
            pad(xx,3.496,-5.297,.034,.006,.013,INK)
        tube(x+.056,3.465,-5.297,.014,.006,RED,0,8)


def build():
    # Override the old combined HUD, seat, and console bone as a unit.
    part('pilot_seat')
    dashboard()
    for side in (-1,1):
        controls(side)
    floor('f22',3.244,-5.574,-4.668,.628)
