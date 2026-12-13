# Flight Blocks 0.1.0 · тестовая сборка

Minecraft Java 1.21.1, Java 21, NeoForge 21.1.219. В папку mods клиента и сервера положи FlightBlocks-0.1.0.jar, [Superb Warfare 0.8.9.2 hotfix](https://modrinth.com/mod/superb-warfare/version/izD7dnxq) и [Kotlin for Forge 5.13.0](https://modrinth.com/mod/kotlin-for-forge/version/9ZlVvei8).

Создание в тестовом мире с разрешёнными командами

    /summon flightblocks:mig_29 ~ ~2 ~
    /summon flightblocks:su_33 ~ ~2 ~
    /summon flightblocks:su_24m ~ ~2 ~

Три типа техники используют игровой класс A10Entity. Профили Rocket и Missile взяты из Superb Warfare. Storm Shadow имеет отдельный идентификатор flightblocks:storm_shadow и модель, а поведение наследует от Ru3m14MissileEntity. Внешние подвески статичны. Геометрия взята из Flight Blocks 1024. Показания экранов статичны. Требуется проверка в клиенте, включая посадку, анимации, коллизии и работу игровых боеприпасов.

Исходный код в src, готовые ресурсы в resources. Для пересборки с установленным Gradle 8.14 и Java 21 используй gradle build. Файлы конфигурации техники адаптированы из data/superbwarfare/sbw/vehicles/a_10a.json проекта Superb Warfare (GPL-3.0). Авторы Superb Warfare — Atsuishio, Roki27, Light_Quanta и другие участники проекта. Исходные модели и текстуры самолётов из архива пользователя, сведения об источниках в ../Flight-Blocks/README.md.
