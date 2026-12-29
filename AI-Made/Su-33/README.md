# Су-33

16 юнитов = 1 метр настоящей машины = 1 блок. Нос в −Z, левый борт −X. Длина с ПВД 21 блок, размах 14,6, со сложенным крылом 9,4 по стабилизаторам.

- `Su-33.bbmodel`, `Su-33.png`: модель и текстура 1024×1024
- `pjm-vehicles.json`: место, глаза, колёса, фонарь, шасси, складывание крыла, гак, рули с осями, экран, сопла в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `wing_fold_*` (складная часть крыла), `slat_*`, `slat_out_*`, `flap_*`, `aileron_*`, `canard_*`, `stabilator_*`, `rudder_*`, `airbrake`, `hook`, `canopy`, `gear_nose/l/r` с колёсами, `gear_door_*`, `nozzle_*`, в кабине `stick`, `throttle`, `gear_lever`, `pedal_*`, `screen_hdd`.

**Анимации:** `gear_up`, `flaps_down`, `canopy_open`, `airbrake`, `wings_fold`, `hook_down`.

**Источники:** форма по трёхпроекционному чертежу Су-27К с airwar.ru; внешний вид и окраска по модели [SU-33 Flanker-D](https://sketchfab.com/3d-models/60ed62f58653469da01b08a097b2316b) автора freakgames; расположение приборов по схеме из [руководства DCS: Su-33](https://www.digitalcombatsimulator.com/upload/iblock/e28/DCS_Su33_FC3_Flight_Manual_EN.pdf). Геометрия и текстура свои. Лист стекла полупрозрачный и виден только снаружи; голубой кант и блики видны с обеих сторон. В игре не проверялась. Поля `landing_gear`, `wing_fold`, `hook`, `surfaces`, `screens` и `controls` заработают, когда их начнёт читать мод.
