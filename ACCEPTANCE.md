# Приёмка bootstrap

Владелец принял инфраструктуру 31 декабря 2026 года с указанными ниже ограничениями Codex Cloud. Пункт 7.1 закрыт. В новой сессии агент самостоятельно готовит окружение по [AGENTS.md](AGENTS.md). Этот способ проверен и согласован. Сохранение состояния машины между чатами для работы не требуется.

## Основания приёмки

- Реализация вошла в `dev` через [PR № 1](https://github.com/BalbekovAD/cloud-lists/pull/1). На последней ревизии `ba924c4` [Quality](https://github.com/BalbekovAD/cloud-lists/actions/runs/52933951854) завершил fast и full со статусом PASS и опубликовал три архива со сборками и отчётами.
- Инструкции для старта без готовых инструментов вошли через [PR № 4](https://github.com/BalbekovAD/cloud-lists/pull/4). [Quality на dev](https://github.com/BalbekovAD/cloud-lists/actions/runs/52955224840) для `f0714a5` прошёл fast.
- Ниже сохранены результаты исходных испытаний bootstrap. Проверки архивного PR учитываются отдельно по его текущему SHA.

## Проверка при закрытии

| Проверка | Статус | Подтверждение |
|---|---|---|
| Полнота | PASS | 8 из 8 задач, 4 из 4 артефактов. В [infrastructure](openspec/specs/infrastructure/spec.md) перенесены оба требования и три сценария. |
| Сборка и качество | PASS | Цели и зависимости в `build.gradle.kts:10–53` и `gradle/libs.versions.toml` соответствуют design. Общий экран использует StateFlow. Cloud и Quality вызывают одни и те же сценарии из `scripts/qa`. |
| Изоляция | PASS | `scripts/qa:4–15` отклонил внешний endpoint и чужой проект с кодом 2 до запуска эмуляторов. `Emulator.kt:22–77` ограничивает адреса и использует пользовательский REST. |
| Конфликт | PASS | `Emulator.kt:82–117` проверяет устаревшую версию в одном клиенте. Отдельная разовая проверка с двумя REST-соединениями и двумя сессиями одного UID подтвердила отказ FAILED_PRECONDITION, сохранение второй записи и 404 после удаления. |
| Холодный старт | PASS | В начале сессии CLI OpenSpec отсутствовал. Агент выполнил `scripts/install core`, проверил OpenSpec 2.5.0 и комплект из 13 навыков. |
| Загрузка Firestore с исходного хоста | BLOCKED | Профиль Package managers вернул HTTP 403 для storage.googleapis.com при установке и первом full. Без доступа к хосту или проверенного кэша этот шаг снова остановится. |
| Повторная установка full | PASS | Из кэша образа `motomotomato/firestore-emulator:15.1-trixie` извлечён только JAR 1.20.2 без запуска образа. Размер и SHA-256 совпали с Firebase CLI, `scripts/install full` повторно проверил SHA-256. Сетевая политика и установщик не менялись. |
| Проверки после архивации | PASS | Строгая валидация обеих спецификаций, локальные `scripts/qa fast` и повторный `scripts/qa full`. Пять тестов Desktop, по одному Android JVM debug и release, APK, JAR, Robot, Detekt, Lint, SQLite, Auth и Firestore. Kover JVM подтвердил 93/102 строк и 17/30 ветвей. |

## Среда и версии при исходных испытаниях

Debian 13 x86_64, nproc 5, квота 4 CPU, 16 ГиБ cgroup без swap. При старте около 30 ГиБ свободно на 32 ГиБ. Пользователь agent без sudo. Установка системных пакетов от root недоступна. Рабочие инструменты распакованы в .tools. В обычной песочнице bind и npm вернули EPERM. В разрешённом Cloud-процессе проверены HTTP 200 на loopback, фоновые процессы, Maven, Google Maven, Gradle Plugin Portal, npm, Git и загрузка Android SDK.

| Проверка | Статус | Подтверждение |
|---|---|---|
| JDK и Gradle | PASS | Temurin 21.0.8+9, javac, Wrapper 8.14.3 с SHA-256, Kotlin DSL |
| Node и npm | PASS | 24.22.3 и 11.19.1, установка и запуск тестов |
| OpenSpec | PASS | 2.5.0, spec-driven, четыре плановых документа, strict validation |
| Навыки Codex | PASS | В чистом checkout и из /workspace Codex skills/list обнаружил 13 навыков. Восстановление отсутствующего навыка проверено отдельно. Меню iPad не проверено |
| SDK | PASS | CLI 12.0, Platform 35 rev. 2, Build Tools 35.0.0, adb 37.0.3 |
| Xvfb | PASS | 21.1.16, xdpyinfo и окно Desktop. Исправлен SIGSEGV Skiko на системном WOFF2 через DejaVu Sans TTF только для тестовой среды |
| Android Emulator | BLOCKED | Нет /dev/kvm и vmx/svm. Образ не загружался, программная эмуляция не измерялась. Есть проверка KVM и сценарий adb для API 35 при доступности. Запуск AVD и REST через 10.0.2.2 не подтверждены |
| Повторная установка full | PASS | Скрипт проверил SDK, Xvfb, Wrapper, CLI и существующие пакеты. SHA-256 Firestore Emulator совпал, повторной загрузки нет |
| Публикация Cloud | BLOCKED | Доступна текущая машина. Сохранение её состояния для следующего чата не подтверждено |

## Тесты

| Проверка | Статус | Результат |
|---|---|---|
| Auth Emulator | PASS | CLI 15.1.0 под JDK 21. Два параллельных клиента Node, регистрация, вход, ошибка пароля, ID token, refresh, удаление и автоматическая остановка |
| Ktor на JVM | PASS | RestTest.twoSessions с Auth Emulator, разные UID, вход и обновление токенов. NetworkTest проверил таймаут на TCP-сокете без ответа |
| Изоляция | PASS | Явный чужой endpoint отклонён до запуска. В прототипе нет production-клиента. Запросы к реальному Firebase не нужны |
| Firestore | PASS | CLI загрузил 1.20.2. Эмуляторы запущены локально и остановлены после теста |
| Firestore CRUD, запрос, ID token и Rules | PASS | Два UID, запрет чужих и анонимных операций, обновление и конфликт updateTime, очистка с проверкой 404. При PATCH с параметром currentDocument.updateTime эмулятор видел нулевую версию. Проверенный вариант передаёт условие в теле documents:commit |
| Синхронизация продукта | NOT RUN | Предусмотрены отдельные клиенты, конфликт версии, отключение сети и таймаут. Повторы, истечение токена, 5xx, роли, отзыв, объединение и восстановление требуют следующих спецификаций |
| Android unit | PASS | ProbeTest на JVM в debug и release |
| Desktop | PASS | ProbeTest, NetworkTest, ScreenTest без ошибок. Дополнительно Robot нажал кнопку в запущенном приложении из JAR, проверено изменение заголовка |
| Detekt | PASS | 1.23.8. Исправлены шесть замечаний без baseline и исключений |
| Android Lint | PASS | После уточнения правил резервного копирования и добавления значка повторный lintAnalyzeDebug и lintReportDebug без кэша задач выдали No issues found |
| Kover | PASS | 0.9.3, HTML и XML, Verify. С интеграцией Firebase покрыто 93 из 102 строк и 17 из 30 ветвей JVM. Порога нет. Покрытие устройства не измерялось |

## Хранение

SQLite через Python проверяет миграцию, атомарность изменения вместе с Outbox, откат и повторное открытие файла. В отдельном эксперименте SQLDelight 2.2.1 прошёл проверку транзакций JDBC и компиляцию Android. В [PR № 3](https://github.com/BalbekovAD/cloud-lists/pull/3) проверены Room KMP 2.8.5, KSP 2.2.21-2.0.5 и SQLite Bundled 2.6.2. Cloud и CI подтвердили Android AAR и пять фаз Desktop с миграцией, Flow, откатом и перезапусками. Версии согласованы. Интеграция в приложение отдельно. Android Emulator исключён из обязательной интеграции.

## GitHub и ограничения

При первоначальной проверке BalbekovAD/cloud-lists был публичным репозиторием личного аккаунта. GitHub сообщил pull, push, maintain, triage, admin. HTTPS push и открытие PR проверены. Репозиторий был пуст, создана dev с пустым начальным коммитом. Ветка master отсутствует. Создать её может только человек. dev не защищена, список rulesets пуст, auto-merge выключен, чтение Actions permissions вернуло 403. При закрытии повторно проверены настройки dev. Защита отключена, применимых правил нет. Обязательные по AGENTS.md проверки контролирует агент перед слиянием. Административные настройки не менялись.

Стандартные Linux runners публичного репозитория не расходуют включённые платные минуты приватных проектов. Тариф, бюджеты и общий расход хранилища неизвестны. Лимиты на запуск — до 30 минут fast и 60 full, до 3 минут ночного сравнения. Это верхние границы времени заданий, без очереди. Ночные отключены. При переходе в private задания заблокированы условиями. Workflow не контролирует биллинг аккаунта. Для жёсткого ограничения проверьте GitHub Settings → Billing & licensing → Budgets and alerts, нулевой бюджет Actions с остановкой потребления при превышении, где доступно. Не включать платный перерасход. Артефакты и кэши также требуют контроля.

Для холодного старта агент запускает `scripts/install core` или `scripts/install full`, затем `source scripts/env`. Нужны доступ к источникам пакетов и storage.googleapis.com для Firestore Emulator. При отсутствии кэша установка занимает дополнительное время. Сохранение снимка и отображение навыков в меню iPad остаются неподтверждёнными.

## Сборка и контроль

Версии приложения — Kotlin 2.2.21, Compose 1.9.3, AGP 8.10.1, activity-compose 1.10.1, Ktor 3.3.2, coroutines 1.10.2, serialization-json 1.9.0. Gradle 9 не проверялся.

| Проверка | Статус | Подтверждение |
|---|---|---|
| Цели Gradle | PASS | android и desktop, общие метаданные KMP |
| Общая компиляция | PASS | compileKotlinDesktop, compileDebugKotlinAndroid |
| Локальный fast | PASS | OpenSpec, Detekt, Android и Desktop |
| Локальный full | PASS | Код возврата 0. Пять тестов Desktop, по одному Android JVM debug и release. APK, JAR, Robot, Lint, SQLite, Auth, Firestore, Kover. Android E2E отдельно BLOCKED |
| APK | PASS | assembleDebug и проверка подписи. Запуск на устройстве NOT RUN |
| Desktop JAR | PASS | packageUberJarForCurrentOS, Linux x64, проверка ZIP и запуск MainKt с AWT Robot |
| Конфигурация Actions | PASS | actionlint 1.7.9 и разбор YAML. В одном workflow три уровня |
| Fast CI | PASS для e10412a | [Проверка комплекта OpenSpec и сборки](https://github.com/BalbekovAD/cloud-lists/actions/runs/52933044982) |
| Full CI и артефакты | PASS для e10412a | APK и JAR, отчёты Fast и Full, хранение семь дней |
| Nightly | NOT RUN | Отключён по умолчанию. После включения нужен workflow в default branch dev |
