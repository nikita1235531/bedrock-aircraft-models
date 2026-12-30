"""Тор-М2 на гусеничном шасси. Запуск: python3 -B build.py. Нос в -Z, верх +Y, левый борт = -X, 20 юнитов на метр."""
import os
from geo import *
import hull, turret, cabin, operators, anim
# имя: (секунды, 'loop' или 'hold', {кость: (канал, конечное значение)})
ANIM = dict(radar_spin=(3, 'loop', dict(radar=('rotation', (0, 360, 0)))), radar_stow=(2.4, 'hold', dict(radar_fold=('rotation', (80, 0, 0)))),
    cells_open=(1.2, 'hold', dict(cell_door_l=('rotation', (0, 0, 92)), cell_door_r=('rotation', (0, 0, -92)))))
m = Model('Tor-M2')
with m.group('root'):
    with m.group('body', (0, Y0, 0)):
        hull.hull(m)
        with m.group('interior', (0, FL, -55)): cabin.build(m); operators.build(m)
    T = hull.running(m); turret.turret(m)
here = os.path.dirname(os.path.abspath(__file__)); path = os.environ.get('OUT') or os.path.join(here, '..', 'Tor-M2.bbmodel')
size, _ = m.save(path, 'Tor-M2.png'); anim.write(path, ANIM); print(m.stats(), 'текстура', size); cabin.numbers(os.path.join(here, '..', 'pjm-vehicles.json'), T)
