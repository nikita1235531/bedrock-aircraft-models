"""Rebuild the KAB-500S game mesh, wrapped skin and two inventory views."""
from math import cos, sin, tau
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from airframe import A, part, box, bridge, cap, plate, root, save, face, tube, parts, smooth_shell

SIZE = 512
WHITE = 0xffffff
SKIN = root/'textures'
# Separate rectangular charts for the barrel, glass, tail cap and both fins.
# The origin stays white for untextured hardware and the rack.
def atlas():
    rng = np.random.default_rng(500)
    im = Image.new('RGB',(SIZE,SIZE),'white')
    d = ImageDraw.Draw(im)

    def stud(x,y):
        d.rectangle((x,y,x+1,y+1),'#596978')
        d.point((x,y),'#81919e')
        d.line((x,y+2,x+1,y+2),'#e1e9ed')

    def seam(x,y,h):
        d.line((x,y,x,y+h),'#697a89')
        d.line((x+1,y,x+1,y+h),'#dbe3e7')

    # Use one continuous sheet around the shell. The upper seam is behind
    # the rack. Draw the lettering independently so both sides read upright.
    for j in range(192):
        a = tau*(j+.5)/192
        tone = 13*cos(a)+17*abs(sin(2*a))**12
        c = tuple(round(v+tone) for v in (169,182,193))
        d.line((8,16+j,503,16+j),c)
    for x in (56,62,165,233,238,342,350,380,462,485):
        seam(x,16,191)
        if x in (62,165,233,350,462):
            for y in range(19,207,8):
                stud(x+(-5 if x==233 else 4),y)
    for y in (28,97,125,194):
        d.line((67,y,340,y),'#899aa7')
        d.line((68,y+1,340,y+1),'#dae3e8')
        for x in range(76,335,12):
            stud(x,y+4)
    for y in (64,160):
        for x,w in ((77,27),(178,33),(357,15)):
            d.rounded_rectangle((x,y-9,x+w,y+8),3,'#b3c0ca','#687985')
            d.line((x+3,y-8,x+w-3,y-8),'#dee6ec')
            for i in (x+3,x+w-4):
                for j in (y-6,y+4):
                    stud(i,j)
            d.line((x+w//2-3,y,x+w//2+2,y),'#43515d',2)
        for x in (57,158,222,344,373,456):
            for dy in (-18,15):
                d.rectangle((x,y+dy,x+6,y+dy+1),'#414d59')
        for j in range(4):
            d.line((300,y+14+j*2,320-j%3*5,y+14+j*2),'#677888')
    # Pixel stencils on the port and starboard sides.
    stencil = Image.new('L',(90,30))
    s = ImageDraw.Draw(stencil)
    for y,size,label in ((0,13,'ИНЕРТНАЯ'),(16,11,'КАБ-500С')):
        font = ImageFont.truetype('DejaVuSans-Bold.ttf',size)
        s.text((45,y),label,font=font,fill=255,anchor='mt')
    stencil = stencil.point(lambda v: 255 if v>104 else 0)
    im.paste('#35424e',(244,49,334,79),stencil.transpose(Image.Transpose.FLIP_LEFT_RIGHT))
    im.paste('#35424e',(244,145,334,175),stencil.transpose(Image.Transpose.FLIP_TOP_BOTTOM))

    # Fin panels with highlighted fasteners and a painted trailing edge.
    for x,y,w,h in ((184,237,172,54),(375,237,65,39)):
        d.rectangle((x-3,y-3,x+w+3,y+h+3),'#b2c0cb')
        for j in (y+4,y+h-6):
            d.line((x,j,x+w,j),'#718392')
            d.line((x,j+1,x+w,j+1),'#e1eaef')
            for i in range(x+4,x+w-2,8):
                stud(i,j+2)
        for i in (x+9,x+w-11):
            seam(i,y,h)
        if w>100:
            d.rectangle((x+w-6,y-2,x+w,y+h+2),'#983f36')
            d.line((x+w-5,y,x+w-5,y+h),'#ee795a')
            for j in range(y+10,y+h-6,7):
                stud(x+w-16,j)
    # Rear cover with a recessed centre.
    for r,c in ((62,'#9baab4'),(54,'#465766'),(51,'#82909b'),(36,'#657584'),
                (33,'#a4b2be'),(15,'#566673'),(12,'#364755')):
        d.ellipse((252-r,378-r,252+r,378+r),c)
    for i in range(16):
        stud(round(251+44*cos(tau*i/16)),round(377+44*sin(tau*i/16)))

    tex = np.asarray(im).copy()
    # Correlated blocks of brushed paint rather than saturated single pixels.
    grain = rng.integers(-4,5,(256,256)).repeat(2,0).repeat(2,1)
    grain += rng.integers(-3,4,(64,64)).repeat(8,0).repeat(8,1)
    painted = tex.min(2)<255
    tex[painted] = np.clip(tex[painted]+grain[painted,None],0,255)
    # Convex smoke glass, a recessed iris, cool reflections and a curved grid.
    j,i = np.mgrid[-80:80,-80:80]
    x,y = (i+.5)/72,(j+.5)/72
    rad = np.hypot(x,y)
    glass = np.zeros((*rad.shape,3)) + [15,25,38]
    glass += np.exp(-((rad-.59)/.09)**2)[:,:,None]*[40,66,79]
    glass[(rad>.43)&(rad<.47)] = [116,94,67]
    glass[(rad>.7)&(rad<.73)] = [48,70,89]
    glass[rad<.31] = [8,17,28]
    glass += np.exp(-((x+.4)**2+(y+.47)**2)/.085)[:,:,None]*[145,161,173]
    glass += np.exp(-((y+.32-.26*x*x)/.065)**2)[:,:,None]*[19,39,58]
    grid = np.minimum(abs((x*(1+.28*rad**2)*6+.5)%1-.5),
                      abs((y*(1+.28*rad**2)*6+.5)%1-.5))<.055
    glass[grid] += [55,57,55]
    glass[(rad>.91)&(rad<.97)] = [76,90,103]
    glass[rad>=.97] = [34,42,50]
    tex[224:384,8:168] = np.clip(glass,0,255)
    return Image.fromarray(tex)


def mesh():
    n = 24
    def loop(z,r):
        return [A([r*sin(tau*i/n),r*cos(tau*i/n),z]) for i in range(n)]
    def disc(x,y,r):
        return lambda u,v,z: ((x+u*r)/SIZE,(y-v*r)/SIZE)
    part('glass')
    rings = [loop(z,r) for z,r in ((-1.5,.034),(-1.492,.075),(-1.47,.113),(-1.434,.142))]
    lens = disc(88,304,72/.142)
    cap(rings[0],WHITE,lens)
    for a,b in zip(rings,rings[1:]):
        bridge(b,a,WHITE,lens)
    parts['glass'][3] = smooth_shell(parts['glass'][3])

    part('case')
    # Start on the glass rim. Split the wrap seam along the top.
    profile = [(-1.434,.142),(-1.427,.153),(-1.403,.17),(-1.365,.187),
               (-1.316,.197),(-1.26,.20),(.66,.20),(.77,.188),(.84,.183),
               (1.439,.183),(1.485,.17),(1.50,.157)]
    for (z,r),(end,r2) in zip(profile,profile[1:]):
        a,b = loop(z,r),loop(end,r2)
        for i in range(n):
            j = (i+1)%n
            rect = ((256+160*z)/SIZE,(16+8*i)/SIZE,(256+160*end)/SIZE,(24+8*i)/SIZE)
            face([a[i],b[i],b[j],a[j]],WHITE,rect)
    parts['case'][3] = list(smooth_shell(parts['case'][3]))
    cap(b[::-1],WHITE,disc(252,378,58/.157))

    part('planes')
    for k in range(4):
        angle = tau*(k+.5)/4
        radial = A([sin(angle),cos(angle),0])
        tangent = A([cos(angle),-sin(angle),0])
        for corners,chart in [
            ([(-.95,.194),(-.86,.305),(-.69,.305),(-.65,.194)],(375,237,65,39)),
            ([(.746,.174),(1.09,.392),(1.475,.392),(1.418,.174)],(184,237,172,54))]:
            x,y,w,h = chart
            def fin(u,v,z):
                f = (z-corners[0][0])/(corners[2][0]-corners[0][0])
                t = (A([u,v,0])@radial-corners[0][1])/(corners[1][1]-corners[0][1])
                return ((x+w*f)/SIZE,(y+h*(1-t))/SIZE)
            edge = [r*radial+A([0,0,z])-.008*tangent for z,r in corners]
            # A separate edge colour keeps narrow faces off the white
            # swatch and carries the red trim around the trailing edge.
            back = edge+.016*tangent
            face(edge[::-1],WHITE,fin)
            face(back,WHITE,fin)
            for i in range(4):
                j = (i+1)%4
                colour = 0x9b483b if i==2 and w>100 else 0x9dacb8
                face([edge[i],edge[j],back[j],back[i]],colour)
            start,stop = corners[0][0],corners[3][0]
            r = corners[0][1]+.006
            plate([r*radial+t*tangent+A([0,0,z]) for t,z in
                   [(-.024,start),(.024,start),(.024,stop),(-.024,stop)]],.008*radial,0x8293a1)
    part('fittings')
    tube(0,.196,-.55,.041,.013,0x9b3735,1,12)
    for z in (-.34,.12):
        box(0,.207,z,.125,.02,.08,0x778490)
        box(0,.22,z,.112,.01,.056,0xc0c6c6)
    # StoreRenderer hides this part on the released model.
    part('carrier_rack')
    plate([(-.075,.26,-.46),(-.075,.26,.24),(-.075,.74,.34),(-.075,.74,-.69)],
          (.15,0,0),0x6a8c9a)
    box(0,.243,-.11,.22,.036,.87,0x405668)
    for side in (-1,1):
        for z in (-.34,.12):
            box(side*.077,.315,z,.012,.093,.121,0x4c6475)
            box(side*.085,.324,z,.009,.034,.057,0x99aeba)
    save('kab500')


def icons(tex):
    icon = Image.new('RGBA',(160,48))
    d = ImageDraw.Draw(icon)
    for sign in (-1,1):
        for shape in [[(29,9),(33,14),(43,14),(45,9)],[(119,8),(137,20),(156,20),(153,8)]]:
            d.polygon([(x,24+sign*y) for x,y in shape],'#afc0cd','#667987')
        d.line((155,24+sign*19,153,24+sign*10),'#aa4b41',2)
    icon.paste(tex.crop((40,112,496,208)).transpose(Image.Transpose.FLIP_TOP_BOTTOM)
               .resize((149,20),Image.Resampling.BOX),(8,14))
    d.ellipse((1,14,20,33),'#b6c4ce')
    d.ellipse((0,16,11,31),'#213345')
    d.arc((1,17,10,30),110,300,'#88b2d0',2)
    d.rectangle((48,12,52,13),'#a04e44')
    hud = Image.new('RGBA',(300,64))
    hud.paste(icon,(27,9))
    hud.save(SKIN/'overlay/kab500.png')
    tile = Image.new('RGBA',(96,96))
    tile.paste(icon.resize((96,29),Image.Resampling.BOX),(0,34))
    tile.rotate(45).save(SKIN/'item/kab500.png')


if __name__ == '__main__':
    tex = atlas()
    tex.save(SKIN/'bedrock/projectile/kab500.png')
    icons(tex)
    mesh()
