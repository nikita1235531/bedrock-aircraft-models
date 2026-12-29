"""Су-24М. Запуск: python3 -B build.py. Нос в -Z, верх +Y, левый борт = -X, 16 юнитов = 1 метр. Крыло в покое сложено."""
import os, json
from geo import *
import hull, wings, gear, cockpit, anim
m = Model('Su-24M')
with m.group('root'):
    with m.group('body', (0, 36, 0)):
        hull.fuselage(m); hull.intakes(m); hull.glove(m); hull.nozzles(m); hull.canopy(m); hull.details(m)
        gear.doors(m); gear.nose_leg(m); [gear.main_leg(m, s, n) for s, n in ((-1, 'l'), (1, 'r'))]
        wings.wing(m); wings.tail(m); wings.belly_bombs(m)
        with m.group('interior', (0, 40, -96)): cockpit.cockpit(m)
here = os.path.dirname(os.path.abspath(__file__)); path = os.environ.get('OUT') or os.path.join(here, '..', 'Su-24M.bbmodel'); size, _ = m.save(path, 'Su-24M.png')
def turn(ax, deg, t0=0, t1=1):
    x, y, z = ax; K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return ('matrix', lambda t: np.eye(3) + math.sin(math.radians(deg) * t) * K + (1 - math.cos(math.radians(deg) * t)) * K @ K, t0, t1)
rot = lambda v, t0=0, t1=1: ('rotation', v, t0, t1); S = SWEEP
up = dict(gear_nose=('matrix', gear.fold('nose'), 0, 1.4), gear_l=('matrix', gear.fold('main', -1), 0, 1.4), gear_r=('matrix', gear.fold('main', 1), 0, 1.4), wheel_l=('matrix', gear.level(-1), 0, 1.4), wheel_r=('matrix', gear.level(1), 0, 1.4)) | {n: ('rotation', (0, 0, -a), 1.4, 2.2) for n, a in gear.DOORS.items()}
spread = {'wing_' + n: rot((0, s * S, 0), 0, 1.6) for s, n in ((-1, 'l'), (1, 'r'))} | {f'pylon_{n}{i}': rot((0, -s * S, 0), 0, 1.6) for s, n in ((-1, 'l'), (1, 'r')) for i in (2,)}
anim.write(path, dict(gear_up=(2.2, 'hold', up), wings_spread=(1.6, 'hold', spread),
    flaps_down=(2.4, 'hold', spread | {k + n: turn(wings.AX[k + n], a, 1.6, 2.4) for n in 'lr' for k, a in (('flap_', 28), ('flap_out_', 28), ('slat_', -16))}),
    canopy_open=(1.6, 'hold', dict(canopy_l=rot((48, 0, 0), 0, 1.6), canopy_r=rot((48, 0, 0), 0, 1.6))), airbrake=(1, 'hold', dict(airbrake_l=rot((52, 0, 0)), airbrake_r=rot((52, 0, 0))))))
b = lambda p: [round(-p[0] / 16, 4), round(p[1] / 16, 4), round(-p[2] / 16, 4)]; ax = lambda a: [round(-a[0], 4), round(a[1], 4), round(-a[2], 4)]
json.dump(dict(scale='16 units = 1 block', rider_scale=.75, seats=[dict(name=nm, **({'driver': True} if s < 0 else {'gunner': True}), position=b((s * EX_, CU, EYE[2] + 1)), eye=b((s * EX_, EYE[1], EYE[2])), exit=b((s * 34, 0, EYE[2]))) for s, nm in ((-1, 'pilot'), (1, 'navigator'))],
    doors=[dict(bone='canopy_' + n, pivot=b(tuple(U3(HOOD) + (s * 3.2, 0, 0))), axis='x', angle=48) for s, n in ((-1, 'l'), (1, 'r'))],
    wheels=[dict(bone='wheel_nose', position=b(NOSE[1]), radius=NOSE[2] / 16, steer=True)] + [dict(bone='wheel_' + n, position=b((s * MAIN[1][0], *MAIN[1][1:])), radius=MAIN[2] / 16) for s, n in ((-1, 'l'), (1, 'r'))],
    wing_sweep=dict(bones=['wing_l', 'wing_r'], pivots=[b((s * WP[0], *WP[1:])) for s in SX], rest_leading_edge=66, spread_leading_edge=16, turn=S, counter=[f'pylon_{n}{i}' for n in 'lr' for i in (2,)]),
    landing_gear=dict(animation='gear_up', legs=['gear_nose', 'gear_l', 'gear_r'], doors=list(gear.DOORS)), screens=[dict(bone=nm, center=b((EX_ - .2, y, cockpit.tz(48) + .6)), size=[4.4 / 16, 2.7 / 16], normal=[0, 0, -1]) for nm, y in (('screen_tv', 47.85), ('screen_radar', 44.45))],
    controls=dict(stick=[12, 9], throttle=25, pedals=14), surfaces=[dict(bone=k, axis=ax(a)) for k, a in wings.AX.items()] + [dict(bone=k, axis=[-1, 0, 0]) for k in ('stabilator_l', 'stabilator_r', 'airbrake_l', 'airbrake_r')],
    nozzles=[b(U(s * hull.EX, hull.EY, 230)) for s in SX], missiles=[dict(bone=f'missile_{k}') for k in ('l2', 'r2', 'c1', 'c2')], tanks=['tank_l', 'tank_r']), open(os.path.join(here, '..', 'pjm-vehicles.json'), 'w'), ensure_ascii=False, indent=1)
print(m.stats(), 'текстура', size)
