"""Generate the side-by-side game variant and its two-tone No. 05 skin after expand_fleet."""
import json
from copy import deepcopy
from PIL import Image, ImageDraw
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
                if z<-111.36:
                    # Flatten the radome towards the nose, preserving the join.
                    v[1]=43+(v[1]-43)*(1-.32*min(1,(-111.36-z)/48))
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
    def colour(x,y,z):
        if y>97:return (182,192,206)
        if y<41 or (abs(x)>37 and y<43.5):return (66,157,191)
        return (36,48,72) if y<60 else (43,55,78)
    for bone in model['minecraft:geometry'][0]['bones']:
        if 'poly_mesh' in bone and 'scar' not in bone['name']:
            project(bone['poly_mesh'],paint,colour)
    for (x,y),tone in paint.items():
        r,g,b,alpha=px[x,y]
        d=r-RAMPS[g-r,b-g]
        if (g-r,b-g)==(42,20):tone=(71,159,192)
        px[x,y]=tuple(max(0,min(255,c+d)) for c in (tone or (36,48,72)))+(alpha,)
    # Opposite side panels have both texture axes reversed.
    digits=['1110111','1010100','1010100','1010111','1010001','1010001','1110111']
    draw=ImageDraw.Draw(atlas)
    for side in (-1,1):
        for ink,pad in [('#e6dfda',1),('#af2e3e',0)]:
            for j,row in enumerate(digits):
                for i,bit in enumerate(row):
                    if bit=='1':
                        x=(620 if side==1 else 396)+side*(i-3)*2
                        y=11-side*(j-3)*2
                        draw.rectangle((x-pad,y-pad,x+1+pad,y+1+pad),fill=ink)
    atlas.save(folder/'su_34.png')


if __name__=='__main__':
    for folder,suffix in [('models/item','.json'),('animations/bedrock/vehicle','.animation.json'),('sbw/vehicles','.json')]:
        put(a/folder/('su_34'+suffix),source(a/folder,suffix))
    geo=a/'models/bedrock/vehicle'
    model=source(geo,'.geo.json')
    cockpit(model)
    put(geo/'su_34.geo.json',model)
    skin(model)
    plane=json.loads((data/'su_33.json').read_text().replace('su_33.png','su_34.png'))
    pilot=plane['Seats']
    crew=deepcopy(pilot)
    crew['Weapons']=[]
    for seat,x in ((pilot,-.338),(crew,.338)):
        seat['Position'][0]=seat['CameraPos']['Position'][0]=seat['DismountInfo']['EjectPosition'][0]=x
    plane['Seats']=[pilot,crew]
    save(data/'su_34.json',plane)
