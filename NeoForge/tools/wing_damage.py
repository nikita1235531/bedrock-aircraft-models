"""Generate visual wing sections from intact aircraft. Use the existing skin colours."""
import json
from pathlib import Path
import numpy as np
from PIL import Image

assets = Path(__file__).resolve().parents[1] / 'resources/assets/flightblocks'
# Span cut and representative impact sites in unmirrored model blocks.
layouts = {
    'mig_29': (4.72, [(2.68,.78),(3.96,1.79),(5.16,2.38)]),
    'su_33': (5.875, [(3.07,.62),(4.97,1.84),(6.56,2.79)]),
    'su_24m': (6.80, [(3.42,2.86),(5.46,3.54),(7.63,4.43)]),
}

def palette(name):
    src = assets/'textures/bedrock/vehicle'
    im = np.asarray(Image.open(src/(name+'.png')).convert('RGBA'))
    valid = im[:,:,3]==255
    ua = src/(name+'_ua.png')
    if ua.exists():
        alt = np.asarray(Image.open(ua).convert('RGBA'))
        for i in range(2):
            for j in range(2):
                valid &= np.all(alt[i::2,j::2]==im,axis=2)
    valid[635:900,:260]=False
    y,x = np.where(valid)
    rgb=im[y,x,:3].astype(int)
    colors=[]
    for tone in [(12,16,19),(45,49,54),(93,92,89),(177,176,166)]:
        k=np.argmin(((rgb-tone)**2).sum(axis=1))
        colors.append([(x[k]+.5)/1024,1-(y[k]+.5)/1024])
    return colors

def empty():
    return dict(normalized_uvs=True,positions=[],uvs=[],polys=[])

def add(mesh,points,tex,normal=None):
    for i in range(1,len(points)-1):
        ids=[0,i,i+1]
        a,b,c=[points[j] for j in ids]
        if np.linalg.norm(np.cross(b-a,c-a))<1e-10:continue
        face=[]
        for j in ids:
            k=len(mesh['positions'])
            mesh['positions'].append(np.round(points[j]*16,7).tolist())
            mesh['uvs'].append(np.round(tex[j],9).tolist())
            if normal is not None:
                n=normal[j]
                mesh.setdefault('normals',[]).append((n/np.linalg.norm(n)).round(7).tolist())
            face.append([k,0 if normal is None else k,k])
        mesh['polys'].append(face)

def cut_mesh(mesh,cut,side,colors):
    inside,outside,cap=empty(),empty(),empty()
    segments=[]
    for face in mesh['polys']:
        poly=[]
        for v,n,t in face:
            normal=mesh['normals'][n] if 'normals' in mesh else []
            poly.append(np.r_[np.array(mesh['positions'][v])/16,mesh['uvs'][t],normal])
        dist=[side*p[0]-cut for p in poly]
        for sign,dest in [(1,outside),(-1,inside)]:
            clipped=[]
            crossings=[]
            for j,e in enumerate(poly):
                a,b=dist[j-1],dist[j]
                if a*b<0:
                    p=poly[j-1]+(e-poly[j-1])*(a/(a-b))
                    clipped.append(p)
                    crossings.append(p[:3])
                if b*sign>=0:clipped.append(e)
            if sign==1 and len(crossings)==2:segments.append(crossings)
            if len(clipped)>=3:
                q=np.array(clipped)
                add(dest,q[:,:3],q[:,3:5],q[:,5:] if q.shape[1]==8 else None)
    middle=np.mean(segments,axis=(0,1))
    for j,(a,b) in enumerate(segments):
        # Dark ribs and a narrow exposed edge, visible only after separation.
        u,v=middle+.82*(a-middle),middle+.82*(b-middle)
        for points,tone in [([a,b,v,u],2+j%2),([u,v,middle],int(j%6==0))]:
            if np.cross(points[1]-points[0],points[2]-points[0])[0]*side>0:points.reverse()
            add(cap,points,[colors[tone]]*len(points))
    return inside,outside,cap

def punctures(mesh,x,z,side,large,colors):
    # Clip each patch to the real skin. No floating cards across a curved leading edge.
    triangles=np.array(mesh['positions'])[np.array(mesh['polys'])[:,:,0]]/16
    mark=empty()
    chips=['..3...','..11.2','.101..','..02..','.2....']
    torn=['...2.....','2..13...2','.2110.31.','..10112..','.100001.2','..1001...','..3211...','.1...3...']
    scar=['...23..','.2.11..','..10012','.10013.','..11...','.3.2...']
    patches=[(0,0,.048,scar),(.24,.15,.025,chips)] if not large else [
        (0,0,.066,torn),(.31,.18,.032,chips),(-.28,-.14,.026,scar)]
    for dx,dz,size,cells in patches:
        for i,row in enumerate(cells):
            for j,digit in enumerate(row):
                if digit=='.':continue
                xx=side*(x+dx+(j-(len(row)-1)/2)*size)
                zz=z+dz+(i-(len(cells)-1)/2)*size
                bounds=[(0,xx-size/2,1),(0,xx+size/2,-1),(2,zz-size/2,1),(2,zz+size/2,-1)]
                for tri in triangles:
                    if any(np.max((tri[:,axis]-edge)*sign)<0 for axis,edge,sign in bounds):continue
                    normal=np.cross(tri[1]-tri[0],tri[2]-tri[0])
                    if abs(normal[1])<1e-8:continue
                    clipped=list(tri)
                    for axis,edge,sign in bounds:
                        q=clipped
                        clipped=[]
                        for k,b in enumerate(q):
                            a=q[k-1]
                            d=(a[axis]-edge)*sign
                            e=(b[axis]-edge)*sign
                            if d*e<0:clipped.append(a+(b-a)*d/(d-e))
                            if e>=0:clipped.append(b)
                    if len(clipped)>=3:
                        # Mirrored X reverses winding. Determine outer skin by height.
                        add(mark,np.array(clipped)+[0,-np.sign(normal[1])*.007,0],
                            [colors[int(digit)]]*len(clipped))
    assert mark['polys']
    return mark

def build(name,cut,sites):
    file=assets/f'models/bedrock/vehicle/{name}.geo.json'
    data=json.loads(file.read_text())
    bones=data['minecraft:geometry'][0]['bones']
    by={b['name']:b for b in bones}
    if 'move_fb_scar0_1_l' in by:
        return
    colors=palette(name)
    for side,suffix in [(1,'l'),(-1,'r')]:
        def attach(key,parent,mesh):
            assert mesh['polys']
            bones.append(dict(name='move_fb_'+key+'_'+suffix,parent=parent,pivot=[0,0,0],poly_mesh=mesh))
        base=by[('move_fb_sweep_' if name=='su_24m' else 'pilot_wing_')+suffix]
        tip=by['move_fb_fold_'+suffix] if name=='su_33' else base
        for index,(x,z) in enumerate(sites):
            part=tip if index==2 else base
            for stage in (1,2):
                attach(f'scar{index}_{stage}',part['name'],punctures(part['poly_mesh'],x,z,side,stage==2,colors))
        if name!='su_33':
            for key,part in [('break',tip),('ailbreak',by['move_fb_ail_'+suffix])]:
                inner,outer,cap=cut_mesh(part['poly_mesh'],cut,side,colors)
                part['poly_mesh']=inner
                attach(key,part['name'],outer)
                attach(key+'cap',part['name'],cap)
    file.write_text(json.dumps(data,separators=(',',':'),ensure_ascii=False))

if __name__=='__main__':
    for name,args in layouts.items():build(name,*args)
