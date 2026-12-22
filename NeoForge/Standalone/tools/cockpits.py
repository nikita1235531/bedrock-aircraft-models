"""Rebuild the pilot and navigator consoles on the 0.9.21 airframes.

Run in Standalone. Local panel units are 1/1000 of its width, y down.
Atlas: four selectable 128px MFDs, horizon/vertical tape, eight 64px gauges.
"""
from math import cos, sin, tau
import numpy as np
from airbrakes import load
from airframe import parts, part, face, box, plate, save

SOURCE = 'd8c2fe7c0fcd24d6180bee3c4cf4614ee872dd34'
BLACK, RUBBER, EDGE, KEY = 0x10171c, 0x232e35, 0x63727a, 0xb6c1bb
HORIZON = (10, 128, 246, 232)
CLIMB = (264, 128, 376, 232)


class Panel:
    def __init__(self, x, top, z, width, colour, height=440, suffix='', slope=.23):
        self.body = 'detail_panel_console'+suffix
        self.lights = 'detail_panel_display'+suffix
        self.origin, self.scale, self.slope = (x,top,z), width/1000, slope
        part(self.body,mat=3)
        # Chamfer the shoulders and return the metalwork under the coaming.
        corners=[(-500,30),(-462,0),(462,0),(500,30),(500,height-30),
                 (473,height),(-473,height),(-500,height-30)]
        plate([(x,-y,-90) for x,y in corners],(0,0,90),colour)
        self.block(0,height-3,934,9,BLACK)
        self.block(0,height+9,870,16,RUBBER,-37,68)
        self.block(0,-6,958,18,BLACK,-18,130)
        self.block(0,5,942,6,EDGE,2,6)
        for hand in (-1,1):
            self.block(hand*492,height/2,14,height-54,RUBBER,4,10)
            rail=[(449,478,7),(494,514,50),(494,514,height-45),(458,481,height)]
            for (a,b,y),(c,d,h) in zip(rail,rail[1:]):
                plate([(hand*u,-v,0) for u,v in [(a,y),(b,y),(d,h),(c,h)]],(0,0,12),BLACK)
            for y in (44,height/2,height-51):
                self.block(hand*492,y,7,7,KEY,15,3)

    def block(self,x,y,w,h,colour,z=8,d=16):
        part(self.body,mat=3)
        box(x,-y,z,w,h,d,colour)

    def image(self,x,y,w,h,uv,z=20):
        part(self.lights,mat=2)
        face([(x+i*w/2,-y+j*h/2,z) for i,j in [(-1,1),(1,1),(1,-1),(-1,-1)]],
             uv=tuple((a+b)/512 for a,b in zip(uv,(.5,.5,-.5,-.5))))

    def screen(self,x,y,w,h,page,keys=4,depth=0):
        uv=(128*page,0,128*(page+1),128) if isinstance(page,int) else page
        self.block(x,y,w+34,h+34,RUBBER,9+depth/2,18+depth)
        self.block(x,y,w+11,h+11,BLACK,19+depth,5)
        self.image(x,y,w,h,uv,22+depth)
        for side in (-1,1):
            for i in range(keys):
                t=(i+.5)/keys-.5
                self.block(x+t*w,y+side*(h/2+11),12,6,KEY,20+depth,6)
                if keys>=4:
                    self.block(x+side*(w/2+11),y+t*h,6,12,EDGE,20+depth,6)

    def clock(self,x,y,r,tile):
        # Recessed circular face and stepped metal bezel around a live tile.
        def point(i,radius,z):
            a=tau*i/16
            return (x+radius*cos(a),-y+radius*sin(a),z)
        part(self.body,mat=3)
        for i in range(16):
            for ra,za,rb,zb,c in [(r,0,r,13,BLACK),(r,13,r-4,17,EDGE),
                                   (r-4,17,r-8,17,RUBBER),(r-8,17,r-8,12,BLACK)]:
                face([point(i,ra,za),point(i+1,ra,za),point(i+1,rb,zb),point(i,rb,zb)],c)
        part(self.lights,mat=2)
        for i in range(0,16,2):
            def uv(u,v,_):
                return ((64*tile+32+31*(u-x)/(r-8))/512,(264-31*(v+y)/(r-8))/512)
            face([(x,-y,12)]+[point(i+j,r-8,12) for j in range(3)],uv=uv)

    def hood(self,x,y,w,depth):
        self.block(x,y,w,13,BLACK,depth/2,depth)
        self.block(x,y-5,w,5,EDGE,depth,6)
        for side in (-1,1):
            self.block(x+side*(w/2-5),y+29,10,49,RUBBER,depth*.34,depth*.68)

    def keypad(self,x,y,w,h,cols,rows):
        self.block(x,y,w,h,BLACK)
        dx,dy=(w-10)/cols,(h-10)/rows
        for i in range(cols):
            for j in range(rows):
                u,v=x+dx*(i-(cols-1)/2),y+dy*(j-(rows-1)/2)
                self.block(u,v,dx*.78,dy*.74,EDGE if i==cols-1 else KEY,20,10)
                self.block(u,v,dx*.35,dy*.13,BLACK,26,3)

    def toggles(self,x,y,n,step=28):
        self.block(x,y,n*step,34,RUBBER)
        for i in range(n):
            u=x+step*(i-(n-1)/2)
            self.block(u,y,15,24,BLACK,17,4)
            self.block(u,y+(-4 if i%3 else 4),11,11,KEY if i else 0xe55030,21,10)

    def finish(self):
        for key in (self.body,self.lights):
            v=np.asarray(parts[key][3],float)
            # Tilt each instrument with the fascia, including normals.
            for j in (0,5):
                y,z=v[:,j+1].copy(),v[:,j+2].copy()
                v[:,j+1]=y+self.slope*z
                v[:,j+2]=z-self.slope*y
            v[:,5:8]/=np.linalg.norm(v[:,5:8],axis=1)[:,None]
            v[:,:3]=self.origin+v[:,:3]*self.scale
            parts[key][3]=v


def fulcrum(ua):
    p=Panel(0,3.278,-5.074,.777,0x446471 if ua else 0x667882,460,'_ua' if ua else '_base')
    p.hood(0,14,254,64)
    p.screen(0,82,232,102,HORIZON,0)
    p.screen(340,148,228,210,0,5 if ua else 0,24)
    p.screen(-360,105,182,142,1,3)
    p.screen(335,349,197,128,3,3)
    p.screen(-365,326,163,168,2,3)
    if ua:
        p.screen(-103,239,216,125,CLIMB,3)
        p.keypad(109,235,122,135,4,4)
    else:
        for i in range(3):p.clock(-168+156*i,234,72,[0,1,4][i])
    for i in range(4):p.clock(-185+i*113,377,53,[6,2,3,5][i])
    p.toggles(-193,83,3,24)
    p.finish()


def fencer(ua):
    p=Panel(0,3.524,-6.408,1.34,0x407783 if ua else 0x398388,445,'_ua' if ua else '_base')
    p.block(7,222,21,422,BLACK)
    p.hood(-248,16,230,65)
    p.screen(-248,90,195,102,HORIZON,0)
    p.screen(-410,218,101,114,1,0)
    p.screen(-98,218,102,114,2,0)
    p.screen(292,166,251,220,0,5 if ua else 0,35)
    p.screen(95,99,93,110,3,0)
    p.keypad(93,243,96,113,4,4)
    for i in range(2):p.clock(-288+i*82,222,39,[0,1][i])
    for i,t in enumerate([2,4,6,5,3]):p.clock(-422+i*85,348,40,t)
    if ua:p.screen(250,366,166,82,CLIMB,3)
    else:
        for i in range(3):p.clock(177+i*85,367,38,[6,1,4][i])
    for x in (-420,-79,83,422):p.toggles(x,365 if x>0 else 76,3,25)
    p.finish()


def flanker():
    p=Panel(0,3.649,-5.663,.84,0x365466,477)
    for side,page in [(-1,1),(1,0)]:
        p.screen(307*side,174,291,253,page,6,12)
        p.toggles(310*side,424,9)
    p.hood(0,20,266,72)
    p.screen(0,108,226,125,HORIZON,0)
    p.clock(-64,249,58,0)
    p.clock(64,249,58,1)
    p.screen(-118,391,166,108,2,3)
    p.screen(118,391,166,108,3,3)
    p.finish()
    p=Panel(0,3.874,-3.604,.718,0x273b44,322,'_rear',.10)
    for i in range(4):p.screen(-369+246*i,151,195,205,i,5)
    p.toggles(0,292,10)
    p.finish()


def navy():
    p=Panel(0,3.662,-5.659,.87,0x4c8796,461)
    p.screen(304,142,268,197,0,0,32)
    p.hood(304,21,315,111)
    p.screen(-347,98,192,132,3,0)
    p.screen(-41,83,246,94,HORIZON,0)
    for i in range(4):
        p.clock(-396+i*151,245,65,[0,1,6,4][i])
        p.clock(-396+i*151,386,57,[2,3,5,7][i])
    p.screen(235,352,128,122,1,0)
    p.screen(399,352,119,122,2,0)
    p.finish()


def fullback():
    p=Panel(0,3.347,-5.258,.87,0x30697c,433)
    for side in (-1,1):
        p.screen(248*side,80,209,90,HORIZON if side<0 else CLIMB,0)
        p.toggles(244*side,399,11)
        p.keypad(420*side,83,104,97,4,3)
        p.clock(69*side,77,50,0 if side<0 else 3)
    for i,page in enumerate([1,0,2,3]):p.screen(-357+238*i,252,195,178,page,5)
    p.block(0,280,10,255,BLACK)
    p.finish()


def rafale():
    p=Panel(0,3.35,-4.913,.72,0x222932,456,slope=.12)
    p.screen(0,148,311,222,1,0,65)
    p.hood(0,23,367,119)
    for side,page in [(-1,0),(1,2)]:
        p.screen(333*side,231,236,198,page,0)
        p.toggles(314*side,385,6)
        p.clock(329*side,61,44,0 if side<0 else 1)
    p.screen(0,369,268,110,3,0)
    p.finish()


def viper():
    p=Panel(0,3.253,-4.112,.703,0x454a4e,562,slope=.13)
    p.hood(0,22,282,60)
    p.keypad(0,112,243,159,5,4)
    p.screen(-321,247,233,220,0,5,14)
    p.screen(321,247,233,220,1,5,14)
    p.screen(314,63,224,59,3,0)
    p.screen(-314,63,212,59,2,0)
    p.screen(0,284,243,112,HORIZON,0)
    for i,t in enumerate([0,6,1]):p.clock(-124+i*124,423,58,t)
    for side in (-1,1):
        p.toggles(side*329,423,7)
        p.clock(side*300,507,40,2 if side<0 else 3)
    p.finish()


def raptor():
    p=Panel(0,3.491,-5.670,.555,0x202c34,430,slope=.15)
    p.hood(0,16,325,63)
    p.keypad(-66,62,166,67,6,3)
    p.toggles(93,60,4)
    p.screen(0,205,263,149,0,6,12)
    p.screen(0,359,221,88,3,4)
    for side,page in [(-1,1),(1,2)]:
        p.screen(side*322,217,241,176,page,5)
        p.toggles(side*305,367,7)
        p.screen(side*318,61,192,54,HORIZON if side<0 else CLIMB,0)
    p.finish()


def build(model,layout):
    load(model,SOURCE)
    # Retain canopy, shell, seats, side consoles and moving flight controls.
    if 'move_fb_displays' in parts:
        # Keep the inclined vertical-speed repeater on the centre pedestal.
        repeater=parts['move_fb_displays'][3][20:24].copy()
        assert np.all(repeater[:,3]>.50) and np.all(repeater[:,4]>.25)
        parts['move_fb_displays'][3]=repeater
    for name in list(parts):
        if name=='move_fb_displays':
            continue
        if parts[name][2]==2 or name=='instrument_hardware':
            del parts[name]
    if model=='f22':
        # The cushion in raptor.py extends under the old flat display. Pull
        # its leading edge back so the lower multifunction display is visible.
        v=parts['pilot_seat'][3]
        front=np.isclose(v[:,2],-5.555) & np.isclose(abs(v[:,0]),.268)
        assert front.sum()==12
        v[front,2]=-5.392
    if model in ('mig_29','su_24m'):
        layout(False)
        layout(True)
    else:
        layout()
    for name,(parent,_,_,v) in parts.items():
        assert not parent or parent in parts,name
        assert np.isfinite(v).all() and len(v)%4==0,name
    save(model)


if __name__=='__main__':
    for model,layout in dict(mig_29=fulcrum,su_24m=fencer,su_30=flanker,su_33=navy,
                             su_34=fullback,rafale_c=rafale,f16c=viper,f22=raptor).items():
        build(model,layout)
