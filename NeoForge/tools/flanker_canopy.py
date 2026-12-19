"""Build the fixed canopy seat from the moving glazing's actual open edges."""
from collections import Counter
import math


def seal(geo, jet):
    bones={b['name']:b for b in geo['bones']}
    glass=bones['move_fb_glass']['poly_mesh']
    points=glass['positions']
    front=min(p[2] for p in points)
    rear=max(p[2] for p in points)
    rise=4.2 if jet=='su_30' else 2.8
    slope=rise/(rear-front)
    def sill(z):
        return 54.2+slope*(z-front)

    # Move the low corners of each arch, retaining roof height and the hinge axis.
    for name in ('move_fb_glass','pilot_glass','pilot_glass_frame'):
        mesh=bones[name]['poly_mesh']
        for p in mesh['positions']:
            x,y,z=p
            weight=max(0,min(1,(67-y)/12.8))
            p[1]=y+weight*(sill(z)-54.2)
        if name=='move_fb_glass':
            for n in mesh['normals']:
                x,y,z=n
                z-=slope*y
                length=math.sqrt(x*x+y*y+z*z)
                if length:n[:]=[x/length,y/length,z/length]

    # Trim the imported raised side panels and remove the opaque cross-piece in
    # the pilot's line of sight. Preserve the texture coordinates at each cut.
    body=bones['pilot_shell_body']
    old=body['poly_mesh']
    shell=body['poly_mesh']=dict(normalized_uvs=True,positions=[],uvs=[],polys=[])
    def add(poly):
        if len(poly)<3:return
        base=len(shell['positions'])
        for p in poly:
            shell['positions'].append(p[:3])
            shell['uvs'].append(p[3:])
        for i in range(1,len(poly)-1):
            shell['polys'].append([[a,0,a] for a in (base,base+i,base+i+1)])
    def split(poly,dist):
        pos,neg=[],[]
        for i,b in enumerate(poly):
            a=poly[i-1]
            u,v=dist(a),dist(b)
            if u*v<0:
                cut=[x+(y-x)*u/(u-v) for x,y in zip(a,b)]
                pos.append(cut)
                neg.append(cut)
            (pos if v>=0 else neg).append(b)
        return pos,neg
    for face in old['polys']:
        poly=[old['positions'][k]+old['uvs'][uv] for k,_,uv in face]
        if max(p[2] for p in poly)<=front or min(p[2] for p in poly)>=rear or max(p[1] for p in poly)<53:
            add(poly)
            continue
        poly,outer=split(poly,lambda p:p[2]-front)
        add(outer)
        poly,outer=split(poly,lambda p:rear-p[2])
        add(outer)
        poly,_=split(poly,lambda p:sill(p[2])-.18-p[1])
        add(poly)

    # Fair the taller two-seat spine into the last glass arch. Subdivide long
    # triangles first so a local height change does not bend the entire spine.
    if jet=='su_30':
        mesh=shell
        shell=body['poly_mesh']=dict(normalized_uvs=True,positions=[],uvs=[],polys=[])
        for face in mesh['polys']:
            poly=[mesh['positions'][k]+mesh['uvs'][uv] for k,_,uv in face]
            if min(p[2] for p in poly)<rear-.0001 or min(p[2] for p in poly)>rear+18 or max(p[1] for p in poly)<55:
                add(poly)
                continue
            pieces=[poly]
            for axis,at in [(2,rear+d) for d in (2,5,9,13,18)]+[(0,x) for x in (-12,-9,-7,-4,0,4,7,9,12)]:
                result=[]
                for q in pieces:
                    if min(p[axis] for p in q)<at<max(p[axis] for p in q):
                        result.extend(split(q,lambda p:p[axis]-at))
                    else:result.append(q)
                pieces=result
            for q in pieces:
                q=[p[:] for p in q]
                for p in q:
                    x,y,z=p[:3]
                    t=min(1,max(0,(z-rear)/18))
                    slope_factor=min(1,max(0,(y-54)/12))
                    reduction=3.45+2.25*min(1,(abs(x)/8)**2)
                    p[1]=y-reduction*slope_factor*(1-t)**2
                add(q)

    # Both sides of the gasket share the exact same boundary, including the
    # front fan and the entire rear arch. The inner rail extends down to the tub.
    counts=Counter()
    for face in glass['polys']:
        for a,b in zip(face,face[1:]+face[:1]):
            counts[tuple(sorted((a[0],b[0])))]+=1
    seat=dict(normalized_uvs=True,positions=[],uvs=[],polys=[])
    geo['bones'].append(dict(name='pilot_canopy_seat',parent=jet,pivot=[0,0,0],poly_mesh=seat))
    def strip(a,b,c,d,shade):
        i=len(seat['positions'])
        seat['positions'].extend([a,b,c,d])
        seat['uvs'].extend([[1013/2048,1-(993+shade*6)/1024]]*4)
        for tri in ((0,1,2),(2,3,0)):
            for winding in (tri,tri[::-1]):
                seat['polys'].append([[i+t,0,i+t] for t in winding])
    for (i,j),count in counts.items():
        if count!=1:continue
        a,b=points[i],points[j]
        if a[2]==b[2] and a[2] in (front,rear):
            dz=.85 if a[2]==rear else -.85
            c,d=([x,y-.35,z+dz] for x,y,z in (b,a))
            strip(a,b,c,d,1)
            if a[2]==rear:
                strip(d,c,[c[0],53,c[2]],[d[0],53,d[2]],0)
            else:
                strip(d,c,[c[0],51,c[2]],[d[0],51,d[2]],0)
            continue
        def rail(p):
            x,y,z=p
            sign=1 if x>0 else -1
            t=(z-front)/(rear-front)
            w=1.45+(.65 if jet=='su_33' else 2.65)*t
            return [[x+sign*.62,y-.12,z],[x+sign*w,y-.78,z],
                    [x+sign*w,y-3.5,z],[x-sign*.62,50.2,z],[x-sign*.62,y-.22,z]]
        u,v=rail(a),rail(b)
        strip(a,b,v[0],u[0],1)
        for k in range(4):strip(u[k],v[k],v[k+1],u[k+1],0 if k<2 else 1)
        strip(u[-1],v[-1],b,a,1)
    assert sum(c==1 for c in counts.values())==102


def hinged_hood(geo,jet):
    """Keep the windshield fixed. Split on a complete transverse vertex ring."""
    bones={b['name']:b for b in geo['bones']}
    glass=bones['move_fb_glass']['poly_mesh']
    rings=sorted(set(p[2] for p in glass['positions']))
    seam=next(z for z in rings if z>-92.84)
    rear=max((p for p in glass['positions'] if p[2]==rings[-1]),key=lambda v:v[1])
    bones['move_fb_canopy']['pivot']=[0,rear[1],rear[2]]
    arch=[p for p in glass['positions'] if p[2]==seam]
    assert len(arch)==33

    def section(m,faces):
        out=dict(polys=[],normalized_uvs=True)
        for column,attr in enumerate(('positions','normals','uvs')):
            used=sorted({v[column] for f in faces for v in f})
            idx={v:i for i,v in enumerate(used)}
            out[attr]=[m[attr][v] for v in used]
            if not column:out['polys']=[[[0,0,0] for v in f] for f in faces]
            for f,g in zip(faces,out['polys']):
                for v,w in zip(f,g):w[column]=idx[v[column]]
        return out

    for moving,fixed in [('move_fb_glass','move_fb_windscreen'),
                         ('pilot_glass','pilot_windshield_rail'),
                         ('pilot_glass_frame','pilot_windshield_frame')]:
        m=bones[moving]['poly_mesh']
        front,back=[],[]
        for f in m['polys']:
            zz=[m['positions'][v[0]][2] for v in f]
            if moving=='move_fb_glass':assert not min(zz)<seam<max(zz)
            (front if sum(zz)/len(zz)<seam else back).append(f)
        assert front and back
        bones[moving]['poly_mesh']=section(m,back)
        geo['bones'].append(dict(name=fixed,parent=jet,pivot=[0,0,0],poly_mesh=section(m,front)))

    # Rounded front bow rides with the raised hood, independently of the windshield.
    frame=bones['pilot_glass_frame']['poly_mesh']
    base=len(frame['positions'])
    for i,(x,y,z) in enumerate(arch):
        a,b=arch[max(0,i-1)],arch[min(i+1,32)]
        dx,dy=b[0]-a[0],b[1]-a[1]
        length=math.hypot(dx,dy)
        for j in range(8):
            angle=math.pi*j/4
            nx,ny,nz=dy/length*math.cos(angle),-dx/length*math.cos(angle),math.sin(angle)
            frame['positions'].append([x+.29*nx,y+.29*ny,z+.29*nz])
            frame['normals'].append([nx,ny,nz])
            frame['uvs'].append(frame['uvs'][0])
    for i in range(32):
        for j in range(8):
            a=base+8*i+j
            b=base+8*i+(j+1)%8
            for tri in ((a,b,a+8),(b,b+8,a+8)):
                frame['polys'].append([[k,k,k] for k in tri])
