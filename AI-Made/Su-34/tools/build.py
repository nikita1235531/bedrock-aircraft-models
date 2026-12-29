"""Су-34. Запуск: python3 -B build.py. Нос в -Z, верх +Y, левый борт = -X, 16 юнитов = 1 метр."""
import os, json
from geo import *
import hull, wings, gear, cockpit, anim
m = Model('Su-34')
with m.group('root'):
    with m.group('body', V(0, 2.3, 10.4)):
        hull.fuselage(m); hull.engines(m); hull.canopy(m); hull.details(m)
        gear.doors(m); gear.nose_leg(m); gear.ladder(m); [gear.main_leg(m, s, n) for s, n in ((-1, 'l'), (1, 'r'))]
        wings.wing(m); wings.tail(m)
        with m.group('interior', V(0, 2.75, 4.4)): cockpit.cockpit(m)
here = os.path.dirname(os.path.abspath(__file__)); path = os.environ.get('OUT') or os.path.join(here, '..', 'Su-34.bbmodel'); size, _ = m.save(path, 'Su-34.png')
def turn(nm, deg):
    x, y, z = wings.AX[nm]; K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return ('matrix', lambda t: np.eye(3) + math.sin(math.radians(deg) * t) * K + (1 - math.cos(math.radians(deg) * t)) * K @ K, 0, 1)
rot = lambda v, t0=0, t1=1: ('rotation', v, t0, t1)
up = dict(gear_nose=('matrix', gear.fold('nose'), 0, 1.6), gear_l=('matrix', gear.fold('main', -1), 0, 1.6), gear_r=('matrix', gear.fold('main', 1), 0, 1.6), bogie_l=('matrix', gear.bogie(-1), 0, 1.6), bogie_r=('matrix', gear.bogie(1), 0, 1.6)) | {n: ('rotation', (0, 0, -a), 1.6, 2.4) for n, a in gear.DOORS.items()}
anim.write(path, dict(gear_up=(2.4, 'hold', up), flaps_down=(1, 'hold', {k + n: turn(k + n, a) for n in 'lr' for k, a in (('flaperon_', 24), ('slat_', -16))}), ladder_down=(1.8, 'hold', dict(ladder=rot((-76, 0, 0), 0, 1.2), ladder_low=('position', (0, 0, -17), 1.2, 1.8)))))
b = lambda p: [round(-p[0] / 16, 4), round(p[1] / 16, 4), round(-p[2] / 16, 4)]; ax = lambda a: [round(-a[0], 4), round(a[1], 4), round(-a[2], 4)]
json.dump(dict(scale='16 units = 1 block', rider_scale=.75, seats=[dict(name=c['n'], **({'driver': True} if i == 0 else {'gunner': True}), position=b((c['eye'][0], c['eye'][1] - 12.2, c['eye'][2] + 1)), eye=b(c['eye']), exit=b((c['eye'][0] * 6, 0, c['eye'][2]))) for i, c in enumerate(CREW)],
    doors=[dict(bone='ladder', pivot=b(V(0, 2.40, 7.74)), axis='x', angle=-76)], wheels=[dict(bone='wheel_nose', position=b(NOSE[1]), radius=NOSE[2] / 16, steer=True)] + [dict(bone=f'wheel{k}_{n}', position=b((s * (MAIN[1][0] + WHX), MAIN[1][1], MAIN[1][2] + q * WHZ)), radius=MAIN[2] / 16) for s, n in ((-1, 'l'), (1, 'r')) for q, k in ((-1, ''), (1, '_rear'))],
    landing_gear=dict(animation='gear_up', legs=['gear_nose', 'gear_l', 'gear_r'], bogies=['bogie_l', 'bogie_r'], doors=list(gear.DOORS)), screens=[dict(bone=f'screen_{i + 1}', center=b(cockpit.at_screen(x, y)), size=[2.5 / 16, 2.5 / 16], normal=[0, 0, -1]) for i, (x, y) in enumerate(cockpit.MFD)],
    controls=dict(stick=[12, 9], throttle=25, pedals=14), surfaces=[dict(bone=k, axis=ax(a)) for k, a in wings.AX.items()] + [dict(bone=k, axis=[-1, 0, 0]) for k in ('stabilator_l', 'stabilator_r', 'canard_l', 'canard_r')], nozzles=[b(V(s * hull.EX, hull.EY, 19.12)) for s in SX]), open(os.path.join(here, '..', 'pjm-vehicles.json'), 'w'), ensure_ascii=False, indent=1)
print(m.stats(), 'текстура', size)
