# Задание 1. Анализ и планирование

### 1. Описание функциональности монолитного приложения

Монолит закрывает два базовых сценария: управление отоплением и просмотр температуры.

В текущей реализации управление отоплением — это изменение значения/статуса сенсора в БД. Явной интеграции с физическим устройством в коде монолита нет: монолит хранит и отдаёт состояние через REST API.

Со стороны пользователя:
- Через веб-интерфейс можно включать/выключать отопление (REST API обновляет значение и статус сенсора).
- Состояние сохраняется в PostgreSQL.

Со стороны устройств:
- Устройство представлено записью в таблице `sensors`; отдельного канала связи с физическим датчиком/реле нет.

Мониторинг температуры:
- Температура для отображения запрашивается в реальном времени из внешнего `temperature-api` (при каждом запросе).
- Поддерживаются запросы температуры по локации и по ID.
- История телеметрии в монолите не хранится; в PostgreSQL хранятся метаданные сенсоров и состояние отопления.



### 2. Анализ архитектуры монолитного приложения

Технически:

Язык программирования: Go  
База данных: PostgreSQL 16

- Монолитная архитектура, все компоненты системы находятся в рамках одного приложения
- Синхронное взаимодействие через HTTP REST API
- Внешний вызов к temperature-api выполняется синхронно при каждом запросе данных о температуре
- Нет асинхронных вызовов, очередей сообщений или событийной архитектуры


### 3. Определение доменов и границы контекстов

Домены/контексты, которые сейчас есть в монолите (As‑Is), и которые понадобятся в целевой SaaS‑экосистеме (To‑Be).

#### As‑Is (текущий монолит)

- Device Management: CRUD “сенсоров”, статус отопления (active/inactive).
- Telemetry: получение температуры из `temperature-api` для отображения (историю не храним).

#### To‑Be MVP (реализуются в Задании 6)

- Device Management Context → `Device Service` + `Device DB`  
  Делает регистрацию/команды/метаданные устройств. Публикует `device.*` события.
- Telemetry Context → `Telemetry Service` + `Telemetry DB`  
  Принимает телеметрию от “новых” устройств. На переходный период умеет подтягивать температуру через `temperature-api` для legacy устройств.

#### To‑Be Future (следующие этапы развития)

- Automation/Rules: пользовательские сценарии (триггеры/действия).
- Billing: подписки/оплаты (SaaS).
- Identity & Access: пользователи/аутентификация/права доступа.

#### Принципы разделения контекстов

1. Независимость данных: каждый контекст владеет своими данными.
2. Асинхронное взаимодействие: интеграции через события (RabbitMQ).
3. Слабая связанность: изменения в одном контексте минимально затрагивают другие.
4. Поэтапность: сначала MVP (декомпозиция), затем future сервисы.

### 4. Проблемы монолитного решения

- Невозможность независимого масштабирования компонентов
- При росте количества пользователей и устройств монолит станет узким местом
- Любое изменение требует перезапуска всего приложения
- Риск при развертывании - ошибка в одном компоненте может привести к падению всей системы
- Невозможность независимого обновления отдельных функциональных модулей
- Тесная связанность компонентов затрудняет параллельную разработку командой из 5 человек
- Сложность тестирования отдельных компонентов из-за монолитной структуры
- Риск конфликтов при работе нескольких разработчиков над одним монолитом
- Сложность добавления новых типов устройств (освещение, ворота, наблюдение) в монолитную архитектуру
- Невозможность использования разных технологий для разных доменов
- Сложность интеграции с устройствами партнеров из-за жесткой структуры
- Падение монолита приводит к недоступности всей системы
- Сложность изоляции ошибок - проблема в одном компоненте может повлиять на другие
- Невозможность graceful degradation при сбоях отдельных компонентов
- Текущее решение не поддерживает самообслуживание (SaaS модель) - требуется выезд специалиста для подключения
- Невозможность самостоятельного подключения устройств пользователями
- Отсутствие поддержки модульности - устройства должны продаваться отдельными комплектами
- Нет поддержки различных типов устройств (только отопление)

### 5. Визуализация контекста системы — диаграммы С4

#### As-Is (текущая система)
[Диаграмма контекста As-Is в формате PlantUML](./schemas/as-is/c4-context-diagram.puml).
![Диаграмма контекста As-Is](./schemas/as-is/c4-context-diagram.png)

#### To-Be (целевая система)

Контекст целевой экосистемы показывает систему с поддержкой самообслуживания пользователей (SaaS модель), различных типов устройств и интеграцией с платёжными системами для подписок.

[Диаграмма контекста To-Be в формате PlantUML](./schemas/to-be/c4-context-diagram.puml).
![Диаграмма контекста To-Be](./schemas/to-be/c4-context-diagram.png)



# Задание 2. Проектирование микросервисной архитектуры

## Диаграмма контейнеров (Containers)

Архитектура учитывает плавную миграцию: **монолит остаётся для отопления** на переходный период, новые контексты выносятся в микросервисы.
Архитектура учитывает плавную миграцию: монолит остаётся для отопления на переходный период, новые контексты выносятся в микросервисы.

### MVP микросервисы

- Device Service (Java) — управление устройствами: регистрация, метаданные, команды.
- Telemetry Service (Python) — сбор/хранение/запросы телеметрии.
- Smart Home Monolith (Go) — переходный период (управление отоплением).

### Future микросервисы (следующие этапы развития)

- API Gateway — единая точка входа, маршрутизация, аутентификация.
- Automation Service — сценарии и правила автоматизации.
- Billing Service — подписки и платежи (SaaS).
- Identity Service — пользователи и доступ.

### Инфраструктура

- Message Broker (RabbitMQ) — асинхронные события.
- Device DB (PostgreSQL) — метаданные устройств.
- Telemetry DB (PostgreSQL) — данные телеметрии.
- Monolith DB (PostgreSQL) — БД монолита (переходный период).

### Внешние системы

- IoT устройства — датчики и исполнительные устройства.
- Temperature API — внешний сервис температуры (legacy, переходный период).
- Payment Gateway — платёжный шлюз (для future Billing Service).

[Диаграмма контейнеров в формате PlantUML](./schemas/to-be/c4-container-diagram.puml).

![Диаграмма контейнеров](./schemas/to-be/c4-container-diagram.png)

## Диаграмма компонентов (Components)

### 1. Device Service - Управление устройствами (Java)

Основной микросервис для управления устройствами. Обеспечивает самообслуживание пользователей: они могут самостоятельно регистрировать устройства, управлять ими, отправлять команды.

Ключевые компоненты:
- Device Controller — REST CRUD и команды.
- Device Service — регистрация и управление устройствами.
- Command Service — обработка команд.
- Device Repository — доступ к БД.
- Event Publisher — публикация событий в RabbitMQ.
- Monolith Client — интеграция с монолитом (переходный период).

[Диаграмма компонентов Device Service в формате PlantUML](./schemas/to-be/c4-component-device-service.puml).

![Диаграмма компонентов Device Service](./schemas/to-be/c4-component-device-service.png)

### 2. Telemetry Service - Телеметрия (Python)

Микросервис для сбора, хранения и предоставления телеметрических данных от устройств.

Ключевые компоненты:
- Telemetry API — REST API (FastAPI).
- Telemetry Receiver — endpoint приёма телеметрии.
- Telemetry Service — сохранение и запросы.
- Event Consumer — consumer событий `device.registered`.
- Telemetry Repository — доступ к БД.
- Temperature API Client — интеграция с внешним API (переходный период).

[Диаграмма компонентов Telemetry Service в формате PlantUML](./schemas/to-be/c4-component-telemetry-service.puml).

![Диаграмма компонентов Telemetry Service](./schemas/to-be/c4-component-telemetry-service.png)

## Диаграмма кода (Code)

### 1. Device Service - Структура классов (Java)

Диаграмма классов Device Service показывает основные компоненты для управления устройствами.

Ключевые классы:
- **DeviceController** - REST контроллер с endpoints для CRUD и команд
- **DeviceService** - сервисный слой для бизнес-логики устройств
- **CommandService** - отправка команд устройствам
- **DeviceRepository** - JPA репозиторий для работы с БД
- **Device** - entity класс устройства (id, userId, name, type, status, protocol)
- **DeviceType** - enum типов устройств (HEATING, LIGHTING, GATE, CAMERA)
- **DeviceStatus** - enum статусов (ONLINE, OFFLINE, ACTIVE, INACTIVE)
- **EventPublisher** - публикация событий в RabbitMQ
- **MonolithClient** - HTTP клиент для синхронизации с монолитом

[Диаграмма классов Device Service в формате PlantUML](./schemas/to-be/c4-code-device-service.puml).

![Диаграмма классов Device Service](./schemas/to-be/c4-code-device-service.png)

### 2. Telemetry Service - Структура классов (Python)

Диаграмма классов Telemetry Service показывает компоненты для работы с телеметрией.

Ключевые классы:
- **TelemetryAPI** - FastAPI/Flask endpoints для получения и приёма телеметрии
- **TelemetryService** - сервисный слой для бизнес-логики телеметрии
- **EventConsumer** - RabbitMQ consumer для событий device.registered
- **TelemetryRepository** - SQLAlchemy репозиторий для работы с БД
- **TelemetryData** - модель телеметрических данных (device_id, metric_name, value, timestamp)
- **TemperatureAPIClient** - HTTP клиент для legacy Temperature API

[Диаграмма классов Telemetry Service в формате PlantUML](./schemas/to-be/c4-code-telemetry-service-classes.puml).

![Диаграмма классов Telemetry Service](./schemas/to-be/c4-code-telemetry-service-classes.png)

### 3. Обработка команды устройству

Диаграмма последовательности показывает сценарий включения отопления через Device Service.

Процесс обработки команды:
1. Пользователь отправляет POST запрос через API Gateway
2. DeviceController принимает запрос и вызывает CommandService
3. CommandService загружает устройство из DeviceRepository
4. CommandService отправляет команду напрямую устройству по HTTP/MQTT
5. CommandService публикует событие device.command_sent в RabbitMQ
6. API Gateway возвращает 200 OK пользователю (синхронно)
7. Устройство отправляет телеметрию в брокер (асинхронно)

[Диаграмма последовательности команды в формате PlantUML](./schemas/to-be/c4-code-command-flow-sequence.puml).

![Диаграмма последовательности команды](./schemas/to-be/c4-code-command-flow-sequence.png)

### 4. Получение телеметрии - Sequence Diagram

Диаграмма последовательности показывает два сценария работы с телеметрией: отправка от устройства и запрос пользователем.

Процесс получения телеметрии:
1. **Отправка телеметрии:** Устройство отправляет POST запрос в Telemetry Service с данными
2. TelemetryService сохраняет данные в БД
3. **Запрос данных:** Пользователь запрашивает телеметрию через API Gateway
4. TelemetryService получает данные из БД по фильтрам (device_id, период времени)
5. Данные возвращаются пользователю

[Диаграмма последовательности телеметрии в формате PlantUML](./schemas/to-be/c4-code-telemetry-flow-sequence.puml).

![Диаграмма последовательности телеметрии](./schemas/to-be/c4-code-telemetry-flow-sequence.png)

# Задание 3. Разработка ER-диаграммы

ER-диаграмма отражает ключевые сущности экосистемы (User → House → Module/Device → Telemetry) и связи между ними.

[ER-диаграмма To-Be в формате PlantUML](./schemas/to-be/er-diagram.puml).
![ER-диаграмма To-Be](./schemas/to-be/er-diagram.png)

Примечание по миграции устройств:

- Поле `protocol` в Device Service используется для маршрутизации команд: HTTP/MQTT.

# Задание 4. Создание и документирование API

### 1. Тип API

Для синхронного взаимодействия используем REST (HTTP/JSON): достаточно для MVP и интеграции через API Gateway.

Для асинхронных интеграций используем RabbitMQ + AsyncAPI: события снижают связанность и упрощают переходный период.

### 2. Документация API

OpenAPI (REST):

- Device Service: [`docs/api/device-service.openapi.yaml`](./docs/api/device-service.openapi.yaml)
- Telemetry Service: [`docs/api/telemetry-service.openapi.yaml`](./docs/api/telemetry-service.openapi.yaml)
- Smart Home Monolith (legacy): [`docs/api/smart-home-monolith.openapi.yaml`](./docs/api/smart-home-monolith.openapi.yaml)
- Temperature API (external, переходный период): [`docs/api/temperature-api.openapi.yaml`](./docs/api/temperature-api.openapi.yaml)

AsyncAPI (events / RabbitMQ):

- Events: [`docs/api/events.asyncapi.yaml`](./docs/api/events.asyncapi.yaml)

Примечание по миграции устройств:

- Для legacy устройств отопления на переходный период используется `legacy_sensor_id`: команды проксируются в монолит через `PATCH /api/v1/sensors/{id}/value`.

# Задание 5. Работа с docker и docker-compose

В рамках задания реализован внешний сервис `temperature-api` на Node.js + Express. Запуск: `docker-compose up -d --build`.

# Задание 6. Разработка MVP

### Сквозной сценарий (legacy + migrated устройства)

Ниже сценарий плавного перехода: у пользователя уже есть legacy-датчик температуры, а новые устройства он подключает самостоятельно.

#### Исходные данные (пример)

- **Дом**: `house_id = 2f0d2f65-2d03-4f5d-8e9e-7c2d3ad0b9aa`
- **Комнаты**: `Living Room`, `Kitchen`

#### Подготовка: legacy датчик уже существует в монолите

В демо-стенде данные для сценария подготавливаются на старте Postgres в `apps/smart_home/init.sql`:

- в БД монолита (`smarthome`) создаются legacy temperature sensors с фиксированными id:
  - `id=1` → `location=Living Room`
  - `id=3` → `location=Kitchen`
- в БД `device-service` (`device_db`) создаются соответствующие legacy-устройства (эмуляция “миграции”):
  - `id=11111111-1111-1111-1111-111111111111` → `legacy_sensor_id=1`
  - `id=33333333-3333-3333-3333-333333333333` → `legacy_sensor_id=3`

Полный пошаговый прогон сценария запросами (в правильном порядке, с переменными) оформлен в [`mvp-scenario.http`](./mvp-scenario.http).

#### Шаг 1. Пользователь добавляет новые устройства (migrated) в Living Room и Kitchen

- **Device Service**: `POST /v1/devices`
  - примеры: `LIGHTING`, `CAMERA`, `GATE`, ещё один `TEMPERATURE` (уже “новый”), и т.п.
  - для migrated устройств указываем `protocol = HTTP|MQTT`
  - `legacy_sensor_id` не указываем

#### Шаг 2. Пользователь запрашивает список устройств своего дома

- **Device Service**: `GET /v1/houses/{houseId}/devices`

Результат: список устройств, в т.ч. legacy и migrated, со своими `device_id`.

#### Шаг 3. Эмулируем работу новых датчиков: отправляем телеметрию в Telemetry Service

- **Telemetry Service**: `POST /v1/telemetry`
  - `device_id` (uuid) — для migrated устройства
  - `metric` (например `temperature`)
  - `value`
  - `unit` (опционально)
  - `recorded_at`

#### Шаг 4. Пользователь запрашивает телеметрию по новым и legacy-устройствам

Независимо от типа устройства, чтение выполняется через Telemetry Service:

- **последнее значение**: `GET /v1/telemetry/latest?device_id=<uuid>&metric=temperature`
- **история**: `GET /v1/telemetry?device_id=<uuid>&metric=temperature&from=...&to=...&limit=...`

Отличие внутри системы:

- для migrated устройств телеметрия попадает в Telemetry DB напрямую через `POST /v1/telemetry`
- для legacy устройства Telemetry Service (переходный период) периодически опрашивает Temperature API
  по `legacy_sensor_id` и сохраняет значения в Telemetry DB, чтобы пользователь получал данные теми же ручками

Примечание: интервал опроса legacy-датчиков настраивается переменными окружения (см. `apps/docker-compose.yml`):
`TEMPERATURE_API_URL`, `LEGACY_POLL_ENABLED`, `LEGACY_POLL_INTERVAL_SEC`.
