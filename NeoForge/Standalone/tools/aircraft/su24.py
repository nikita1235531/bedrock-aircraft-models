"""Bake the Su-24M airframe: tools/aircraft/su24.py writes su_24m.mesh and both liveries.

Outline follows the three-view drawing, 20 pixels per metre. The cabin, canopy, exhaust petals, wheels
and parachute come from the previous airframe and are fitted to the new hull. Run from any directory.
"""
import math, sys
from meshkit import *
import meshkit
from su24_paint import paint

OFFSET = (0, .17, -1.08)                 # metres. Puts the seats where CockpitSeat expects them.
REV = 'a630d36'
P = lambda x, y, z: tuple((V(x, y, z)-OFFSET)*20)    # blocks to pixels
old = Donor('su_24m', ('su_24m', 'su_24m_ua'), REV)

root = Bone('su24m', '', P(0, 2.67, 0))
hull = Bone('pilot_shell_body', root)
spine = Bone('pilot_spine', root)
fin_ = Bone('pilot_fin_r', root)
extra = Bone('detail_access', root)
mast = Bone('pitot_mast', root)
BN = {}
for s, S in ((1, 'r'), (-1, 'l')):
    BN['intake', s] = Bone('pilot_intake_'+S, root)
    BN['glove', s] = Bone('pilot_wing_'+S, root)
def both(m, k): return m.mirror(BN[k, -1])

# Openings: x0 x1 z0 z1. Wheel wells match LandingGear, the brake sits ahead of them.
well = lambda x, w, a, b: (P(x-w, 0, 0)[0], P(x+w, 0, 0)[0], P(0, 0, a)[2], P(0, 0, b)[2])
MAIN = .80, .408, -.10, 2.39
NOSE = 0, .301, -6.87, -4.19
BRAKE = .75, .40, -1.86, -.26
# ---------------------------------------------------------------- fuselage
nose=[(-205,[(.8,40.6),(1.6,40),(1.6,38.8),(.8,38.2)]),(-190,[(3.4,46),(6.4,43),(6.4,36.8),(3.4,33.8)]),(-170,[(6,52),(11.6,47),(11.6,35),(6,30)]),(-150,[(8,56),(15.2,50),(15.2,34),(8,27.8)]),(-136,[(10,58),(16.8,52),(16.8,34),(10,27.3)])]
Mesh('radome',hull).loft([full(h,z) for z,h in nose],cap0='metal')
fw=[(-136,nose[-1][1]),(-126,[(15.6,58.8),(17.6,53),(17.2,34),(10,27.3)]),(-122,[(16.9,59),(17.6,53),(17.2,34),(10,27.3)]),(-84,[(16.9,59),(17.6,53),(17.2,34),(10,27.3)]),(-40,[(15.4,60),(17.2,54),(17.2,34),(10,27.3)])]
F=[full(h,z) for z,h in fw];m=Mesh('forward',hull)
for k,(a,b) in enumerate(zip(F,F[1:])):
    for i in range(8):
        j=(i+1)%8
        if i==7 and k==2 or i==3 and k: continue      # cockpit opening, belly
        m.f(a[i],a[j],b[j],b[i])
NOSE_BELLY=[(-10,27.3,-126),(10,27.3,-126),(10,27.3,-40),(-10,27.3,-40)]
Mesh('belly',hull).cut(NOSE_BELLY,[well(*NOSE)])
c=Mesh('cabin_wall',hull,'inner')
c.f((-16.6,51,-84.2),(16.6,51,-84.2),(16.6,59.2,-84.2),(-16.6,59.2,-84.2))
c.f((16.6,51,-121.6),(-16.6,51,-121.6),(-16.6,58.9,-121.6),(16.6,58.9,-121.6))
for s in(1,-1):
    q=[(s*16.7,51,-121.6),(s*16.7,51,-84.2),(s*16.7,59,-84.2),(s*16.7,59,-121.6)];c.f(*(q if s>0 else q[::-1]))
bd=[(-40,[(26,60.5),(28.7,58),(28.7,32.5),(26,29.5),(10,27.3)]),(-18,[(25,63),(28.7,60.5),(28.7,32.5),(25.6,28),(17,28)]),(0,[(25,64),(28.7,60.5),(28.7,32.5),(25.6,28),(17,28)]),(110,[(25,64),(28.7,60.5),(28.7,32.5),(25.6,28),(17,28)]),(182,[(25,64),(28.7,60),(28.7,35),(25,30.5),(17,30.5)])]
F=[full(h,z) for z,h in bd];m=Mesh('centre',hull)
for k,(a,b) in enumerate(zip(F,F[1:])):
    for i in range(10):
        j=(i+1)%10
        if k in(1,2) and i in(3,4,5): continue
        m.f(a[i],a[j],b[j],b[i])
m.f(*F[0][::-1])
MAIN_BELLY=[(-25.6,28,-18),(25.6,28,-18),(25.6,28,110),(-25.6,28,110)]
Mesh('belly',hull).cut(MAIN_BELLY,[well(s*w[0],*w[1:]) for w in(MAIN,BRAKE) for s in(1,-1)])
# Behind the wing the box melts into two round nacelles that hug the exhaust petals.
TL=[(182,[(5,64),(14,64),(25,64),(28.7,60),(28.7,35),(25,30.5),(14,30.5),(5,30.5)]),(196,[(4,63),(13,63.4),(22.6,61.2),(26.8,55.8),(26.8,41.6),(22,35),(12.5,33.4),(4,33.6)]),(210,[(2,57),(10,59.6),(19,57),(23,53),(23,45),(19,40.4),(10,38.2),(2,41)])]
Mesh('tail_fuselage',hull).loft([full(h,z) for z,h in TL])
EX,EY,NS=12.2,49,8
for s in(1,-1):
    A=[octo(s*EX,EY,r,z,NS) for r,z in((12.6,184),(14.4,194),(14.4,205),(14,213),(13.3,220),(12.2,220.4),(12.2,216))]
    m=Mesh('nacelle',hull,'nacelle',s);m.loft(A[:5]);m.loft(A[4:],mats=['lip']*NS)
Mesh('tail_keel',hull,'skin').loft([octo(0,yy,r,z) for yy,r,z in((33.6,1,180),(35.2,3.4,194),(37.4,4.2,212),(38.6,3,228),(39.2,1,234))],cap0='skin',cap1='skin')
sp=[(-84,8.2,73.2,14.9,66.8,16.6,59),(-61,8.8,74,15,67,16.6,58.5),(-35,8.5,73.6,13.5,67.5,16.5,60),(0,7.5,72.4,11,68.5,15,63.5),(60,6,71,9,68,13,63.7),(113,5,70.2,7.5,67.4,11,63.7),(190,4,69.7,6,67,9,62),(222,3.5,69,5.5,66,7,61)]
Mesh('spine',spine).loft([full([(a,b),(c_,d),(e,f)],z) for z,a,b,c_,d,e,f in sp],cap0='inner',cap1='skin')
# ---------------------------------------------------------------- intakes
o=[(18,60.5),(18,29.5),(26,29.5),(28.7,32.5),(28.7,58),(26,60.5)];i_=[(19,59.3),(19,30.7),(25.4,30.7),(27.6,33),(27.6,57.4),(25.4,59.3)]
zf=lambda x,y:-66+(x-18)*1.0+(60.5-y)*.12
I=Mesh('intake',BN['intake',1],side=1)
O0=[(x,y,zf(x,y)) for x,y in o];O1=[(x,y,-42) for x,y in o];N0=[(x,y,zf(x,y)) for x,y in i_];N1=[(x,y,-42.1) for x,y in i_]
for k in range(6):
    j=(k+1)%6;I.f(O0[k],O0[j],O1[j],O1[k]);I.f(N0[j],N0[k],N1[k],N1[j],mat='duct');I.f(O0[j],O0[k],N0[k],N0[j],mat='pyl')
I.f(*N1[::-1],mat='duct')
both(I,'intake')
both(box('intake_diverter',BN['intake',1],(16.6,33,-60),(18.1,60.3,-41),'skin',1),'intake')
# ---------------------------------------------------------------- wing glove + fence
G=Mesh('wing_glove',BN['glove',1],'wing',1)
T=[(26,63.4,-6),(34,63.2,16),(51.5,62.6,62),(52,62.4,98),(26,63.4,113)];B=[(x,57.4 if x<40 else 57,z) for x,y,z in T]
L=[(26,60.2,-22),(53,59.6,51.5)]
G.f(T[0],T[4],T[1]);G.f(T[1],T[4],T[3],T[2]);G.f(B[0],B[1],B[4]);G.f(B[1],B[2],B[3],B[4])
G.f(L[0],T[0],T[1],mat='le');G.f(L[0],T[1],T[2],L[1],mat='le');G.f(L[0],B[1],B[0],mat='le');G.f(L[0],L[1],B[2],B[1],mat='le')
G.f(L[1],T[2],T[3],B[3],mat='slot');G.f(L[1],B[3],B[2],mat='slot');G.f(T[3],T[4],B[4],B[3],mat='wing')
both(G,'glove')
# ---------------------------------------------------------------- moving wings (rest = 16 deg)
zL=lambda x:51+(x-53)*.2867
zT=lambda x:109+(x-42)*.015
yc=lambda x:60-max(0,x-42)*.0787
TH=lambda x:2.3-(x-33)/143.4*1.35
prof=lambda c:float(np.interp(c,[0,.13,.4,.72,1],[.16,.74,1,.72,.14]))
def wp(m,xs,cs):
    f=lambda x,z,h:(x,yc(x)+h,z)
    return m.slab([(x,[zL(x)+(zT(x)-zL(x))*c for c in cs],[TH(x)*prof(c) for c in cs]) for x in xs],f)
H=lambda x,c,dy=0:(x,yc(x)+dy,zL(x)+(zT(x)-zL(x))*c)
CUT=136                                  # the tip panel breaks off at 6.8 m
def hang(name,parent,p,q=None):
    p=V(*p) if q is None else (V(*p)+V(*q))/2
    return Bone(name,parent,p)
def scar(bone,x,z,r,level):
    c_=(z-zL(x))/(zT(x)-zL(x));h=TH(x)*prof(c_)
    for t in(1,-1):
        m=Mesh('scar',bone,'scar%d'%level,1);q=[(x-r,yc(x-r)+t*(h+.35),z-r),(x-r,yc(x-r)+t*(h+.35),z+r),(x+r,yc(x+r)+t*(h+.35),z+r),(x+r,yc(x+r)+t*(h+.35),z-r)]
        m.F.append(([V(*p) for p in(q if t>0 else q[::-1])],m.mat))
for s,S in((1,'r'),(-1,'l')):
    # The hinge line keeps the station at the glove edge in place while the panel sweeps.
    flex=Bone('move_fb_flex_'+S,root,P(s*2.56,3.0,1.44));span=Bone('move_fb_span_'+S,flex,flex.pivot);w=Bone('move_fb_sweep_'+S,span,flex.pivot)
    tip=Bone('move_fb_break_'+S,w,(0,0,0));BN['w',s],BN['tip',s]=w,tip;Bone('move_fb_ail_'+S,w,(s*120,55,105))
    def flip(m):
        if s<0: b=m.g;b.ch.remove(m);m=m.mirror(b)
        return m
    def add(name,g,xs,cs,mt='wing'):
        m=Mesh(name,g,mt,1);wp(m,xs,cs);return flip(m)
    at=lambda p:(s*p[0],p[1],p[2])
    def tongue(g,p,q,c0,c1):
        # Buried lip that keeps the slot closed while the surface is deflected.
        a,b=sorted((c0,c1));m=Mesh('lip',g,'slot',1)
        m.slab([(x,[zL(x)+(zT(x)-zL(x))*c for c in(a,b)],[TH(x)*prof(c)*(.80 if c==c0 else .45) for c in(a,b)]) for x in(p+.4,q-.4)],lambda x,z,h:(x,yc(x)+h,z));flip(m)
    add('wing_root',w,(38,42,55),(0,.13,.4,.72,1));add('wing_panel',w,(55,CUT),(.13,.4,.72))
    add('wing_panel',tip,(CUT,159),(.13,.4,.72));add('wing_tip',tip,(159,173),(.13,.4,.72,1));add('wing_tip_edge',tip,(173,176.4),(.2,.45,.72,.97),'le')
    for k,(p,q) in enumerate(((54.6,94),(94,CUT),(CUT,173))):
        g=hang(f'move_fb_slat_{k}_{S}',tip if k==2 else w,at(H(p,.13)),at(H(q,.13)));add('slat',g,(p,q),(0,.13),'le');tongue(g,p,q,.125,.185)
    for n,p,q in(('move_fb_flap_',55,105),('move_fb_flap_1_',105,CUT),('move_fb_flap_2_',CUT,159)):
        g=hang(n+S,tip if p>=CUT else w,at(H(p,.72)),at(H(q,.72)));add('flap',g,(p,q),(.72,.86,1));tongue(g,p,q,.725,.66)
    for k,(p,q) in enumerate(((60,92),(93,125))):
        g=hang(f'move_fb_spoiler_{k}_{S}',w,at(H(p,.5,TH(p)*.92)),at(H(q,.5,TH(q)*.92)))
        m=Mesh('spoiler',g,'spoil',1);m.slab([(x,[zL(x)+(zT(x)-zL(x))*c for c in(.5,.7)],[.3,.3]) for x in(p,q)],lambda x,z,h:(x,yc(x)+h+.25+TH(x)*float(np.interp((z-zL(x))/(zT(x)-zL(x)),[.4,.72],[1,.72])),z));flip(m)
    g=Bone('move_fb_tip_'+S,tip,(0,0,0));box('nav_light',g,(s*174,yc(175)-.8,86.5),(s*177,yc(175)+.8,91),'green' if s>0 else 'red',s)
    g=Bone('nav_lens_'+S,g,(0,0,0));box('nav_lens',g,(s*176.6,yc(175)-.5,87),(s*177.4,yc(175)+.5,90.5),'green' if s>0 else 'red',s)
    for k,(x,z) in enumerate(((73,80),(112,86),(154,90))):
        for level in(1,2):
            g=Bone(f'move_fb_scar{k}_{level}_{S}',tip if k==2 else w,(0,0,0));n0=len(g.ch);scar(g,x,z,5 if level==1 else 9,level)
            if level==2: scar(g,x+7,z+9,4,1)
            for m in g.ch[n0:]: flip(m)
    # Open wing box behind a lost tip
    g=Bone('move_fb_breakcap_'+S,w,(0,0,0));m=Mesh('cap',g,'torn',1);x=CUT+.05;cs=(0,.13,.4,.72,1)
    top=[(x,yc(x)+TH(x)*prof(c_),zL(x)+(zT(x)-zL(x))*c_) for c_ in cs];low=[(x,2*yc(x)-y,z) for _,y,z in top]
    for i in range(4): m.f(top[i],top[i+1],low[i+1],low[i])
    flip(m);g=Bone('move_fb_breakcap_torn_'+S,w,(0,0,0));m=Mesh('shards',g,'torn',1)
    for c_,d,l in((.2,.05,5),(.38,.07,3),(.55,.05,6),(.8,.06,4)):
        a,b=H(CUT,c_,TH(CUT)*prof(c_)*.8),H(CUT,c_+d,TH(CUT)*prof(c_)*.8);e=H(CUT+l,c_+d*.4,.2);m.f(a,b,e);m.f(e,b,a)
    flip(m)
# ---------------------------------------------------------------- tailplanes
tl=lambda x:137+(x-28.7)*1.463
for s,S in((1,'r'),(-1,'l')):
    g=Bone('move_fb_tail_'+S,root,(s*24,55,194))
    m=Mesh('stabilizer',g,'tail',1);rows=[]
    for x in(20,28.7,72,82):
        a=tl(x);b=222+(x-24)*.125 if x<=72 else 218;h=1.9-(x-20)/62*1.2;rows.append((x,[a,a+(b-a)*.09,a+(b-a)*.55,b],[.25,h*.62,h,.25]))
    m.slab(rows,lambda x,z,h:(x,55+h,z))
    if s<0: g.ch.remove(m);m.mirror(g)
# ---------------------------------------------------------------- fin, rudder, ventral fins
fl=lambda y:113+(y-69)*1.873
ft=lambda y:222+(y-72)*.469
fh=lambda y:191+(y-75)*.881
fth=lambda y:2.1-(y-66)/58*1.3
fmp=lambda y,z,h:(h,y,z)
def fin(n,g,ys,ends,mt='fin'):
    rows=[]
    for y in ys:
        a,b=ends(y);full_=[a,a+7,a+(b-a)*.5,b];rows.append((y,full_,[.3,fth(y)*.7,fth(y),fth(y)*.62 if b<ft(y)-1 else .3]))
    return Mesh(n,g,mt).slab(rows,fmp)
fin('fin_root',fin_,(66,75),lambda y:(fl(max(y,69)),ft(y)));fin('fin_mid',fin_,(75,113.5),lambda y:(fl(y),fh(y)-.2));fin('fin_tip',fin_,(113.5,122),lambda y:(fl(y),ft(y)));
Mesh('fin_cap',fin_,'fin').slab([(122,[fl(122),fl(122)+7,ft(122)],[.3,.7,.3]),(124,[219,224,241],[.2,.5,.2])],fmp)
r=Bone('move_fb_rudder_r',root,(0,94.3,fh(94.3)))
Mesh('rudder',r,'fin').slab([(y,[fh(y)+.2,ft(y)],[fth(y)*.62,.25]) for y in(75.4,113.2)],fmp)
V_=Mesh('ventral_fin',BN['glove',1],'fin',1);V_.slab([(32,[106,114,178],[.4,1.2,.4]),(18,[118,124,169],[.3,.7,.3])],lambda y,z,h:(21+(32-y)*.27+h,y,z));both(V_,'glove')
# ---------------------------------------------------------------- brake chute, small details
Mesh('brake_chute',spine,'skin').loft([octo(0,yy,r,z) for yy,r,z in((69.2,2.8,172),(69.3,6.2,190),(69.3,6.6,230))],cap0='skin')
Mesh('brake_chute_cap',spine,'dome').loft([octo(0,69.3,r,z) for r,z in((6.6,230),(7.1,230.2),(7.1,233),(6.6,233.2),(6.6,236),(4.6,239.6))],cap1='dome')
Mesh('tail_bullet',fin_,'pyl').loft([octo(0,78,r*1.15,z,4) for r,z in((.8,214),(1.7,222),(1.7,238),(.6,246))],cap0='pyl',cap1='pyl')
Mesh('tail_bullet_low',spine,'pyl').loft([octo(0,61,r*1.15,z,4) for r,z in((1.3,216),(1.4,232),(.5,238))],cap0='pyl',cap1='pyl')
Mesh('pitot',mast,'metal').loft([octo(0,39.4,r,z,4) for r,z in((.35,-228),(.6,-218),(1.1,-204))],cap0='dark')
box('pitot_vane',mast,(-2.2,39.2,-221),(2.2,39.6,-218.5),'metal');box('pitot_vane',mast,(-.2,37.2,-221),(.2,41.6,-218.5),'metal')
Mesh('refuel_probe',extra,'skin').loft([full([(1,60),(1.7,59),(1.7,57)],-142),full([(1.3,62.4),(2,60.5),(2,57)],-138),full([(1.2,62),(2,60.5),(2,57)],-131)],cap0='dark',cap1='dark')
Mesh('kaira_window',extra,'white').loft([full([(4,27.5),(4.5,25.6),(3,24)],-137),full([(4.5,27.5),(5,24.6),(3.6,22.4)],-132),full([(4.5,27.5),(5,24.4),(3.6,22.4)],-126),full([(2,27.5),(2,27),(1,26)],-118)],cap0='lens',cap1='white')
_=box('aoa_vane',extra,(17,47,-121),(22,47.5,-119),'frame',1);_.mirror(extra);_=box('aoa_vane',extra,(21,46,-122.5),(21.6,48.6,-117.5),'frame',1);_.mirror(extra)
box('nose_antenna',extra,(-.4,24,-140),(.4,28,-135),'white')
Mesh('spine_scoop',spine,'skin').loft([full([(1.8,75.4),(3.2,74),(3.2,70)],14),full([(2,76),(3.4,74.2),(3.4,69)],22),full([(1.6,74.4),(2.8,73),(2.8,68)],40),full([(.4,70.8),(.8,70.4),(1,68)],50)],cap0='duct',cap1='skin')
D=Mesh('deck_scoop',spine,'skin',1);D.loft([[(20.5-w,63.5,z),(20.5+w,63.5,z),(20.5+w*.6,63.5+h,z),(20.5-w*.6,63.5+h,z)] for z,w,h in((86,2,3.2),(94,2.4,3.6),(110,1.9,2.6),(120,.5,.9))],cap0='duct',cap1='skin');D.mirror(spine)
Mesh('sensor_dome',extra,'dark').loft([[(x*q,71+h,-26+zz*q) for x,zz in((-1,-2.4),(-2.4,-1),(-2.4,1),(-1,2.4),(1,2.4),(2.4,1),(2.4,-1),(1,-2.4))][::-1] for q,h in((1,0),(1,1.8),(.5,2.7))],cap0='dark',cap1='dark').orient()
box('spine_beacon',extra,(-.8,71.6,-2.4),(.8,73.6,-.4),'red');box('antenna_blade',extra,(-.3,72.5,-66),(.3,80.5,-62),'frame',rot=[-18,0,0])
for zz in(150,162): _=box('engine_vent',extra,(28.4,50,zz),(29.4,55,zz+8),'dark',1);_.mirror(extra)
Mesh('gun_fairing',extra,'white',1).loft([[(x,y,z) for x,y in((7,28),(8,yb),(13,yb),(14,28))] for z,yb in((-60,27),(-52,24),(-30,24),(-21,27.6))],cap0='white',cap1='white')
box('gun_barrels',extra,(9,24.8,-67),(12,26.6,-58),'dark',1)
Mesh('camera_fairing',extra,'white',-1).loft([[(x,y,z) for x,y in((-14,28),(-13,yb),(-8,yb),(-7,28))] for z,yb in((-60,27),(-50,24.6),(-30,24.6),(-21,27.6))],cap0='white',cap1='white')
Mesh('fin_fillet',fin_,'fin').loft([full([(.25,69.8),(.5,69)],84),full([(.6,73.6),(1.5,69)],108),full([(.9,79),(2,69)],130)],cap0='fin',cap1='fin')
Mesh('fin_bullet',fin_,'white').loft([octo(0,80.5,r*1.15,z,4) for r,z in((1.2,124),(2.1,128),(2.1,146),(.7,156))],cap0='dark',cap1='white')
Mesh('fin_strip',fin_,'white').slab([(113.6,[196,204,238,243],[.4,2.8,2.6,.5]),(115.4,[199,207,239,244],[.4,2.8,2.6,.5])],fmp)
box('fin_light',fin_,(-.8,112,240.5),(.8,114,243),'white')
# ---------------------------------------------------------------- wheel wells, covers, legs
ROOF=2.70
def bay(leg,poly,row):
    """Open box above the belly and two hinged covers. Closed covers carry the paint of the belly."""
    x,wd,z0,z1=row;y=poly[0][1]/20+OFFSET[1];X=leg*x;a,b=X-wd,X+wd
    m=Mesh('bay',Bone(f'gear_well_{leg}'),'bay');q=lambda u,h,z:P(u,h,z)
    m.f(q(a,ROOF,z0),q(b,ROOF,z0),q(b,ROOF,z1),q(a,ROOF,z1))
    for (u,z),(v,w) in(((a,z0),(b,z0)),((b,z0),(b,z1)),((b,z1),(a,z1)),((a,z1),(a,z0))): m.f(q(u,y,z),q(v,y,w),q(v,ROOF,w),q(u,ROOF,z))
    for side in(-1,1):
        hx=X+side*wd;g=Bone(f'move_fb_door_{leg}_0_{side}','',P(hx,y,(z0+z1)/2));lo,hi=sorted((X+side*.004,hx-side*.004));e=.006
        skin_=[P(lo,y,z0+e),P(hi,y,z0+e),P(hi,y,z1-e),P(lo,y,z1-e)];m=Mesh('cover',g,'skin');m.F.append(([V(*p) for p in skin_],'skin'));m.src[0]=[V(*p) for p in poly]
        box('cover_back',g,P(lo,y,z0+e),P(hi,y+.035,z1-e),'cover',skip='D')
bay(0,NOSE_BELLY,NOSE)
for leg in(-1,1): bay(leg,MAIN_BELLY,MAIN)
def bar(b,p,q,w,d,mat_='gear'):
    """Square bar between two points in blocks. w across, d along the airframe."""
    p,q=V(*p),V(*q);a=(q-p)/np.linalg.norm(q-p);v=V(0,0,1)-a*a[2];v/=np.linalg.norm(v);u=np.cross(a,v)
    ring=lambda c:[P(*(c+u*w*i/2+v*d*j/2)) for i,j in((-1,-1),(1,-1),(1,1),(-1,1))]
    return Mesh('bar',b,mat_).loft([ring(p),ring(q)],cap0=mat_,cap1=mat_).orient()
def wheel(b,x0,x1,y,z,r):
    """Eight-sided tyre with a flat tread and a recessed green hub."""
    x0,x1=sorted((x0,x1));k=.022
    ring=lambda x,q:[P(x,y+q*math.sin(2*math.pi*(i+.5)/8),z+q*math.cos(2*math.pi*(i+.5)/8)) for i in range(8)]
    A=[(x0+k,.56),(x0,.62),(x0,.86),(x0+.04,1),(x1-.04,1),(x1,.86),(x1,.62),(x1-k,.56)];m=Mesh('tyre',b,'tire')
    R=[ring(x,r*q) for x,q in A]
    for i,(p,q) in enumerate(zip(R,R[1:])): m.loft([p,q],mats=['strut' if i in(0,6) else 'tire']*8)
    m.f(*R[0][::-1],mat='hub');m.f(*R[-1],mat='hub');m.orient()
    for x,t in((x0+k,-1),(x1-k,1)): box('cap',b,P(x+t*.03,y-r*.17,z-r*.17),P(x,y+r*.17,z+r*.17),'strut',skip='EW'[t>0])
def leg_bones(leg,hinge,axle):
    g=Bone(f'move_gear_{leg}',root,P(*hinge));return g,Bone(f'move_fb_strut_{leg}',g,g.pivot),Bone(f'move_fb_bogie_{leg}',g,P(*axle))
# Main legs: 950x300 tyres, 3.31 m track. They swing forwards into the hull.
for s in(1,-1):
    h,x=(s*.80,1.76,1.995),(s*1.65,.475,1.995);g,st,bo=leg_bones(s,h,x);w=Bone(f'move_fb_wheel_{s}',bo,bo.pivot)
    t=lambda f,dz=0:tuple(V(*h)+(V(*x)-V(*h))*f+V(0,0,dz))
    bar(st,t(-.04),t(.52),.17,.19);bar(st,t(.52),t(1.0),.115,.125,'strut');bar(st,t(.46),t(.55),.21,.23,'metal')
    bar(st,t(.10,-.46),t(.60,-.06),.08,.08,'strut');bar(st,t(.10,-.46),t(-.02,-.02),.07,.07)       # drag brace
    bar(st,t(.56,.09),t(.74,.20),.07,.045,'metal');bar(st,t(.74,.20),t(.93,.08),.07,.045,'metal')     # torque link
    bar(st,t(.05,.12),t(.42,.12),.035,.035,'frame')                                                    # hydraulic line
    bar(bo,(x[0]-.09,x[1],x[2]),(x[0]+.09,x[1],x[2]),.17,.17,'strut')
    for q in(1,-1): wheel(w,x[0]+q*.03,x[0]+q*.33,x[1],x[2],.50)
# Nose leg: 660x200 tyres and a mudguard. It swings aft under the cabin.
h,x=(0,2.10,-6.48),(0,.33,-6.48);g,st,bo=leg_bones(0,h,x);w=Bone('move_fb_wheel_0',bo,bo.pivot)
bar(st,(0,2.12,-6.48),(0,1.10,-6.48),.15,.16);bar(st,(0,1.10,-6.48),(0,.33,-6.48),.09,.10,'strut');bar(st,(0,1.16,-6.48),(0,1.04,-6.48),.19,.20,'metal')
bar(st,(0,2.02,-6.08),(0,1.20,-6.42),.07,.07,'strut');bar(st,(0,.98,-6.42),(0,.78,-6.31),.07,.04,'metal');bar(st,(0,.78,-6.31),(0,.52,-6.42),.07,.04,'metal')
box('leg_cover',st,P(-.17,1.02,-6.60),P(.17,1.56,-6.575),'white')
for s in(1,-1): bar(st,(s*.12,1.14,-6.50),(s*.12,.70,-6.50),.03,.04,'frame')
L=Bone('move_fb_lenses',st,(0,0,0))
for s in(1,-1): box('lamp',st,P(s*.06,.90,-6.60),P(s*.17,1.01,-6.50),'frame',skip='N');box('lens',L,P(s*.07,.91,-6.604),P(s*.16,1.0,-6.598),'lamp',skip='SEWUD')
bar(bo,(-.05,.33,-6.48),(.05,.33,-6.48),.12,.12,'strut')
for q in(1,-1): wheel(w,q*.02,q*.22,.33,-6.48,.348)
for (y0,z0),(y1,z1) in zip([(.70,-6.30),(.56,-6.13),(.33,-6.095)],[(.56,-6.13),(.33,-6.095),(.16,-6.16)]):      # mudguard follows the tread
    for a,c,mt in((-.235,.235,'white'),): Mesh('guard',bo,mt).f(P(a,y0,z0),P(c,y0,z0),P(c,y1,z1),P(a,y1,z1)).f(P(a,y1,z1+.012),P(c,y1,z1+.012),P(c,y0,z0+.012),P(a,y0,z0+.012))
for s in(1,-1): bar(bo,(s*.245,.33,-6.48),(s*.245,.42,-6.10),.02,.05,'white')
for s,S in((1,'r'),(-1,'l')):          # speed brakes
    x0,x1,z0,z1=well(s*BRAKE[0],*BRAKE[1:]);r_=Bone('brake_recess_'+S,root);m=Mesh('recess',r_,'recess')
    y,t=28,31;m.f((x0,t,z0),(x1,t,z0),(x1,t,z1),(x0,t,z1))
    for a,b in(((x0,z0),(x0,z1)),((x0,z1),(x1,z1)),((x1,z1),(x1,z0)),((x1,z0),(x0,z0))): m.f((a[0],y,a[1]),(b[0],y,b[1]),(b[0],t,b[1]),(a[0],t,a[1]))
    g=Bone('move_fb_brake_lower_'+S,BN['intake',s],(0,28,z0));m=Mesh('brake',g,'skin');m.F.append(([V(x0+.1,28,z0),V(x1-.1,28,z0),V(x1-.1,28,z1),V(x0+.1,28,z1)],'skin'));m.src[0]=[V(*p) for p in MAIN_BELLY]
    box('brake_back',g,(x0+.1,28.02,z0),(x1-.1,28.9,z1),'white',s,skip='D');box('brake_ram',g,(s*14,28.9,z0+12),(s*16,30.4,z0+20),'strut',s,skip='D')
# ---------------------------------------------------------------- cabin, canopy, exhaust, parachute
CABIN=('move_fb_dashboard','pilot_panel','pilot_seat','pilot_side_consoles','seat_left','console_left','seat_right','console_right','instrument_deck','move_fb_dials','move_fb_displays',
 'move_fb_stick_left','move_fb_pedal_left-1','move_fb_pedal_left1','move_fb_power_left','move_fb_stick_right','move_fb_pedal_right-1','move_fb_pedal_right1','move_fb_power_right',
 'move_fb_ready','move_fb_gear','move_fb_warn','move_fb_panel_trim','move_fb_switches','instrument_hardware','instrument_gauge_panel','move_fb_gauge_speed_l','move_fb_gauge_power_l','move_fb_gauge_speed_r','move_fb_gauge_power_r',
 'fixed_glass','windscreen_frame','seal_fixed_glass','move_boarding_0','move_boarding_1')
# Nothing of the cabin may reach into the nose wheel bay below its floor.
floor=lambda q:np.stack([q[:,0],np.maximum(q[:,1],ROOF+.02),q[:,2]],1)
for n in CABIN: old.take(n,shape=floor if n=='pilot_panel' else None)
HOOD=lambda s:(s*.40,3.62,-5.24)         # both halves open upwards about the rear arch
for n,s in(('move_fb_canopy',1),('move_fb_canopy_right',-1)):
    old.take(n,pivot=HOOD(s))
    for k in('door_glass_','door_frame_','seal_door_glass_'): old.take(k+('left' if s>0 else 'right'))
DZ=.47
for s,S in((1,'r'),(-1,'l')):
    # Eight flat petals. Bone names drive the animated aperture and the glow.
    for n in('move_fb_nozzle_','move_fb_jet_'): old.take(n+S,(s*.01,-.01,DZ))
    g=Bone('pilot_rim_'+S,'move_fb_nozzle_'+S,(0,0,0));q=lambda R,z:octo(s*EX,EY,R,z,NS)
    Mesh('collar',g,'petal',s).loft([q(12.6,215.5),q(12.9,223)]);Mesh('petals',g,'petal',s).loft([q(12.9,223),q(12.4,223.4),q(12.2,230),q(10.9,238.5)])
    Mesh('lip',g,'lipmetal',s).loft([q(10.9,238.5),q(9.9,238.7)]);d=Mesh('throat',g,'nozin',s).loft([q(9.9,238.7),q(9.3,226)])
    k=Bone('rim_back_'+S,g,(0,0,0));Mesh('burner',k,'burn',s).f(*q(9.3,226))
    k=Bone('detail_pilot_rim_'+S,g,(0,0,0));ring=octo(s*EX,EY,1,0,NS)
    for i in range(NS):                                   # actuator covers over the seams
        a_=2*math.pi*(i+.5)/NS;ca,sa=math.cos(a_),math.sin(a_);t=V(-sa,ca,0)*.55;c0,c1=V(s*EX+ca*12.6,EY+sa*12.6,223.6),V(s*EX+ca*11.0,EY+sa*11.0,237.6);o=V(ca,sa,0)*.5
        m=Mesh('link',k,'lipmetal',s);m.f(c0-t+o,c0+t+o,c1+t+o,c1-t+o);m.f(c0-t+o,c1-t+o,c1-t-o,c0-t-o);m.f(c0+t+o,c0+t-o,c1+t-o,c1+t+o);m.f(c1-t+o,c1+t+o,c1+t-o,c1-t-o)
old.take('detail_drag_chute',(0,.315,.72))
# ---------------------------------------------------------------- pylons: heavy glove rail, two on the swivelling panel
STATIONS=[(2.21,2.14,.70),(5.60,2.283,2.98),(4.10,2.44,2.62)]
# Height of the original store above its anchor (Weapon.rail), pylon depth, rail length
RAILS=[(.302,.63,1.62),(.119,.43,1.20),(.085,.44,1.08)]
def pylon(b,s,x,y,z,rail,depth,length):
    base=y+rail;q=lambda dx,h,dz:P(s*x+dx,h,z+dz);L=length
    def ring(h,w,a,e): return [q(-w,h,a+w*1.5),q(0,h,a),q(w,h,a+w*1.5),q(w,h,e-w),q(0,h,e),q(-w,h,e-w)]
    m=Mesh('pylon',b,'pylon',s);A=[ring(base+.05,.062,-L*.46,L*.36),ring(base+depth*.5,.075,-L*.40,L*.35),ring(base+depth,.082,-L*.33,L*.34)]
    for a,c in zip(A,A[1:]):
        for i in range(6): j=(i+1)%6;m.f(a[i],c[i],c[j],a[j])
    m.f(*A[0]);m.orient()
    box('shoe',b,q(-.075,base+.02,-L*.48),q(.075,base+.06,L*.42),'pylon',s);box('rail',b,q(-.05,base-.018,-L*.50),q(.05,base+.022,L*.50),'metal',s)
    for t in(-.27,.22): box('clamp',b,q(-.09,base-.018,L*t-.04),q(.09,base+.062,L*t+.04),'gear',s)
for i,(x,y,z) in enumerate(STATIONS):
    for s,S in((1,'r'),(-1,'l')):
        arm=('inner','outer','mid')[i]
        Bone(f'move_fb_{arm}_{S}','move_fb_flex_'+S,(s*x,y,z),blocks=True);pylon(Bone(f'move_fb_pylon_{i}_{S}',f'move_fb_{arm}_{S}',(s*x,y,z),blocks=True),s,x,y,z,*RAILS[i])
if __name__=='__main__': save('su_24m',('su_24m','su_24m_ua'),paint,OFFSET)
