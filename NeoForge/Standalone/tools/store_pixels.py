"""Flight Blocks 128 px store art. Hard-edged paint, no resampling or grain."""
from PIL import Image, ImageDraw, ImageColor

# Original base paint, nose, collar, fin and accent colours. The American
# models keep their per-vertex tints on top of the original near-white paint.
PAINT = {
    'r27': ('9baaae','2e333c','465159','9ba9ac','a14641'),
    'r60': ('d7dace','2b3b39','565f54','d7dace','a14641'),
    'r73': ('a6b4b6','1d1e24','465159','9ba9ac','a14641'),
    'r77': ('dbe0de','e9ece6','535862','dbe0de','be7025'),
    'meteor': ('e7e9ed','869ab7','798796','eef1f3','262c38'),
    'mica_ir': ('e1e6e9','202e3b','798796','eef1f3','a58264'),
    'aim120c': ('e2e8eb','d7e0e5','96a4b2','ccd5de','d7ac4c'),
    'aim9': ('e2e8eb','263344','96a4b2','ccd5de','707e87'),
    'raven': ('e2e8eb','263344','96a4b2','ccd5de','76b4bf'),
    'kh59m': ('c3d0d5','162737','859ba7','c4d2d7','384350'),
    'kab500': ('a9b6c1','0f1926','697a89','b2c0cb','983f36'),
}

# Three-pixel stencils remain crisp on the small side charts.
GLYPHS = {
    'Х':'55255','-':'00700','5':'74717','9':'75717',
    'К':'55655','А':'25755','Б':'74657','0':'75557','С':'74447',
    'И':'55775','Н':'55755','Е':'74647','Р':'75744','Т':'72222',
    'Я':'75735','I':'72227','C':'74447','A':'25755',
    'E':'74647','T':'72222','O':'75557','R':'75655',' ':'00000',
}


def label(d, x, y, text, ink):
    for char in text:
        if char in ('М','M','И'):
            strokes = ('10001','11011','10101','10001','10001') if char!='И' else (
                '10001','10011','10101','11001','10001')
            for j,row in enumerate(strokes):
                for i,bit in enumerate(row):
                    if bit=='1':
                        d.point((x+i,y+j),ink)
            x+=6
            continue
        for j,row in enumerate(GLYPHS[char]):
            for i in range(3):
                if int(row) & (4>>i):
                    d.point((x+i,y+j),ink)
        x+=4


def shade(rgb, n):
    return tuple(max(0,min(255,c+n)) for c in rgb)


def skin(name):
    base,nose,steel,fin,accent = [ImageColor.getrgb('#'+c) for c in PAINT[name]]
    im = Image.new('RGB',(128,128),'white')
    d = ImageDraw.Draw(im)
    kab = name=='kab500'
    russian = name in ('r27','r60','r73','r77')
    american = name in ('aim120c','aim9','raven')
    # Body charts run from x=2 to 97 inclusive. Keep both edge colours
    # continuous over bevels and the upper and lower flats.
    def strip(y,top):
        def rect(a,b,c,e,colour):
            d.rectangle((a+2,b+y,c+2,e+y),shade(base,colour) if isinstance(colour,int) else colour)
        rect(0,0,95,15,0)
        if top:
            rect(0,0,95,1,16)
            rect(0,12,95,15,-9)
            rect(0,14,95,15,10)
        else:
            rect(0,0,95,1,17)
            rect(0,2,95,4,7)
            rect(0,10,95,13,-10)
            rect(0,14,95,15,-23)
        if name=='meteor':
            for x in (31,53):
                rect(x,0,x+1,15,accent)
            for x in (38,81,92):
                rect(x,0,x,15,-14)
            if not top:
                label(d,5,y+1,'METEOR','#1c2231')
                for i in range(3,25):
                    rect(i,7+(i%5==1),i,7+(i%5==1),'#ce787c')
                rect(16,11,26,12,'#353945')
                for x in (41,43,44,46,48):
                    rect(x,4,x,6,steel)
                rect(41,8,48,8,steel)
            return
        joins = {
            'r27':(14,32,55,72,89),'r60':(13,28,47,63,88),
            'r73':(12,21,37,59,78,88),'r77':(15,26,48,72,86),
            'kh59m':(6,15,30,51,63,86,92),'kab500':(9,30,44,78,89),
        }.get(name,(4,26,49,78,91))
        for x in joins:
            rect(x-1,0,x,15,-20)
            rect(x-1,5,x,11,-30)
            rect(x+1,0,x+1,15,15)
            rect(x+1,12,x+1,15,-3)
        if russian:
            end = {'r27':4,'r60':4,'r73':5,'r77':13}[name]
            rect(0,0,end,15,nose)
            rect(0,2,end,5,shade(nose,13))
            rect(end+1,0,end+1,15,steel)
            rect(end+2,0,end+3,15,22)
            rect(92,0,94,15,-19)
            rect(95,0,95,15,steel)
        if american:
            for x in (8,69):
                rect(x,0,x+2,15,accent)
                rect(x,0,x+2,2,shade(accent,18))
                rect(x,12,x+2,15,shade(accent,-19))
        elif name=='mica_ir':
            rect(41,0,42,15,(88,117,139))
            rect(81,0,82,15,accent)
            rect(83,0,83,15,(83,100,121))
        if top:
            # Hatch and the paired dark pads visible from above.
            x=34 if name!='r73' else 41
            rect(x,4,x+10,11,-12)
            rect(x+8,4,x+10,11,-27)
            rect(x+1,4,x+2,11,13)
            for x in (54,59):
                rect(x,5,x+2,9,-18)
            return
        if kab:
            rect(46,1,77,14,1)
        elif name=='kh59m':
            label(d,32,y+5,'Х-59М',(37,69,104))
            rect(17,7,23,8,-33)
        elif name=='mica_ir':
            rect(4,2,40,8,2)
            for j,c in enumerate(('#254785','#ffffff','#be423e')):
                rect(4+j*2,3,5+j*2,7,c)
            label(d,12,y+3,'MICA IR',(50,69,86))
        else:
            at=20 if name=='r60' else 17
            rect(at,4,at+3,5,'#b85c55' if american else accent)
        x=34 if kab else 66 if name=='kh59m' else 53 if american else 45
        rect(x,5,x+7,9,-13)
        rect(x,5,x+7,5,12)
        rect(x+1,6,x+2,8,-30)
        start=12 if kab else 69 if name=='kh59m' else 54 if name=='r73' else 32 if american else 57
        for i in range(4):
            rect(start+i*3,11,start+i*3+1,12,-30)
    strip(2,False)
    strip(20,True)
    # Opposite side. The two labels must read in the same direction.
    if kab:
        # Wider side charts leave room around the two lines of stencilling.
        side=im.crop((2,2,98,18)).resize((124,21),Image.Resampling.NEAREST)
        upper=im.crop((2,20,98,36)).resize((124,10),Image.Resampling.NEAREST)
        im.paste(side,(2,2))
        im.paste(upper,(2,24))
        label(d,65,6,'ИНЕРТНАЯ',(53,66,78))
        label(d,66,13,'КАБ-500С',(53,66,78))
        im.paste(im.crop((2,2,126,23)),(2,36))
        im.paste(im.crop((65,2,98,23)).transpose(Image.Transpose.FLIP_LEFT_RIGHT),(65,36))
    else:
        im.paste(im.crop((2,2,98,18)),(2,38))
        if name in ('meteor','mica_ir','kh59m'):
            left,right={'kh59m':(32,53),'meteor':(5,30),'mica_ir':(12,41)}[name]
            im.paste(im.crop((left,2,right,12 if name=='meteor' else 18)).transpose(Image.Transpose.FLIP_LEFT_RIGHT),(left,38))
    if name=='meteor':
        d.rectangle((2,90,97,103),base)
        d.rectangle((2,90,97,91),shade(base,8))
        d.rectangle((2,101,97,103),shade(base,-12))
        d.rectangle((2,90,4,103),shade(base,11))
        for x in (14,68):
            d.rectangle((x,90,x,103),shade(base,-12))
    # The Kh-59M mesh maps the dorsal panel along V instead of U.
    if name=='kh59m':
        im.paste(im.crop((2,20,98,36)).transpose(Image.Transpose.TRANSPOSE),(104,2))
    for x,w in ((2,30),(36,20)):
        d.rectangle((x,58,x+w-1,73),fin)
        d.rectangle((x,58,x+2,73),shade(fin,20))
        d.rectangle((x,58,x+w-1,59),shade(fin,16))
        d.rectangle((x+3,60,x+4,73),shade(fin,-15))
        d.rectangle((x,70,x+w-1,73),shade(fin,-17))
        d.rectangle((x+w-5,58,x+w-4,73),shade(fin,-21))
        d.rectangle((x+w-3,58,x+w-2,73),shade(fin,15))
        if kab and x==2:
            d.rectangle((x+w-2,58,x+w-1,73),accent)
    # Flat swatches for the end caps, hinge edges and glass.
    for i,c in enumerate((base,nose,steel,fin,accent,(29,30,36),shade(fin,-15),shade(base,16))):
        d.rectangle((2+6*i,80,7+6*i,85),c)
    return im


def chip(index):
    u=(5+6*index)/128
    return (u,83/128,u,83/128)


def wrap(a,b,u0,u1,tint=0xffffff,*,kab=False):
    from airframe import face
    bottom=22.75 if kab else 17.75
    for i in range(8):
        j=(i+1)%8
        lo,hi=u0,u1
        if i==0:
            v,w=(56.75,36.25) if kab else (53.75,38.25)
        elif i==4:
            v,w=2.25,bottom
        elif i in (2,6):
            v,w=(24.25,33.75) if kab else (20.25,35.75)
        else:
            v=w=2.25 if i<4 else bottom
        face([a[j],b[j],b[i],a[i]],tint,(lo/128,w/128,hi/128,v/128))
