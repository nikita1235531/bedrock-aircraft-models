# Панцирь-С2 на КамАЗ-6560

16 юнитов = 1 метр = 1 блок, нос в −Z, левый борт −X.

- `Pantsir-S2.bbmodel`, `Pantsir-S2.png`: модель и текстура 512×512
- `pjm-vehicles.json`: места, глаза, оси колёс, погон, дула, ракеты и двери в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `turret`, `barrel_l/r` (подъём 0–55°), `gun_tube_*`, `missile_l1–6`, `missile_r1–6`, `radar`, `radar_fold`, `optic`, `optic_head`, `wheelL0–3`, `wheelR0–3`, `door_l/r`, `crew_door_l/r`, `cab_hatch`, `jack_*`.

**Кабина:** `steering_wheel`, `gear_lever`, `park_brake`, `control_grip`, `pedal_clutch/brake/gas`, `screen_1/2`. Оси и ход рычагов, центры и размеры экранов лежат в `pjm-vehicles.json`. Открытых фото кабины изнутри не нашлось: приборы расставлены по обычной компоновке такого шасси, экраны нарисованы свои.

**Отсек операторов:** группа `operators`: `ops_shell`, `ops_console`, `ops_seats`, экраны `screen_op1–3`, места `operator_1–3` в `pjm-vehicles.json`, вход через `crew_door_l/r`. Сделан по кадрам изнутри из [ролика о работе расчётов](https://archive.org/details/youtube-6AlalhpYroY). Штыри антенн качаются: `whip_l/r`.

**Анимации:** `radar_spin`, `radar_stow`, `weapons_up`, `jacks_down`.

Пропорции сняты с модели [Pantsir S2 Air Defense System](https://sketchfab.com/3d-models/pantsir-s2-air-defense-system-a406be8539cc4f7d934abdb4665a91d5) автора timonfreud. Геометрия и текстура свои. В игре не проверялась.
