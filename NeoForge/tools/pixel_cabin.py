from pathlib import Path
import json,zipfile,io,math
from PIL import Image,ImageDraw
import numpy as np

base=zipfile.ZipFile("FlightBlocks-0.5.25-AMW.jar")
ash={}
for name in ['su_30','su_33','su_34','mig_29','su_24m']:
    path='assets/flightblocks/models/bedrock/vehicle/'+name+'.geo.json'
    data=json.loads(base.read(path))
    g=data['minecraft:geometry'][0]
    W,H=[g['description']['texture_'+k] for k in ('width','height')]
    mask=Image.new('1',(W,H))
    pen=ImageDraw.Draw(mask)
    for b in g['bones']:
        m=b.get('poly_mesh')
        if m:
            assert m['normalized_uvs']
            pts=[(x*W,(1-y)*H) for x,y in m['uvs']]
            for poly in m['polys']:
                pen.polygon([pts[v[2]] for v in poly],fill=1)
        for c in b.get('cubes',[]):
            if isinstance(c['uv'],list):
                x,y=c['uv'];w,h,d=c['size']
                pen.rectangle((x,y,x+2*(w+d),y+d+h),fill=1)
            else:
                for a in c['uv'].values():
                    x,y=a['uv'];w,h=a['uv_size']
                    pen.rectangle((min(x,x+w),min(y,y+h),max(x,x+w),max(y,y+h)),fill=1)
    used=np.array(mask)
    used[640:896,:256]=True
    def free():
        for y,x in zip(*np.where(~used)):
            if x+10<=W and y+10<=H and not used[y:y+10,x:x+10].any():
                used[y:y+10,x:x+10]=True
                yield int(x+1),int(y+1)
    slots=free()
    tiles={}
    for b in g['bones']:
        n=b['name'].removeprefix('move_fb_')
        seat=n.startswith('seat_')
        if not (seat or n.startswith(('stick_','power_','console_','pedal_')) or n in ('pilot_side_consoles','panel_trim','switches','dials','pilot_panel')):continue
        for i,c in enumerate(b.get('cubes',[])):
            x,y,z=c['size']
            if not isinstance(c['uv'],dict):continue
            u,v=next(iter(c['uv'].values()))['uv']
            # Keep original warning colors, dial faces, straps and legends.
            if seat:
                if sorted([x,y,z])[1]<1.4:continue
                kind=5 if i%2 else 4
            elif 600<=u<729 and 955<=v<995:kind=int((u-600)//32)
            elif n=='pilot_side_consoles' and u in (990,996,920,837):kind={990:1,996:3,920:2,837:0}[u]
            elif n=='switches' and max(x,y,z)>.65:kind=1
            elif n.startswith('console_') and max(x,y,z)>2:kind=0
            else:continue
            for side,a in c['uv'].items():
                w,h=(x,z) if side in ('up','down') else (z,y) if side in ('east','west') else (x,y)
                if min(w,h)<=0:continue
                ratio=w/h
                shape=0 if .52<ratio<1.92 else 1 if ratio>1 else 2
                key=(kind,shape)
                if key not in tiles:tiles[key]=next(slots)
                a.update(uv=tiles[key],uv_size=[8,8])
    print(name,len(tiles))
    def save(p,raw):
        if name=='su_34':ash[p]=raw
        else:(Path('resources')/p).write_bytes(raw)
    save(path,json.dumps(data,separators=(',',':'),ensure_ascii=False).encode())
    for suffix in (['','_ua'] if W==1024 else ['']):
        p=path.replace('/models/','/textures/').replace('.geo.json',suffix+'.png')
        im=Image.open(io.BytesIO(base.read(p))).convert('RGBA')
        scale=im.width//W
        for (kind,shape),(u,v) in tiles.items():
            color=[(24,34,41),(46,63,73),(69,92,99),(118,145,145),(45,63,57),(65,83,70)][kind]
            w,h=[(8,8),(8,3),(3,8)][shape]
            tile=Image.new('RGB',(w,h))
            for j in range(h):
                for i in range(w):
                    d=[-4,0,3,0,0,6,-3][(i*7+j*3+i*j+kind*3+i//2)%7]
                    if kind>=4 and j%4==2:d-=10
                    if i==0 or j==0:d=23
                    if i==w-1 or j==h-1:d=-15
                    if shape==0 and kind<4 and i in (1,6) and j in (1,6):d=42
                    if shape==0 and kind==2 and j==3 and 2<=i<=5:d=-31
                    tile.putpixel((i,j),tuple(k+d for k in color))
            im.paste(tile.resize((8*scale,8*scale),Image.Resampling.NEAREST),(u*scale,v*scale))
        buf=io.BytesIO()
        im.save(buf,'PNG')
        save(p,buf.getvalue())
pack=Path('FlightBlocks-Ash-Su34.zip')
with zipfile.ZipFile(pack) as src,zipfile.ZipFile(pack.with_suffix('.tmp'),'w') as dst:
    for f in src.infolist():dst.writestr(f,ash.get(f.filename,src.read(f)))
pack.with_suffix('.tmp').replace(pack)
