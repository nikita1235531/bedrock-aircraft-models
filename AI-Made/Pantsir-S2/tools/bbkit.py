"""Геометрия + пиксельная покраска по палитре -> .bbmodel (Blockbench, формат Free).
1 юнит = 1 пиксель, нос модели в -Z, верх +Y, левый борт = -X. Одна текстура, одинаковые грани делят место на ней.
Краски — словарь M: каждая из 8 оттенков, своя добавляется через material() или tint()."""
import json,math,uuid,base64,io,random,zlib
import numpy as np
from PIL import Image
def hx(s): return tuple(int(s[i:i+2],16) for i in (0,2,4))
# c0 угол, h1/h2 свет, a/b основа верх/низ, s1/s2 тень, d тёмный угол
def ramp(s): return dict(zip(('c0','h1','h2','a','b','s1','s2','d'),map(hx,s.split())))
# оттенки эталона VVP: серо-олива, сине-чёрная резина, брезент маски
M={'olive':ramp('787862 60604d 60604d 545443 545443 45463a 45463a 3a3b30'),
'tyre':ramp('4a4951 42414a 3b3a42 333238 302f35 2b2a30 26252a 1e1d21'),
'disc':ramp('7d7d68 6b6b58 696956 555546 505042 43443a 3c3e34 33352c'),
'iron':ramp('6a6a72 55555c 4c4c52 3f3f45 3b3b40 313135 2a2a2e 1d1c20'),
'grate':ramp('666161 575252 4d4848 3d3d3d 303030 28262b 28262b 212024'),
'canvas':ramp('6a5148 5b463f 554139 4f3f3b 493a35 413732 3a302c 332a27'),
'green':ramp('6b7155 525b3f 4d553b 454d34 424830 3a432a 363e28 2c321b'),
'steel':ramp('353746 2c2c39 282833 23232d 202029 1b1b22 1b181f 101013'),
'gun':ramp('4c4c56 41414b 3b3b43 313138 2c2c33 25252b 202026 17171b'),
'rubber':ramp('535353 494949 434343 303030 2b2b2b 232323 1c1c1c 171717'),
'heavy':ramp('666161 575252 4d4848 3d3d3d 383838 303030 2b2b2b 212121'),
'metal':ramp('b1b7be 9ca2a9 92989f 888e95 81878d 6a7077 60666d 4e5259'),
'chrome':ramp('fefefe e5eef4 e5eef4 ccdae7 c4d2db aab3bd aab3bd 8d8d98'),
'brown':ramp('7c635a 614e48 5b4941 4f3f3b 493c37 413432 3a312c 322923'),
'tan':ramp('fadfb4 c0ad8b b6a382 a79677 9e8d70 8e7f65 86795f 695f4a'),
'red':ramp('9a1e1d 861413 7d1313 710908 6c0907 5f0304 560404 3d0303'),
'orange':ramp('f99857 fa7a22 ed731b d96717 d26214 bb5812 b14d12 853f16'),
'signal':ramp('e24b42 d83a31 c9342b b53129 a92d25 a22822 96231e 851d1c'),
'lime':ramp('82cd37 61a71c 5d9e17 559213 518c13 4a7f10 46760f 3e6711'),
'case':ramp('74838c 5f6a70 5b656b 4e575c 4a5256 41494d 3e4347 353a3e'),
# для салона: у зелёных красный выше зелёного на 4, иначе импорт PJM-Vehicles примет их за броню и положит камуфляж
'cloth':ramp('757155 5f5b3f 59553b 514d34 4c4830 47432a 423e28 36321b'),
'ochre':ramp('7c7846 666230 605c2e 595527 534f25 4f4b1f 49451e 3e3a13'),
'fabric':ramp('948e68 837d5a 787452 6f6b4a 666246 5d593e 534f36 4d4931'),
'glass':ramp('ebf8fd d6eef6 c4e3ee a9d0dd 93bfce 7fadbd 739fb0 5d8797')}
FLAT={'olive','disc','tyre','iron','grate','canvas'} # ровная основа; остальные краски получают потёки к низу грани
def material(name,shades,flat=True):
    """Краска из 8 оттенков 'c0 h1 h2 a b s1 s2 d' (hex через пробел)."""
    M[name]=ramp(shades); (FLAT.add if flat else FLAT.discard)(name); return name
material('sign','ffffff fbfaf5 fbfaf5 f5f3ec f5f3ec ebe8de ebe8de dedacd') # белая краска знаков, тёплая, без серого
def tint(name,base,flat=True):
    """Краска из одного основного цвета: перепады света и тени как у оливы эталона."""
    b=np.array(hx(base),float); k=[1.44,1.146,1.146,1,1,.83,.83,.7]
    return material(name,' '.join('%02x%02x%02x'%tuple(int(v) for v in np.clip(np.round(b*q),0,255)) for q in k),flat)
def rotm(r):
    x,y,z=[math.radians(a) for a in r];c,s=math.cos,math.sin
    X=np.array([[1,0,0],[0,c(x),-s(x)],[0,s(x),c(x)]]);Y=np.array([[c(y),0,s(y)],[0,1,0],[-s(y),0,c(y)]]);Z=np.array([[c(z),-s(z),0],[s(z),c(z),0],[0,0,1]])
    return Z@Y@X
class Paint:
    """Холст одной грани; pts — контур в пикселях."""
    def __init__(s,w,h,pts,mat,up=False,bevel=True,seed='',tone=None,skew=.25):
        s.skew=skew
        s.w,s.h,s.pts=w,h,pts; s.m=M[mat]; s.img=np.zeros((h,w,4),np.uint8); s.rnd=random.Random(zlib.crc32(f'{w}x{h}{mat}{seed}'.encode()))
        gx,gy=np.meshgrid(np.arange(w)+.5,np.arange(h)+.5); n=len(pts)
        area=sum(pts[i][0]*pts[(i+1)%n][1]-pts[(i+1)%n][0]*pts[i][1] for i in range(n)); sg=1 if area>0 else -1
        s.D=[]
        for i in range(n):
            (x0,y0),(x1,y1)=pts[i],pts[(i+1)%n]; l=math.hypot(x1-x0,y1-y0)
            if l<1e-6: continue
            nx,ny=-(y1-y0)/l*sg,(x1-x0)/l*sg # внутрь
            s.D.append((nx,ny,(gx-x0)*nx+(gy-y0)*ny))
        s.inside=np.all([d[2]>-.01 for d in s.D],0) if s.D else np.ones((h,w),bool)
        s.img[...,3]=255
        m=s.m; s.fill(tone or 'a')
        if tone is None and mat not in FLAT: s.drip(up)
        if bevel: s.edge()
    def fill(s,k): s.img[...,:3]=(s.m[k] if k in s.m else hx(k)) if isinstance(k,str) else k
    def drip(s,up):
        w,h=s.w,s.h
        if h<4 or w<3: return
        if up and w*h>160:
            for _ in range(w*h//85):
                x,y=s.rnd.randrange(w),s.rnd.randrange(h); l=s.rnd.choice((1,1,2,3))
                s.img[y,x:min(w,x+l),:3]=s.m['b']
            return
        mid=h*.56; amp=min(h*.26,4)
        k=mid
        wide=w>24; mid=h*.66 if wide else mid; x=0
        while x<w: # потёки: на мелочи по 1 px, на длинных листах спокойными ступенями
            k=mid+s.rnd.uniform(-amp,amp); l=s.rnd.choice((2,3,4,6)) if wide else 1
            s.img[int(round(k)):,x:x+l,:3]=s.m['b']; x+=l
    def edge(s):
        w,h,m=s.w,s.h,s.m
        L=np.zeros((h,w),int); S=np.zeros((h,w),int)
        for nx,ny,d in s.D:
            if min(abs(nx),abs(ny))>s.skew: continue # косые кромки без лесенки: скос даёт сама геометрия
            t=(d<.98)&(d>-1.5); (L if nx+ny>1e-6 or (abs(nx+ny)<=1e-6 and ny>0) else S)[t]+=1
        if min(w,h)==1:
            for y in range(h):
                for x in range(w):
                    t=(x+y)/max(1,w+h-2); s.img[y,x,:3]=m['h2'] if t<.25 else m['a'] if t<.7 else m['s1']
            return
        for y in range(h):
            for x in range(w):
                l,q=L[y,x],S[y,x]; t=(x/w if w>h else y/h)
                if min(w,h)==2 and l and q and not(x==0 and y==h-1 or x==w-1 and y==0): q=0 if (x==0 or y==0) and l>=q else q; l=0 if q>l else l
                if l and q: c=m['a']
                elif l>1: c=m['c0']
                elif q>1: c=m['d']
                elif l: c=m['h1'] if t<.45 else m['h2']
                elif q: c=m['s1'] if t<.45 else m['s2']
                else: continue
                s.img[y,x,:3]=c
    def px(s,x,y,c):
        x,y=int(x),int(y)
        if 0<=x<s.w and 0<=y<s.h: s.img[y,x,:3]=(s.m[c] if isinstance(c,str) and c in s.m else hx(c) if isinstance(c,str) else c)
    def hole(s,x,y): s.img[int(y),int(x)]=0 # сквозной вырез
    def rect(s,x,y,w,h,c):
        for j in range(int(h)):
            for i in range(int(w)): s.px(x+i,y+j,c)
    def rivet(s,*xy):
        for x,y in xy: s.px(x,y,'s1')
    def chip(s,*xy):
        for x,y in xy: s.px(x,y,'c0')
    def rivets(s,x0,y0,x1,y1,n):
        for i in range(n):
            t=i/max(1,n-1); s.rivet((round(x0+(x1-x0)*t),round(y0+(y1-y0)*t)))
    def vline(s,x,y0,y1): s.rect(x,y0,1,y1-y0,'s2'); s.rect(x+1,y0,1,y1-y0,'h1')
    def hline(s,y,x0,x1): s.rect(x0,y,x1-x0,1,'s2'); s.rect(x0,y+1,x1-x0,1,'h1')
    def panel(s,x,y,w,h,mat=None,sunk=False):
        m=M[mat] if mat else s.m; hi,lo=(('h1','h2','c0'),('s1','s2','d'))
        if mat: s.rect(x,y,w,h,m['a'])
        a,b=(lo,hi) if sunk else (hi,lo)
        for i in range(w): s.px(x+i,y,m[a[0] if i<w*.5 else a[1]]); s.px(x+i,y+h-1,m[b[0] if i<w*.5 else b[1]])
        for j in range(h): s.px(x,y+j,m[a[0] if j<h*.5 else a[1]]); s.px(x+w-1,y+j,m[b[0] if j<h*.5 else b[1]])
        s.px(x,y,m[a[2]]); s.px(x+w-1,y+h-1,m[b[2]]); s.px(x+w-1,y,m['a']); s.px(x,y+h-1,m['a'])
    def glass(s,x,y,w,h):
        g=M['glass']
        for j in range(h):
            for i in range(w):
                k=(i+j)/(max(1,w+h-2)); s.px(x+i,y+j,g['c0'] if k<.2 else g['h2'] if k<.5 else g['b'] if k<.8 else g['s2'])
    def disc(s,cx,cy,r,mat,ring=None):
        m=M[mat]
        for y in range(s.h):
            for x in range(s.w):
                dx,dy=x+.5-cx,y+.5-cy; d=math.hypot(dx,dy)
                if d<=r:
                    k=dx+dy; c='a'
                    if d>r-1.05: c=('h1' if k<-r*.5 else 's2' if k>r*.5 else 'a')
                    s.px(x,y,m[c] if ring is None or d>r-1.05 else M[ring]['a' if k<r*.4 else 'b'])
    def text(s,t,x,y,c='c7ccd0'):
        G={'0':('111','101','101','101','111'),'1':('010','110','010','010','111'),'2':('111','001','111','100','111'),'3':('111','001','011','001','111'),'4':('101','101','111','001','001'),'5':('111','100','111','001','111'),'6':('111','100','111','101','111'),'7':('111','001','010','010','010'),'8':('111','101','111','101','111'),'9':('111','101','111','001','111')}
        for i,ch in enumerate(t):
            for j,r in enumerate(G[ch]):
                for k,b in enumerate(r):
                    if b=='1': s.px(x+i*4+k,y+j,c if j<3 else 'b0b7bd')
def facets(P):
    """Плоский контур (точки по кругу, часть может лежать на одной прямой) -> треугольники и четырёхугольники без вырожденных углов.
    Blockbench и импорт мода сами сортируют вершины четырёхугольника, и при угле около 180° он выворачивается: в листе дыра. Поэтому четвёрка берётся только явно выпуклой."""
    n=len(P); c=lambda a,b,d: (P[b][0]-P[a][0])*(P[d][1]-P[a][1])-(P[b][1]-P[a][1])*(P[d][0]-P[a][0]); sg=1 if sum(c(0,i,i+1) for i in range(1,n-1))>0 else -1
    def cost(a,b,d):
        k=c(a,b,d)*sg; l=max(math.dist(P[a],P[b]),math.dist(P[b],P[d]),math.dist(P[d],P[a])); return 1e6 if k<l*.004 else l*l/k+l*.01
    B={}
    def best(i,j):                               # самое ровное разбиение куска контура i..j
        if j-i<2: return 0,None
        if (i,j) not in B: B[i,j]=min((best(i,k)[0]+best(k,j)[0]+cost(i,k,j),k) for k in range(i+1,j))
        return B[i,j]
    T=[]; st=[(0,n-1)]
    while st:
        i,j=st.pop(); k=best(i,j)[1]
        if k is not None: st+=[(i,k),(k,j)]; T+=[(i,k,j)] if cost(i,k,j)<1e6 else []
    def quad(a,b):
        q=sorted(set(a)|set(b))
        if len(q)!=4: return None
        for i in range(4):
            x,y,z=q[i-1],q[i],q[(i+1)%4]
            if c(x,y,z)*sg<.08*math.dist(P[x],P[y])*math.dist(P[y],P[z]): return None
        return q
    R=[]
    while T:
        a=T.pop(0); b=next((t for t in T if quad(a,t)),None)
        if b is not None: T.remove(b); R.append(quad(a,b))
        else: R.append(list(a))
    return R
class Model:
    def __init__(s,name): s.name=name; s.el=[]; s.groups=[]; s.root=[]; s.isl={}; s.stack=[]; s.raw=[]; s.r=random.Random(7); s.K=1.0; s.O=np.zeros(3); s.size=1.0
    def scaled(s,k,o=(0,0,0)):
        """Масштаб для всего, что строится внутри with: k раз от точки o; k — число или тройка по осям. Рисунок считается уже по новому размеру, пиксель остаётся равен юниту."""
        m=s
        class Z:
            def __enter__(q): q.b=(m.K,m.O); j=np.array(k,float); m.O=m.O+m.K*np.array(o,float)*(1-j); m.K=m.K*j; return m
            def __exit__(q,*a): m.K,m.O=q.b
        return Z()
    def T(s,p): return [float(v) for v in np.array(p,float)*s.K+s.O]
    def uid(s): return str(uuid.UUID(int=s.r.getrandbits(128),version=4))
    def group(s,name,origin=(0,0,0)):
        m=s
        class G:
            def __enter__(q):
                g=dict(name=name,origin=m.T(origin),uuid=m.uid(),children=[]); m.groups.append(g)
                (m.stack[-1]['children'] if m.stack else m.root).append(g); m.stack.append(g); return g
            def __exit__(q,*a): m.stack.pop()
        return G()
    def add(s,e): e['uuid']=s.uid(); s.el.append(e); (s.stack[-1]['children'] if s.stack else s.root).append(e['uuid'])
    def island(s,p,mask,own=False):
        """Место рисунка в текстуре. Одинаковые грани делят одно; own — своё: иначе в камуфляже мода у них будут одинаковые пятна."""
        im=p.img.copy(); cut=(im[...,3]==0)&mask; im[~mask]=0; k=(im.tobytes(),p.w,p.h)+((len(s.isl),) if own else ())
        if k not in s.isl: s.isl[k]=dict(img=im,cut=cut,w=p.w,h=p.h)
        return s.isl[k]
    def cube(s,name,a,b,mat='olive',deco=None,rot=None,o=None,hide='',bevel=True,tone=None):
        """hide — буквы граней n s e w u d, которых не видно; deco={буква:функция}"""
        a=s.T(a); b=s.T(b); o=s.T(o) if o is not None else None; d=[b[i]-a[i] for i in range(3)]
        mats=mat if isinstance(mat,dict) else {'*':mat}; F={}; deco=deco or {}
        for f,k,(i,j) in (('north','n',(0,1)),('east','e',(2,1)),('south','s',(0,1)),('west','w',(2,1)),('up','u',(0,2)),('down','d',(0,2))):
            if k in hide: F[f]=dict(uv=[0,0,0,0],texture=None); continue
            w,h=max(1,round(d[i])),max(1,round(d[j])); p=Paint(w,h,[(0,0),(w,0),(w,h),(0,h)],mats.get(k,mats.get('*','olive')),up=k in 'ud',bevel=bevel,tone=tone)
            u,v,n={'n':((-1,0,0),(0,-1,0),(0,0,-1)),'s':((1,0,0),(0,-1,0),(0,0,1)),'e':((0,0,-1),(0,-1,0),(1,0,0)),'w':((0,0,1),(0,-1,0),(-1,0,0)),'u':((1,0,0),(0,0,1),(0,1,0)),'d':((1,0,0),(0,0,1),(0,-1,0))}[k]
            C=np.array([a,b],float); u,v,n=(np.array(q,float) for q in (u,v,n)); p.frame=(u,v,np.array([(C@u).min(),(C@v).min()]),np.array([w/max(d[i],1e-6),h/max(d[j],1e-6)]),n,float((C@n).max()),s.K,s.O)
            if k in deco: deco[k](p)
            F[f]=dict(uv=s.island(p,np.ones((h,w),bool)),texture=0)
        s.add(dict(name=name,box_uv=False,render_order='default',locked=False,export=True,scope=0,allow_mirror_modeling=True,**{'from':a,'to':b},autouv=0,color=s.r.randrange(8),**({'rotation':list(rot)} if rot else {}),origin=list(o or [(a[i]+b[i])/2 for i in range(3)]),faces=F,type='cube'))
    def mesh(s,name,faces,origin=(0,0,0),rot=(0,0,0)):
        """faces: список dict(v=[точки по контуру], out=вектор наружу|None (тогда от центра), mat, tone, deco, bevel, skew,
        v_axis=куда на грани смотрит низ текстуры, along=(p,q) — ребро, вдоль которого идут строки пикселей).
        Контур грани обязан быть выпуклым и плоским. Точки абсолютные, до поворота rot вокруг origin."""
        c=np.mean([p for f in faces for p in f['v']],0)*s.K+s.O; S=[]; origin=[round(v,3) for v in s.T(origin)]
        for f in faces:
            P=np.array(f['v'],float)*s.K+s.O; n=np.zeros(3)
            for i in range(len(P)): n+=np.cross(P[i],P[(i+1)%len(P)])
            n/=np.linalg.norm(n); out=np.array(f['out'],float) if f.get('out') is not None else P.mean(0)-(np.array(f['c'],float)*s.K+s.O if f.get('c') is not None else c)
            if n@out<0: P=P[::-1]; n=-n
            if f.get('v_axis') is not None: dn=np.array(f['v_axis'],float)
            else: dn=np.array([0,-1,0.]) if abs(n[1])<.8 else np.array([0,0,1.])
            if f.get('along') is not None:
                e=np.array(f['along'][1],float)-np.array(f['along'][0],float); q=np.cross(e,n); dn=q if q@dn>0 else -q
            v=dn-n*(dn@n); v/=np.linalg.norm(v); u=np.cross(-v,n)
            if f.get('grid'):                    # обшивка: пиксели лежат по осям модели, поэтому шов и лючок сходятся на стыке листов разного наклона
                k=int(np.argmax(np.abs(n)*(1,1.0,.6))); i,j=[(2,1),(0,2),(0,1)][k]; I3=np.eye(3); u,v=I3[i],I3[j]*(1 if k==1 else -1); d_=float(P[0]@n); fr=(I3[i]-I3[k]*n[i]/n[k],(I3[j]-I3[k]*n[j]/n[k])*(1 if k==1 else -1),I3[k]/n[k],d_)
            A=np.stack([P@u,P@v],1); mn=A.min(0); sz=A.max(0)-mn; r_=f.get('res',1); w,h=max(1,round(sz[0]*r_)),max(1,round(sz[1]*r_)); sc=np.array([w/max(sz[0],1e-6),h/max(sz[1],1e-6)])
            if f.get('grid'): mn=np.floor(mn+1e-4); w,h=(max(1,int(q)) for q in np.ceil(A.max(0)-mn-1e-4)); sc=np.ones(2)      # пиксели по целым координатам: шов сходится на стыке листов
            T=(A-mn)*sc
            pts=[(0,0),(w,0),(w,h),(0,h)] if f.get('fan') else [tuple(t) for t in T]
            p=Paint(w,h,pts,f.get('mat','olive'),up=abs(n[1])>.8,bevel=f.get('bevel',True),tone=f.get('tone'),seed=f.get('seed',''),skew=f.get('skew',.25))
            p.at=lambda x,y,z:(lambda q:tuple((np.array([np.dot(q,u),np.dot(q,v)])-mn)*sc))(s.T((x,y,z)))
            p.frame=(u,v,mn,sc,n,float(P[0]@n),s.K,s.O); p.nrm=n
            if f.get('grid'): p.frame=(fr[0],fr[1],mn,sc,fr[2],fr[3],s.K,s.O)
            if f.get('deco'): f['deco'](p)
            mask=np.ones((h,w),bool)
            for nx,ny,d in p.D: mask&=d>-1.3
            I=s.island(p,mask,f.get('own')); N=len(P); uv=(u,v,mn,sc)
            if f.get('fan'): C=P.mean(0); S+=[(I,uv,[C]+[P[t%N] for t in (a,a+1,a+2)]) for a in range(0,N,2)]
            else: S.append((I,uv,list(P)))
        s.add(dict(color=s.r.randrange(8),name=name,origin=list(origin),rotation=list(rot),export=True,visibility=True,locked=False,render_order='default',allow_mirror_modeling=True,
            vertices={},faces={},type='mesh')); s.raw.append((s.el[-1],s.stack[-1]['uuid'] if s.stack else '',S))
    def weld(s,near=.012,on=.02):
        """Сшить листы каждой кости: близкие вершины сводятся в одну, а вершина соседа, лёгшая на чужое ребро, становится вершиной и этого листа.
        Без этого на Т-стыках мерцают просветы, а обводка детали в игре вспыхивает точками. Повёрнутый меш сшивается только сам с собой."""
        by={}
        for e,bone,S in s.raw: by.setdefault((bone,e['uuid'] if any(e['rotation']) else ''),[]).append((e,S))
        for L in by.values():
            H={}; A=[]
            def vid(p):
                k=tuple(int(math.floor(x/.05)) for x in p)
                for q in ((k[0]+i,k[1]+j,k[2]+l) for i in (0,-1,1) for j in (0,-1,1) for l in (0,-1,1)):
                    for t in H.get(q,()):
                        if np.abs(A[t]-p).max()<near: return t
                A.append(np.round(np.array(p,float),3)); H.setdefault(tuple(int(math.floor(x/.05)) for x in A[-1]),[]).append(len(A)-1); return len(A)-1
            W=[(e,[(I,uv,[vid(p) for p in P]) for I,uv,P in S]) for e,S in L]; X=np.array(A)
            for e,S in W:
                V={}; F={}; o=np.array(e['origin'])
                for I,(u,v,mn,sc),K in S:
                    R=[]
                    for a,b in zip(K,K[1:]+K[:1]):
                        if a==b: continue
                        R.append(a); d=X[b]-X[a]; l=np.linalg.norm(d); t=(X-X[a])@d/l; m=(t>near)&(t<l-near)&(np.linalg.norm(X-X[a]-np.outer(t/l,d),axis=1)<on); R+=[int(i) for i in np.nonzero(m)[0][np.argsort(t[m])]]
                    R=[k for i,k in enumerate(R) if k not in R[:i]]
                    if len(R)<3: continue
                    P2=np.array([(X[k]@u,X[k]@v) for k in R]); T=(P2-mn)*sc
                    for q in facets(P2):
                        for t in q: V.setdefault(R[t],'v%03x'%len(V))
                        F['f%03x'%len(F)]=dict(isl=I,uv={V[R[t]]:[float(T[t][0]),float(T[t][1])] for t in q},vertices=[V[R[t]] for t in q],texture=0)
                e['faces']=F; e['vertices']={n:[round(float(q),4) for q in X[k]-o] for k,n in V.items()}
        s.raw=[]
    def pack(s,size):
        L=sorted(s.isl.values(),key=lambda i:(-i['h'],-i['w'])); used=np.zeros((size,size),bool)
        # полочная укладка с дозаполнением по маске
        for i in L:
            w,h=i['w']+2,i['h']+2; done=False
            sat=np.zeros((size+1,size+1),int); sat[1:,1:]=used.cumsum(0).cumsum(1)
            free=(sat[h:,w:]-sat[:-h,w:]-sat[h:,:-w]+sat[:-h,:-w])==0
            ys,xs=np.nonzero(free)
            if not len(ys): return None
            j=np.argmin(np.maximum(ys+h,xs+w)*1000+ys+xs); i['x'],i['y']=int(xs[j])+1,int(ys[j])+1; used[ys[j]:ys[j]+h,xs[j]:xs[j]+w]=True
        T=np.zeros((size,size,4),np.uint8)
        for i in L: T[i['y']:i['y']+i['h'],i['x']:i['x']+i['w']]=i['img']
        for _ in range(1): # подложка в 1 px, чтобы на стыках не просвечивало
            for dy,dx in ((0,1),(0,-1),(1,0),(-1,0)):
                R=np.roll(T,(dy,dx),(0,1)); m=(T[...,3]==0)&(R[...,3]>0); T[m]=R[m]
        for i in L: T[i['y']:i['y']+i['h'],i['x']:i['x']+i['w']][i['cut']]=0
        return T
    def fit(s,e):
        """Готовая деталь в размере size: форма меняется, рисунок остаётся тем же."""
        k=lambda P: [round(float(v)*s.size,4) for v in P]; e=dict(e)
        for q in ('from','to','origin'):
            if q in e: e[q]=k(e[q])
        if 'vertices' in e: e['vertices']={i:k(P) for i,P in e['vertices'].items()}
        return e
    def save(s,path,texname,size=256):
        s.weld()
        while (T:=s.pack(size)) is None: size*=2
        b=io.BytesIO(); Image.fromarray(T).save(b,'PNG'); src='data:image/png;base64,'+base64.b64encode(b.getvalue()).decode()
        E=[]
        for e in s.el:
            e=json.loads(json.dumps({k:v for k,v in e.items() if k!='faces'}))|{'faces':e['faces']}; F={}
            for k,f in e['faces'].items():
                f=dict(f)
                if e['type']=='cube':
                    I=f['uv']
                    if isinstance(I,dict):
                        r=[I['x'],I['y'],I['x']+I['w'],I['y']+I['h']]
                        f['uv']=r if k not in ('down',) else [r[0],r[3],r[2],r[1]]
                else:
                    I=f.pop('isl'); f['uv']={v:[round(p[0]+I['x'],4),round(p[1]+I['y'],4)] for v,p in f['uv'].items()}
                F[k]=f
            e['faces']=F; E.append(s.fit(e))
        def out(L): return [x if isinstance(x,str) else dict(uuid=x['uuid'],isOpen=False,children=out(x['children'])) for x in L]
        G=[dict(name=g['name'],origin=s.fit(g)['origin'],rotation=[0,0,0],color=0,uuid=g['uuid'],export=True,mirror_uv=False,isOpen=False,locked=False,visibility=True,autouv=0,selected=False) for g in s.groups]
        d=dict(meta=dict(format_version='5.0',model_format='free',box_uv=False),name=s.name,model_identifier='',visible_box=[1,1,0],variable_placeholders='',variable_placeholder_buttons=[],timeline_setups=[],unhandled_root_fields={},
            resolution=dict(width=size,height=size),elements=E,groups=G,outliner=out(s.root),
            textures=[dict(path='',name=texname,folder='',namespace='',id='0',group='',width=size,height=size,uv_width=size,uv_height=size,particle=True,use_as_default=False,layers_enabled=False,sync_to_project='',render_mode='default',render_sides='auto',pbr_channel='color',frame_time=1,frame_order_type='loop',frame_order='',frame_interpolate=False,visible=True,internal=True,saved=False,uuid=s.uid(),source=src)])
        json.dump(d,open(path,'w'),ensure_ascii=False); Image.fromarray(T).save(path.replace('.bbmodel','.png')); return size,len(s.isl)
    def stats(s):
        c=sum(e['type']=='cube' for e in s.el)
        q=sum(len(e['faces']) if e['type']=='mesh' else sum(x['texture'] is not None for x in e['faces'].values()) for e in s.el)
        return f'элементов {len(s.el)} (кубов {c}, мешей {len(s.el)-c}), граней {q}'
# --- заготовки
def f(v,out=None,mat='olive',deco=None,**k): return dict(v=v,out=out,mat=mat,deco=deco)|k
def mirror(s,pts):
    """Точки правого борта -> борт s (1 правый, -1 левый)."""
    return [(s*x,y,z) for x,y,z in pts]
def ring(c,r,n,ax,ph=0,ry=None):
    P=[]
    for i in range(n):
        a=2*math.pi*(i+ph)/n; p,q=r*math.cos(a),(ry or r)*math.sin(a)
        P.append({'x':(c[0],c[1]+p,c[2]+q),'y':(c[0]+q,c[1],c[2]-p),'z':(c[0]+q,c[1]+p,c[2])}[ax])
    return P
def loft(A,B,c=None,side=None,capA=None,capB=None):
    """Боковина между контурами A и B + крышки. side(i,n)->dict свойств или None"""
    n=len(A); F=[]; c=np.mean(A+B,0) if c is None else c
    for i in range(n):
        q=side(i) if callable(side) else dict(side or {})
        if q is None: continue
        F.append(dict(v=[A[i],A[(i+1)%n],B[(i+1)%n],B[i]],c=c)|q)
    if capA is not None: F.append(dict(v=A,out=np.mean(A,0)-c)|capA)
    if capB is not None: F.append(dict(v=B,out=np.mean(B,0)-c)|capB)
    return F
def cyl(c0,c1,r0,r1,n,ax,ph=.5,mat='olive',capA={},capB={},side=None):
    A,B=ring(c0,r0,n,ax,ph),ring(c1,r1,n,ax,ph); v={'x':(1,0,0),'y':(0,-1,0),'z':(0,0,1)}[ax]
    def sd(i):
        m=np.mean([A[i],A[(i+1)%n]],0)-np.array(c0); t=m[1]/max(r0,.01) if ax!='y' else (-m[0]-m[2])/max(r0,.01)/1.4
        k='h2' if t>.6 else 'a' if t>-.2 else 'b' if t>-.6 else 's1'
        def d(p):
            p.fill(k)
            if p.h>2: p.rect(0,0,p.w,1,'h1' if t>-.2 else 'h2'); p.rect(0,p.h-1,p.w,1,'s1' if t>-.2 else 's2')
            if side: side(p,i)
        return dict(mat=mat,v_axis=v,bevel=False,deco=d)
    return loft(A,B,side=sd,capA=None if capA is None else dict(mat=mat)|capA,capB=None if capB is None else dict(mat=mat)|capB)
def frustum(x0,z0,x1,z1,y0,y1,k,mat='olive',deco=None,cut=0,**kw):
    """Люк/крышка: низ x0..x1 z0..z1 на y0, верх уже на k; cut — скос углов"""
    def R(a,b,c,d,y,q):
        if not q: return [(a,y,b),(c,y,b),(c,y,d),(a,y,d)]
        return [(a+q,y,b),(c-q,y,b),(c,y,b+q),(c,y,d-q),(c-q,y,d),(a+q,y,d),(a,y,d-q),(a,y,b+q)]
    return loft(R(x0,z0,x1,z1,y0,cut),R(x0+k,z0+k,x1-k,z1-k,y1,cut),side=dict(mat=mat),capB=dict(mat=mat,deco=deco)|kw)
