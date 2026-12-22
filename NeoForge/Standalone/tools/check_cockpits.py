from check_rafale import mesh,check
import numpy as np
for id in 'mig_29 mig_29_ua su_24m su_24m_ua su_30 su_33 su_34 rafale_c f16c f22'.split():
 hull=mesh(id.replace('_ua',''))
 cab=mesh('cab_'+id)
 a=np.concatenate([q for p,q in cab.values()])
 lo,hi=a.min((0,1)),a.max((0,1))
 hits=[]
 for name,(_,b) in hull.items():
  if name in cab or not len(b):continue
  b=b[((b.max(1)>=lo)&(b.min(1)<=hi)).all(1)]
  try:check(id,a,{name:b})
  except AssertionError:hits.append(name)
 assert not hits,(id,hits)
 print(id,"clear")
