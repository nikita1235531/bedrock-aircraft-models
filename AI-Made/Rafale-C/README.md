# Rafale C

16 юнитов = 1 метр настоящей машины = 1 блок. Нос в −Z, левый борт −X. Длина 15,2 блока, размах 10,8.

- `Rafale-C.bbmodel`, `Rafale-C.png`: модель и текстура 512×512
- `pjm-vehicles.json`: место, глаза, колёса, фонарь, шасси, рули с осями, экраны, сопла в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `canard_*`, `slat_*`, `elevon_in_*`, `elevon_out_*`, `rudder`, `canopy` (открывается вправо), `gear_nose/l/r` с колёсами, `gear_door_*`, `nozzle_*`, в кабине `stick`, `throttle`, `gear_lever`, `pedal_*`, `screen_hld`, `screen_left`, `screen_right`.

**Анимации:** `gear_up`, `flaps_down`, `canopy_open`.

**Источники:** форма по трёхпроекционному чертежу Rafale с airwar.ru; внешний вид и окраска по модели [Rafale C (WARNO mod)](https://sketchfab.com/3d-models/0e8ba0b803134b4693149bdd1efea636) автора rran81, шасси по модели [Rafale](https://sketchfab.com/3d-models/174c3fe6483248df9bb52d9f2a487b69) автора freakgames; состав кабины по описаниям [Flightglobal](https://www.flightglobal.com/flight-test-dassault-rafale-rampant-rafale/90047.article) и [Janes](https://janes.migavia.com/fra/dassault/rafale.html), мелкие кнопки расставлены по смыслу. Геометрия и текстура свои. Лист стекла полупрозрачный и виден только снаружи; голубой кант и блики видны с обеих сторон. В игре не проверялась. Поля `landing_gear`, `surfaces`, `screens` и `controls` заработают, когда их начнёт читать мод.
