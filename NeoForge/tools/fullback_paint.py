"""Paint the No. 05 exterior in aircraft coordinates on either Su-34 airframe.

All lengths below are in Blockbench pixels. Paint is shared across the hinges,
while cockpit instruments, weapons and engine inserts retain their original UVs.
"""
from math import cos, sin, pi
import numpy as np
from PIL import Image, ImageDraw

NAVY = (42,60,83)
BELLY = (91,157,182)
WHITE = (218,226,234)
CRIMSON = (199,38,53)
S = 4


def tint(rgb, amount):
    return tuple(c+amount for c in rgb)


class Chart:
    def __init__(self, rect, transform, base):
        self.x, self.y, self.w, self.h = rect
        self.project = transform
        self.img = Image.new('RGB',(self.w*S,self.h*S),base)
        self.draw = ImageDraw.Draw(self.img)

    def xy(self, point):
        return tuple(round(S*a) for a in self.project(*point))

    def line(self, points, color, width=.42):
        self.draw.line([self.xy(p) for p in points],color,max(1,round(width*S*self.scale)))

    def fill(self, points, color):
        self.draw.polygon([self.xy(p) for p in points],color)

    def disc(self, z, y, radius, color):
        self.draw.ellipse([self.xy((z-radius,y+radius)),self.xy((z+radius,y-radius))],color)

    def seam(self, points, color=NAVY):
        self.line([(z+.33,y-.33) for z,y in points],tint(color,9),.43)
        self.line(points,tint(color,-13),.44)

    def paste(self, atlas):
        atlas.paste(self.img.resize((self.w,self.h),Image.Resampling.LANCZOS),(self.x,self.y))


def numbers(c, centre, h, direction):
    # Squared, bevel-ended stencils with a continuous light border.
    zero=[(-.91,.39),(-.84,.5),(-.33,.5),(-.25,.41),(-.25,-.41),
          (-.33,-.5),(-.84,-.5),(-.91,-.39),(-.91,.39),(-.84,.5)]
    five=[(.91,.5),(.25,.5),(.25,.01),(.80,.01),(.91,-.09),(.91,-.40),
          (.81,-.5),(.33,-.5),(.24,-.41),(.24,-.32)]
    for color,stroke in ((WHITE,.31),(CRIMSON,.19)):
        for path in (zero,five):
            c.line([(centre[0]+x*h*direction,centre[1]+y*h) for x,y in path],color,stroke*h)


def hatch(c, z, y, w, h, base):
    # Recessed service cover, clipped corners, fasteners and latch.
    pts=[(z+1,y),(z+w-1,y),(z+w,y+1),(z+w,y+h-1),
         (z+w-1,y+h),(z+1,y+h),(z,y+h-1),(z,y+1),(z+1,y)]
    c.fill(pts,tint(base,5))
    c.seam(pts,base)
    for a in (z+1.25,z+w-1.25):
        for b in (y+1.25,y+h-1.25):
            c.disc(a,b,.30,tint(base,-21))
    c.line([(z+w*.38,y+1.25),(z+w*.62,y+1.25)],tint(base,-23),.65)


def hull():
    c=Chart((4,192,1016,144),lambda z,y:((z+178)*2.65,(72-y)*2.65),NAVY)
    c.scale=2.65
    c.fill([(-178,72),(206,72),(206,50),(-178,50)],tint(NAVY,4))
    for i,(l,r) in enumerate(zip((-128,-106,-66,-53,-28,1,39,72,100,115,137),
                                 (-106,-66,-53,-28,1,39,72,100,115,137,156))):
        c.fill([(l,40),(l,50),(l+2,53),(r+2,53),(r,50),(r,40)],tint(NAVY,[3,0,-3,5][i%4]))
    c.line([(-122,51),(112,51),(138,46)],tint(NAVY,16),.5)
    boundary=[(-178,36),(-128,36.8),(-107,40.5),(-60,40),(20,41.5),(78,41.5),(124,35),(140,34),(161,30),(206,25)]
    c.fill(boundary+[(206,16),(-178,16)],BELLY)
    c.line(boundary,tint(BELLY,10),.55)
    for z in (-118,-106,-66,-53,-28,1,39,72,100,115,137,156,182):
        c.seam([(z,42),(z,50),(z+2,53),(z+2,69)])
        c.seam([(z,39),(z,22)],BELLY)
        for y in range(44,63,3):
            c.disc(z+.95,y,.21,tint(NAVY,25))
    # Repaint the dorsal fairing at the exhausts after the panel lines.
    c.fill([(147,34),(204,34),(204,18),(161,18),(161,30)],NAVY)
    for z in (-40,12,65):
        c.seam([(z,31),(z+3,28),(z+24,28),(z+27,31),(z+27,35),(z,35),(z,31)],BELLY)
        for i in range(6):
            c.line([(z+8+i*2,30),(z+7+i*2,33)],tint(BELLY,-27),.7)
    for z in range(-48,128,3):
        c.disc(z,42.6,.24,tint(NAVY,24))
    for z in (14,52,93):
        c.disc(z,48,2,tint(NAVY,-13))
        c.disc(z,48,1.52,tint(NAVY,8))
        c.disc(z,48,.65,NAVY)
    for z in (-50,-23,18,59,80,118):
        hatch(c,z,44,10,5.6,NAVY)
    for z in (-41,32,89):
        for i in range(5):
            c.line([(z+i*1.35,47),(z+i*1.35+.8,44)],(18,30,44),.65)
    for z in (-112,-57,29,106):
        c.line([(z,46),(z+3,46)],(157,171,183),.5)
        c.line([(z,45),(z+1.6,45)],(103,121,139),.33)
    c.fill([(-178,73),(-129,73),(-129,16),(-178,16)],WHITE)
    c.line([(-130,18),(-130,70)],(163,176,194),.48)
    c.line([(-129,18),(-129,70)],(16,25,43),.6)
    c.line([(-154,42),(-131,42)],(190,201,214),.38)
    c.line([(-120,49),(-112,49)],(93,110,134),.39)
    return c


def side_markings(c,direction,ash):
    numbers(c,(-91,45.0 if ash else 45.8),5.5 if ash else 6.8,direction)
    for z in (-79,-71):
        c.fill([(z-1.6,47),(z+1.6,47),(z,44)],(243,192,54))
        c.fill([(z-.79,46.6),(z+.79,46.6),(z,45)],(43,46,54))
        c.line([(z-1.6,43),(z+1.6,43)],(198,200,189),.35)
    c.line([(-107,48),(-102,48)],(190,200,207),.53)
    c.line([(-106,47),(-103,47)],(154,169,186),.38)


def fin(ash):
    c=Chart((700,340,320,138),lambda z,y:((z-35)*2.05,(100-y)*2.05),NAVY)
    c.scale=2.05
    leading = 91 if ash else 101
    c.fill([(leading-22,53),(leading-8,90),(111,90),(111,53)],tint(NAVY,5))
    c.line([(leading-22,53),(leading-8,90)],tint(NAVY,28),1)
    for y in range(58,90,3):
        c.disc(leading-21+(y-53)*.38,y,.26,tint(NAVY,40))
    for z in (leading-25,leading-13,leading):
        c.seam([(z,47),(z+10,92)])
    for y in (54,61,72,88):
        c.seam([(40,y),(135,y)])
    c.fill([(40,91.7),(138,91.7),(138,100),(40,100)],(169,184,204))
    c.line([(40,92),(138,92)],(208,219,229),.58)
    c.line([(40,91),(138,91)],(15,21,34),.6)
    c.line([(112,52),(112,91)],(13,22,37),.68)
    for y in range(56,91,3):
        c.disc(113,y,.22,(73,84,103))
    for r,col in ((10.25,(15,20,36)),(9.7,WHITE),(8.2,CRIMSON)):
        star=[]
        for i in range(10):
            radius=r*(.405 if i%2 else 1)
            star.append(((99 if ash else 101)+radius*sin(i*pi/5),78+radius*cos(i*pi/5)))
        c.fill(star,col)
    return c


def deck(bottom):
    base=BELLY if bottom else NAVY
    if bottom:
        c=Chart((72,102,760,82),lambda z,x:((z+178)*1.98,(38-x)*2),base)
        c.scale=2
    else:
        c=Chart((4,340,694,138),lambda z,x:((z+178)*1.80,(56-x)*2.35),base)
        c.scale=1.8
    for z in (-121,-66,-53,-28,1,39,72,100,115,137,156,182):
        c.seam([(z,0),(z,13),(z+2,15),(z+2,48)],base)
    for x in (4,13,22,30):
        c.seam([(-62 if x<16 else -17,x),(116,x),(125,x-2)],base)
        for z in range(7,115,4):
            c.disc(z,x+.95,.22,tint(base,16))
    for z in (-46,-20,12,52,84):
        hatch(c,z,4,14,7,base)
    for z in (-17,19,55,91):
        c.line([(z,24),(z+22,24)],tint(base,19),.6)
        c.line([(z,25),(z+22,25)],tint(base,-18),.45)
    for z,x in [(15,6),(44,9),(89,5),(100,24)]:
        c.disc(z,x,2.4,tint(base,-14))
        c.disc(z,x,1.9,tint(base,10))
        c.disc(z,x,.8,tint(base,-7))
    for i in range(9):
        z=62+i*1.6
        c.line([(z,15),(z-1,20)],tint(base,-14),.88)
    if bottom:
        c.fill([(143,-2),(205,-2),(205,36),(153,36),(153,8)],NAVY)
    c.fill([(-178,-2),(-129,-2),(-129,55),(-178,55)],WHITE)
    c.line([(-130,-2),(-130,55)],(163,176,194),.48)
    c.line([(-129,-2),(-129,55)],(16,25,43),.6)
    return c


def ash_wing(bottom):
    base=BELLY if bottom else NAVY
    c=Chart((1024,512 if bottom else 0,1024,512),
            lambda z,x:((z+112)*3.6,(123-x)*4),base)
    c.scale=3.6
    for front,rear,stations in [
        (lambda x:.62*x-24,lambda x:.57*x+27,[31,47,63,78,94,105,116]),
        (lambda x:1.04*x+45,lambda x:.31*x+133,[25,39,55,68,82])]:
        for i,(l,r) in enumerate(zip(stations,stations[1:])):
            outline=[(front(l),l),(front(r),r),(rear(r),r),(rear(l),l)]
            c.fill(outline,tint(base,[1,7,-2,5,0,6][i]))
            c.fill([(front(l),l),(front(r),r),(front(r)+2.4,r),(front(l)+2.4,l)],tint(base,27))
            c.fill([(rear(l)-5,l),(rear(r)-5,r),(rear(r),r),(rear(l),l)],tint(base,-8))
            c.line([(rear(l)-5,l),(rear(r)-5,r)],tint(base,-21),.55)
            for x in range(l+1,r,2):
                c.disc(front(x)+3.6,x,.21,tint(base,32))
            if i<3 and r-l>=12:
                hatch(c,front(r)+3,l+3,7,5,base)
            if not bottom and i==1:
                c.line([(front(r)+1,r),(rear(r)-6,r)],(202,162,74),.52)
            c.seam([(front(l),l),(rear(l),l)],base)
            for curve in (front,lambda x:front(x)+2.5,lambda x:.55*front(x)+.45*rear(x),rear):
                c.seam([(curve(l),l),(curve(r),r)],base)
            for x in range(l+1,r,2):
                c.disc(rear(x)-1.2,x,.20,tint(base,24))
        for x in stations[1:-1]:
            z=front(x)+.65*(rear(x)-front(x))
            c.disc(z,x-5,1.9,tint(base,-14))
            c.disc(z,x-5,1.5,tint(base,6))
            c.disc(z,x-5,.55,tint(base,-10))
    return c


def paint(model,atlas):
    ash=atlas.width==2048
    side=hull()
    reverse=Chart((340,2,175,44),lambda z,y:((z+115)*2.65,(54-y)*2.65),NAVY)
    reverse.scale=2.65
    start=side.xy((-115,54))
    reverse.img.paste(side.img,(-start[0],-start[1]))
    side_markings(side,1,ash)
    side_markings(reverse,-1,ash)
    tail=fin(ash)
    top,under=deck(False),deck(True)
    charts=[side,reverse,tail,top,under]
    if ash:
        upper,lower=ash_wing(False),ash_wing(True)
        charts.extend([upper,lower])
    for chart in charts:
        chart.paste(atlas)

    for bone in model['minecraft:geometry'][0]['bones']:
        name=bone['name']
        if 'poly_mesh' not in bone:continue
        vertical=name.startswith(('pilot_fin_', 'move_fb_rudder_'))
        wing=name.startswith(('pilot_wing_', 'move_fb_fold_', 'move_fb_tip_', 'move_fb_ail_',
                              'move_fb_flap_', 'move_fb_tail_'))
        body=name.startswith(('pilot_shell_body','pilot_intake_','pilot_fairing_','pilot_spine','move_fb_brake'))
        if not (body or vertical or (ash and wing)):continue
        m=bone['poly_mesh']
        m['uvs']=[]
        for face in m['polys']:
            points=np.array([m['positions'][k] for k,_,_ in face])
            a,b,c=points[:3]
            normal=np.cross(c-a,b-a)
            up=normal[1]/max(np.linalg.norm(normal),1e-8)
            x,y,z=points.mean(0)
            if vertical:
                chart=tail
            elif wing:
                chart=upper if up>=0 else lower
            elif ash and -112<z<-59 and abs(x)<14 and (up>.8 or x*normal[0]<0):
                # The upper and inward faces of the Ash sills are visible
                # from both seats. Keep the exterior number off the consoles.
                for corner in face:
                    corner[2]=len(m['uvs'])
                    m['uvs'].append([185.5/atlas.width,1-223.5/atlas.height])
                continue
            elif x>0 and -111.5<=points[:,2].min() and points[:,2].max()<=-59.9 and 40<=y<=50 and points[:,1].min()>38:
                chart=reverse
            elif up>.72 and y>41 and (z<-121 or z>-57):
                chart=top
            elif up<-.72 and y<41 and z<122:
                chart=under
            else:
                chart=side
            for item,(x,y,z) in zip(face,points):
                u,v=chart.project(z,abs(x) if chart in (top,under) or wing else y)
                u=max(1,min(chart.w-1,u))
                v=max(1,min(chart.h-1,v))
                item[2]=len(m['uvs'])
                m['uvs'].append([(chart.x+u)/atlas.width,1-(chart.y+v)/atlas.height])
