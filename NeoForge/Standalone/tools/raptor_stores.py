"""Generate the three internal stores and their inventory and map artwork."""
from airframe import A,root,part,ring,bridge,cap,plate,tube,save
from math import cos,sin,pi
from PIL import Image,ImageDraw
import json
for name,length,accent,paint in [('aim120c',3.65,'#d7ac4c',0xc1cbd2),('aim9',2.94,'#707e87',0xd1d8dd),('raven',3.34,'#76b4bf',0x7d8d9e)]:
    part('body')
    tex=Image.new('RGB',(128,128),'white')
    d=ImageDraw.Draw(tex)
    for y,c in enumerate(['#f6fafb','#e2e8eb','#d8e1e5','#c6d0d5']):
        d.rectangle((0,8+6*y,127,13+6*y),c)
    for u in [5,36,65,112]:
        d.line((u,8,u,31),'#96a4b2')
        for v in range(10,32,5):d.point((u+2,v),'#7a8a9b')
    for u in [10,92]:d.rectangle((u,8,u+3,31),accent)
    d.rectangle((23,17,29,19),'#b85c55')
    d.rectangle((0,40,126,78),'#ccd5de')
    d.rectangle((0,40,126,45),'#f0f3f4')
    d.rectangle((76,46,99,49),accent)
    d.rectangle((31,40,37,78),'#a2afbb')
    tex.save(root/'textures/bedrock/projectile'/(name+'.png'))
    l=length/2
    ir=name=='aim9'
    raven=name=='raven'
    r=.083 if ir else .107
    def circle(z,w):return ring(0,0,z,w,w,12)
    nose=[(0,.044),(.023,.061),(.114,.064),(.18,r)] if ir else [(0,.032),(.061,.053),(.25,.09),(.39,r)]
    rows=[circle(z-l,w) for z,w in nose]
    cap(rows[0][::-1],0x293441)
    for k,(a,b) in enumerate(zip(rows,rows[1:])):
        bridge(a,b,0x263344 if ir or raven and k<2 else 0xd7e0e5)
    rear=circle(l-.085,r)
    for k in range(12):
        j=(k+1)%12
        v=8.2+(k%3)*7.8
        facepts=[rows[-1][j],rear[j],rear[k],rows[-1][k]]
        from airframe import face
        face(facepts,paint,(.002,(v+7.8)/128,.998,v/128))
    bridge(rear,circle(l,r*.9),0x526170)
    bridge(circle(l,r*.9),circle(l,r*.68),0x96a3aa)
    cap(circle(l,r*.68),0x17212b)
    profiles=[(l-.55,l-.087,.235,.19)]
    if ir:profiles+=[(-l+.29,-l+.61,.197,.16)]
    elif raven:profiles+=[(-.65,.43,.229,.49)]
    else:profiles+=[(-.29,.34,.227,.28)]
    for i in range(4):
        a=pi/4+i*pi/2
        x=A([cos(a),sin(a),0]);y=A([-sin(a),cos(a),0])
        for z,end,span,sweep in profiles:
            plate([x*t-y*.011+[0,0,f] for t,f in [(r*.9,z),(span,z+sweep),(span,end-.04),(r*.9,end)]],y*.022,paint,(.002,.316,.985,.61))
    save(name)
    for overlay in (False,True):
        im=Image.new('RGBA',(300,64) if overlay else (64,64))
        d=ImageDraw.Draw(im)
        def poly(coords,c):
            pts=[]
            for z,t in coords:
                a,b=z/length,t/length
                pts.append((107+151*a,32+151*b) if overlay else (32+39*(a+b),32+39*(b-a)))
            d.polygon(pts,c)
        color='#%06x'%paint
        for z,end,w,sw in profiles:
            for s in [-1,1]:poly([(z,0),(z+sw,w*s),(end,w*s),(end,0)],color)
        h=.105 if overlay else .17
        poly([(-l,0),(-l+.25,-h),(l,-h),(l,h),(-l+.25,h)],color)
        for z in [-l+.54,l-.63]:poly([(z,-h),(z+.09,-h),(z+.09,h),(z,h)],accent)
        im.save(root/'textures'/('overlay' if overlay else 'item')/(name+'.png'))
    (root/'models/item'/(name+'.json')).write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'flightblocks:item/'+name}},indent=2)+'\n')
