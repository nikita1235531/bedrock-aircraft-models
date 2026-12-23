"""Model-specific instrument panels for the Flight Blocks cockpit wells."""
from math import cos, sin, tau
import numpy as np
from airframe import A, beam, bridge, cap, face, part, plate
from cabin_trim import pad, trim, furniture
from legacy_cabin import interior, retain

BLACK, RIM, STEEL = 0x15191e, 0x353c43, 0x828b8e
IVORY, RED, YELLOW = 0xdcd9bf, 0xc13e32, 0xe9a625


def metal():
    part('fine_avionics',mat=3)


def display():
    part('move_fb_displays',mat=2)


class Panel:
    def __init__(self,y,z):
        self.y,self.z=y,z

    def v(self,x,y,d=0):
        return A((x,self.y+y,self.z-.235*y+d))

    def outline(self,points,d=0):
        return A([self.v(x,y,d) for x,y in points])

    def rect(self,x,y,w,h,d):
        return self.outline([(x+i*w/2,y+j*h/2) for i,j in [(1,1),(-1,1),(-1,-1),(1,-1)]],d)

    def bar(self,x,y,w,h,c,d=.002,z=0):
        metal()
        a=self.rect(x,y,w,h,z)
        b=self.rect(x,y,w,h,z+d)
        bridge(a,b,BLACK)
        face(b,c)

    def circle(self,x,y,r,d,n=0):
        # A square pixel grid on the bezels and chunky octagonal switches.
        if n:
            return self.outline([(x+r*cos(tau*i/8),y+r*sin(tau*i/8)) for i in range(8)],d)
        return self.outline([(x+r*a/5,y+r*b/5) for a,b in
            [(5,2),(4,2),(4,4),(2,4),(2,5),(-2,5),(-2,4),(-4,4),(-4,2),(-5,2),
             (-5,-2),(-4,-2),(-4,-4),(-2,-4),(-2,-5),(2,-5),(2,-4),(4,-4),(4,-2),(5,-2)]],d)

    def knob(self,x,y,r,c,d=.009,z=0):
        metal()
        a=self.circle(x,y,r,z,10)
        b=self.circle(x,y,r*.84,z+d,10)
        bridge(a,b,RIM)
        cap(b,c)

    def dial(self,x,y,r,cell,base=.002):
        metal()
        a=self.circle(x,y,r,base)
        for k,d,c in [(1,.008,BLACK),(.94,.010,STEEL),(.84,.011,BLACK),(.79,.009,RIM)]:
            b=self.circle(x,y,r*k,base+d)
            bridge(a,b,c)
            a=b
        # The last row contains live needles. The attitude indicator uses
        # a circular crop of the pitch/roll strip, independent of page swaps.
        u,v,scale=(128,194,36) if cell=='horizon' else (32+64*cell,288,31)
        display()
        def uv(X,Y,Z):
            return ((u-scale*(X-x)/(.79*r))/512,(v-scale*(Y-self.y-y)/(.79*r))/512)
        for i,b in enumerate(a):
            face([self.v(x,y,base+.009),b,a[(i+1)%len(a)]],0xffffff,uv)

    def screen(self,x,y,w,h,cell,buttons=0,base=0):
        metal()
        edge=min(w,h)*(.116 if buttons else .074)
        a=self.rect(x,y,w,h,base)
        for f,d,c in [(0,.012,BLACK),(.15,.015,STEEL),(1,.015,RIM),(1.15,.011,BLACK)]:
            b=self.rect(x,y,w-2*f*edge,h-2*f*edge,base+d)
            bridge(a,b,c)
            a=b
        for sign in (-1,1):
            # Captive corner screws with a dark slot, outside the live UVs.
            for side in (-1,1):
                u=x+side*(w-edge)/2
                v=y+sign*(h-edge)/2
                self.bar(u,v,.45*edge,.45*edge,STEEL,.001,base+.015)
                self.bar(u,v,.32*edge,.11*edge,BLACK,.0004,base+.016)
            for i in range(buttons):
                t=(i+.5)/buttons-.5
                size=.51*edge
                self.bar(x+t*(w-2*edge),y+sign*(h-edge)/2,size,size,IVORY,.003,base+.015)
                self.bar(x+sign*(w-edge)/2,y+t*(h-2*edge),size,size,IVORY,.003,base+.015)
        display()
        uv=(181,158,75,231) if cell=='horizon' else (128*cell+127,1,128*cell+1,127)
        face(a,0xffffff,tuple(k/512 for k in uv))

    def sight(self,x,y,w,h):
        metal()
        self.bar(x,y,w,.058,0x44484a,.033,.005)
        self.bar(x,y,w*.76,.043,0xa0a5a0,.004,.038)
        for s in (-1,1):
            self.knob(x+s*w*.245,y,.013,BLACK,.012,.042)
            self.bar(x+s*w*.245,y,.015,.003,IVORY,.002,.054)
            post=x+s*w*.445
            p=self.v(post,y+.029,.016)
            q=p+[s*.009,h,-.048]
            beam(p,q,.006,0x41494b)
            beam(p+[0,.02,0],q+[s*.022,-.014,-.007],.003,STEEL)
        self.bar(x,y+.039,w*.78,.020,BLACK,.032)
        self.bar(x,y+.051,w*.72,.004,0x6ab395,.019,.004)


def fulcrum(ua):
    p=Panel(3.0,-5.063)
    paint=0x9caebd if ua else 0xa2adb0
    metal()
    edge=[(-.392,-.025),(.392,-.025),(.392,.185),(.306,.23),(.18,.263),
          (-.168,.263),(-.236,.237),(-.392,.18)]
    plate(p.outline(edge),(0,0,-.041),paint)
    for a,b in zip(edge[2:],edge[3:]):
        beam(p.v(*a),p.v(*b),.005,BLACK)
    # Main analogue cluster and separate black instrument housings.
    for i,(x,y,r,k) in enumerate([(-.218,.133,.043,0),(-.116,.132,.052,'horizon'),
            (-.009,.133,.044,2),(.087,.132,.044,5),(.174,.132,.035,1),
            (-.218,.042,.041,4),(-.116,.029,.048,7),(-.012,.045,.035,3),
            (.184,.061,.022,6)]):
        if i in (0,1,5,6):
            p.bar(x,y,r*2.08,r*2.05,RIM,.002)
        p.dial(x,y,r,k)
        for side in (-1,1):
            p.knob(x+side*r*.81,y+side*r*.80,.0026,STEEL,.002,.002)
    # Original page selectors still drive all four screens.
    p.screen(.212,.221,.162,.109,0)
    p.screen(.081,.036,.087,.078,1)
    p.screen(.251,.064,.071,.080,2)
    p.screen(-.326,.048,.077,.081,3)
    p.sight(0,.222,.19,.132)
    p.bar(-.209,.208,.091,.045,0x586365)
    for i in range(3):
        p.knob(-.238+i*.029,.209,.010,RED if i==0 else BLACK,.013,.002)
    p.bar(-.329,.138,.091,.077,0xc3cbc7)
    p.knob(-.33,.146,.018,YELLOW,.004,.002)
    p.knob(-.33,.146,.012,BLACK,.006,.006)
    p.bar(.341,.084,.085,.202,BLACK,.010)
    for i in range(10):
        for j in range(2):
            c=0x72d29a if (i,j) in ((2,0),(3,1)) else IVORY if i>=2 else RED
            p.bar(.323+j*.036,.002+i*.018,.029,.012,c,.003,.010)
    for i in range(5):
        p.knob(-.37+i*.017,.099,.005,BLACK,.012)
        p.bar(.147+i*.014,.010,.008,.024,RED if i==1 else BLACK,.009)
    for x in (-.385,-.278,-.055,.046,.294,.384):
        p.knob(x,.176,.0035,IVORY,.002)
    metal()
    # Yellow and red emergency handle on the right console.
    for z in (-4.948,-4.841):
        beam((.362,2.926,z),(.362,2.966,z),.006,YELLOW)
    beam((.362,2.966,-4.948),(.362,2.966,-4.841),.009,RED)


def fullback():
    p=Panel(3.1,-5.246)
    metal()
    paint=0x397e89
    outline=[(-.412,-.067),(.412,-.067),(.412,.185),(.358,.219),
             (.025,.243),(-.303,.243),(-.412,.183)]
    plate(p.outline(outline),(0,0,-.047),paint)
    for a,b in zip(outline[2:],outline[3:]):
        beam(p.v(*a),p.v(*b),.009,0x142129)
    # The two crewmembers share a single uninterrupted flight display row.
    for i,cell in enumerate((0,1,2,3,'horizon')):
        x=(i-2)*.159
        p.screen(x,.078,.152,.160,cell,7)
        p.bar(x,-.034,.141,.054,0x296573,.003)
        for j in range(5):
            xx=x+(j-2)*.024
            p.knob(xx,-.033,.008,BLACK,.009,.003)
            p.bar(xx,-.032,.004,.014,RED if j==3 else IVORY,.004,.012)
    p.sight(-.202,.193,.153,.127)
    for i,cell in enumerate((0,2,4,3)):
        p.dial(-.081+i*.068,.197,.025,cell)
    for i in range(7):
        p.knob(.174+i*.031,.182,.008,YELLOW if i==1 else BLACK)
        p.bar(.174+i*.031,.202,.019,.006,IVORY)
    metal()
    pad(0,3.045,-4.8,.109,.029,.401,0x345661)
    for i in range(7):
        for s in (-1,1):
            x=s*.026
            z=-4.957+i*.05
            pad(x,3.063,z,.039,.007,.035,RIM)
            pad(x,3.071,z,.015,.009,.022,RED if i==1 else IVORY if i==3 else BLACK)


def shell(p,w,h,top,c):
    metal()
    outline=[(-w,0),(w,0),(w,h*.61),(top,h),(-top,h),(-w,h*.61)]
    plate(p.outline(outline),(0,0,-.038),c)
    for a,b in zip(outline[2:],outline[3:]):
        beam(p.v(*a),p.v(*b),.006,BLACK)


def keys(p,x,y,w,h):
    p.bar(x,y,w,h,RIM,.010)
    for i in range(5):
        for j in range(4):
            p.bar(x+(i-2)*w*.172,y+(j-1.5)*h*.206,w*.12,h*.137,
                  IVORY if j!=3 else YELLOW,.004,.010)


def switches(p,x,y,n,step):
    for i in range(n):
        xx=x+i*step
        p.knob(xx,y,.007,BLACK)
        p.bar(xx,y,.005,.012,RED if i%5==1 else STEEL,.004,.010)


def fencer(ua):
    p=Panel(3.060,-6.359)
    shell(p,.679,.401,.478,0x569699 if not ua else 0x568b99)
    p.sight(-.338,.335,.207,.110)
    for i,(x,y,r,k) in enumerate([(-.588,.193,.054,0),(-.459,.195,.062,2),
            (-.313,.192,.068,'horizon'),(-.169,.189,.058,5),(-.584,.070,.047,1),
            (-.46,.066,.049,4),(-.32,.058,.048,7),(-.17,.063,.050,3),
            (.053,.27,.046,6),(.100,.144,.048,1),(.215,.15,.043,2),
            (.055,.045,.031,0),(.167,.048,.036,4)]):
        p.bar(x,y,2*r+.008,2*r+.008,0x35565a)
        p.dial(x,y,r,k)
    for i in range(3):
        x=-.078+i*.037
        p.bar(x,.161,.032,.205,BLACK)
        p.bar(x,.166,.007,.172,STEEL,.001,.002)
        p.bar(x,.130+i*.025,.020,.011,YELLOW,.002,.003)
    for i in range(7):
        for j in range(3):
            p.bar(-.147+i*.034,.315+j*.027,.029,.021,RED if (i+j)%5==0 else RIM)
    p.screen(.372,.273,.221,.142,0)
    p.screen(.367,.102,.183,.157,3)
    p.screen(.56,.165,.135,.119,1)
    p.screen(.178,.274,.129,.100,2)
    switches(p,-.541,.277,6,.037)
    switches(p,.494,.060,5,.029)
    p.bar(.469,.102,.009,.152,YELLOW)


def flanker():
    p=Panel(3.318,-5.634)
    shell(p,.404,.337,.215,0x73a9ae)
    p.screen(-.289,.137,.177,.176,'horizon',5)
    p.screen(-.101,.137,.176,.176,0,5)
    p.screen(.291,.137,.176,.176,3,5)
    for i,k in enumerate((0,2,7,5)):
        p.dial(.039+(i%2)*.079,.176-(i//2)*.083,.034,k)
    p.screen(.078,.039,.127,.039,2)
    p.screen(-.174,.267,.098,.067,1)
    p.dial(-.242,.265,.031,4)
    keys(p,0,.261,.169,.059)
    p.sight(0,.307,.168,.126)
    for i in range(3):
        for j in range(2):
            p.bar(.159+i*.037,.254+j*.028,.030,.021,IVORY if i!=1 else RED)
    switches(p,-.357,.021,9,.036)
    switches(p,.216,.021,5,.036)


def operator():
    # The second crew member has a large central repeater, separate
    # instrument rails and a keypad below the three main monitors.
    p=Panel(3.496,-3.532)
    shell(p,.40,.364,.266,0x598e9a)
    p.screen(0,.217,.240,.224,0,7)
    for s,cell in ((-1,'horizon'),(1,3)):
        x=s*.226
        p.screen(x,.190,.189,.172,cell,5)
        p.bar(x,.299,.165,.033,BLACK)
        for i in range(6):
            p.bar(x+(i-2.5)*.026,.299,.018,.014,
                  (STEEL,STEEL,RED,0x70c6a9,YELLOW,STEEL)[i if s>0 else 5-i],.003,.002)
        p.dial(s*.358,.196,.032,2 if s>0 else 0)
        p.dial(s*.358,.116,.031,4 if s>0 else 1)
        switches(p,x-.061,.078,5,.030)
        p.bar(x,.032,.144,.035,RIM,.005)
        for j in range(4):
            p.knob(x+(j-1.5)*.032,.032,.008,IVORY if j==2 else BLACK,.012,.005)
    keys(p,0,.052,.129,.085)
    p.screen(-.110,.051,.080,.072,1)
    p.screen(.110,.051,.080,.072,2)
    p.bar(0,.345,.207,.016,BLACK)
    p.bar(0,.345,.146,.005,0x90d1be,.002,.002)
    metal()
    # Dedicated stick with the same pivot convention as the front seat.
    pad(0,3.239,-2.974,.104,.136,.111,BLACK)
    pad(0,3.317,-2.974,.087,.020,.096,RIM)
    part('move_fb_stick_operator',(0,3.328,-2.974),mat=3)
    pad(0,3.419,-2.974,.040,.152,.044,RIM)
    pad(0,3.530,-2.974,.068,.071,.064,BLACK)
    pad(-.013,3.572,-2.970,.025,.013,.024,RED)
    pad(.017,3.553,-2.937,.019,.016,.010,STEEL)
    metal()


def naval():
    p=Panel(3.31,-5.628)
    shell(p,.409,.348,.277,0x81a8bb)
    p.sight(-.019,.289,.211,.125)
    for x,y,r,k in [(-.348,.185,.049,0),(-.242,.185,.049,2),(-.348,.079,.049,1),
                    (-.242,.079,.049,5),(-.115,.188,.055,'horizon'),
                    (-.115,.066,.054,7),(.002,.186,.036,4),(.095,.183,.043,3),
                    (.096,.083,.036,6)]:
        p.bar(x,y,r*2.08,r*2.08,0x415767)
        p.dial(x,y,r,k)
    p.screen(.251,.246,.157,.142,0)
    p.screen(.307,.084,.144,.116,3)
    p.screen(.186,.079,.067,.105,2)
    p.screen(.002,.077,.077,.082,1)
    p.bar(-.015,.240,.126,.032,BLACK)
    p.bar(-.015,.240,.090,.003,IVORY,.002,.002)
    switches(p,-.318,.264,6,.033)
    switches(p,-.017,.02,5,.033)


def side_controls(model):
    # Reuse the donor pivots. These parts move with the normal stick and
    # throttle animation, including their thumb switches and grip ridges.
    french=model=='rafale_c'
    x,y,z=(.37,3.07,-4.62) if french else (.295,2.87,-3.86)
    part('move_fb_stick_r')
    pad(x,y+.019,z,.064,.038,.058,BLACK)
    pad(x,y+.084,z+.006,.043,.105,.044,RIM)
    for i in range(3):
        pad(x,y+.056+.026*i,z+.029,.044,.012,.008,BLACK)
    pad(x,y+.150,z+.011,.047,.046,.039,RIM)
    pad(x,y+.185,z+.017,.078,.050,.056,0xb0b9ba if french else BLACK)
    pad(x-.014,y+.189,z+.048,.023,.020,.008,RED)
    pad(x+.016,y+.189,z+.048,.017,.017,.008,RIM if french else STEEL)
    pad(x+.012,y+.215,z+.01,.023,.011,.025,BLACK if french else IVORY)
    part('move_fb_power_l')
    x,y,z=(-.4,3.067,-4.68) if french else (-.30,2.89,-3.78)
    for dx in ((-.027,.027) if french else (0,)):
        w=.052 if french else .106
        pad(x+dx,y+.051,z,w*.69,.102,.049,BLACK)
        pad(x+dx,y+.122,z,w,.049,.078,RIM)
        pad(x+dx,y+.149,z,w*.89,.010,.066,BLACK)
        pad(x+dx,y+.155,z,w*.60,.003,.012,IVORY)
    pad(x+.056,y+.122,z,.009,.023,.025,RED)


def viper():
    p=Panel(2.897,-4.204)
    shell(p,.319,.210,.217,0x20262c)
    for s,cell in ((-1,1),(1,0)):
        p.screen(s*.17,.084,.149,.143,cell,5)
        p.screen(s*.154,.175,.094,.035,2 if s==-1 else 3)
        p.dial(s*.282,.070,.024,4 if s==1 else 3)
    keys(p,0,.159,.162,.094)
    p.dial(-.042,.065,.037,0)
    p.dial(.042,.065,.037,2)
    metal()
    plate(p.outline([(-.089,-.159),(.089,-.159),(.089,0),(-.089,0)]),(0,0,-.048),0x404547)
    p.dial(0,-.02,.044,'horizon')
    p.dial(0,-.110,.042,7)
    for s in (-1,1):
        for i in range(5):
            p.knob(s*.068,-.025*i,.007,STEEL)


def rafale():
    p=Panel(3.089,-5.014)
    shell(p,.373,.216,.233,0x171c24)
    p.screen(0,.103,.219,.202,0)
    p.screen(-.189,.137,.139,.109,1)
    p.screen(.189,.137,.139,.109,2)
    p.dial(.297,.072,.045,'horizon')
    p.screen(-.298,.07,.092,.078,3)
    for s in (-1,1):
        p.bar(s*.115,.104,.008,.201,STEEL)
        switches(p,s*.18-.046,.043,4,.03)
        p.knob(s*.277,.148,.009,YELLOW)
    metal()
    plate(p.outline([(-.081,-.099),(.081,-.099),(.107,0),(-.107,0)]),(0,0,-.048),BLACK)
    switches(p,-.059,-.027,5,.029)
    p.bar(0,-.069,.108,.010,STEEL)


def build(model):
    base=model.replace('_ua','')
    limit={'mig_29':-5.02,'su_34':-5.06,'su_24m':-6.25,'su_30':-5.565,'su_33':-5.565}
    def keep(id,name,q):
        if base in ('f16c','rafale_c') and name in ('move_fb_stick_r','move_fb_power_l'):
            return q[:0]
        if name=='move_fb_ready' and base in limit:
            # Remove the old monitor lamps as whole cuboids. The illuminated
            # strips on the side consoles must still follow aircraft power.
            groups=q.reshape(-1,6,4,9)
            return groups[groups[:,:,:,2].mean((1,2))>limit[base]+.035].reshape(-1,4,9)
        if base in limit and name.startswith(('pilot_seat','seat_')):
            return q[:0]
        if name=='pilot_panel':
            assert len(q)==882
            return np.concatenate((q[636:744],q[768:]))
        if name=='move_fb_panel_trim':
            return q[q[:,:,2].mean(1)>limit[base]]
        if name=='instrument_hardware':
            return q[:0]
        return retain(id,name,q)
    trim(model,keep)
    if base in limit:
        part('move_fb_switches')
    if base=='rafale_c':
        # The original French HUD used a different key for its floating screens.
        part('move_fb_dials',mat=2)
    if base in ('su_30','f16c','rafale_c'):
        interior(model)
    if base=='su_30':
        flanker()
        operator()
    elif base=='su_33':
        furniture(model)
        naval()
    elif base=='su_24m':
        fencer(model.endswith('_ua'))
    elif base=='su_34':
        fullback()
    elif base=='mig_29':
        fulcrum(model.endswith('_ua'))
    elif base=='f16c':
        viper()
        side_controls(model)
    elif base=='rafale_c':
        rafale()
        side_controls(model)
