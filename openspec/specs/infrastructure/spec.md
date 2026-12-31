# infrastructure Specification

## Purpose
Обеспечить воспроизводимую сборку Android и Desktop JVM и проверку изменений без доступа к рабочим данным Firebase.

## Requirements

### Requirement: Сборка и качество
Проект SHALL собирать только Android APK и запускаемый Desktop JVM из общего Compose UI с фиксированными версиями.
#### Scenario: Проверка изменения
- **WHEN** готовится слияние в dev
- **THEN** на актуальной ревизии проходят сборки, Android unit, Desktop unit, интеграция и UI на Desktop JVM, Detekt, Android Lint и Kover JVM, отчёты и сборки доступны семь дней

### Requirement: Изоляция
Тесты SHALL использовать только demo-shopping-lists, Auth и Firestore Emulator через REST с пользовательским ID token.
#### Scenario: Недопустимая конфигурация
- **WHEN** задан production endpoint или чужой проект
- **THEN** процесс завершается ошибкой до отправки запроса
#### Scenario: Конкурирующие клиенты
- **WHEN** второй клиент изменил документ после чтения первым
- **THEN** запись со старым updateTime отклонена, данные очищаются после сценария
