# Cloud Lists

Инфраструктура совместных списков покупок. Сейчас приложение показывает техническую кнопку со счётчиком. Сценарии продукта определены в [OpenSpec](openspec/specs/product/spec.md). Подключения к production нет.

## Структура

Один проект Kotlin Multiplatform. `src/commonMain` содержит общий Compose UI, модель состояния на StateFlow и прототип клиента Ktor с kotlinx.serialization. Платформенные входы находятся в androidMain и desktopMain. Тесты Kotlin расположены в commonTest и desktopTest. Версии библиотек зафиксированы в [каталоге](gradle/libs.versions.toml), CLI — в package-lock.json. Тестовые правила находятся в firestore.rules, составные индексы для прототипа не нужны.

## Воспроизведение в Cloud

Команды выполняет Codex в корне репозитория. Базовая среда — Linux x86_64, Bash, curl, tar, xz, unzip, Python 3, xauth, xdpyinfo и библиотеки X11, DejaVu Sans TTF. Для сборки нативных пакетов npm нужны make и g++. Целевая среда Cloud — Debian 13. В CI используется Ubuntu 24.04. Нужен сетевой профиль Package managers и доступ к storage.googleapis.com для Firestore Emulator.

- `scripts/install core` подготавливает JDK, CLI, SDK, Node и Xvfb. `scripts/install` дополнительно загружает Firestore Emulator. Install Script после интеграции — `cd /workspace/cloud-lists && scripts/install`. Для новой сессии проверять версии через `scripts/install core`. Не держать эмуляторы запущенными между задачами.
- `source scripts/env` подключает окружение для отдельных команд, например `./gradlew run` и `openspec status --change bootstrap`. Сценарии подключают его автоматически.

## Навыки OpenSpec в Codex

В поле сообщения введите `$openspec` и выберите навык. Например, `$openspec-explore` помогает разобрать идею, `$openspec-propose` готовит предложение, `$openspec-apply-change bootstrap` выполняет согласованный план, `$openspec-verify-change bootstrap` проверяет результат. Если меню пустое, напишите имя навыка обычным текстом, например «Используй openspec-explore для анализа требований». По инструкции в AGENTS.md агент прочитает соответствующий SKILL.md из репозитория. При первом рабочем запросе на машине без инструментов агент запустит установку. Это займёт дополнительное время.

В Git хранятся 13 оригинальных навыков OpenSpec 2.5.0 с файлами справки. Для Cloud с рабочим каталогом `/workspace` установщик добавляет ссылки на них. Codex проверяет комплект через `scripts/skills check` и обновляет его через `scripts/skills refresh` после согласованного обновления CLI. Профиль изолирован от пользовательских настроек. Обычный `openspec update` с профилем core может сократить набор.

## Проверки

| Команда | Проверка |
|---|---|
| `scripts/qa fast` | OpenSpec, Detekt, компиляция, тесты Desktop и Android JVM |
| `scripts/qa full` | Fast, сборки, Lint, SQLite, Firebase Emulator Suite, отчёты, Desktop E2E |
| `scripts/qa unit` | Состояние экрана и Android unit |
| `scripts/qa desktop` | Семантика Compose, таймаут и запуск JAR с AWT Robot под Xvfb |
| `scripts/qa android` | Android unit, debug APK, Lint |
| `scripts/qa avd` | Отдельная необязательная проверка вне full. При доступном KVM проверяет нажатие в Android API 35 x86_64 через adb |
| `scripts/qa build` | APK и Linux JAR |
| `scripts/qa auth` | Изолированный тест Auth REST |
| `scripts/qa integration` или `scripts/qa rules` | Два пользователя, Firestore, права и конфликт |
| `scripts/qa database` | SQLite через Python, миграция, атомарность, откат и повторное открытие |
| `scripts/qa reports` | HTML, XML и Kover Verify для JVM без интеграции |

Результаты находятся в `build/outputs/apk/debug`, `build/compose/jars` и `build/reports`. Для запуска Linux JAR используется `java -jar` с именем файла из каталога сборки. Порог Kover пока не задан. Проверки будущей критической логики добавляются вместе с реализацией.

## Локальная интеграция

Firebase CLI через emulators:exec ожидает готовности и останавливает сервисы. Порты Auth 9099 и Firestore 8188 привязаны к 127.0.0.1. Для Android AVD адрес хоста 10.0.2.2. Платформенный REST на Android пока не проверен. Не включать глобальный cleartext для обхода политики Android. Сценарии используют случайные UID и учётные данные, очищают записи в finally. Не запускать два комплекта эмуляторов на одних портах. Клиенты внутри комплекта независимы.

| Путь probes/{uid}/records/{id} | Создание | Чтение и запрос | Изменение | Удаление |
|---|---|---|---|---|
| Совпадает UID, корректное поле value | Да | Да | Да | Да |
| Другой UID | Нет | Нет | Нет | Нет |
| Без входа | Нет | Нет | Нет | Нет |

Правила ограничены технической коллекцией. Клиент проверяет версию через currentDocument.updateTime в теле documents:commit. Сами правила не требуют передачи версии. Desktop проверяет тег increment в дереве семантики.

## GitHub Actions

Quality запускает fast для PR в dev и push в dev, full для готовых PR после fast и вручную через Run workflow. Ночью в 02:21 UTC проверка включается только переменной NIGHTLY=true на dev при публичном репозитории. При неизменном SHA после успешной ночной или ручной проверки полный запуск пропускается. Для защиты от пропуска важных изменений fast проверяет все пути. Срок хранения отчётов и сборок семь дней.

Предлагаемая защита master — ограничить создание и обновление человеком, запретить удаление и force push. Для dev — PR, проверка актуальности ветки, обязательные fast и full и устранение замечаний. Административные настройки не применены. Ограничения и фактическую приёмку см. в [отчёте](ACCEPTANCE.md).

Для отдельной проверки Auth без Firestore используется `scripts/qa auth`.
