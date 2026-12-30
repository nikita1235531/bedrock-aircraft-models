# Тор-М2 на гусеничном шасси

20 юнитов = 1 метр настоящей машины, 16 юнитов = 1 блок. Нос в −Z, левый борт −X.

- `Tor-M2.bbmodel`, `Tor-M2.png`: модель и текстура 512×512
- `pjm-vehicles.json`: места, глаза, гусеница, погон, ракеты, створки и люки в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `turret`, `cell_door_l/r`, `missile_1–16`, `fire_radar`, `radar`, `radar_fold`, `driver_hatch`, `commander_hatch`, `locker_*`, `wheelL0–8`, `wheelR0–8`, `link` (трак для PJM-Vehicles), `trackL/R` (только для вида, в игре прячутся).

**Кабина:** `steer_l/r`, `gear_lever`, `control_grip`, `pedal_brake/gas`, `screen_1/2`. Оси и ход рычагов, центры и размеры экранов лежат в `pjm-vehicles.json`. Открытых фото кабины изнутри не нашлось: приборы расставлены по обычной компоновке такого шасси, экраны нарисованы свои.

**Анимации:** `radar_spin`, `radar_stow`, `cells_open`.

Пропорции сняты с модели [Tor-M2 SAM](https://sketchfab.com/3d-models/tor-m2-sam-russian-army-warno-mod-0fc2b4788fc8478fa0f6aa5d6ff862e0) автора rran81. Геометрия и текстура свои. В игре не проверялась.

**Отсек оператора:** группа `operators` в `interior`: `ops_shell`, `ops_console`, `ops_seats`, экраны `screen_op1–3`, место `operator` в `pjm-vehicles.json`. Сделан по кадрам изнутри из [ролика о работе расчётов](https://archive.org/details/youtube-_rTgIVSlPgg). На борту добавлены ступени и поручни.
