# Cloud Lists

Инфраструктура совместных списков покупок. Сейчас приложение показывает техническую кнопку со счётчиком. Сценарии продукта определены в [OpenSpec](openspec/specs/product/spec.md). Подключения к production нет.

## Структура

Один проект Kotlin Multiplatform. `src/commonMain` содержит общий Compose UI, модель состояния на StateFlow и прототип клиента Ktor с kotlinx.serialization. Платформенные входы находятся в androidMain, desktopMain и wasmJsMain. Тесты Kotlin расположены в commonTest и desktopTest. Версии библиотек зафиксированы в [каталоге](gradle/libs.versions.toml), CLI — в package-lock.json. Тестовые правила находятся в firestore.rules, составные индексы для прототипа не нужны.

## Воспроизведение в Cloud

Команды выполняет Codex в корне репозитория. Базовая среда — Linux x86_64, Bash, curl, tar, xz, unzip, Python 3, xauth, xdpyinfo и библиотеки X11, DejaVu Sans TTF. Для сборки нативных пакетов npm нужны make и g++. Целевая среда Cloud — Debian 13. В CI используется Ubuntu 24.04. Нужен сетевой профиль Package managers и доступ к storage.googleapis.com, cdn.playwright.dev и playwright.download.prss.microsoft.com. В CI зависимости браузеров устанавливает Playwright.

- `scripts/install core` подготавливает JDK, CLI, SDK, Node и Xvfb. `scripts/install` дополнительно загружает Firestore и браузеры и проверяет хранилище. Install Script после интеграции — `cd /workspace/cloud-lists && scripts/install`. Для новой сессии проверять версии через `scripts/install core`. Не держать эмуляторы запущенными между задачами.
- `source scripts/env` подключает окружение для отдельных команд, например `./gradlew run` и `openspec status --change bootstrap`. Сценарии подключают его автоматически.
- На машине без прав root недостающие системные библиотеки WebKit нужно включить в базовый образ. Установка в текущем чате не публикует образ.

| Команда | Проверка |
|---|---|
| `scripts/qa fast` | OpenSpec, Detekt, компиляция, тесты Desktop и Android JVM |
| `scripts/qa full` | Fast, сборки, Lint, SQLite, эмуляторы, отчёты, E2E |
| `scripts/qa unit` | Состояние экрана и Android unit |
| `scripts/qa desktop` | Семантика Compose, таймаут и запуск JAR с AWT Robot под Xvfb |
| `scripts/qa android` | Android unit, debug APK, Lint |
| `scripts/qa avd` | При доступном KVM проверяет нажатие в Android API 35 x86_64 через adb |
| `scripts/qa build` | APK, Linux JAR и Web Wasm distribution |
| `scripts/qa auth` | Изолированный тест Auth REST |
| `scripts/qa integration` или `scripts/qa rules` | Два пользователя, Firestore, права и конфликт |
| `scripts/qa database` | SQLite и IndexedDB в двух браузерах |
| `scripts/qa web` | Wasm, нажатие, REST, перезагрузка, offline/online |
| `scripts/qa reports` | HTML, XML и Kover Verify для JVM без интеграции |

Результаты находятся в `build/outputs/apk/debug`, `build/compose/jars`, `build/dist/wasmJs/productionExecutable` и `build/reports`. Для запуска Linux JAR используется `java -jar` с именем файла из каталога сборки. Порог Kover пока не задан. Проверки будущей критической логики добавляются вместе с реализацией.

## Локальная интеграция

Firebase CLI через emulators:exec ожидает готовности и останавливает сервисы. Порты Auth 9099 и Firestore 8188 привязаны к 127.0.0.1. Для Android AVD адрес хоста 10.0.2.2. Платформенный REST на Android пока не проверен. Не включать глобальный cleartext для обхода политики Android. Браузер запускается на loopback, отдельный origin проверяет CORS. Сценарии используют случайные UID и учётные данные, очищают записи в finally. Не запускать два комплекта эмуляторов на одних портах. Клиенты внутри комплекта независимы.

| Путь probes/{uid}/records/{id} | Создание | Чтение и запрос | Изменение | Удаление |
|---|---|---|---|---|
| Совпадает UID, корректное поле value | Да | Да | Да, при верной версии | Да |
| Другой UID | Нет | Нет | Нет | Нет |
| Без входа | Нет | Нет | Нет | Нет |

Правила ограничены технической коллекцией. Web E2E нажимает кнопку на Canvas и проверяет заголовок, который меняет обработчик Compose. Результат REST сигнализируется отдельно. Desktop проверяет тег increment в дереве семантики. WebKit не подтверждает поведение Safari на iPad.

## GitHub Actions

Quality запускает fast для PR в dev и push в dev, full для готовых PR после fast и вручную через Run workflow. Ночью в 02:21 UTC проверка включается только переменной NIGHTLY=true на dev при публичном репозитории. При неизменном SHA после успешной ночной или ручной проверки полный запуск пропускается. Для защиты от пропуска важных изменений fast проверяет все пути. Срок хранения отчётов и сборок семь дней.

Предлагаемая защита master — ограничить создание и обновление человеком, запретить удаление и force push. Для dev — PR, проверка актуальности ветки, обязательные fast и full и устранение замечаний. Административные настройки не применены. Ограничения и фактическую приёмку см. в [отчёте](ACCEPTANCE.md).

При частичной доступности сети Codex может независимо проверить Auth в собранном Wasm через `source scripts/env` и `firebase emulators:exec --project demo-shopping-lists --only auth "node scripts/browser.mjs --system --wasm-auth --auth"`. Этот сценарий использует системный Chromium. Полный сценарий требует оба браузера Playwright и оба эмулятора.
