# Су-24М

16 юнитов = 1 метр настоящей машины = 1 блок. Нос в −Z, левый борт −X. Длина с ПВД около 24 блоков, размах 17,6 при развёрнутом крыле.

- `Su-24M.bbmodel`, `Su-24M.png`: модель и текстура 1024×1024
- `pjm-vehicles.json`: два места, глаза, колёса, створки фонаря, шасси, поворот крыла, рули с осями, экраны, бомбы, сопла в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `wing_l/r` (поворот крыла), `slat_*`, `flap_*`, `flap_out_*`, `spoiler_*`, `stabilator_*`, `rudder`, `airbrake_*`, `canopy_l/r`, `gear_nose/l/r` с колёсами, `gear_door_*`, `nozzle_*`, `pylon_*`, `tank_l/r`, `missile_l2/r2/c1/c2`, в кабине `stick_l/r`, `throttle`, `gear_lever`, `pedal_*`, `screen_tv`, `screen_radar`.

**Анимации:** `gear_up`, `wings_spread`, `flaps_down` (разворачивает крыло и выпускает закрылки), `canopy_open`, `airbrake`. В покое крыло сложено, как на референсе. Пилоны под подвижной частью крыла при повороте смотрят вперёд.

**Источники:** форма по трёхпроекционному чертежу Су-24М с airwar.ru и модели [Su-24M Fencer Bomber](https://sketchfab.com/3d-models/su-24m-fencer-bomber-59faf89f4a0c48df82d1561a4bcb1966) автора Tim Samedov, по ней же окраска и расположение приборов кабины. Геометрия и текстура свои. В игре не проверялась. Поля `landing_gear`, `wing_sweep`, `surfaces`, `screens` и `controls` заработают, когда их начнёт читать мод.
