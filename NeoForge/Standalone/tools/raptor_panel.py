"""F-22 front office. Coordinates in airframe space, +Z towards the pilot."""
from math import sin, cos, pi
from airframe import A, part, face, bridge, emit, plate, tube, beam
from cabin_trim import pad
from legacy_cabin import original, transform, floor

CHARCOAL, SLATE, EDGE = 0x161b22, 0x333e4b, 0x59636b
IVORY, RED, YELLOW = 0xd8d1b9, 0xb34536, 0xe7a941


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
    ring=rim(0,0)
    for off,z,c in [(0,.010,CHARCOAL),(.002,.013,EDGE),(edge,.013,0x242932),(edge+.002,.010,0x090d14)]:
        inner=rim(off,z)
        bridge(ring,inner,c)
        ring=inner
    for side in (-1,1):
        for i in range(n):
            t=(i+.5)/n-.5
            size=edge*.54
            color=IVORY if i%3 else 0xaca99d
            block(x+t*(w-2*edge),y+side*(h-edge)/2,.013,size,size,.003,color)
            block(x+side*(w-edge)/2,y+t*(h-2*edge),.013,size,size,.003,color)
    part('move_fb_dials',mat=2)
    u,v,r,b=uv
    face(ring,0xffffff,(r/512,v/512,u/512,b/512))


def dashboard():
    trim()
    # Broad shoulders taper to the keypad. An independent drop panel leaves
    # both pedal wells open. The rear surface ends inside the cockpit liner.
    outline=[(.298,3.305),(.303,3.39),(.212,3.514),(.195,3.520),
             (-.195,3.520),(-.212,3.514),(-.303,3.39),(-.298,3.305)]
    plate([front(x,y) for x,y in outline],(0,0,-.116),SLATE)
    plate([front(x,y) for x,y in [(.084,3.215),(.088,3.305),(-.088,3.305),(-.084,3.215)]],
          (0,0,-.115),0x424953)
    for side in (-1,1):
        # Shallow light shield, swept into the side rail.
        rail=[(.195,3.520),(.212,3.514),(.303,3.39),(.298,3.305)]
        for a,b in zip(rail,rail[1:]):
            p,q=front(side*a[0],a[1]),front(side*b[0],b[1])
            plate([p,q,q+[0,0,.026],p+[0,0,.026]],(side*.006,.003,0),EDGE)
    # Live map, power, fuel, flight data, attitude, gear and heading.
    screen(0,3.379,.184,.146,(1,1,127,127),6)
    screen(-.183,3.377,.168,.126,(129,1,255,127),5)
    screen(.183,3.377,.168,.126,(257,1,383,127),5)
    screen(-.139,3.479,.091,.070,(385,129,511,255),4)
    screen(.139,3.479,.091,.070,(77,158,179,231),4)
    screen(0,3.260,.124,.084,(385,1,511,127),5)
    trim()
    block(0,3.486,0,.174,.064,.008,CHARCOAL)
    for i in range(10):
        block((i-4.5)*.016,3.510,.008,.012,.008,.004,IVORY)
    for row in range(4):
        for col in range(4):
            block(-.069+.018*col,3.498-.0115*row,.008,.013,.008,.004,0xb7b6ac)
    for row in range(3):
        block(.036,3.463+.008*row,.008,.064,.005,.002,EDGE)
    part('move_fb_dials',mat=2)
    face([front(x,y,.010) for x,y in [(.075,3.501),(.001,3.501),(.001,3.482),(.075,3.482)]],
         0xffffff,(167/512,130/512,90/512,156/512))
    trim()
    # Rounded HUD frame around the original luminous ready cue.
    curve=[(-.094,3.519),(-.094,3.632)]
    for i in range(1,7):
        a=pi-i*pi/12
        curve.append((-.051+.043*cos(a),3.632+.043*sin(a)))
    curve.extend([(-x,y) for x,y in reversed(curve[:])])
    rim=[(x,y,-5.827-(y-3.52)*.28) for x,y in curve]
    for a,b in zip(rim,rim[1:]):
        beam(a,b,.006,0x24262a)
    for s in (-1,1):
        pad(s*.094,3.524,-5.827,.028,.008,.052,0x191d22)


def joint(x,y,z,r):
    # A moving rounded knuckle rests tangent to the fixed base even at full throw.
    for i in range(-4,4):
        def row(j):
            a=pi*j/8
            return [(x+r*cos(a)*sin(t*pi/6),y+r*sin(a),z+r*cos(a)*cos(t*pi/6)) for t in range(12)]
        bridge(row(i),row(i+1),CHARCOAL)


def controls(side):
    x=side*.393
    trim()
    # Angled transition between the forward bulkhead and each switch deck.
    cheek=[(side*u,v,-5.629) for u,v in ((.285,3.236),(.476,3.236),(.476,3.355),(.285,3.405))]
    plate(cheek,(0,0,-.099),0x212933)
    # A chamfered switch pod fills the inboard corner of each side console.
    pad(x,3.388,-5.583,.127,.046,.089,SLATE)
    for i in (-1,0,1):
        xx=x+.035*i
        tube(xx,3.388,-5.538,.012,.007,CHARCOAL,2,10)
        tube(xx,3.388,-5.531,.008,.006,IVORY if i else RED,2,10)
    if side==-1:
        for xx in (x-.028,x+.028):
            beam((xx,3.411,-5.597),(xx,3.442,-5.597),.004,YELLOW)
        beam((x-.028,3.442,-5.597),(x+.028,3.442,-5.597),.005,YELLOW)
    else:
        for xx in (x-.025,x+.025):
            tube(xx,3.411,-5.588,.013,.012,CHARCOAL,1,10)
            tube(xx,3.423,-5.588,.008,.002,IVORY,1,10)
    pad(x,3.301,-5.163,.169,.114,.932,0x252f3c)
    pad(x,3.361,-5.163,.154,.006,.914,EDGE)
    for z,d in [(-5.502,.076),(-5.312,.286),(-5.067,.181),(-4.846,.238)]:
        pad(x,3.368,z,.148,.008,d,SLATE)
    for row,z in enumerate((-5.513,-5.485,-5.128,-5.075,-5.022,-4.922,-4.875,-4.828,-4.781)):
        for col in range(4):
            xx=x+(col-1.5)*.033
            if (row+col)%4==0:
                tube(xx,3.372,z,.012,.008,CHARCOAL,1,8)
                tube(xx,3.380,z,.008,.008,EDGE if col else RED,1,8)
            else:
                pad(xx,3.376,z,.021,.008,.026,CHARCOAL)
                pad(xx,3.383,z,.012,.006,.014,(IVORY,EDGE,YELLOW,EDGE)[(row*5+col)%4])
    if side==1:
        for i in range(4):
            tube(x,3.372+.008*i,-5.312,.061-.009*i,.008,0x141820 if i%2 else 0x30353a,1)
        part('move_fb_stick_raptor_controls',(x,3.424,-5.312),mat=3)
        joint(x,3.424,-5.312,.020)
        beam((x,3.424,-5.312),(x,3.515,-5.294),.020,0x22252c)
        pad(x,3.516,-5.299,.065,.057,.058,0x343b46)
        for i,(dx,dy) in enumerate([(-.017,0),(.002,.014),(.017,-.008)]):
            tube(x+dx,3.516+dy,-5.270,.008,.006,(RED,IVORY,EDGE)[i],2,10)
    else:
        for q in (-1,1):
            pad(x+q*.029,3.376,-5.31,.048,.008,.227,CHARCOAL)
            pad(x+q*.029,3.382,-5.31,.015,.004,.208,EDGE)
        part('move_fb_power_raptor_controls',(x,3.396,-5.297),mat=3)
        for q in (-1,1):
            xx=x+q*.029
            beam((xx,3.396,-5.297),(xx,3.462,-5.297),.012,0x191e26)
            tube(xx-.027,3.465,-5.297,.033,.054,0x1d2129,0,12)
            pad(xx,3.496,-5.297,.034,.006,.013,IVORY)
        tube(x+.056,3.465,-5.297,.014,.006,RED,0,10)


def build():
    # Override the old combined HUD, seat, and console bone as a unit.
    part('pilot_seat')
    dashboard()
    for side in (-1,1):
        controls(side)
    floor('f22',3.244,-5.574,-4.668,.628)
    part('fine_legacy_seat')
    seat=transform(original()['seat_center'],(0,2.671,-3.803),(1.06,.565/.832,1.),(0,3.245,-4.68))
    for v in seat.reshape(-1,9):
        emit(v)
