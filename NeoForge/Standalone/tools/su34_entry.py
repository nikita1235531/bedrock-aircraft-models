"""Fit the Su-34 entrance to the 0.15.10 shell. All coordinates in model space."""
import numpy as np
from airbrakes import load
from PIL import Image
from airframe import box, part, parts, save, root

load('su_34',None)
part('detail_access_cabin')
white=(359.5/1024,19.5/1024)*2
steel,edge,deep,trim=0x638795,0xa0b9be,0x172931,0x355360
amber=0xeab055


def block(x,y,z,w,h,d,c):
    box(x,y,z,w,h,d,c,white)


# Tread plate and the forward sill. Leave the ladder and hatch arc clear.
for j in range(10):
    block(0,2.546,-3.53-.06*j,.57,.012,.023,0x465964)
for s in (-1,1):
    block(.291*s,2.555,-3.79,.019,.012,.58,amber)
    # Enclose the side voids behind the grab rails.
    block(s*.378,3.10,-3.34,.04,1.14,1.54,0x284654)
    for z in (-2.85,-3.34,-3.83):
        block(s*.35,3.11,z,.025,.97,.45,0x406575)
        block(s*.332,3.18,z,.019,.56,.388,trim)
        block(s*.321,3.19,z,.01,.49,.343,0x507987)
        for y in (2.95,3.425):
            for dz in (-.163,.163):
                block(s*.312,y,z+dz,.01,.018,.018,edge)
        for j in range(5):
            block(s*.314,3.04+j*.037,z,.009,.018,.23,deep)
        block(s*.309,3.36,z,.02,.043,.19,deep)
        block(s*.295,3.36,z,.01,.021,.155,0xc0ebe6)
        block(s*.315,3.09,z-.233,.055,1.05,.03,steel)
    for y,c in [(2.765,steel),(2.81,deep),(3.56,deep),(3.60,steel)]:
        block(s*.318,y,-3.35,.035,.028,1.49,c)
    for z in (-3.15,-3.63,-3.99):
        block(s*.31,3.58,z,.055,.086,.024,edge)
    # Service panels, webbing and latches on each seat back.
    x=s*.252
    block(x,3.08,-4.112,.352,.96,.04,deep)
    block(x,3.12,-4.083,.315,.82,.022,trim)
    block(x,3.31,-4.066,.27,.325,.025,0x54605c)
    for j in range(4):
        block(x,3.20+.072*j,-4.048,.258,.06,.021,0x63716a)
    for a in (-1,1):
        block(x+a*.093,3.31,-4.031,.029,.347,.018,0x303d3e)
        block(x+a*.093,3.245,-4.018,.044,.049,.015,edge)
        block(x+a*.093,3.244,-4.008,.026,.026,.008,deep)
        block(x+a*.164,3.09,-4.074,.018,.92,.032,steel)
    block(x,3.024,-4.064,.26,.147,.025,deep)
    for j in range(5):
        block(x,2.977+.023*j,-4.046,.214,.009,.014,steel)
    block(x,2.81,-4.065,.248,.18,.031,0x435969)
    block(x,2.84,-4.042,.125,.043,.02,amber)
    for j in range(3):
        block(x,2.795-.017*j,-4.042,.127-j*.024,.006,.02,edge)
    block(x,3.517,-4.067,.21,.03,.025,amber)
    for j in range(4):
        block(x-.076+j*.05,3.517,-4.05,.022,.03,.01,deep)
# Overhead equipment channel, panel joints and recessed cabin lights.
block(0,3.734,-3.35,.706,.046,1.48,trim)
for z in (-2.86,-3.35,-3.84):
    block(0,3.694,z,.672,.032,.035,steel)
    block(0,3.692,z-.16,.234,.043,.135,deep)
    block(0,3.665,z-.16,.193,.013,.087,0xd5f6ee)

# Dedicate a free atlas strip to painted metal, webbing, cushions and lamp lenses.

path=root/'textures/bedrock/vehicle/su_34.png'
atlas=np.array(Image.open(path).convert('RGBA'))
rng=np.random.default_rng(34)
v,u=np.indices((64,64))
for i in range(7):
    x=320+72*i
    tile=atlas[840:904,x:x+64]
    assert not tile[:,:,3].any()
    shade=rng.integers(228,248,u.shape)
    if i==0:  # Blue-grey access plates, raised perimeter and recessed screw heads
        shade[(u%16==0)|(v%32==0)]-=25
        shade[(u%16==1)|(v%32==1)]+=9
        for offset,delta in [(0,-63),(1,14)]:
            shade[((u%16==3)&(v%8==3+offset))|((v%32==28+offset)&(u%8==4))]+=delta
        shade[(u>24)&(u<40)&(v>8)&(v<14)]-=32
    elif i==1:  # Brushed frame and worn edges
        shade+=rng.integers(-16,9,(1,64))
        shade[(u<3)|(u>60)]=255
        shade[(v%16==2)&(u%16==4)]-=44
    elif i==2:  # Woven seat padding
        shade-=((u+v)%4==0)*33+((u-v)%4==0)*14
        shade[(v%16==0)|(u%32==0)]-=46
    elif i==3:  # Strap stitching
        shade-=((v%3)==1)*35
        shade[(u%8==1)&(v%4<2)]=255
    elif i==4:
        shade[:]=255
        shade[(u%16)<2]=200
    elif i==5:  # Anti-slip treads
        shade-=((u+v)%7<2)*42+((u-v)%7<2)*30
    else:
        shade-=((u+v//2)%16<6)*158
    tile[:,:,:3]=np.clip(shade,0,255)[:,:,None]
    tile[:,:,3]=255
Image.fromarray(atlas).save(path)

for name in ('detail_access_cabin','access_liner'):
    data=np.asarray(parts[name][3],float)
    for f in data.reshape(-1,4,9):
        x,y,z=f[:,:3].mean(0)
        color=int(f[0,8])
        seat=name=='detail_access_cabin' and z<-4 and y<3.63
        if seat:
            f[:,0]=np.sign(x)*.191+(f[:,0]-np.sign(x)*.252)*.75
        material=0
        if color in (steel,edge,0x435969,0x9caab0,0xb9c3c6):material=1
        if color in (0x54605c,0x63716a):material=2
        if color==0x303d3e:material=3
        if color in (0xd5f6ee,0xc0ebe6):material=4
        if color in (0x465964,0x263745):material=5
        if color in (amber,0xe1aa40,0xe3aa45):material=6
        # The long axis follows the grain. Tiny latches use a small patch.
        axes=np.argsort(np.ptp(f[:,:3],axis=0))
        for axis,base,coord in [(axes[1],320+72*material,3),(axes[2],840,4)]:
            a=f[:,axis]
            span=np.ptp(a)
            if span>0:
                f[:,coord]=(base+1.5+(a-a.min())/span*np.clip(span*88,3,61))/1024
    parts[name][3]=data
save('su_34')

# Leave clearance for the camera between the two rear seat shells.
load('cab_su_34',None)
v=parts['pilot_seat_cockpit'][3]
inner=(np.abs(v[:,0])<.01)&(v[:,2]>-4.30)&(v[:,2]<-4.12)
assert inner.any()
v[inner,0]=np.sign(v[inner,0])*.054
save('cab_su_34')
