# F-16C

16 юнитов = 1 метр настоящей машины = 1 блок. Нос в −Z, левый борт −X. Длина с ПВД 14,8 блока, размах 9,8 по рельсам законцовок.

- `F-16C.bbmodel`, `F-16C.png`: модель и текстура 512×512
- `pjm-vehicles.json`: место, глаза, колёса, фонарь, шасси, рули с осями, экраны, сопло в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `slat_*`, `flaperon_*`, `stabilator_*`, `rudder`, `airbrake_up_*`, `airbrake_low_*`, `canopy`, `gear_nose` с поворотной вилкой `gear_nose_fork`, `gear_l/r` с колёсами, `gear_door_*`, `nozzle`, в кабине `stick`, `throttle`, `gear_lever`, `pedal_*`, `screen_mfd_left`, `screen_mfd_right`, `screen_ded`.

**Анимации:** `gear_up`, `flaps_down`, `canopy_open`, `airbrake`.

**Источники:** форма по трёхпроекционному чертежу F-16C Block 52 с airwar.ru; внешний вид и окраска по модели [F-16 Fighting Falcon](https://sketchfab.com/3d-models/81ac66f8ec544649927fb2fc0e44fba1) автора freakgames; пульты, кресло и ручка по объёмному скану [F-16C Cockpit Photogrammetry](https://sketchfab.com/3d-models/41cdec4eac10453c8a272579d0e2c9fa) автора VTX, доска по описанию [приборной панели F-16C](https://wiki.hoggitworld.com/view/Instrument_Panel). Геометрия и текстура свои. Лист стекла полупрозрачный и виден только снаружи; голубой кант и блики видны с обеих сторон. В игре не проверялась. Поля `landing_gear`, `surfaces`, `screens` и `controls` заработают, когда их начнёт читать мод.
