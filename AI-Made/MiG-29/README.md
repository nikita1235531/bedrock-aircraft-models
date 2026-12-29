# МиГ-29 (9-12)

16 юнитов = 1 метр настоящей машины = 1 блок. Нос в −Z, левый борт −X. Длина с ПВД около 17 блоков, размах 11,3.

- `MiG-29.bbmodel`, `MiG-29.png`: модель и текстура 1024×1024
- `pjm-vehicles.json`: место, глаза, колёса, фонарь, шасси, рули с осями, экран, ракеты, сопла в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `canopy`, `gear_nose/l/r` с колёсами `wheel_*`, `gear_door_*`, `flap_*`, `aileron_*`, `slat_*`, `rudder_*`, `stabilator_*`, `brake_up/down`, `nozzle_*`, `pylon_*`, `missile_l1–r3`, в кабине `stick`, `throttle`, `pedal_L/R`, `gear_lever`, `screen_hdd`.

**Анимации:** `gear_up`, `canopy_open`, `flaps_down`, `airbrake`.

**Источники:** форма и двухцветная окраска по трёхпроекционному чертежу МиГ-29 с airwar.ru и модели [MiG-29A](https://sketchfab.com/3d-models/f97323349d2f4d83bef2607235112f08) автора JD24; приборы кабины по фото доски из руководства DCS: MiG-29. Геометрия и текстура свои. В игре не проверялась. Поля `landing_gear`, `surfaces`, `screens` и `controls` заработают, когда их начнёт читать мод.
