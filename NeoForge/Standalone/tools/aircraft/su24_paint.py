"""Pixel paint of the Su-24M: 0 Russian, 1 Ukrainian."""
import numpy as np,random,zlib,math
C=lambda *a:np.array(a,float)
GREY=C(148,157,168);WHITE=C(222,227,228);HOT=C(112,109,106)
FLAT=dict(dark=C(33,34,39),black=C(20,21,25),duct=C(26,27,32),tire=C(34,34,37),hub=C(78,124,62),gear=C(196,201,204),strut=C(150,155,160),teal=C(62,154,160),
 console=C(52,58,64),seat=C(70,82,58),seatd=C(44,48,46),strap=C(150,128,84),frame=C(124,132,141),white=WHITE,red=C(205,52,44),green=C(60,190,90),dome=C(206,210,212),rim=C(170,176,182),bombb=C(140,176,184),bombg=C(112,122,116),nozzle=C(60,64,73),nozin=C(38,34,34),burn=C(20,18,18),bay=C(96,112,92),metal=C(120,122,124),pyl=C(168,175,182),tank=C(206,212,215),lens=C(40,96,130),msl=C(150,160,154),mslnose=C(92,99,98),mslwing=C(134,144,139),burn2=C(30,24,22),bulk=C(58,66,70))
INK=(C(240,242,242),C(240,208,66))
FLAT.update(inner=C(62,68,74),recess=C(40,44,50))
def star(dx,dy,r):
    a=np.arctan2(dx,dy);d=np.hypot(dx,dy);k=2*math.pi/5;a=np.abs((a+k/2)%k-k/2);ri=.42
    # edge between outer tip (r,0) and inner vertex (ri*r, k/2)
    x=d*np.cos(a);y=d*np.sin(a);bx,by=ri*math.cos(k/2),ri*math.sin(k/2)
    nx,ny=by,1-bx;return (nx*(r-x)-ny*y)/math.hypot(nx,ny)
DIG={'1':["0010","0110","0010","0010","0010","0010","0111"],'4':["1001","1001","1001","1111","0001","0001","0001"],'2':["1111","0001","0001","1111","1000","1000","1111"]}
def num(sx,sy,txt,scale):
    """sx right, sy down in px -> mask"""
    m=np.zeros(sx.shape,bool)
    for i,c in enumerate(txt):
        g=np.array([[int(q) for q in r] for r in DIG[c]]);x=np.floor((sx-i*5*scale)/scale).astype(int);y=np.floor(sy/scale).astype(int)
        ok=(x>=0)&(x<4)&(y>=0)&(y<7);m[ok]|=g[y[ok],x[ok]]>0
    return m
FONT={'В':'110101110101110','С':'011100100100011','Р':'110101110100100','О':'010101101101010','И':'10011001101111011001',' ':'0'*15}
def text(sx,sy,t):
    m=np.zeros(sx.shape,bool);X=np.floor(sx).astype(int);Y=np.floor(sy).astype(int)
    o=0
    for c in t:
        g=np.array([int(q) for q in FONT[c]]).reshape(5,-1);k=g.shape[1];x=X-o;o+=k+1;ok=(x>=0)&(x<k)&(Y>=0)&(Y<5);m[ok]|=g[Y[ok],x[ok]]>0
    return m
def panels(img,c,fl,seed,k=1):
    u,v=c['u'],c['v']
    if fl: v=np.abs(v)
    u0,u1,v0,v1=c['q'][:,0].min(),c['q'][:,0].max(),(0 if fl else c['q'][:,1].min()),np.abs(c['q'][:,1]).max() if fl else c['q'][:,1].max()
    r=random.Random(seed);iu=np.floor(u);iv=np.floor(v)
    dark=np.ones(u.shape);segs=[]
    def rec(a,b,p,q,d):
        W,H=b-a,q-p
        if (W<26 and H<20) or d>6 or (d>2 and r.random()<.12):
            t=r.choice([1,1,1,1.018,.982]);m=(iu>=a)&(iu<b)&(iv>=p)&(iv<q);dark[m]*=t
            if W>14 and H>11 and r.random()<.3 and len(c['q'])>3:   # access hatch
                w,h=r.randint(5,8),r.randint(4,6);x,y=r.randint(int(a)+3,int(b-w)-2),r.randint(int(p)+3,int(q-h)-2)
                e=(iu>=x)&(iu<x+w)&(iv>=y)&(iv<y+h);inn=(iu>x)&(iu<x+w-1)&(iv>y)&(iv<y+h-1);dark[e&~inn]=.86
                if r.random()<.3: segs.append(('dot',x+1,y+1,r.choice([C(200,60,50),C(214,176,60)])))
            return
        if W*.8>H or H<16:
            s=round(a+W*r.uniform(.34,.66));segs.append(('u',s,p,q,r.random()<.6));rec(a,s,p,q,d+1);rec(s,b,p,q,d+1)
        else:
            s=round(p+H*r.uniform(.36,.64));segs.append(('v',s,a,b,r.random()<.6));rec(a,b,p,s,d+1);rec(a,b,s,q,d+1)
    if u1-u0>9 and v1-v0>4: rec(math.floor(u0),math.ceil(u1),math.floor(v0),math.ceil(v1),0)
    for s in segs:
        if s[0]=='dot':continue
        A,B=(iu,iv) if s[0]=='u' else (iv,iu);m=(B>=s[2])&(B<s[3])
        dark[m&(A==s[1]+1)]=1.09;dark[m&(A==s[1])]=.8
        if s[4]: dark[m&((A==s[1]-2))&(B%5==2)]=.83
    img[...,:3]*=dark[...,None]
    for s in segs:
        if s[0]=='dot': m=(iu>=s[1])&(iu<s[1]+2)&(iv==s[2]);img[m,:3]=s[3]
def noise(a,b,seed):
    """Smooth value noise in 0..1 on an integer grid."""
    ia,ib=np.floor(a).astype(np.int64),np.floor(b).astype(np.int64);fa,fb=a-ia,b-ib
    h=lambda i,j:((((i*73856093)^(j*19349663)^(seed*83492791))*2654435761)%4294967296)/4294967296.
    fa,fb=fa*fa*(3-2*fa),fb*fb*(3-2*fb)
    return (h(ia,ib)*(1-fa)+h(ia+1,ib)*fa)*(1-fb)+(h(ia,ib+1)*(1-fa)+h(ia+1,ib+1)*fa)*fb
def camo(P,n):
    """Digital pattern in world space, continuous across neighbouring panels."""
    a=np.floor(P[...,2]/3);b=np.floor((P[...,0] if abs(n[1])>.7 else P[...,1]+np.abs(P[...,0])*.5)/3)
    out=np.empty(a.shape+(3,));out[:]=C(160,169,174)
    for k,(t,col) in enumerate(((.66,C(136,128,120)),(.68,C(205,201,188)),(.70,C(98,100,99)))):
        v=.72*noise(a/5.5,b/4,k+3)+.28*noise(a/1.7,b/1.5,k+9);out[v>t]=col
    return out
def paint(c):
    ua=c['livery']==1;PALE=C(188,194,196) if ua else WHITE
    P,n,E,mt=c['P'],c['n'],c['E'],c['mat'];x,y,z=P[...,0],P[...,1],P[...,2];X=np.abs(x);sh=x.shape
    img=np.empty(sh+(4,));img[...,3]=255;em=E.min(0) if len(E) else np.full(sh,9.)
    key=(round(float(c['q'][:,0].min())),round(float(np.abs(c['q'][:,1]).max())),c['w'],c['h'],mt)
    seed=zlib.crc32(repr(key).encode());iu,iv=np.floor(c['u']),np.floor(c['v'])
    if mt in('skin','wing','tail','fin','pylon'):
        img[...,:3]=camo(P,n) if ua else GREY;tl=137+(X-28.7)*1.463;fl=113+(y-69)*1.873;j=((iu*7+iv*13)%5<2)*1.0
        if mt=='skin':
            w=(z<-120) if ua else (y<31.5)|(n[1]<-.5)|(z<-120);img[w,:3]=C(104,107,103) if ua else PALE
            hot=(z>206)&~w;img[hot,:3]*=.86
        elif mt in('wing','tail'):
            if ua: pass
            elif n[1]<-.05: img[...,:3]=PALE
            elif mt=='tail': img[z<tl+5,:3]=PALE
        elif mt=='pylon':
            if n[1]<-.5 and not ua: img[...,:3]=PALE
            if abs(n[0])>.8: img[(iu==np.floor(c['q'][:,0].mean()))&(em>1),:3]=C(206,170,58)
        elif mt=='fin':
            if not ua: img[(y>113.5)|((z<fl+7)&(y>72)),:3]=PALE;img[y<33,:3]=GREY*1.12
        panels(img,c,c['side']==0 and abs(n[1])>.8,seed)
        if mt=='wing' and n[1]>.2:   # walkway marking and spoiler outline
            pass
        if mt=='skin':
            r=(np.floor(z)==-136);img[r,:3]*=.72
            if abs(n[0])>.35:
                for a,b in((-108,55),(-76,55),(-30,38),(96,44),(150,52)): img[(z>a)&(z<a+5)&(np.floor(y)==b),:3]=C(206,170,58)
            if n[1]>.9 and not ua: img[(X<3.5)&(z>-49)&(z<-41),:3]=PALE
    elif mt=='nacelle':              # painted front, bare heat-stained rear
        img[...,:3]=camo(P,n) if ua else PALE if n[1]<-.55 else GREY;k=np.floor(z)
        for a,col in((206,C(126,128,132)),(210,C(112,108,106)),(214,C(92,87,86)),(218,C(70,67,69))): img[k>=a,:3]=col
        for a in(193,206,214): img[k==a,:3]*=.74;img[k==a+1,:3]*=1.08
        img[(k==203)&(iv%4==1),:3]*=.84;img[(k==211)&(iv%3==0),:3]*=1.14
    elif mt=='duct':                 # painted walls that darken with depth
        t=np.clip((z+64)/22,0,1)[...,None];img[...,:3]=(GREY if not ua else C(160,169,174))*(.74-.44*np.floor(t*5)/5);img[np.floor(z)%5==0,:3]*=.88
    elif mt=='slot':                 # sealed gaps around moving surfaces, a shade below the skin
        img[...,:3]=(camo(P,n) if ua else GREY)*.80;img[iu%12==0,:3]*=.90
    elif mt=='petal':                # heat-tinted plates split along the airflow
        k=np.floor(z);img[...,:3]=C(74,70,74)
        for a,col in((219,C(92,84,78)),(223,C(66,64,72)),(229,C(78,72,74)),(234,C(98,88,80))): img[k>=a,:3]=col
        for a in(222,229): img[k==a,:3]*=.70
        img[iv%5==0,:3]*=.72;img[iv%5==1,:3]*=1.10
    elif mt=='lipmetal':
        img[...,:3]=C(112,106,104);img[em<.6,:3]*=.8
    elif mt=='bay':                  # ribbed well walls
        img[...,:3]=FLAT['bay']*.62;img[(iu%8==0),:3]=FLAT['bay']*.42;img[(iu%8==1),:3]=FLAT['bay']*.78;img[(iv%9==4)&(iu%8!=0),:3]=FLAT['bay']*.50;img[em<1,:3]=FLAT['bay']*.38
    elif mt=='cover':                # inner side of the covers
        img[...,:3]=C(176,184,180);img[em<1,:3]=C(120,128,126);img[(iu%7==3)&(em>1),:3]=C(140,150,146);img[(iu%7==4)&(em>1),:3]=C(198,204,200)
    elif mt=='lamp':
        img[...,:3]=C(250,244,214);img[em<.6,:3]=C(214,206,170)
    elif mt=='lip':
        img[...,:3]=C(34,33,36);img[np.floor(z)>=220,:3]=C(96,93,94)
    elif mt=='dome':
        img[...,:3]=FLAT['dome']*(.86 if ua else 1);k=np.floor(z);img[k<=231,:3]*=.80;img[k>=236,:3]*=1.05
    elif mt=='le':
        img[...,:3]=camo(P,n) if ua else PALE;panels(img,c,False,seed)
        img[(iu%31==0)&(em>0),:3]*=.78
    elif mt=='spoil':
        img[...,:3]=camo(P,n) if ua else GREY*1.03;img[em<1,:3]*=.74;img[(iu%5==2)&(iv%3==0)&(em>2),:3]*=.86
    elif mt in('scar1','scar2'):     # burnt holes: soot, bare edge, black core
        cu,cv=c['q'].mean(0);d=np.hypot((c['u']-cu)/(c['w']/2),(c['v']-cv)/(c['h']/2));k=((iu*37+iv*61+(iu*iv)%7*13)%11)/11*.42;d=d+k
        img[...,:3]=C(58,55,53);img[d>.86,:3]=C(92,86,80);img[...,3]=np.where(d<1.08,255,0)
        core=d<(.42 if mt=='scar1' else .66);img[core,:3]=C(20,19,19);rim=core&(d>(.30 if mt=='scar1' else .52));img[rim,:3]=C(168,160,150)
    elif mt=='torn':                 # open wing box
        img[...,:3]=C(44,46,50);img[iu%5==0,:3]=C(150,152,150);img[em<1,:3]=C(120,122,122);img[((iu*3+iv*7)%9==0),:3]=C(24,22,22)
    elif mt=='glass':
        img[...,:3]=C(74,104,116);img[...,3]=120
        g=((iu+iv)%13<2);img[g,:3]=C(150,182,192);img[g,3]=125
        zz=c['q'][:,0];f=(c['u']-zz.min()<1.6)|(zz.max()-c['u']<1.6)|(y<61)|(X<1.7);img[f,:3]=FLAT['frame'];img[f,3]=255
    elif mt=='nozzle':
        img[...,:3]=FLAT[mt];img[em<.8,:3]*=.72;img[(iu%6==0),:3]*=.8;img[(iu%6==1),:3]*=1.18
    elif mt=='burn':
        cx=np.where(x>0,12.2,-12.2);d=np.hypot(x-cx,y-49);img[...,:3]=C(24,21,21);img[(d>4)&(d<5.4),:3]=C(88,58,40);img[d<1.6,:3]=C(70,62,58)
    elif mt=='dial':                 # instrument panel
        img[...,:3]=C(52,120,126);img[em<1,:3]=C(38,88,94)
        gx=(iu%4);gy=(iv%4);d=(gx<3)&(gy<3)&(em>1);img[d,:3]=C(22,26,30);t=d&(gx==1)&(gy==1);img[t,:3]=C(214,224,220)
        img[t&((iu//4+iv//4)%3==0),:3]=C(96,220,120)
    elif mt=='screen':
        img[...,:3]=C(24,40,32);img[em<1,:3]=C(30,32,36);img[(em>1)&(iv%2==0),:3]=C(70,196,104)
    elif mt=='chaff':
        img[...,:3]=C(96,100,106);img[em<1,:3]*=.75;d=(iu%4!=0)&(iv%3!=0)&(em>1);img[d,:3]=C(44,46,50)
    else:
        b=FLAT[mt]*(.86 if ua and mt in('white','dome','pyl') else 1);img[...,:3]=b
        if mt not in('black','duct','burn','red','green','lens'):
            if min(c['w'],c['h'])>=4: img[em<1,:3]*=.84
            img[((iu*5+iv*3)%17==0)&(em>1),:3]*=.95
        if mt=='tire': img[iv%3==0,:3]*=.8
        if mt=='hub':
            d=em>2;img[d&((iu+iv)%4==0),:3]*=.72
        if mt in('tank','pyl') and c['w']>14:
            img[iu%18==0,:3]*=.78;img[iu%18==1,:3]*=1.06;img[(iu%18==16)&(iv%4==1),:3]*=.85
        if mt=='msl':
            m=z+10;img[(iu%22==4),:3]*=.78;img[(iu%22==5),:3]*=1.07;img[(iu%22==2)&(iv%4==1),:3]*=.86
            img[(m>=31)&(m<33),:3]=C(214,178,52);img[(m>=80)&(m<82),:3]=C(122,84,54)
    # decals -------------------------------------------------------
    def st(dx,dy,r):
        if ua:
            d=np.hypot(dx,dy);img[d<r*.92,:3]=C(236,202,62);img[d<r*.6,:3]=C(38,98,176);return
        s=star(dx,dy,r);img[s>-2.0,:3]=C(38,84,178);img[s>-1.1,:3]=C(240,242,242);img[s>-.05,:3]=C(214,40,40)
    if mt=='fin' and abs(n[0])>.8 and y.max()>60:
        st(z-187,y-97,8);s=np.sign(n[0]);sx=(-(z-199) if s>0 else z-157)
        if ua:
            f=(np.abs(z-190)<9)&(np.abs(y-85)<5);img[f&(y>=85),:3]=C(38,98,176);img[f&(y<85),:3]=C(236,202,62)
        else: img[text(sx,84-y,'ВВС РОССИИ'),:3]=C(36,40,50)
        img[num((-(z-215) if s>0 else z-206),113-y,'11' if ua else '42',1),:3]=INK[ua]
    if mt=='wing' and abs(n[1])>.8: st(X-(119 if n[1]>0 else 97),-(z-85),7.0)
    if mt=='skin' and abs(n[0])>.95:
        s=np.sign(n[0]);sx=(-(z+12.5) if s>0 else (z+30.5));sy=54.5-y
        img[num(sx,sy,'11' if ua else '42',2),:3]=INK[ua]
    return np.clip(img,0,255)
