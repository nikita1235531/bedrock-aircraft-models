# Flight Blocks · Самолёты

Версия проекта 0.9.45. Восемь внешних моделей и десять вариантов текстур. МиГ-29 и Су-24М используют общую геометрию со своими вариантами UA.

## Правка модели

В каталоге airframes/aircraft находятся файлы Bedrock geometry 1.12 с индексированными poly_mesh. Для редактирования нужен импортёр с поддержкой poly_mesh. Редакторы, поддерживающие только cubes, могут потерять грани. Единица координат равна 1/16 блока. Файлы cab_* содержат кабины. В visual/rafale_c.geo.json продублирован узел airframe французского фюзеляжа для клиентского загрузчика. При правке этого узла обновите обе версии.

В .materials.json для каждого узла записаны номер материала и RGB-оттенки четырёх вершин на грань в порядке отрисовки. Геометрия, нормали, UV, имена и оси находятся в .geo.json. При перестановке полигонов меняйте порядок оттенков вместе с ними. Пустые кости оставлены для старых точек привязки и будущей анимации. Кинематика не проверена в игре. Основные текстуры лежат в resources/assets/flightblocks/textures/bedrock/vehicle. Пилоны используют отдельную текстуру 64×32, предусмотренную движком.

Из каталога Standalone запустите `python tools/compile_airframes.py` для записи игровых .mesh, затем `python tools/compile_airframes.py --check` для проверки соответствия. Требуется Python 3.10 или новее. Готовые .mesh уже включены в ресурсы проекта. Сервер загружает геометрию для столкновений из мода. Клиентский ресурспак меняет только визуальную часть. После включения перезапустите клиент.

## Ориентиры для чертежей

- airframe или pilot_shell_body — центральная часть корпуса. shell_radome, shell_pitot и shell_forebody — обтекатель, приёмник и носовая часть.
- shell_dorsal_spine, shell_belly, shell_strake_* — верх, днище и наплывы. intake_*, nacelle_*, exhaust_case_* — воздухозаборники, мотогондолы и выхлопная часть.
- pilot_wing_*, move_fb_sweep_*, move_fb_fold_*, move_fb_canard_*, move_fb_tail_* — крылья, поворотные и складные секции, переднее и заднее оперение.
- move_fb_pylon_* и move_fb_tip_rail_* — пилоны и концевые направляющие. У F-22 внешних пилонов нет.
- Суффиксы _l и _r обозначают стороны в системе координат модели. Точные имена, родители, оси и число граней перечислены в parts.tsv.

## Визуальные ориентиры

Внешняя геометрия и кабины построены заново. Из Flight Blocks взяты имена костей, их иерархия и точки вращения. У Rafale сохранена модификация C. Всего 44 внешних крепления. Для внешнего вида использовались следующие страницы Sketchfab. Файлы сторонних моделей и их текстуры не включены.

- [Dassault Rafale (M) - Fighter Jet - Free](https://sketchfab.com/3d-models/dassault-rafale-m-fighter-jet-free-0abf2465adb04bc8bc638688fa54ce21) — bohmerang
- [MiG-29 - Fighter Jet - Free](https://sketchfab.com/3d-models/mig-29-fighter-jet-free-0a21787096244220b246ec8747e7b09c) — bohmerang
- [F-22 Raptor - Fighter Jet - Free](https://sketchfab.com/3d-models/f-22-raptor-fighter-jet-free-508de5c48845456bb033fb267ebe1d1e) — bohmerang
- [Su-24M Fencer Bomber](https://sketchfab.com/3d-models/su-24m-fencer-bomber-59faf89f4a0c48df82d1561a4bcb1966) — Tim Samedov
- [Su-30SM with Kh-31PD](https://sketchfab.com/3d-models/su-30sm-with-kh-31pd-e3680326bb584af186a1abb81a5c1777) — Jeyhun1985
- [Russian Su-34 "22 Red"](https://sketchfab.com/3d-models/russian-su-34-22-red-ac8d88ee1a4f4983b0ec959a1982f067) — 42manako
- [Sukhoi Su-33 Сухой Су-33](https://sketchfab.com/3d-models/sukhoi-su-33-33-d80603a8a13b49bda90f19d80cac61d4) — andertan
- [[War Thunder] F-16C (Block 50) Fighting Falcon](https://sketchfab.com/3d-models/war-thunder-f-16c-block-50-fighting-falcon-599242a3ab9f4dc49558299ceaf1e10d) — >corrupted ogre

## Обшивка 0.9.47

Комплект из десяти атласов 1024×1024 и общей текстуры пилонов 64×32. Разметка элеронов, закрылков, предкрылков и консолей следует существующим UV. Верх и низ крыльев используют общие участки, поэтому опознавательные знаки видны с обеих сторон. Номера на общей зеркальной развёртке не нанесены. Чертежи «Уголка неба», The-Blueprints и лист окраски «Звезды» 7314 использовались в качестве ориентиров вместе с превью Sketchfab и палитрами предоставленных моделей Blockbench.

Исправлены направления нормалей 2661 грани восьми наружных моделей. Вершины, индексы, UV, родительские связи, точки вращения и модели кабин сохранены. Пиксели полосы приборов Су-24М в обеих окрасках переносятся из существующих атласов. Для повторной генерации оставьте эти PNG на месте.

Из каталога Standalone выполните команды с Python 3.10+, Pillow и NumPy.

```sh
python tools/airframe_paint.py
python tools/airframe_paint.py --check
python tools/compile_airframes.py --check
python tools/check_airframe_surfaces.py
```

Проверки сравнивают готовые текстуры с генератором, сверяют кеш моделей с исходниками, выявляют вырожденные и повторные грани внутри детали, выход UV за границы и обращённые внутрь нормали основных плоскостей. Статические проверки не выявляют пересечения частей во время анимаций.
