# Су-34

16 юнитов = 1 метр настоящей машины = 1 блок. Нос в −Z, левый борт −X. Длина с ПВД 24,4 блока, размах 14,6.

- `Su-34.bbmodel`, `Su-34.png`: модель и текстура 1024×1024
- `pjm-vehicles.json`: два места, глаза, шесть колёс, шасси с тележками, рули с осями, пять экранов, сопла в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `slat_*`, `flaperon_*`, `canard_*`, `stabilator_*`, `rudder_*`, `gear_nose/l/r`, `bogie_l/r` с колёсами `wheel_*` и `wheel_rear_*`, `gear_door_*`, `ladder` с выдвижной `ladder_low`, `nozzle_*`, в кабине `screen_1`…`screen_5`, `stick_*`, `throttle`, `pedal_*`.

**Анимации:** `gear_up`, `flaps_down`, `ladder_down`. Фонарь у Су-34 не открывается: экипаж заходит по лесенке через нишу носовой стойки.

**Источники:** форма по чертежу Су-34 с airwar.ru; форма носа, внешний вид и окраска по модели [Su-34 Fullback – Russian Air Force](https://sketchfab.com/3d-models/su-34-fullback-russian-air-force-warno-mod-862149a490d547c4b64e3547738aa275) автора rran81, мелкие детали по модели [Sukhoi Su-34 Fullback](https://sketchfab.com/3d-models/fcba809f43a7437891ead0ae1ee0ee82) автора Tim Samedov; кабина по фото серийного самолёта из статьи [Air Power Australia](https://www.ausairpower.net/APA-Fullback.html) и фото тренажёра с [Shephard Media](https://shephardmedia.com/news/training-simulation/su-34-cockpit-simulator-enters-service). Геометрия и текстура свои. Остекление полупрозрачное и видно только снаружи. В игре не проверялась. Поля `landing_gear`, `surfaces`, `screens` и `controls` заработают, когда их начнёт читать мод.
