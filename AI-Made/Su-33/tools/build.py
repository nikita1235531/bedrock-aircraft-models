"""Су-33. Запуск: python3 -B build.py. Нос в -Z, верх +Y, левый борт = -X, 16 юнитов = 1 метр."""
import os, json
from geo import *
import hull, wings, gear, cockpit, anim
m = Model('Su-33')
with m.group('root'):
    with m.group('body', V(0, 2.3, 10.4)):
        hull.fuselage(m); hull.engines(m); hull.airbrake(m); hull.canopy(m); hull.details(m); hull.hook(m)
        gear.doors(m); gear.nose_leg(m); [gear.main_leg(m, s, n) for s, n in ((-1, 'l'), (1, 'r'))]
        wings.wing(m); wings.tail(m)
        with m.group('interior', V(0, 3, 4.8)): cockpit.cockpit(m)
here = os.path.dirname(os.path.abspath(__file__)); path = os.environ.get('OUT') or os.path.join(here, '..', 'Su-33.bbmodel'); size, _ = m.save(path, 'Su-33.png')
def turn(nm, deg):
    x, y, z = wings.AX[nm]; K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return ('matrix', lambda t: np.eye(3) + math.sin(math.radians(deg) * t) * K + (1 - math.cos(math.radians(deg) * t)) * K @ K, 0, 1)
rot = lambda v, t0=0, t1=1: ('rotation', v, t0, t1)
up = dict(gear_nose=('matrix', gear.fold('nose'), 0, 1.6), gear_l=('matrix', gear.fold('main', -1), 0, 1.6), gear_r=('matrix', gear.fold('main', 1), 0, 1.6)) | {n: ('rotation', (0, 0, -a), 1.6, 2.4) for n, a in gear.DOORS.items()}
anim.write(path, dict(gear_up=(2.4, 'hold', up), flaps_down=(1, 'hold', {k + n: turn(k + n, a) for n in 'lr' for k, a in (('flap_', 34), ('aileron_', 14), ('slat_', -16), ('slat_out_', -16))}), canopy_open=(1.8, 'hold', dict(canopy=rot((38, 0, 0), 0, 1.8))), airbrake=(1, 'hold', dict(airbrake=rot((-48, 0, 0)))), wings_fold=(2.5, 'hold', dict(wing_fold_l=rot((0, 0, -117), 0, 2.5), wing_fold_r=rot((0, 0, 117), 0, 2.5))), hook_down=(1, 'hold', dict(hook=rot((40, 0, 0))))))
b = lambda p: [round(-p[0] / 16, 4), round(p[1] / 16, 4), round(-p[2] / 16, 4)]; ax = lambda a: [round(-a[0], 4), round(a[1], 4), round(-a[2], 4)]
json.dump(dict(scale='16 units = 1 block', rider_scale=.75, wing_fold=dict(bones=['wing_fold_l', 'wing_fold_r'], axis='z', angle=117), hook=dict(bone='hook', angle=40), seats=[dict(name=nm, **({'driver': True} if i == 0 else {'gunner': True}), position=b((0, c['eye'][1] - 12.2, c['eye'][2] + 1)), eye=b(c['eye']), exit=b((-34, 0, c['eye'][2]))) for i, (nm, c) in enumerate(zip(('pilot',), CREW))],
    doors=[dict(bone='canopy', pivot=b(HOOD), axis='x', angle=38)], wheels=[dict(bone='wheel_nose', position=b(NOSE[1]), radius=NOSE[2] / 16, steer=True)] + [dict(bone='wheel_' + n, position=b((s * MAIN[1][0], *MAIN[1][1:])), radius=MAIN[2] / 16) for s, n in ((-1, 'l'), (1, 'r'))],
    landing_gear=dict(animation='gear_up', legs=['gear_nose', 'gear_l', 'gear_r'], doors=list(gear.DOORS)), screens=[dict(bone='screen_hdd', center=b(cockpit.HDD), size=[2.3 / 16, 2.3 / 16], normal=[0, 0, -1])],
    controls=dict(stick=[12, 9], throttle=25, pedals=14), surfaces=[dict(bone=k, axis=ax(a)) for k, a in wings.AX.items()] + [dict(bone=k, axis=[-1, 0, 0]) for k in ('stabilator_l', 'stabilator_r', 'canard_l', 'canard_r', 'airbrake')], nozzles=[b(V(s * hull.EX, hull.EY, 19.12)) for s in SX]), open(os.path.join(here, '..', 'pjm-vehicles.json'), 'w'), ensure_ascii=False, indent=1)
print(m.stats(), 'текстура', size)
