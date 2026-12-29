# Тор-М2 на гусеничном шасси

20 юнитов = 1 метр настоящей машины, 16 юнитов = 1 блок. Нос в −Z, левый борт −X.

- `Tor-M2.bbmodel`, `Tor-M2.png`: модель и текстура 512×512
- `pjm-vehicles.json`: места, глаза, гусеница, погон, ракеты, створки и люки в блоках
- `tools/build.py`: пересобирает модель, `python3 -B tools/build.py`
- `preview/chat`: кадры

**Кости:** `turret`, `cell_door_l/r`, `missile_1–16`, `fire_radar`, `radar`, `radar_fold`, `driver_hatch`, `commander_hatch`, `locker_*`, `wheelL0–8`, `wheelR0–8`, `link` (трак для PJM-Vehicles), `trackL/R` (только для вида, в игре прячутся).

**Анимации:** `radar_spin`, `radar_stow`, `cells_open`.

Пропорции сняты с модели [Tor-M2 SAM](https://sketchfab.com/3d-models/tor-m2-sam-russian-army-warno-mod-0fc2b4788fc8478fa0f6aa5d6ff862e0) автора rran81. Геометрия и текстура свои. В игре не проверялась.
