"""SBW oriented half-extents in blocks, measured on baked model parts."""
import json
from pathlib import Path
base=Path(__file__).resolve().parents[1]/'resources/data/flightblocks/sbw/vehicles'
for n in ['mig_29','su_33','su_24m']:
 p=base/(n+'.json')
 d=json.loads(p.read_text()); boxes=[]
 def box(x,y,z,a,b,c,part=None):
    v=dict(Position=[x,y,z],Size=[a,b,c])
    if part:v['Part']=part
    boxes.append(v)
 def pair(x,y,z,a,b,c,eng=False):
    for s in (-1,1):box(s*x,y,z,a,b,c,('MainEngine' if s<0 else 'SubEngine') if eng else None)
 if n=='mig_29':
    box(0,2.52,0,.8,.67,3.55)
    box(0,2.54,4.79,.65,.63,1.56)
    box(0,3.36,4.82,.48,.39,1.34)
    box(0,2.52,7.22,.47,.45,1.15)
    box(0,2.49,8.94,.26,.26,.69)
    box(0,2.41,-5.43,.46,.39,2.27)
    pair(1.13,2.03,.86,.72,.69,2.49)
    pair(1.05,2.1,-4.62,.65,.65,3.2,True)
    pair(1.73,3.48,-5.28,.2,.91,1.65)
    pair(1.85,4.94,-6.29,.17,.62,1.01)
    pair(2.6,2.44,-6.63,1.12,.14,1.07)
    pair(2.16,2.5,-1.02,.76,.19,2.08)
    pair(3.54,2.5,-1.8,.66,.16,1.49)
    pair(4.79,2.5,-2.36,.63,.14,1.01)
    pair(5.58,2.47,-2.86,.22,.11,.95)
    gear=(1.27,1.04,-.58,4.46)
 elif n=='su_33':
    box(0,2.89,0,.98,.67,4.1)
    box(0,2.91,5.75,.79,.69,2.26)
    box(0,3.76,5.37,.59,.44,1.64)
    box(0,2.92,8.69,.49,.44,.89)
    box(0,2.86,10.15,.24,.25,.64)
    box(0,2.72,-6.55,.59,.38,3.87)
    pair(1.32,2.31,.24,.74,.74,2.57)
    pair(1.34,2.33,-5.78,.74,.74,3.53,True)
    pair(1.87,4,-6.12,.21,1.12,2.03)
    pair(1.91,5.78,-7.42,.15,.73,1.08)
    pair(3,2.74,-7.95,1.21,.15,1.21)
    pair(2.01,2.99,2.52,1.09,.12,.56)
    pair(2.57,2.9,-1.27,1.03,.19,2.53)
    pair(4.12,2.86,-2.29,.7,.15,1.68)
    pair(5.45,2.81,-2.77,.67,.15,1.22)
    pair(6.76,2.72,-3.39,.66,.15,1.13)
    gear=(1.68,1.16,-1.52,5.01)
 else:
    box(0,2.43,.98,1.12,.89,3.82)
    box(0,2.57,6.18,.95,.73,1.84)
    box(0,3.46,6.38,.85,.4,1.21)
    box(0,2.61,8.95,.53,.49,1.08)
    box(0,2.57,10.92,.26,.25,1.04)
    box(0,2.66,-10.43,.39,.39,1.04)
    pair(1.42,2.35,.76,.48,.78,3.12)
    pair(.77,2.33,-6.51,.77,.78,3.91,True)
    box(0,4.02,-7.69,.19,1.13,2.32)
    box(0,5.93,-9.41,.15,.89,1.24)
    pair(2.35,2.5,-8.69,.97,.16,1.34)
    pair(4.07,2.52,-9.43,.78,.13,.81)
    pair(2.12,2.87,-2.81,.63,.21,1.87)
    # Last six before gear rotate around the model hinges.
    pair(3.59,2.9,-3.02,1.04,.17,1.68)
    pair(5.69,2.9,-3.99,1.08,.16,1.23)
    pair(7.84,2.86,-4.91,1.12,.15,1.17)
    gear=(1.52,1.15,-2,5.87)
 x,h,z,front=gear
 pair(x,h,z,.42,h,.64)
 box(0,h,front,.23,h,.59)
 d['OBB']=boxes
 print(n,len(boxes))
 p.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n')
