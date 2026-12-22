from check_rafale import mesh,check
import numpy as np
for id in 'mig_29 mig_29_ua su_24m su_24m_ua su_30 su_33 su_34 rafale_c f16c f22'.split():
 hull=mesh(id.replace('_ua',''))
 cab=mesh('cab_'+id)
 hull.update(cab)
 cab={k:v for k,v in cab.items() if k in ("fine_avionics","move_fb_dials","move_fb_displays")}
 a=np.concatenate([q for p,q in cab.values()])
 lo,hi=a.min((0,1)),a.max((0,1))
 hits=[]
 for name,(_,b) in hull.items():
  if name in cab or not len(b):continue
  low,high=b.min(1),b.max(1)
  mask=((high>=lo)&(low<=hi)).all(1)
  b,low,high=b[mask],low[mask],high[mask]
  if not len(b):continue
  for i in range(0,len(a),128):
   group=a[i:i+128]
   mask=((high>=group.min((0,1)))&(low<=group.max((0,1)))).all(1)
   try:check(id,group,{name:b[mask]})
   except AssertionError:
    hits.append(name)
    print(id,name,group.mean((0,1)).round(3))
    break
 if not hits:print(id,"clear")
 assert not hits,(id,hits)
