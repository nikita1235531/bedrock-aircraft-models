"""Adapt Blockbench 4/5 Flankers to the Flight Blocks moving skeleton.
Run 'prepare' on the bbmodel folder, bake the intermediate projectile_*.json
with tests/Check.java -Dexport=true, then run 'fit' using that work folder.
"""
import base64, json, sys, io, zipfile
from pathlib import Path
import numpy as np
from PIL import Image

assets=Path('resources/assets/flightblocks')
work=Path(sys.argv[2])
def prepare(src, jet):
    doc=json.loads((src/('su_30sm.bbmodel' if jet=='su_30' else 'su_33.bbmodel')).read_text(encoding='utf8'))
    (work/(jet+'.png')).write_bytes(base64.b64decode(doc['textures'][0]['source'].split(',')[-1]))
    groups={g['uuid']:g for g in doc.get('groups',[])}
    cubes={e['uuid']:e for e in doc['elements']}
    gear={}
    bones=[]
    def visit(out):
        for item in out:
            if isinstance(item,str):continue
            g=groups.get(item['uuid'],item)
            name=g['name'].lower()
            visit(item['children'])
            if 'gear' in name:gear[name]=g['origin']
            if name not in ('fgear','lgear','rgear','frgearhatch','fgearhatch','lgearhatch','lgearhatch2','rgearhatch',
                            'bone21','bone27','bone3','bone4','bone5','bone23','bone24','fr_wheels2') and name not in ('main','group','group2','group4','group7','group8','group9','group10','lflap','rflap',
                            'blflap','brflap','vblflap','vbrflap','flflap','frflap'):continue
            b=dict(name=f'move_{len(bones)}_{name}',pivot=[0,0,0],cubes=[])
            for key in item['children']:
                if not isinstance(key,str):continue
                e=cubes[key]
                x,y,z=e['from']
                X,Y,Z=e['to']
                a,h,c=e.get('origin',[0,0,0])
                rx,ry,rz=e.get('rotation',[0,0,0])
                cube=dict(origin=[-X,y,z],size=[X-x,Y-y,Z-z],pivot=[-a,h,c],rotation=[-rx,-ry,rz])
                if e.get('inflate'):cube['inflate']=e['inflate']
                if e.get('box_uv'):
                    cube['uv']=e['uv_offset']
                    cube['mirror']=e.get('mirror_uv',False)
                else:
                    cube['uv']={}
                    for side,f in e['faces'].items():
                        if f.get('texture') is None:continue
                        u,v,U,V=f['uv']
                        if side in ('up','down'):u,v,U,V=U,V,u,v
                        cube['uv'][side]=dict(uv=[u,v],uv_size=[U-u,V-v])
                b['cubes'].append(cube)
            if b['cubes']:bones.append(b)
    visit(doc['outliner'])
    (work/(jet+'.pivots')).write_text(json.dumps(gear))
    geometry=dict(description=dict(identifier='geometry.'+jet,texture_width=1024,texture_height=1024),bones=bones)
    (work/('projectile_'+jet+'.json')).write_text(json.dumps({'format_version':'1.12.0','minecraft:geometry':[geometry]}))

def parts(jet):
    for name,_,data in json.loads((work/('projectile_'+jet+'.json.baked')).read_text()):
        if not data.get('positions'):continue
        pos=np.asarray(data['positions']).reshape(-1,4,3)*[-16,16,16]
        uv=np.asarray(data['uvs']).reshape(-1,4,2)
        yield name.split('_',2)[-1],pos,uv

if sys.argv[1]=='prepare':
    for jet in ('su_30','su_33'):prepare(Path(sys.argv[3]),jet)
if sys.argv[1]=='stats':
    for name,p,u in parts(sys.argv[3]):
        print(name,len(p),p.min((0,1)).round(),p.max((0,1)).round())
if sys.argv[1]=='inspect':
    for name,p,u in parts(sys.argv[3]):
        if name not in ('main','group','group7'):continue
        for i,v in enumerate(p.reshape(-1,24,3)):
            x,y,z=v.mean(0)
            if x<-.5:continue
            if (z<-50 and v[:,1].max()>60) or (z>145 and x<36) or (x>58 and i%6==0):
                print(name,i,*map(int,v.min(0)),':',*map(int,v.max(0)))
def clip(poly,axis,k,greater):
    out=[]
    for i,b in enumerate(poly):
        a=poly[i-1]
        l,r=a[axis]-k,b[axis]-k
        if l*r<0:out.append(a+(b-a)*l/(l-r))
        if (r>=0 if greater else r<=0):out.append(b)
    return out if len(out)>=3 else []

def fit(jet):
    gp=assets/'models/bedrock/vehicle'/(jet+'.geo.json')
    tp=assets/'textures/bedrock/vehicle'/(jet+'.png')
    with zipfile.ZipFile('FlightBlocks-0.5.22-AMW.jar') as base:
        model=json.loads(base.read(gp.relative_to('resources').as_posix()))
        texture=base.read(tp.relative_to('resources').as_posix())
    geo=model['minecraft:geometry'][0]
    bones={b['name']:b for b in geo['bones']}
    assert geo['description']['texture_width']==1024, 'Start with the pre-import base model'
    geo['description']['texture_width']=2048
    atlas=Image.new('RGBA',(2048,1024))
    atlas.paste(Image.open(io.BytesIO(texture)),(0,0))
    atlas.paste(Image.open(work/(jet+'.png')),(1024,0))
    for n,b in bones.items():
        if n.startswith(('pilot_wing_', 'pilot_fin_', 'pilot_intake_', 'pilot_fairing_', 'move_fb_tail_',
                         'move_fb_rudder_', 'move_fb_flap_', 'move_fb_fold_', 'move_fb_tip_', 'move_fb_ail_',
                         'pilot_spine','pilot_shell_body')):
            b.pop('poly_mesh',None)
        elif 'poly_mesh' in b and n!='move_fb_glass':
            for uv in b['poly_mesh']['uvs']:uv[0]*=.5
        if n=='move_fb_displays':
            for c in b['cubes']:
                for f in c['uv'].values():
                    f['uv'][0]*=2
                    f['uv_size'][0]*=2

    def emit(n,p):
        if len(p)<3:return
        m=bones[n].setdefault('poly_mesh',dict(positions=[],uvs=[],normalized_uvs=True,polys=[]))
        base=len(m['positions'])
        for x,y,z,u,v in p:
            m['positions'].append([round(x,5),round(y,5),round(z,5)])
            m['uvs'].append([round(.5+.5*u,7),round(1-v,7)])
        for j in range(1,len(p)-1):
            if np.linalg.norm(np.cross(p[j][:3]-p[0][:3],p[j+1][:3]-p[0][:3]))>1e-6:
                m['polys'].append([[k,0,k] for k in (base,base+j,base+j+1)])

    # Use the actual Blockbench legs, tyres, rims and hatch leaves, including their hinge points.
    gear=json.loads((work/(jet+'.pivots')).read_text())
    def gear_point(p):
        return [-p[0]*.835,p[1]*.846,p[2]*.846-6]
    for b in list(geo['bones']):
        n=b['name']
        if n.startswith('move_fb_door_'):geo['bones'].remove(b)
        if n.startswith(('move_gear_','move_fb_wheel_')):b.pop('cubes',None)
    for i,leg,door in [(-1,'lgear','lgearhatch'),(1,'rgear','rgearhatch' if jet=='su_30' else 'lgearhatch2'),
                       (0,'fgear','fgearhatch' if jet=='su_30' else 'frgearhatch')]:
        bones['move_gear_'+str(i)]['pivot']=gear_point(gear[leg])
        n='move_fb_hatch_'+str(i)
        bones[n]=dict(name=n,parent=jet,pivot=gear_point(gear[door]))
        geo['bones'].append(bones[n])
    leg_id={'lgear':-1,'rgear':1,'fgear':0,'fr_wheels2':0}
    wheel_id={'bone21':0,'bone27':0,'bone3':0,'bone4':1,'bone5':1,'bone23':-1,'bone24':-1}
    door_id={'fgearhatch':0,'frgearhatch':0,'lgearhatch':-1,'lgearhatch2':1,'rgearhatch':1}
    for name,p,u in parts(jet):
        if name in leg_id:n='move_gear_'+str(leg_id[name])
        elif name in wheel_id:n='move_fb_wheel_'+str(wheel_id[name])
        elif name in door_id:n='move_fb_hatch_'+str(door_id[name])
        else:continue
        for xyz,uv in zip(p,u):
            emit(n,np.column_stack([xyz*[.835,.846,.846]+[0,0,-6],uv]))
    for i in (-1,0,1):
        wheel=bones['move_fb_wheel_'+str(i)]
        points=np.asarray(wheel['poly_mesh']['positions'])
        wheel['pivot']=((points.min(0)+points.max(0))/2).tolist()
    # Keep landing lights on the imported fork rather than at the old axle.
    axis=bones['move_fb_wheel_0']['pivot']
    for i,c in enumerate(bones['move_fb_lenses']['cubes']):
        c['origin']=[axis[0]+(i-.5)*1.5-c['size'][0]/2,axis[1]+6,axis[2]-1.8]
        c.pop('rotation',None)
        c.pop('pivot',None)
    # Use small metal swatches in the unoccupied atlas margin.
    swatches=[(67,69,76),(52,54,60),(83,85,91)] if jet=='su_30' else [(76,139,172),(58,112,150),(96,164,193)]
    for i,color in enumerate(swatches):
        atlas.paste(color+(255,),(1010,990+i*6,1016,996+i*6))
    brake=bones['move_fb_brake']['poly_mesh']
    for face in brake['polys']:
        pts=np.array([brake['positions'][v[0]] for v in face])
        shade=1 if np.ptp(pts[:,1])>1 else (2 if abs(pts[:,0].mean())>8 else 0)
        for v in face:brake['uvs'][v[2]]=[1013/2048,1-(993+shade*6)/1024]
    for n,b in bones.items():
        if n.startswith('move_fb_extra_pylon_'):
            for c in b['cubes']:
                for face in c['uv'].values():face.update(uv=[1012,992],uv_size=[2,2])

    # Match the existing seats and engine mounts without moving the camera or hardpoints.
    stations=[-220,-138,-78,-60,0,85,131,157,210]
    target=[-172,-111,-60,-46,-6,49,98,131,170]
    if jet=='su_30': target[2:4]=[-47,-30]
    for name,points,tex in parts(jet):
        if name in leg_id or name in wheel_id or name in door_id:continue
        for i,(p,t) in enumerate(zip(points,tex)):
            box=points[(i//6)*6:(i//6+1)*6].reshape(-1,3)
            x,y,z=box.mean(0)
            side='l' if x>0 else 'r'
            sign=1 if x>0 else -1
            if name in ('lflap','rflap'):group='flap'
            elif name in ('blflap','brflap'):group='move_fb_tail_'+side
            elif name.startswith('vb'):group='move_fb_rudder_'+side
            elif name in ('group2','group4'):group='pilot_intake_'+side
            elif name in ('group9','group10','group8') or (name=='group' and len(points)==12):group='pilot_fairing_'+side
            elif abs(x)>29 and z>95 and box[:,1].max()>60:group='pilot_fin_'+side
            elif (abs(box[:,0]).max()>48 and z<135 and y>46 and not name.startswith('f')):group='wing'
            else:group='pilot_shell_body'
            # The imported cockpit furniture would cover the live instruments.
            q=np.column_stack([p[:,0]*.835,p[:,1]*.846+1,p[:,2],np.clip(t,0,1)])
            pieces=[q]
            for k in stations[1:-1]:
                if p[:,2].min()<k<p[:,2].max():
                    last=pieces.pop()
                    pieces.extend([clip(last,2,k,False),clip(last,2,k,True)])
            for piece in pieces:
                if len(piece)<3:continue
                poly=np.asarray(piece)
                poly[:,2]=np.interp(poly[:,2],stations,target)
                if group in ('wing','flap'):
                    inside=clip(poly,0,94*sign,sign<0)
                    outer=clip(poly,0,94*sign,sign>0)
                    emit(('move_fb_flap_' if group=='flap' else 'pilot_wing_')+side,inside)
                    emit(('move_fb_ail_' if group=='flap' else 'move_fb_fold_')+side,clip(outer,0,116.4*sign,sign<0))
                    emit('move_fb_tip_'+side,clip(outer,0,116.4*sign,sign>0))
                else:emit(group,poly)
    for side in ('l','r'):
        for part in ('rudder','flap','ail','tail','fold'):
            bone=bones['move_fb_'+part+'_'+side]
            p=np.asarray(bone['poly_mesh']['positions'])
            bone['pivot'][1]=float((p[:,1].min()+p[:,1].max())/2)
            if part!='fold':bone['pivot'][2]=float(p[:,2].min())
            if part=='rudder':bone['pivot'][0]=float(p[:,0].mean())
    # Seat the moving brake against the lower spine of each donor airframe.
    def spine_height(z):
        heights=[]
        shell=bones['pilot_shell_body']['poly_mesh']
        for face in shell['polys']:
            a,b,c=(np.array(shell['positions'][idx]) for idx,_,_ in face)
            if z<min(a[2],b[2],c[2]) or z>max(a[2],b[2],c[2]):continue
            basis=np.column_stack(((b-a)[::2],(c-a)[::2]))
            if abs(np.linalg.det(basis))<1e-6:continue
            u,v=np.linalg.solve(basis,np.array([.5,z])-a[::2])
            if min(u,v,1-u-v)>=-1e-6:heights.append((a+u*(b-a)+v*(c-a))[1])
        return max(heights)
    height=[spine_height(5.1),spine_height(29.9)]
    for v in brake['positions']+[bones['move_fb_brake']['pivot']]:
        f=(v[2]-5)/25
        v[1]+=(height[0]-60.9)*(1-f)+(height[1]-58.5)*f
    sys.path.insert(0,str(Path(__file__).parent))
    from flanker_canopy import seal, hinged_hood
    seal(geo,jet)
    hinged_hood(geo,jet)
    result=work/'fitted'
    result.mkdir(exist_ok=True)
    (result/gp.name).write_text(json.dumps(model,separators=(',',':')))
    atlas.save(result/tp.name)

if sys.argv[1]=='fit':
    for jet in ('su_30','su_33'):fit(jet)
