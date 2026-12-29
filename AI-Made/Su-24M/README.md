# Су-24М

16 юнитов = 1 метр настоящей машины = 1 блок. Нос в −Z, левый борт −X. Длина с ПВД около 24 блоков, размах 17,6.

- `Su-24M.bbmodel`, `Su-24M.png`: модель и текстура 1024×1024
- `pjm-vehicles.json`: два места, глаза, колёса, створки фонаря, шасси, поворот крыла, рули с осями, экраны, сопла в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `wing_l/r` (поворот крыла), `slat_*`, `flap_*`, `flap_out_*`, `spoiler_*`, `stabilator_*`, `rudder`, `airbrake_*`, `canopy_l/r`, `gear_nose/l/r` с колёсами, `gear_door_*`, `nozzle_*`, в кабине `stick_l/r`, `throttle`, `gear_lever`, `pedal_*`, `screen_tv`, `screen_radar`.

**Анимации:** `gear_up`, `wings_sweep` (складывает крыло), `flaps_down`, `canopy_open`, `airbrake`. В покое крыло развёрнуто.

**Источники:** форма по трёхпроекционному чертежу Су-24М с airwar.ru; внешний вид и окраска по модели [SU-24 Fencer](https://sketchfab.com/3d-models/su-24-fencer-jet-fighter-aircraft-fbac9a5779a64506a80f6c9bf71fa8c2) автора freakgames; расположение приборов кабины по модели [Su-24M Fencer Bomber](https://sketchfab.com/3d-models/su-24m-fencer-bomber-59faf89f4a0c48df82d1561a4bcb1966) автора Tim Samedov. Геометрия и текстура свои. Лист стекла полупрозрачный и виден только снаружи; голубой кант и блики видны с обеих сторон. В игре не проверялась. Поля `landing_gear`, `wing_sweep`, `surfaces`, `screens` и `controls` заработают, когда их начнёт читать мод.
