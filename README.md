# Самолёты для Blockbench и Minecraft Bedrock

[Flight Blocks Independent 0.15.0 · Java 1.21.1](NeoForge/Standalone/README.md) · [Скачать JAR](NeoForge/Standalone/FlightBlocks-Independent-0.15.0.jar)

[Тестовый мод для Minecraft Java 1.21.1](NeoForge/README.md) · [JAR](NeoForge/FlightBlocks-0.3.0.jar) · [JAR с AMW](NeoForge/FlightBlocks-0.5.17-AMW.jar)

### Storm Shadow · Flight Blocks 0.5.17

[Проект Blockbench](storm_shadow.bbmodel) · [Текстура 128×128](storm_shadow.png) · [Геометрия Bedrock](storm_shadow.geo.json)

![Storm Shadow с раскрытыми и сложенными крыльями](storm_shadow_preview.png)

## Flight Blocks · Блочные модели

[Скачать архив](Flight-Blocks.zip) · [Открыть галерею и список моделей](Flight-Blocks/README.md)

Модели с текстурами 1024×1024, секционными подушками кресел и боковыми пультами. В просмотрщике нажми **7**, чтобы рассмотреть [кресла](Flight-Blocks/Cockpits.jpg). Для каждой модели есть проект Blockbench, геометрия Bedrock и GLB. Для просмотра открой `Cockpit.html` из архива.

## Flight 512 · МиГ-29, Су-33 и Су-24М

[Скачать комплект 512×512](Flight-512.zip) · [Модели и управление](Flight-512/README.md)

У всех трёх самолётов есть кабина от первого лица, объёмные сопла, шасси и пиксельные текстуры 512×512. Распакуй архив и открой `Cockpit.html`. Выбери самолёт слева вверху и нажми **4**, чтобы рассмотреть сопла.

## МиГ-29 с видом от первого лица

[Скачать отдельный комплект](MiG-29-Pilot.zip) · [Модели и управление](flight/mig_29/pilot/README.md)

Распакуй архив и открой `Cockpit.html` в браузере. Внутри есть вид с места пилота, крупный план приборов и внешний обзор. Эту версию можно редактировать отдельно от Flight-Pixel.

## Су-33, украинский МиГ-29 и Су-24М в масштабе 1∶1

[Скачать весь комплект](https://raw.githubusercontent.com/nikita1235531/bedrock-aircraft-models/main/Flight-Pixel.zip) · [Модели и превью](flight/README.md) · [Скачать геометрию и текстуры Bedrock](https://raw.githubusercontent.com/nikita1235531/bedrock-aircraft-models/main/Flight-Bedrock.zip)

[![Размеры в блоках](flight/scale.png)](flight/README.md)

На один блок приходится один метр при масштабе сущности 1. Обновляй геометрию и текстуру вместе. [Смотреть украинский МиГ-29](flight/mig_29/preview.png)

Для каждого самолёта в папке `flight` есть полигональный проект Blockbench, отдельная версия Bedrock и GLB со сглаженными поверхностями. Текстуры встроены в проекты. Для геометрии Bedrock используй соответствующий PNG и материал с поддержкой прозрачности.

[Прежний размер и пиксельные текстуры](https://github.com/nikita1235531/bedrock-aircraft-models/tree/42ca92350fa415a9980b7fe9c33975b064faa4a6/flight) · [Версия с прежней окраской](https://github.com/nikita1235531/bedrock-aircraft-models/tree/f7cc678db784db2a59286c48b530f6a4e07c69b6/flight)

## Предыдущие модели

### Су-24М для Bedrock с выпущенным шасси

[Скачать ZIP с моделью, текстурой и двумя ракурсами](Su-24M-Bedrock.zip)

[Скачать проект Blockbench со встроенной текстурой](https://raw.githubusercontent.com/nikita1235531/bedrock-aircraft-models/main/su_24m_bedrock.bbmodel)

![Су-24М, рендер геометрии Bedrock](su_24m_bedrock_preview.png)

В проекте 20 групп. Передняя стойка находится в `gear_nose`, основные — в `gear_main_l` и `gear_main_r`. Створки собраны в отдельных группах `door_*`. Анимаций в комплекте нет.

Для изменения стреловидности выдели в Blockbench группы `wing_l` и `wing_r` по очереди и поверни их вокруг оси Y на противоположные углы. Группы `glove_l` и `glove_r` остаются на месте.

## Полигональная версия

![Су-24М, полигональная версия](su_24m_preview.png)

## Выбор модели

| Файл | Назначение |
| --- | --- |
| [su_24m_bedrock.bbmodel](su_24m_bedrock.bbmodel) | Кубическая версия для Blockbench с текстурой внутри. Для экспорта выбери формат Bedrock Geometry. |
| [su_24m.bbmodel](su_24m.bbmodel) | Полигональный проект для Blockbench. Текстуры обшивки, приборов, кресел и стекла встроены. На изображении выше показана эта версия. |
| [su_24m.geo.json](su_24m.geo.json) и [su_24m.png](su_24m.png) | Геометрия Bedrock 1.12.0 из 576 кубов, идентификатор `geometry.su_24m`. Текстура 1024×1024. |
| [storm_shadow.geo.json](storm_shadow.geo.json) и [storm_shadow.png](storm_shadow.png) | Декоративная модель Bedrock, идентификатор `geometry.storm_shadow`. Текстура 128×128. |

Открой выбранный файл модели в Blockbench. При открытии файла `.geo.json` импортируй одноимённый PNG во вкладку текстур. Проекты сохраняются независимо. После правок кубической версии повторно экспортируй геометрию в `su_24m.geo.json` и сохрани изменённую текстуру в `su_24m.png`.

## Кабина

В полигональном проекте детали кабины имеют префиксы Cockpit, Seats и Glass. В версии Bedrock используй группы `fuselage` (интерьер и лобовое стекло) и `canopy` (фонарь). Приборы статичные. Для полупрозрачного фонаря в игре нужен материал с поддержкой смешивания прозрачности. В репозитории лежат модели и текстуры, готового пакета ресурсов здесь нет.

Полигональная версия основана на предоставленном GLB. Для формы панелей использован пример Eurofighter.

Версия Bedrock основана на предоставленной геометрии `su24m.geo.json`. Масштаб уменьшен в 3,2 раза для сохранения длины предыдущей модели. Шасси выпущено, колёса на уровне Y = 0. Нос собран из пяти секций с 16 гранями. Фонарь имеет дугообразное сечение, кромки крыльев и стабилизаторов скошены. Борта плавно сужаются к хвосту. Колёса и сопла 16-гранные. Для этой геометрии сделана отдельная UV-развёртка и окраска борта 39.

## Открытие на другом компьютере

В GitHub Desktop выбери File → Clone repository и найди `nikita1235531/bedrock-aircraft-models`. Перед работой нажми Fetch origin и при наличии обновлений Pull origin. После правок сохрани проект в этой папке, сделай коммит и нажми Push origin.
