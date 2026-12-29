# Су-30СМ

16 юнитов = 1 метр настоящей машины = 1 блок. Нос в −Z, левый борт −X. Длина с ПВД 22 блока, размах 14,6.

- `Su-30SM.bbmodel`, `Su-30SM.png`: модель и текстура 1024×1024
- `pjm-vehicles.json`: два места, глаза, колёса, фонарь, шасси, рули с осями, экраны, сопла в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `slat_*`, `flaperon_*`, `canard_*`, `stabilator_*`, `rudder_*`, `airbrake`, `canopy`, `gear_nose/l/r` с колёсами, `gear_door_*`, `nozzle_*`, в кабинах `stick_*`, `throttle_*`, `pedal_*`, `screen_*` (по три экрана у каждого).

**Анимации:** `gear_up`, `flaps_down`, `canopy_open`, `airbrake`.

**Источники:** форма по чертежу Су-27 с airwar.ru, вторая кабина, гаргрот и ПГО по модели [Russian Su-30SM](https://sketchfab.com/3d-models/8dc883ebe3c84da3834f10aae5d58386) автора 42manako; с неё же окраска и расположение приборов. Геометрия и текстура свои. Лист стекла полупрозрачный и виден только снаружи; голубой кант и блики видны с обеих сторон. В игре не проверялась. Поля `landing_gear`, `surfaces`, `screens` и `controls` заработают, когда их начнёт читать мод.
