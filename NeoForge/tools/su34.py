"""Generate the side-by-side game variant and its two-tone No. 05 skin after expand_fleet."""
import json
import numpy as np
from copy import deepcopy
from PIL import Image, ImageDraw
from tail_clearance import fit
from loadouts import a, put
from expand_fleet import data, save
from su30_livery import RAMPS, project


def source(folder, suffix):
    path = folder / ('su_33'+suffix)
    return json.loads(path.read_text().replace('su_33','su_34'))


def resize(bone, scale, dx=0):
    for obj in [bone]+bone.get('cubes', []):
        # Rotated instrument cubes have their width along local Z or Y.
        if 'size' in obj:
            rx,ry,rz=obj.get('rotation',[0,0,0])
            axis=2 if abs(rz)==90 and abs(rx)==90 or abs(ry)==90 else 1 if abs(rz)==90 else 0
            centre=obj['origin'][0]+obj['size'][0]/2
            obj['origin'][axis]-=obj['size'][axis]*(scale-1)/2
            obj['size'][axis]*=scale
            obj['origin'][0]+=centre*(scale-1)+dx
        if 'pivot' in obj:
            obj['pivot'][0]=obj['pivot'][0]*scale+dx


def cockpit(model):
    bones=model['minecraft:geometry'][0]['bones']
    for bone in bones[:]:
        name=bone['name']
        if name in ('pilot_shell_body','pilot_spine','pilot_glass','pilot_glass_frame','move_fb_glass'):
            for v in bone['poly_mesh']['positions']:
                z=v[2]
                blend=max(0,min(1,(z+162)/50,(-12-z)/48))
                v[0]*=1+.64*blend
        elif name in ('pilot_rear_wall','pilot_collar','pilot_side_consoles','pilot_panel',
                      'instrument_deck','move_fb_panel_trim','move_fb_displays','move_fb_switches',
                      'move_fb_dials','move_fb_ready','move_fb_gear','move_fb_warn'):
            resize(bone,1.64)
        elif name=='pilot_seat' or 'center' in name:
            bones.remove(bone)
            for sign,side in ((-1,'right'),(1,'left')):
                copy=deepcopy(bone)
                copy['name']=name.replace('center',side) if 'center' in name else name+'_'+side
                if name=='pilot_seat':
                    if sign<0:
                        wall=copy['cubes'].pop()
                        base=dict(name='seat_back',parent=bone['parent'],pivot=[0,0,0],cubes=[wall])
                        resize(base,1.64)
                        bones.append(base)
                    else:
                        copy['cubes'].pop()
                if name.startswith('move_fb_power') and sign<0:
                    for part in [copy]+copy['cubes']:
                        for key in ('origin','pivot'):
                            if key in part:
                                part[key][0]=-part[key][0]-(part['size'][0] if key=='origin' else 0)
                resize(copy,.84 if name.startswith(('console','move_fb_power')) else 1,sign*5.408)
                bones.append(copy)


def reshape(mesh):
    # Rebuild the forward and aft sections. Keep the cockpit ring and engine joins.
    positions,uvs,normals,polys=[],[],[],[]
    def face(points,uv):
        n=np.cross(points[2]-points[0],points[1]-points[0])
        n/=max(np.linalg.norm(n),1e-10)
        ids=[]
        for v,t in zip(points,uv):
            i=len(positions)
            ids.append([i,i,i])
            positions.append(v.round(6).tolist())
            uvs.append(t.tolist())
            normals.append(n.round(6).tolist())
        polys.append(ids)
    for poly in mesh['polys']:
        pts=np.array([mesh['positions'][i] for i,_,_ in poly])
        tex=np.array([mesh['uvs'][k] for _,_,k in poly])
        z=pts[:,2]
        if z.max()<-161:continue
        if z.max()<-159 and z.min()<-161:continue
        if z.min()<-159 and z.max()<-159 and z.min()>-160.6:continue
        for v in pts:
            if v[2]<-159:
                v[:]=[v[0]*2.05,38.5+(v[1]-40.4)*1.48,-175]
            elif v[2]<-140:
                v[:]=[v[0]*1.37,40.5+(v[1]-42)*.88,-150]
            elif v[2]<-120:
                v[:]=[v[0]*1.22,42.5+(v[1]-42.4)*.97,-130]
            elif v[2]>160:
                v[:]=[v[0]*1.17,42+(v[1]-41)*1.06,198.44]
        # Additional stations round the bill in plan view and lengthen the tail fairing.
        if z.min()<-159 and z.max()>-159:
            stations=[(0,1,1,0),(.08,2.4,1.8,.05),(.26,2,1.42,.12),
                      (.6,1.4,1.2,.22),(1,1,1,0)]
        elif z.min()>130 and z.min()<140 and z.max()>160:
            stations=[(0,1,1,0),(.38,.84,1,.6),(.88,1.35,1.21,.2),(1,1,1,0)]
        else:
            face(pts,tex)
            continue
        def ring(t,w,h,lift):
            q=pts[[0,3]]*(1-t)+pts[[1,2]]*t
            cy=38.5+2*t if q[0,2]<0 else 41.2+.8*t
            q[:,0]*=w
            q[:,1]=cy+(q[:,1]-cy)*h+lift
            return q,tex[[0,3]]*(1-t)+tex[[1,2]]*t
        last,prev=ring(*stations[0])
        for station in stations[1:]:
            cur,uv=ring(*station)
            face([last[0],cur[0],cur[1],last[1]],[prev[0],uv[0],uv[1],prev[1]])
            last,prev=cur,uv
    mesh.update(positions=positions,normals=normals,uvs=uvs,polys=polys)


def dimensions(model):
    bones=model['minecraft:geometry'][0]['bones']
    by={b['name']:b for b in bones}
    reshape(by['pilot_shell_body']['poly_mesh'])
    # 16 model pixels per block. Include the neutral pose hinge clearance.
    tip=max(v[0] for v in by['move_fb_tip_l']['poly_mesh']['positions'])
    top=max(v[1] for v in by['pilot_fin_l']['poly_mesh']['positions'])
    for b in bones:
        m=b.get('poly_mesh')
        if not m:continue
        name=b['name']
        for v in m['positions']:
            if abs(v[0])>116.4:
                v[0]=np.sign(v[0])*(116.4+(abs(v[0])-116.4)*(117.565-116.4)/(tip-116.4))
            if v[1]>70:
                v[1]=70+(v[1]-70)*(6.09*16+.08448-70)/(top-70)
        if name.startswith(('pilot_wing_', 'move_fb_fold_', 'move_fb_tip_', 'move_fb_ail_', 'move_fb_flap_', 'move_fb_tail_')):
            # The inherited canard cap shares a fan centre with the main wing.
            # Give it its own centre inside the canard to keep the gap clear.
            if name.startswith('pilot_wing_'):
                cap=[]
                for face in m['polys']:
                    points=[m['positions'][i] for i,_,_ in face]
                    if (all(abs(abs(v[0])-40)<.01 for v in points)
                            and min(v[2] for v in points)<-38 and max(v[2] for v in points)>-26):
                        cap.append(face)
                rim={tuple(m['positions'][i]) for f in cap for i,_,_ in f if m['positions'][i][2]<-38}
                centre=len(m['positions'])
                m['positions'].append(np.mean(sorted(rim),axis=0).tolist())
                for face in cap:
                    for item in face:
                        if m['positions'][item[0]][2]>-26:
                            item[0]=centre
            # Split the UVs at the leading edge so the underside cannot inherit the upper paint.
            for poly in m['polys']:
                a,b1,c=[np.array(m['positions'][i]) for i,_,_ in poly[:3]]
                n=np.cross(c-a,b1-a)
                origin=232 if n[1]>0 else 624
                for item in poly:
                    x,_,z=m['positions'][item[0]]
                    item[2]=len(m['uvs'])
                    m['uvs'].append([(origin+wing_u(z))/1024,1-(516+abs(x))/1024])


def wing_u(z):
    return 8+1.65*(z+74)


def panel_skin(base):
    # Shared plan projection keeps panel seams continuous across moving parts.
    scale=4
    tile=Image.new('RGB',(384*scale,120*scale),base)
    ink=ImageDraw.Draw(tile)
    def shade(delta):
        return tuple(v+delta for v in base)
    def pt(x,z):
        return round(scale*wing_u(z)),round(scale*x)
    def seam(x,z,x1,z1,depth=12):
        a,b=pt(x,z),pt(x1,z1)
        dx,dy=(3,0) if abs(x1-x)>abs(z1-z) else (0,3)
        ink.line([(u+dx,v+dy) for u,v in (a,b)],shade(7),3)
        ink.line([a,b],shade(-depth),3)
    def hatch(x,z):
        u,v=pt(x,z)
        for radius,d in [(10,-13),(7,5),(3,-9)]:
            ink.ellipse((u-radius,v-radius,u+radius,v+radius),fill=shade(d))
    # Leading edge strips, spar lines, and the hinged trailing surfaces.
    for x0,x1,front,rear,stations in [
        (31,118,lambda x:.75*x-44,lambda x:49+max(0,x-94)*.26,[40,55,74,94,108,116]),
        (19,70,lambda x:.714*x+75,lambda x:.17*x+128,[32,49,64])]:
        for i,(l,r) in enumerate(zip([x0]+stations,stations+[x1])):
            ink.polygon([pt(l,front(l)),pt(r,front(r)),pt(r,rear(r)),pt(l,rear(l))],
                        fill=shade([0,2,-1,1][i%4]))
            for f in (front,rear):
                seam(l,f(l),r,f(r))
            seam(l,front(l)+3,r,front(r)+3,8)
            seam(l,(front(l)+rear(l))*.5,r,(front(r)+rear(r))*.5,7)
            if l!=x0:
                seam(l,front(l),l,72 if x1==118 else rear(l)+10,9)
            for x in range(l+2,r,3):
                u,v=pt(x,rear(x)-1.6)
                ink.rectangle((u,v,u+3,v+3),shade(13))
    seam(40,59,116,69,8)
    seam(15,-66,50,-44,8)
    seam(32,-55,32,-32,8)
    for x,z in [(46,27),(60,35),(80,40),(101,46),(39,116),(55,124)]:
        hatch(x,z)
    return tile.resize((384,120),Image.Resampling.LANCZOS)


def skin(model):
    folder=a/'textures/bedrock/vehicle'
    atlas=Image.open(folder/'su_33.png').convert('RGBA')
    px=atlas.load()
    paint={}
    for y in range(512):
        for x in range(1024):
            r,g,b,alpha=px[x,y]
            if alpha and (g-r,b-g) in RAMPS:
                paint[x,y]=None
    upper_body=(30,39,62)
    def colour(x,y,z):
        if y>97:return (182,192,206)
        if y<42 or (abs(x)>37 and y<43.5):return (69,157,191)
        if z>45 and y<44:return (62,142,181)
        return upper_body if y<60 else (38,47,70)
    for bone in model['minecraft:geometry'][0]['bones']:
        if 'poly_mesh' in bone and 'scar' not in bone['name']:
            project(bone['poly_mesh'],paint,colour)
    for (x,y),tone in paint.items():
        r,g,b,alpha=px[x,y]
        d=r-RAMPS[g-r,b-g]
        if (g-r,b-g)==(42,20):tone=(71,159,192)
        px[x,y]=tuple(max(0,min(255,c+d)) for c in (tone or upper_body))+(alpha,)
    # Opposite side panels have both texture axes reversed.
    digits=['1110111','1010100','1010100','1010111','1010001','1010001','1110111']
    draw=ImageDraw.Draw(atlas)
    for side in (-1,1):
        for ink,pad in [('#e6dfda',1),('#af2e3e',0)]:
            for j,row in enumerate(digits):
                for i,bit in enumerate(row):
                    if bit=='1':
                        x=(620 if side==1 else 396)+side*(i-3)*3
                        y=11-side*(j-3)*3
                        draw.rectangle((x-pad,y-pad,x+2+pad,y+2+pad),fill=ink)
    for origin,base in [(232,upper_body),(624,(69,157,188))]:
        assert not atlas.crop((origin,516,origin+384,636)).getchannel('A').getbbox()
        atlas.paste(panel_skin(base),(origin,516))
    atlas.save(folder/'su_34.png')


if __name__=='__main__':
    for folder,suffix in [('models/item','.json'),('animations/bedrock/vehicle','.animation.json'),('sbw/vehicles','.json')]:
        put(a/folder/('su_34'+suffix),source(a/folder,suffix))
    geo=a/'models/bedrock/vehicle'
    model=source(geo,'.geo.json')
    cockpit(model)
    dimensions(model)
    fit({b["name"]: b for b in model["minecraft:geometry"][0]["bones"]})
    put(geo/'su_34.geo.json',model)
    skin(model)
    plane=json.loads((data/'su_33.json').read_text().replace('su_33.png','su_34.png'))
    # SBW game settings, between the Su-24M and the Su-33.
    plane['EngineInfo'].update(SpeedRate=.855, Increment=.96, Decrement=1.02,
        PitchSpeed=.96, RollSpeed=.91, YawSpeed=.92, LiftSpeed=1.03, Resistance=.84)
    pilot=plane['Seats']
    crew=deepcopy(pilot)
    crew['Weapons']=[]
    for seat,x in ((pilot,-.338),(crew,.338)):
        seat['Position'][0]=seat['CameraPos']['Position'][0]=seat['DismountInfo']['EjectPosition'][0]=x
    plane['Seats']=[pilot,crew]
    save(data/'su_34.json',plane)
