"""One-time mesh migration from 0.14.2, after su34_uv.py and pylons.py."""
from airbrakes import load, cut
from airframe import parts, part, save, box, face
import numpy as np
from math import sin, cos, tau

load('su_34', None)
def opening(x, y0, y1, z0, z1):
    return [(np.array(axis),limit) for axis,limit in [
        ((1,0,0),-x),((-1,0,0),-x),((0,1,0),y0),((0,-1,0),-y1),
        ((0,0,1),z0),((0,0,-1),-z1)]]

# Open the belly and the aisle in the double skin, leaving the dorsal panels intact.
cut('airframe',opening(.345,1.3,2.65,-3.42,-2.52),lambda q:True)
cut('airframe',opening(.345,2.54,3.8,-4.7,-2.52),lambda q:True,False)
parts['move_fb_canopy'][1]=(-.345,2.276,-2.97)
parts['entry_hatch'][3][:,0]*=1.30
parts['entry_hatch'][3][:,1]-=.131
parts['entry_hatch'][3][:,2]=(parts['entry_hatch'][3][:,2]+2.97)*1.12-2.97
white=(359.5/1024,19.5/1024)*2
part('access_liner')
for side in [-1,1]:
    box(side*.352,2.415,-2.97,.025,.32,.94,0x40515f,white)
    box(side*.34,2.57,-3.32,.04,.05,1.52,0x889ba5,white)
    box(side*.305,2.71,-3.03,.035,.56,.035,0x9caab0,white)
    box(side*.305,2.975,-3.18,.035,.035,.34,0xb9c3c6,white)
    box(side*.305,2.87,-3.34,.035,.22,.035,0xe3aa45,white)
for z in (-3.434,-2.506):
    box(0,2.415,z,.71,.32,.028,0x32424e,white)
box(0,2.51,-3.8,.68,.06,.72,0x263745,white)
box(0,2.55,-3.46,.65,.025,.055,0xe1aa40,white)
box(0,2.94,-2.49,.72,1.18,.035,0x364553,white)
# Continue the cheek paint to the last panel seam. Leave only the tip white.
for f in parts['airframe'][3].reshape(-1,4,9):
    if f[:,2].max() < -6.52 and f[:,2].min() > -10.25 and f[:,2].min() < -7.5:
        if f[:,2].mean() < -9.22:
            f[:,3:5]=white[:2]
            f[:,8]=0xf5f6f7
        else:
            f[:,3]=(398.3+np.clip((f[:,1]-1.78)*9,0,13))/1024
            f[:,4]=(398.3+np.clip((-f[:,2]-6.6)*8,0,22))/1024
            f[:,8]=0xffffff
save('su_34')

load('rafale_c',None)
for side,sign in [('l',-1),('r',1)]:
    v=parts['move_fb_canard_'+side][3]
    v[abs(v[:,0])<1.05,0]=sign*1.0347
    # Broader triangular root, clipped tip and a much straighter trailing edge.
    for station,front,back,new_front,new_back in [
        (1.035,-3.711,-2.433,-3.711,-2.285),
        (1.420,-3.292,-2.190,-3.345,-2.197),
        (2.312,-2.306,-1.662,-2.495,-1.997),
        (2.431,-2.167,-1.732,-2.380,-2.035)]:
        mask=abs(abs(v[:,0])-station)<.002
        v[mask,2]=new_front+(v[mask,2]-front)*(new_back-new_front)/(back-front)
        v[mask,1]=3.147+(v[mask,1]-3.147)*.78
    for f in v.reshape(-1,4,9):
        n=np.cross(f[1,:3]-f[0,:3],f[2,:3]-f[0,:3])
        if np.linalg.norm(n)>1e-8:
            f[:,5:8]=n/np.linalg.norm(n)*np.sign(n@f[0,5:8])
    v[:,3]=(952.2+40*v[:,2])/1024
    v[:,4]=(528+40*abs(v[:,0]))/1024
    # Deepen the support under the moving root, without stretching the tip.
    v=parts['canard_pivot_'+side][3]
    v[abs(v[:,0])<.81,1]-=.044
save('rafale_c')

load('su_33',None)
body=parts['airframe']
q=body[3].reshape(-1,4,9)
# Pick a clean naval panel with a longitudinal seam on both cheeks.
for index in (294,324,832,1386,775,877):
    f=q[index]
    for axis,start,span in ((3,233,10),(4,407,38)):
        values=f[:,axis]
        f[:,axis]=(start+span*(values-values.min())/np.ptp(values))/1024
# Inset belly UVs to prevent sampling neighbouring islands on oblique views.
for f in q:
    x,y,z=f[:,:3].mean(0)
    if -5.8<z<2 and abs(x)<1.9 and y<2.6 and np.ptp(f[:,2])>.25:
        for axis in (3,4):
            span=np.ptp(f[:,axis])
            if span>2/1024:
                f[:,axis]+=(f[:,axis].mean()-f[:,axis])*.95/(1024*span)
# Keep the full shoulder blocks, projecting the cheek paint across their sides.
for f in q[1899:1943]:
    f[:,3]=(233+np.clip((f[:,1]-2.46)*43,0,10))/1024
    f[:,4]=(407+(f[:,2]+6.7)*6)/1024
# A dark, open-looking bore, without a hub or blades.
for index in (3332,3909):
    assert abs(q[index,:,2].mean()-9.225)<.01
    q[index,:,2]-=.08
part('exhaust_liners')
white=(872.5/1024,443.5/1024)*2
for x in (-1.204,1.204):
    def point(r,z,a):return (x+r*cos(a),2.072+r*sin(a),z)
    for i in range(24):
        a,b=i*tau/24,(i+1)*tau/24
        face([point(.37,9.25,a),point(.37,9.25,b),point(.33,9.16,b),point(.33,9.16,a)],0x232b34,white)
        face([point(.33,9.16,a),point(.33,9.16,b),(x,2.072,9.16)],0x0d1016,white)
save('su_33')
