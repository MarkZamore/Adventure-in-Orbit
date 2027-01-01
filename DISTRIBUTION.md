# Распространение Adventure in Orbit

Владелец поставки подтвердил отдельное разрешение на размещение всего выбранного состава этой сборки в её GitHub Releases, включая Wavey Capes 1.11.4, шейдеры и авторские ресурсы. Подтверждение относится к этому выпуску. Оно не предоставляет сторонним лицам дополнительных прав на повторное распространение.

Владелец отдельно подтвердил разрешение на публикацию всех добавленных модов и зависимостей в этом обновлении, включая Productive Bees и The Backwoods. Список файлов CurseForge и их контрольные суммы приведены в [реестре источников](upstream-lock.json). Для Dog Skinwalker 9830898 страница проекта указывает All Rights Reserved, а mods.toml указывает MIT. Для Why Creepers Fear Cats 9863432 страница указывает MIT, а mods.toml содержит All Rights Reserved. В реестре указаны лицензии страниц CurseForge. Оба архива сохранены без изменений. Для встроенных WaterUI и CrackersLib в библиотеке указаны страницы поставляющих их проектов WATERFrAMES и Cracker’s Wither Storm Mod.

Файл upstream-lock.json перечисляет точные версии, контрольные суммы SHA-256, лицензии, источники и идентификаторы проектов Modrinth, CurseForge, GitHub и Maven. Поле source указывает авторский репозиторий, если автор его указал. Для Canary см. https://github.com/AbdElAziz333/Canary. Авторские уведомления вложены в исходные архивы и собраны отдельно в mod-licenses. Вложенные библиотеки распространяются в составе их оригинальных JAR. Авторы сохраняют права на свои материалы.

Modern Content Backport 3.2.2 и Vanilla Backport 1.2.2 предоставлены владельцем сборки. Ecologics 2.2.7 получен из библиотеки владельца. Для этого обновления владелец предоставил MTI 1.2.0, GeckoLib 4.8.6, Aura Farm, Grotesque Steve, Мистер Бист, NeoJenny и Unbound и подтвердил разрешение на повторную публикацию. Исходные JAR этих модов сохранены. Музыка поставляется только внутри оригинальных пользовательских файлов. Сборка не создаёт отдельных копий записей.

Собственный мод Orbit Data и его сборочные инструменты в tools/intro распространяются по MIT. Настройки совместимости при запуске описаны в README.md. Отдельный служебный компонент отключения экспериментального предупреждения содержит лицензию ASM.

## Состав обновления

Вложенные компоненты C2MEF и Unbound используют страницы родительских проектов. Официальная страница русской версии Мистера Биста от Manolito Dev не подтверждена. Ссылка для неё отключена. Для закрытых поставок указаны идентификаторы и контрольные суммы файлов владельца.

Проигрыватель [Cinematic Intro 1.0.1](https://www.curseforge.com/minecraft/mc-mods/cinematic-intro/files/9494631) сохраняет код lovashik0 и лицензию автора. Видео и звук заменены ресурсами Reimagined Intro из Better Vanilla (CC0, уведомление внутри архива). Контрольные суммы обоих входных файлов закреплены в tools/intro/video.py. Для сборки использован FFmpeg 9.0.2 из imageio-ffmpeg. Дистрибутивный хеш хранится в tools/distribution-lock.json.

[Боря World 2.1.1](https://borya.world/download) от Team Desiignerskii поставляется без изменений по отдельному разрешению, подтверждённому владельцем сборки. Владелец подтвердил разрешение для 2.1.1. SHA-256 [архива Forge 1.20.1](https://borya.world/api/download/java/java-1.20.1-forge) равен df0abc4f4ae76e68ec5d01f309f36b33a60f46711ffa14f47b166b9e6b0496bd. Хеш JAR совпадает с SHA256SUMS.txt внутри архива. Лицензия вложена в JAR.

Владелец подтвердил разрешение на публикацию пяти дополнительных файлов CurseForge в GitHub Releases сборки. Catastrophe: Ultimates 9532302, Ronova 9635846, The Shooting Star Addition: SA Series 10706472, TON 618 9769964 и TON 618 Addition 9799304 поставляются без изменения JAR. Для дополнений указаны условия из mods.toml конкретного файла. The Shooting Star 10625351 и RimuLib 1.4.6 сохранены.

Для SS-21 Quasar 1.10.0 Forge от Aether21 (CurseForge 10704322) владелец отдельно подтвердил разрешение на публикацию оригинального JAR в GitHub Releases сборки.

Владелец сборки подтвердил разрешение на размещение оригинального Upgrader Items 1.2.1 для Forge от EXEcheINZ (CurseForge 8991574) в GitHub Releases сборки.

[Immersive Portals 3.0.7 для Forge](https://modrinth.com/mod/immersive-portals-neoforge/version/Q6Z7eOLL) от qouteall, порт Nick1st, поставляется без изменений. Файл совпадает с [выпуском на CurseForge](https://www.curseforge.com/minecraft/mc-mods/immersive-portals-for-forge/files/6368524). В него входят Immersive Portals, Immersive Portals Core и QMiscUtil. Текст [лицензии Apache 2.0 из ветки 1.20.1](https://github.com/iPortalTeam/ImmersivePortalsModForForge/blob/1.20.1/LICENSE) с уведомлением Copyright 2020 qouteall приложен в архиве mod-licenses по пути immersive-portals-neoforge/LICENSE.

[Eureka 1.7.0](https://modrinth.com/mod/EO8aSHxh/version/7wGdKm4q) распространяется по Apache License 2.0. Для [Valkyrien Skies 2.4.11](https://modrinth.com/mod/V5ujR2yw/version/pOkdwuUh) в исходном коде указана LGPL-3.0-only, а в метаданных JAR указана Apache License 2.0. В архив mod-licenses включены оба текста лицензий.
