# Adventure in Orbit

Самостоятельная сборка для Minecraft Java 1.20.1 на Forge 47.4.29 и Java 17. В библиотеке LANMinecraft её можно найти в разделе «Приключения и кампании». Начните новый мир. Не открывайте сохранения Better Vanilla 26.3 в старой версии игры.

В основе [Better Vanilla](https://github.com/MarkZamore/Better-Vanilla/tree/c6b553d24a9caa1bba59184a3316c9d64f0bcd8b). В состав входят 81 корневой JAR, три набора Fresh Animations и три шейдера. Forge загрузил 92 компонента сборки без учёта самой игры, Forge и e4steam.

## Что изменилось

- Vanilla Backport 1.2.2 и Modern Content Backport 3.2.2 переносят часть новых биомов, блоков, мобов и механик вплоть до 26.4. Сохранены исходные JAR. Это не полная реализация новых версий игры.
- Tectonic, Terralith и Incendium отвечают за ландшафт и Нижний мир. Чтобы новые биомы появлялись при использовании таблицы Terralith, Orbit Intro добавляет климатические точки ледяных пещер и выделяет часть диапазонов тёмного и берёзового леса для бледного сада и леса с тополями. Основные диапазоны исходных лесов сохранены. Для ледяных пещер добавлен и холодный континентальный диапазон.
- Агент tools/compat проверяет SHA-256 обоих бэкпортов перед запуском. Экипировка мобов и поведение лошади-зомби остаются за Vanilla Backport. Для дополнительного критерия копья используется отдельное пространство имён. В конфигурации Modern Content Backport отключены повторные появления общих мобов и пересекающиеся действия. Отдельные моды на медных големов, подушки и шерстяные ступени исключены.
- Orbit Intro показывает короткую заставку после штатной загрузки. Пропустить её можно клавишей или щелчком мыши. Этот же мод содержит слой данных Forge для исправления условий рецептов и таблиц добычи Cultural Delights и Naturalist. Рецепты супов, отключённые автором Cultural Delights, остаются выключенными. Рецепт ферментации требует Brewin’ and Chewin’.
- В графике используются Embeddium, Oculus, MoreMcmeta, Dynamic Lights, Wakes Reforged, Particle Rain и Just Zoom. Вместо Lithium установлен Canary. Нет отдельных эквивалентов C2ME, MoreCulling, Cool Rain и Explosive Enhancement. Меню модов обеспечивает Forge. Curios заменяет Trinkets. Библиотеки Fabric исключены.
- Сохранены RightClickHarvest, Farmer’s Delight и дополнения, Naturalist, Ecologics, мебель, карты Xaero, рюкзаки, JEI, Inventory Profiles Next и Shoulder Surfing. Порядок ресурсов — Fresh Animations, All Extensions, Player Extension. Настройки Not Enough Animations согласованы с EMF Compat. В IPN 1.10.20 часть опций более новой версии отсутствует, в том числе сохранение двух ключей стрелок. Их визуальное отсутствие отдельно не подтверждено.
- Cinematic Interactions, First-person Model и Dark Loading Screen отсутствуют. Личные настройки графики, дальность и выбор шейдеров остаются у игрока. Поставляются Bliss, Complementary Reimagined и MakeUp Ultra Fast.

## Управление

Карта открывается на M, новая метка на B, список меток на N. Рюкзак открывается на V, переключение инструмента на H. Запятая меняет плечо, точка включает приближение. I переключает Do a Barrel Roll, J открывает выбор шейдеров. Пресет в лаунчере восстанавливает эти клавиши.

## Сборка и проверка

Исходные материалы и условия поставки перечислены в [DISTRIBUTION.md](DISTRIBUTION.md). Встроенные части MoreMcmeta и библиотека emlib перечислены у включающих их проектов. Чистая установка запускается из [pack-latest](https://github.com/MarkZamore/Adventure-in-Orbit/releases/tag/pack-latest).

Команды выполняются из LANMinecraft. Переменная PACK обозначает каталог исходников, WORK обозначает зарегистрированный пустой стенд под artifacts/agent-runs, ORIGINALS содержит предоставленные авторские JAR. В JAVA_HOME нужен JDK 25 с поддержкой --release 17. Папка libraries должна содержать проверенные библиотеки Forge 47.4.29, включая клиент SRG.

```powershell
python -B "$PACK/tools/materialize.py" "$ORIGINALS" "$libraries" "$WORK"
python -B "$PACK/tools/generate_manifest.py" --pack "$WORK/source" --out "$WORK/dist" --launcher .
python -B "$PACK/tools/generate_manifest.py" --pack "$WORK/source" --out "$WORK/dist" --launcher . --verify-only
python -B "$PACK/tools/notices.py" "$WORK/source" "$WORK/notices"
```

При смене модов перепроверьте конфликты и обновите список загруженных компонентов по native-mods.tsv. Версию адаптера нужно сверить до запуска. Для повторной сборки слоя совместимости выполните tools/compat/build.py с каталогом для промежуточных классов.

## Приёмка

В изолированной установке ForgeRuntimeQa с контрактом tools/qa/launcher-runtime-contract.json подтверждены создание мира OrbitQagen7, штатная остановка и повторный вход. Проверены списки модов и назначений клавиш, оба захода дали одинаковые координаты четырёх биомов. Проверка генерации использует tools/qa/biome_probe.py и tools/qa/verify.py. Последний проверяет и сохранённые данные регионов. [Результат испытаний](tools/qa/result.json) содержит контрольные суммы и ограничения.

Тест выполнялся с техническим профилем без авторизации Mojang и без активного клиента Steam. В каждом финальном журнале шесть сообщений ERROR, включая отказ авторизации профиля, инициализацию Steam, проверку версий, предупреждения YACL и Embeddium об Oculus. Фатальных ошибок, ошибок рецептов и таблиц добычи в этих запусках нет. Реальное подключение друга, отображение скина, визуальные эффекты, ручные действия, ведение боя и выбор шейдеров не проверялись.
