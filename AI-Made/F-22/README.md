# F-22A

16 юнитов = 1 метр настоящей машины = 1 блок. Нос в −Z, левый борт −X. Длина 19 блоков, размах 13,6.

- `F-22.bbmodel`, `F-22.png`: модель и текстура 1024×1024
- `pjm-vehicles.json`: место, глаза, колёса, фонарь, шасси, отсеки, рули с осями, экраны, сопла в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `slat_*`, `flap_*`, `aileron_*`, `stabilator_*`, `fin_*` с рулями `rudder_*`, `canopy`, `bay_door_l1/l2/r1/r2`, `gear_nose/l/r` с колёсами, `gear_door_*`, `nozzle_*`, в кабине `stick`, `throttle`, `gear_lever`, `pedal_*`, `screen_pmfd`, `screen_smfd_left/right/low`, `screen_ufd_left/right`.

**Анимации:** `gear_up`, `flaps_down`, `canopy_open`, `bays_open`.

**Источники:** форма по трёхпроекционному чертежу F-22 с airwar.ru; внешний вид и окраска по модели [F-22 Raptor](https://sketchfab.com/3d-models/552520f0ca0a46f6a606afaa1c36edbd) автора freakgames; доска и пульты по модели [F-22 Raptor Cockpit](https://sketchfab.com/3d-models/5c35488e72fd442598d03c68a79c0b78) автора Cn_Erl. Геометрия и текстура свои. Лист стекла полупрозрачный и виден только снаружи; голубой кант и блики видны с обеих сторон. В игре не проверялась. Поля `landing_gear`, `weapon_bays`, `surfaces`, `screens` и `controls` заработают, когда их начнёт читать мод.
