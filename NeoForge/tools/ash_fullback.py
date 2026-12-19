"""Build the Flight Blocks 1.21.1 visual override from the 4.6-8.9 Su-34 Check export."""
from pathlib import Path
import json
import sys
import zipfile
import numpy as np
from PIL import Image
from tail_clearance import fit
from fullback_paint import paint

root=Path(__file__).resolve().parents[1]
src=root/'resources/assets/flightblocks'
work=root.parent/'AshVehicle/Su-34'
dest=Path(sys.argv[2])
dest.mkdir(exist_ok=True,parents=True)
_,_,faces=json.loads(Path(sys.argv[1]).read_text())[0]
points=np.asarray(faces['positions']).reshape(-1,4,3)*[-16,16,16]
uvs=np.asarray(faces['uvs']).reshape(-1,4,2).clip(0,1)
assert len(points)==5020, 'Expected the original AshVehicle 4.6-8.9 Su-34'
model=json.loads((src/'models/bedrock/vehicle/su_34.geo.json').read_text())
geo=model['minecraft:geometry'][0]
bones={b['name']:b for b in geo['bones']}
geo['description']['texture_width']=2048
atlas=Image.new('RGBA',(2048,1024))
atlas.paste(Image.open(src/'textures/bedrock/vehicle/su_34.png'))
for name,b in bones.items():
    if name.startswith(('pilot_wing_', 'pilot_fin_', 'pilot_intake_', 'pilot_fairing_', 'move_fb_tail_',
                        'move_fb_rudder_', 'move_fb_flap_', 'move_fb_fold_', 'move_fb_tip_', 'move_fb_ail_',
                        'pilot_spine','pilot_shell_body')):
        b.pop('poly_mesh',None)
    elif 'poly_mesh' in b and name!='move_fb_glass':
        for uv in b['poly_mesh']['uvs']:
            uv[0]*=.5
    if name=='move_fb_brake':
        b['pivot'][1]-=4.2
        for v in b['poly_mesh']['positions']:v[1]-=4.2
    if name.startswith('move_fb_displays'):
        # The panel renderer binds a separate dynamic texture.
        for c in b['cubes']:
            for f in c['uv'].values():
                f['uv'][0]*=2
                f['uv_size'][0]*=2


def cut(poly,axis,at,positive):
    result=[]
    for i,b in enumerate(poly):
        a=poly[i-1]
        da,db=a[axis]-at,b[axis]-at
        if da*db<0:
            result.append(a+(b-a)*(-da/(db-da)))
        if (db>=0 if positive else db<=0):
            result.append(b)
    return result if len(result)>2 else []


def emit(name,poly):
    if not len(poly): return
    m=bones[name].setdefault('poly_mesh',dict(positions=[],uvs=[],normalized_uvs=True,polys=[]))
    for j in range(1,len(poly)-1):
        a,b,c=poly[0],poly[j],poly[j+1]
        if np.linalg.norm(np.cross(b[:3]-a[:3],c[:3]-a[:3]))<1e-6:continue
        face=[]
        for x,y,z,u,v in [a,b,c]:
            k=len(m['positions'])
            m['positions'].append([round(x,5),round(y,5),round(z,5)])
            if name=='move_fb_glass':
                m['uvs'].append([round(.5+x/32,7),round((-z-58)/55,7)])
            elif name=='pilot_glass_frame':
                m['uvs'].append([185.5/2048,1-223.5/1024])
            else:
                m['uvs'].append([round(.5+.5*u,7),round(1-v,7)])
            face.append([k,0,k])
        m['polys'].append(face)


def wing(poly,flap,side):
    sign=1 if side=='l' else -1
    inside=cut(poly,0,94*sign,sign<0)
    outer=cut(poly,0,94*sign,sign>0)
    emit(('move_fb_flap_' if flap else 'pilot_wing_')+side,inside)
    emit(('move_fb_ail_' if flap else 'move_fb_fold_')+side,cut(outer,0,116.4*sign,sign<0))
    emit('move_fb_tip_'+side,cut(outer,0,116.4*sign,sign>0))


# The Ash windshield, frame and body stay at their original coordinates.
# Fit only the Flight Blocks instruments and seats inside the smaller opening.
scale=.70
eye=np.array([-5.408*scale,54.9,-75.])
offset=eye-scale*np.array([-5.408,62.56,-78.96])
geo['bones'].append(dict(name='move_fb_eye',parent='su_34',pivot=eye.tolist()))
for name,b in bones.items():
    if name in ('pilot_glass','pilot_glass_frame','move_fb_glass'):
        b.pop('poly_mesh',None)
    if name in ('pilot_collar','pilot_rear_wall','seat_back'):
        b.pop('cubes',None)
    if name.startswith(('pilot_panel','pilot_side_consoles','pilot_seat_', 'instrument_deck',
                        'console_', 'seat_', 'move_fb_dashboard','move_fb_displays','move_fb_dials',
                        'move_fb_warn','move_fb_ready','move_fb_gear','move_fb_panel_trim',
                        'move_fb_switches','move_fb_stick_','move_fb_power_','move_fb_pedal_')):
        b['pivot']=(np.array(b['pivot'])*scale+offset).tolist()
        for cube in b.get('cubes',[]):
            for key in ('origin','pivot'):
                if key in cube:cube[key]=(np.array(cube[key])*scale+offset).tolist()
            cube['size']=(np.array(cube['size'])*scale).tolist()

bones['move_fb_canopy']['pivot']=[0,64.3,-60]


# Face spans in the original baked model. Reuse the native moving landing gear,
# instrument panel, pylons and engine petals instead of copying fixed substitutes.
for i,(p,t) in enumerate(zip(points,uvs)):
    # The donor's fixed stabilator fairings extend through the moving engine petals.
    if i//6 in (199,200,205,206,207,209,210,214):continue
    if 138<=i<870 or 2022<=i<2268 or 2508<=i<2754 or 4054<=i<4900:continue
    # The donor panes are thin boxes. Keep just the outer sheet for the
    # transparent pass, so the cockpit can be seen through both sides.
    pane=3970<=i<4054
    if pane and (i-3970)%6!=1:continue
    x,y,z=p.T
    side='l' if x.mean()>0 else 'r'
    xx=x*.84619
    yy=y*.8568
    stations=[-230.462,-148,-94,-7,76,114,146,222.81]
    targets=[-175,-111.4,-60,-8,49,82,132,198.44]
    if i<24:
        name='move_fb_rudder_'+side
    elif 54<=i<138:
        name='move_fb_tail_'+side
    elif 1290<=i<1380 or 1584<=i<1590:
        name='pilot_fin_'+side
    elif (24<=i<54 or 870<=i<924 or 1386<=i<1428 or 1560<=i<1584 or
          1590<=i<1632 or 2754<=i<2772 or 2790<=i<2796):
        name='wing'
    elif 1782<=i<2022 or 2268<=i<2508:
        name='pilot_intake_'+side
        xx=xx+np.sign(xx)*1.8
        yy=yy+1.4
    else:
        name='body'
    # Split surfaces before the length adjustment so adjacent boxes stay flush.
    pieces=[np.column_stack([xx,yy,z,t])]
    for station in stations[1:-1]:
        if z.min()<station<z.max():
            last=pieces.pop()
            pieces.extend([cut(last,2,station,False),cut(last,2,station,True)])
    for piece in pieces:
        poly=np.array(piece)
        poly[:,2]=np.interp(poly[:,2],stations,targets)
        if pane:
            emit('move_fb_glass',poly)
        elif 3000<=i<3006 or 3554<=i<3560:
            emit('pilot_glass_frame',poly)
        elif name=='wing' and poly[:,1].max()>40:
            wing(poly,24<=i<54 or 870<=i<900 or 1392<=i<1428,side)
        elif name in ('body','wing'):
            emit('pilot_shell_body',poly)
        else:
            emit(name,poly)

for side,sign in [('l',1),('r',-1)]:
    for part in ('rudder','flap','ail','tail'):
        bone=bones['move_fb_'+part+'_'+side]
        p=np.asarray(bone['poly_mesh']['positions'])
        bone['pivot'][2]=float(p[:,2].min())-(.4 if part!='rudder' else .5)
        bone['pivot'][1]=float((p[:,1].min()+p[:,1].max())/2)
        if part=='rudder':bone['pivot'][0]=sign*32.25
    for index in range(3):
        for stage in (1,2):
            scar=bones[f'move_fb_scar{index}_{stage}_{side}']['poly_mesh']
            for v in scar['positions']:
                v[2]+=[9,14,14][index]
                v[1]=46.98 if v[1]>45 else 43.85
fit(bones)
paint(model,atlas)
atlas.save(dest/"su_34.png")
(dest/'su_34.geo.json').write_text(json.dumps(model,separators=(',',':')))

# The JSON and PNG in the pack are editable directly. No donor Java code is loaded.
with zipfile.ZipFile(root/'FlightBlocks-Ash-Su34.zip','w',zipfile.ZIP_DEFLATED) as pack:
    pack.writestr('pack.mcmeta',json.dumps({'pack':{'pack_format':34,'description':'Flight Blocks 0.5.17 • AshVehicle Su-34 | Minecraft 1.21.1'}},ensure_ascii=False))
    pack.write(dest/'su_34.geo.json','assets/flightblocks/models/bedrock/vehicle/su_34.geo.json')
    pack.write(dest/'su_34.png','assets/flightblocks/textures/bedrock/vehicle/su_34.png')
    for folder in ('item','vehicle_icon','vehicle_icon/container'):
        icon=dest/'textures'/folder/'su_34.png'
        if icon.is_file():
            pack.write(icon,'assets/flightblocks/textures/'+folder+'/su_34.png')
    pack.write(work/'COPYING','COPYING')
    pack.write(work/'CREDITS.txt','CREDITS.txt')
