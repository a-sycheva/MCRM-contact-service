# demo-service

Учебный эталонный микросервис курса «Java с нуля до оффера».  
Реализует управление персонами (contacts) в учебной CRM-системе MCRM.

> **Это Gitea template repo.** Скопируй его под свой сервис — см. раздел
> [«Как создать свой сервис на основе эталона»](#как-создать-свой-сервис-на-основе-эталона).

---

## Содержание

1. [Стек](#стек)
2. [Гексагональная архитектура](#гексагональная-архитектура)
3. [REST API](#rest-api)
4. [Доступ через gateway](#доступ-через-gateway)
5. [Liquibase — управление схемой БД](#liquibase)
6. [Интеграции](#интеграции)
7. [Локальный запуск](#локальный-запуск)
8. [Тесты](#тесты)
9. [CI/CD](#cicd)
10. [Как создать свой сервис на основе эталона](#как-создать-свой-сервис-на-основе-эталона)

---

## Стек

| Компонент           | Версия / значение                                         |
|---------------------|-----------------------------------------------------------|
| Java                | 21 LTS (Eclipse Temurin)                                  |
| Spring Boot         | 3.5.8                                                     |
| Spring Cloud        | 2025.0.2 (Northfields)                                    |
| PostgreSQL          | 16 (Beget Managed PG в prod, Testcontainers в тестах)    |
| Liquibase           | управляет схемой БД (мастер YAML + changeset'ы SQL)       |
| Spring Security     | OAuth2 Resource Server (JWT → Keycloak)                   |
| Jib                 | сборка Docker-образа без Dockerfile                       |
| Spotless            | Google Java Format, форматирование в CI                   |
| SpotBugs            | 6.5.4 (статический анализ байткода)                       |
| PMD                 | 7.16.0 (статический анализ исходников)                    |

---

## Гексагональная архитектура

demo-service построен по паттерну **Ports & Adapters** (гексагональная архитектура).
Главный принцип: **домен не зависит ни от чего** — ни от Spring, ни от JPA, ни от HTTP.
Зависимости всегда направлены внутрь — к домену.

### Дерево пакетов

```
ru.mentee.power.crm.demo/
├── DemoServiceApplication.java           ← точка входа (@SpringBootApplication)
│
├── domain/                               ← Слой 1: ДОМЕН (нет ни одной внешней зависимости)
│   ├── model/
│   │   └── Person.java                   ← чистый Java-класс, без @Entity/@JsonProperty
│   └── exception/
│       ├── PersonNotFoundException.java  ← доменное исключение → 404
│       └── DuplicateEmailException.java  ← доменное исключение → 409
│
├── usecase/                              ← Слой 2: БИЗНЕС-ЛОГИКА (зависит только от domain)
│   ├── port/
│   │   ├── input/                        ← ВХОДЯЩИЙ порт (один на сущность) + команды
│   │   │   ├── PersonUseCase.java         ← все сценарии персоны за одним портом
│   │   │   └── CreatePersonCommand.java
│   │   └── output/                       ← ИСХОДЯЩИЕ порты (абстракции инфраструктуры)
│   │       ├── PersonRepositoryPort.java       ← абстракция хранилища
│   │       └── PersonEventPublisherPort.java   ← абстракция публикации событий
│   └── service/                          ← Реализация use case
│       └── PersonService.java             ← реализует PersonUseCase
│
├── adapter/                              ← Слой 3: АДАПТЕРЫ (зависят от usecase через порты)
│   ├── input/rest/                       ← Driving-адаптер: HTTP → use case
│   │   ├── PersonRestController.java
│   │   ├── RestExceptionHandler.java     ← @RestControllerAdvice → RFC 7807 ProblemDetail
│   │   └── dto/
│   │       ├── CreatePersonRequest.java  ← Bean Validation аннотации только здесь
│   │       └── PersonResponse.java
│   ├── input/messaging/                  ← Driving-адаптер: Kafka → use case
│   │   └── PersonEventKafkaListener.java
│   ├── output/persistence/               ← Driven-адаптер: use case → JPA → PostgreSQL
│   │   ├── PersonPersistenceAdapter.java ← implements PersonRepositoryPort
│   │   ├── PersonEntity.java             ← @Entity только здесь
│   │   ├── PersonJpaRepository.java      ← Spring Data JPA только здесь
│   │   ├── OutboxEntity.java             ← @Entity строки таблицы outbox
│   │   └── OutboxJpaRepository.java      ← выборка недоставленных событий
│   └── output/messaging/                 ← Driven-адаптер: публикация событий
│       ├── OutboxPersonEventPublisher.java ← implements PersonEventPublisherPort (пишет в outbox)
│       ├── OutboxRelay.java                ← @Scheduled-поллер: доставка из outbox
│       ├── OutboxDispatcher.java           ← абстракция доставки одного события
│       ├── KafkaOutboxDispatcher.java      ← реальная отправка в Kafka (crm.kafka.enabled=true)
│       ├── LoggingOutboxDispatcher.java    ← локальный режим без брокера (crm.kafka.enabled=false)
│       └── OutboxTracePropagation.java     ← перенос трейс-контекста через границу outbox
│
└── config/                               ← Spring-конфигурация
    ├── CorrelationIdFilter.java          ← X-Correlation-Id header + MDC
    ├── KafkaConfig.java                  ← бины Kafka (активны при crm.kafka.enabled)
    ├── OpenApiConfig.java                ← springdoc / Swagger UI
    └── SecurityConfig.java               ← OAuth2 Resource Server (JWT)
```

### Роль каждого слоя

**`domain/`** — ядро системы. Чистые Java-классы и record'ы. Здесь живут бизнес-правила.
Никаких аннотаций Spring, JPA, Jakarta. Если бизнес-правило изменилось — меняется только
этот слой.

**`usecase/`** — оркестрация бизнес-логики. Сервисы реализуют входящие порты
(`port/input/`) и вызывают исходящие (`port/output/`). Они не знают, пришёл ли запрос
по HTTP или из Kafka, хранятся ли данные в PostgreSQL или MongoDB. Замена БД = замена
адаптера, use case не трогаем.

**`adapter/input/rest/`** — HTTP-фасад. Принимает JSON, валидирует, конвертирует в команды,
вызывает use case, конвертирует результат в DTO ответа. Ошибки транслирует в RFC 7807 через
`RestExceptionHandler`.

**`adapter/input/messaging/`** — Kafka-фасад. Слушает входящие события и вызывает use case.

**`adapter/output/persistence/`** — JPA-реализация `PersonRepositoryPort`. Здесь единственное
место в проекте с `@Entity`, Spring Data JPA и SQL-запросами. Маппинг между `Person`
(доменная модель) и `PersonEntity` (JPA) — ответственность этого адаптера.

**`adapter/output/messaging/`** — реализация `PersonEventPublisherPort` через паттерн
Transactional Outbox: `OutboxPersonEventPublisher` пишет событие в таблицу `outbox`,
`OutboxRelay` (`@Scheduled`) асинхронно его доставляет (см. «Доставка событий»).

**`config/`** — Spring-бины, которые не относятся к бизнес-логике: фильтры, security,
OpenTelemetry, специфика конфигурации среды.

### Почему домен изолирован?

1. **Тестируемость:** `PersonService` тестируется без Spring context и без БД —
   только Mockito-моки выходных портов. Запускается за миллисекунды.

2. **Замена инфраструктуры:** чтобы перейти с PostgreSQL на Cassandra, нужно написать
   новый `PersonCassandraAdapter`. Use case и домен не меняются.

3. **Ясность намерений:** читая `PersonService`, видишь только бизнес-правила,
   никакого шума от JPA/HTTP/JDBC.

---

## REST API

Все ручки требуют заголовка `Authorization: Bearer <jwt-token>` (Keycloak).

| Метод  | Путь                   | Тело запроса          | Ответ                   | Описание              |
|--------|------------------------|-----------------------|-------------------------|-----------------------|
| `POST` | `/api/v1/persons`      | `CreatePersonRequest` | `201` + `PersonResponse`| Создать персону       |
| `GET`  | `/api/v1/persons/{id}` | —                     | `200` + `PersonResponse`| Получить персону по id |

### CreatePersonRequest

```json
{
  "fullName": "Иван Иванов",
  "email":    "ivan@example.com",
  "phone":    "+7-999-000-00-00"
}
```

- `fullName` — обязательное, не пустое, до 255 символов
- `email` — обязательное, формат email
- `phone` — необязательное, до 50 символов

### PersonResponse

```json
{
  "id":        "550e8400-e29b-41d4-a716-446655440000",
  "fullName":  "Иван Иванов",
  "email":     "ivan@example.com",
  "phone":     "+7-999-000-00-00",
  "createdAt": "2026-05-21T10:00:00Z"
}
```

### Коды ошибок (RFC 7807 ProblemDetail)

| HTTP | type                   | Когда                           |
|------|------------------------|---------------------------------|
| 400  | `/problems/validation` | Нарушение Bean Validation       |
| 404  | `/problems/not-found`  | Персона с таким id не найдена   |
| 409  | `/problems/conflict`   | Email уже занят другой персоной |

Пример ответа при ошибке:
```json
{
  "type":   "/problems/conflict",
  "title":  "Конфликт: email уже занят",
  "status": 409,
  "detail": "Персона с таким email уже существует: ivan@example.com",
  "email":  "ivan@example.com"
}
```

---

## Доступ через gateway

demo-service — внутренний сервис типа `ClusterIP` (`expose: false`). Наружу он **не
публикуется** и собственного Ingress не имеет. Единственная точка входа стенда —
demo-gateway: он владеет хостом `demo.dev.k8s.mentee-power.ru` целиком и адресует
demo-service по префиксу-имени `/demo-service/`.

Карта demo-стенда (внешний URL → что доходит до сервиса):

```
https://demo.dev.k8s.mentee-power.ru/demo-service/api/v1/**             → demo-service, бизнес-API
https://demo.dev.k8s.mentee-power.ru/demo-service/swagger-ui/index.html → demo-service, Swagger UI
https://demo.dev.k8s.mentee-power.ru/demo-service/v3/api-docs           → demo-service, OpenAPI
```

Gateway снимает сегмент `/demo-service` фильтром `StripPrefix=1`, прокидывает JWT
вошедшего пользователя фильтром `TokenRelay` и проставляет `X-Forwarded-Host/Proto/Prefix`
— по ним springdoc строит корректные URL Swagger UI и OpenAPI за префиксом.

Когда команда копирует шаблон: её gateway владеет хостом `<team>.dev.k8s.mentee-power.ru`,
каждый сервис команды доступен под своим префиксом `/<имя-сервиса>/`.

`/actuator/**` через Ingress **наружу не торчит** — actuator слушает на отдельном
internal-only порту 8081 (см. ниже).

---

## Actuator на отдельном internal-only порту (ADR-025)

Все actuator-эндпоинты (`/actuator/health`, `/actuator/info`, `/actuator/prometheus`,
`/actuator/refresh`) живут на **отдельном TCP-порту 8081**. Это не «закрытый»
поверх 8080 — это **физически другой servlet container** в том же поде.

| Порт   | Что слушает                              | Security                                  | Кто ходит                          | Ingress |
|--------|------------------------------------------|-------------------------------------------|------------------------------------|---------|
| `8080` | бизнес-API (`/api/v1/**`), Swagger        | Spring Security OAuth2 Resource Server (JWT) | внешние клиенты через gateway      | да      |
| `8081` | Actuator (`/actuator/**`)                 | **autoconfig выключен**, без auth         | K8s probes, Prometheus-scrape       | нет     |

### Почему два порта

- **Prometheus-scrape без JWT** — Prometheus-оператор не носит токенов; на одном
  порту OAuth2-фильтр блокировал бы `/actuator/prometheus` → 401 → метрики не
  собираются. Делать «дырку» для actuator в JWT-фильтре основного порта —
  плохая практика: точечные `permitAll` копятся, легко проглядеть.
- **Actuator не доступен снаружи никогда** — helm-chart создаёт IngressRoute
  только на `http: 80 → 8080`. На 8081 нет ни Ingress'а, ни Service-port'а
  снаружи; только ClusterIP. Внешний клиент любым URL-трюком на actuator не
  попадёт.
- **K8s probes работают одинаково** — readiness/liveness ходят на `:8081/actuator/health`,
  это часть конфига helm-chart.

### Где задано

В `application.yaml` сервиса (commit-time, **не в Consul** — см. ниже):

```yaml
spring:
  autoconfigure:
    exclude:
      # для сервлетных сервисов (этот demo-service, contact-service и т.п.):
      - org.springframework.boot.actuate.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration
      # для реактивных (gateway на WebFlux): пакет .reactive вместо .servlet

management:
  server:
    port: 8081
```

В `helm-values` команды (`<env>/values.yaml`) — соответствующий `managementPort: 8081`
у сервиса; helm-chart по нему добавляет второй containerPort, переключает probes и
ServiceMonitor.

### Почему НЕ в Consul

`management.server.port` и `spring.autoconfigure.exclude` — **bootstrap-параметры**.
Их Spring читает до того, как сервис вообще подключится к Consul Config Server. Менять
их через Consul KV технически невозможно: смена порта = открытие нового socket =
рестарт процесса. Refresh без рестарта тут не работает по определению. Поэтому им
место рядом с `server.port: 8080` и `spring.application.name` — в коде сервиса.

В Consul живёт то, что **может** меняться без рестарта (см.
[onboarding/05 — Применить изменения без рестарта](https://gitea.mentee-power.ru/mentee-power/onboarding/src/branch/master/05-config-consul-vault.md#применить-изменения-без-рестарта)):
бизнес-таймауты, feature-flags, gateway-routes, OAuth issuer-uri и т.п. Сетевая
топология сервиса — нет.

### Как команда это наследует

Команда копирует репозиторий через `Use this template` — **ничего настраивать руками
не надо**. `application.yaml` уже приходит с правильными `management.server.port`
и `autoconfigure.exclude`. В `helm-values` команда наследует структуру `demo-*`
с `managementPort: 8081`. Сразу работает.

---

## Liquibase

Схема БД управляется Liquibase. Hibernate только проверяет соответствие
(`ddl-auto: validate`) — не создаёт и не меняет таблицы.

Файлы:
- `src/main/resources/db/changelog/db.changelog-master.yaml` — мастер-changelog
  (YAML): только список `include` дочерних changelog'ов, без DDL;
- `src/main/resources/db/changelog/demo-service-*.sql` — changeset'ы в формате
  **Liquibase formatted SQL** (`-1-initial`, `-2-outbox`, `-3-outbox-traceparent`):
  DDL пишется обычным SQL.

Мастер — YAML (удобно для дерева `include`), а changeset'ы со схемой — SQL: DDL виден
как есть, без YAML-обёртки над `createTable`/`addColumn`. Идентичность changeset'а —
`id` + `author` + путь файла; менять его после применения нельзя.

Таблица `persons`:

| Колонка      | Тип            | Ограничения                               |
|--------------|----------------|-------------------------------------------|
| `id`         | `uuid`         | PRIMARY KEY                               |
| `full_name`  | `varchar(255)` | NOT NULL                                  |
| `email`      | `varchar(320)` | NOT NULL, UNIQUE (`uq_persons_email`)     |
| `phone`      | `varchar(50)`  | nullable                                  |
| `created_at` | `timestamptz`  | NOT NULL                                  |

Каждый changeset содержит секцию `rollback` — обязательное требование MCRM.

---

## Доставка событий — transactional outbox

При создании персоны сервис публикует доменное событие `PersonCreated`. Наивный путь —
«сохранить персону в БД, потом отправить в брокер» — **гарантий не даёт**: БД и брокер
это две разные системы, одной транзакции на обе не существует. Упадёт отправка после
коммита БД — событие потеряно; упадёт коммит после отправки — ушло событие о данных,
которых нет.

demo-service решает это паттерном **Transactional Outbox** — в две фазы:

1. **Запись (атомарно).** `PersonService.create` — метод `@Transactional` — сохраняет
   персону **и** строку события в таблицу `outbox` в одной транзакции: коммитятся
   вместе или откатываются вместе, событие не теряется и не опережает данные. Делает
   это `OutboxPersonEventPublisher` — реализация выходного порта `PersonEventPublisherPort`.
2. **Доставка (асинхронно).** `OutboxRelay` — `@Scheduled`-поллер — отдельно вычитывает
   недоставленные строки `outbox` (`published_at IS NULL`), доставляет во внешний брокер
   через `OutboxDispatcher` и проставляет `published_at`. Сбой доставки не критичен: строка
   уйдёт на следующем цикле (at-least-once). Интервал — `crm.outbox.poll-interval` (мс).

Доставка реальная и зависит от флага `crm.kafka.enabled`:

- **на стенде** (`crm.kafka.enabled=true` в `application.yaml`) активен `KafkaOutboxDispatcher`
  — событие действительно уходит в топик Kafka `demo.dev.person-events`;
- **при локальной разработке** без брокера (`crm.kafka.enabled=false`) активен
  `LoggingOutboxDispatcher` — событие в брокер не отправляется, факт пишется в лог. Это
  режим разработки, а не продакшн-заглушка.

`@ConditionalOnProperty` на обеих реализациях взаимоисключающие — в контексте всегда ровно
один бин `OutboxDispatcher`.

### Сквозной трейсинг через outbox

Запись события и его доставка идут в разных потоках (HTTP-поток против потока планировщика),
поэтому трейс-контекст не переживает эту границу сам по себе. Чтобы трейс не обрывался:

1. при записи события `OutboxPersonEventPublisher` сохраняет W3C-`traceparent` текущего
   трейса в колонку `outbox.trace_parent` (через `OutboxTracePropagation.capture()`);
2. `OutboxRelay` перед доставкой восстанавливает трейс из `trace_parent`
   (`OutboxTracePropagation.runWithRestoredTrace(...)`) и выполняет отправку дочерним span'ом
   этого трейса.

В итоге в Jaeger один трейс связывает POST-запрос, `PersonService`, запись в outbox, цикл
relay, Kafka-продьюсер и консьюмера — несмотря на асинхронный разрыв.

---

## Интеграции

### Consul — источник конфигурации

demo-service читает конфигурацию из Consul KV. Spring Cloud Consul Config матчит ключ
по имени сервиса (`spring.application.name`); префикс задаётся настройкой
`spring.cloud.consul.config.prefix: config/<team>/dev`. Итоговая раскладка ключа:

```
config/<team>/dev/<spring.application.name>/application.yml
```

Для demo-стенда namespace команды = `mcrm/demo`, имя сервиса = `demo-service`:

```
config/mcrm/demo/demo-service/application.yml
```

Ключи, которые должны быть в Consul:
- `demo.db.host`, `demo.db.port`, `demo.db.name`, `demo.db.username` — параметры БД
- `demo.keycloak.issuer-uri` — issuer URL Keycloak (`https://auth.mentee-power.ru/realms/demo`)

Consul подключается через переменные окружения (в кластере чарт инъектит
приватный IP data-host):
```
SPRING_CLOUD_CONSUL_HOST=10.16.0.4
SPRING_CLOUD_CONSUL_PORT=8500
```

### Vault — секреты

Секреты demo-стенда лежат в Vault (KV v2), путь **`secret/mcrm/demo`**. Сервис
читает оттуда параметры на старте (`spring.config.import: vault://secret/mcrm/demo`).

| Ключ | Что это |
|---|---|
| `demo.db.password` | пароль БД `demo_db` |
| `demo.keycloak.client-secret` | секрет конфиденциального OAuth2-клиента `demo-gateway` |
| `spring.cloud.consul.token` | ACL-токен Consul для чтения Consul KV |
| `demo.keycloak.username` | логин тестового пользователя Keycloak (`demo-user`) |
| `demo.keycloak.password` | пароль тестового пользователя |

`demo.keycloak.username` / `demo.keycloak.password` нужны человеку, а не сервису:
ими получают JWT-токен, чтобы дёргать это API через gateway (curl, Postman, Swagger).
Полная инструкция — раздел [«Получение токена для тестирования API»](https://gitea.mentee-power.ru/mentee-power/demo-gateway#получение-токена-для-тестирования-api)
в README demo-gateway.

**Посмотреть и обновить из браузера** — Vault UI (вход по `X-Vault-Token`, токен
выдаёт ментор):
```
https://vault.data.mentee-power.ru/ui/vault/secrets/secret/kv/mcrm%2Fdemo/details
```
Правка значения здесь подхватывается сервисом при следующем рестарте или по
`POST /actuator/refresh`.

Внутри кластера сервис ходит в Vault по приватному адресу — дефолт в
`application.yaml` (`http://10.16.0.4:8200`); Vault-токен приходит из K8s Secret
`vault-token` как `SPRING_CLOUD_VAULT_TOKEN` — это единственный внешний секрет,
всё остальное сервис достаёт уже из Vault.

### Keycloak — аутентификация (JWT)

Все бизнес-ручки требуют JWT-токен, выданный Keycloak.
Spring Security проверяет подпись через `issuer-uri` — запрашивает публичные ключи Keycloak
автоматически (JWKS endpoint).

Настройка в Consul: `demo.keycloak.issuer-uri=https://auth.mentee-power.ru/realms/demo`

В тестах JWT мокируется через `SecurityMockMvcRequestPostProcessors.jwt()` — настоящий
Keycloak не нужен.

### OpenTelemetry — трейсинг

Трейсы (Micrometer Tracing → OTLP) отправляются **напрямую в Jaeger** — отдельного
OTel-коллектора на стенде нет, Jaeger v2 принимает OTLP по HTTP на порту 4318. Адрес
инжектит helm-chart переменной окружения:
```
MANAGEMENT_OTLP_TRACING_ENDPOINT=http://jaeger.observability.svc.cluster.local:4318/v1/traces
```

Если переменная не задана (локальный запуск) — трейсинг не отправляется (безопасный дефолт).

### Kafka — события (демо)

Работа с Kafka управляется флагом `crm.kafka.enabled`. demo-service — эталон работы с
Kafka, поэтому в `application.yaml` флаг задан явно `true`: **на стенде Kafka включена**,
интеграция рабочая, не заглушка. Профили `test` и `local` переопределяют флаг на `false`
(`application-test.yaml` / `application-local.yaml`) — там брокера нет, Kafka-бины не создаются.

- **Исходящие** события идут через Transactional Outbox (раздел «Доставка событий»
  выше). На стенде `OutboxRelay` **реально отправляет** недоставленные строки `outbox`
  в топик `demo.dev.person-events` через `KafkaOutboxDispatcher`. При локальной
  разработке без брокера активен `LoggingOutboxDispatcher` — событие в Kafka не уходит,
  только логируется (режим разработки).
- **Входящие** — `PersonEventKafkaListener` (`adapter/input/messaging`): демо-консьюмер
  `@KafkaListener` читает события из того же топика. `traceId` продолжается из заголовков
  сообщения, поэтому цепочка producer → consumer видна одним трейсом в Jaeger.
- `KafkaConfig` (`config/`) создаёт топик при старте; схема имён топиков стенда —
  `<team>.<env>.<событие>`.

**Сквозной трейсинг.** Запись события и его доставка идут в разных потоках. Чтобы трейс
не обрывался на этой асинхронной границе, `traceparent` исходного трейса сохраняется в
строку outbox (колонка `trace_parent`), а `OutboxRelay` восстанавливает по нему трейс
перед отправкой. Результат — один трейс в Jaeger от POST-запроса до Kafka-консьюмера,
проходящий сквозь асинхронный outbox.

Подробно про Kafka на DevStand — [onboarding/08-kafka.md](https://gitea.mentee-power.ru/mentee-power/onboarding/src/branch/master/08-kafka.md).

#### Проверка end-to-end

1. **Создай персону** — `POST /api/v1/persons` через gateway, с JWT-токеном Keycloak
   (см. [«Доступ через gateway»](#доступ-через-gateway)). Запрос записывает персону и
   строку события `PersonCreated` в `outbox` в одной транзакции.
2. **Дождись relay.** В пределах poll-interval (`crm.outbox.poll-interval`, мс)
   `OutboxRelay` выберет недоставленную строку и `KafkaOutboxDispatcher` отправит событие
   в топик `demo.dev.person-events`.
3. **Проверь приём.** `PersonEventKafkaListener` залогирует полученное сообщение
   (`Получено событие person: key=… value=…`).
4. **Посмотри трейс в Jaeger** — `https://jaeger.k8s.mentee-power.ru`. Должен быть **один**
   трейс, проходящий через всю цепочку: POST → `PersonService` → запись в outbox → цикл
   relay → Kafka-продьюсер → консьюмер.
5. **Посмотри логи этого трейса** в Grafana / Loki — `https://grafana.k8s.mentee-power.ru`.
   В каждой строке лога есть поле `traceID=…`; derived field в Loki по нему ведёт прямо
   в соответствующий трейс Jaeger.

Прогоны CI demo-service — [вкладка Actions](https://gitea.mentee-power.ru/mentee-power/demo-service/actions).

---

## Локальный запуск

### Предварительно

Запусти PostgreSQL локально (или через docker):
```bash
docker run -d --name demo-pg \
  -e POSTGRES_DB=demo_db \
  -e POSTGRES_USER=demo \
  -e POSTGRES_PASSWORD=demo_secret \
  -p 5432:5432 postgres:16-alpine
```

Consul и Vault локально не нужны — профиль `local` их отключает.

### Запуск

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

Сервис стартует на `http://localhost:8080`.

### Проверить здоровье (Actuator, без JWT)

```bash
curl http://localhost:8080/actuator/health
```

### Форматирование и анализ кода

```bash
./gradlew spotlessApply   # автоформатирование (Google Java Style)
./gradlew spotlessCheck   # проверка форматирования
./gradlew spotbugsMain    # SpotBugs (статический анализ байткода)
./gradlew pmdMain         # PMD (статический анализ исходников)
```

---

## Тесты

```bash
./gradlew test   # unit + интеграционные (Testcontainers поднимает PostgreSQL сам)
```

### Unit-тесты (`*Test`)

Тестируют бизнес-логику в изоляции. Без Spring context, без БД. Зависимости мокируются
через Mockito.

Пример: `PersonServiceTest` проверяет `PersonService` с мок-реализациями выходных
портов. Сценарии: создание, дубль email, получение по id, отсутствие персоны.

### Интеграционные тесты (`*IT`)

Поднимают полный Spring context + PostgreSQL через Testcontainers. Consul и Vault
отключены через профиль `test`.

JWT мокируется через `SecurityMockMvcRequestPostProcessors.jwt()`.

Пример: `PersonRestControllerIT` тестирует REST API end-to-end:
POST 201, POST дубль 409, GET 200, GET несуществующий 404, запись события в `outbox`.

---

## CI/CD

CI реализован в `.gitea/workflows/ci.yaml` — тонкий вызов composite actions из
`mentee-power/ci`. Все стадии на JDK 21:

| Стадия            | Когда                  | Что делает                          |
|-------------------|------------------------|-------------------------------------|
| spotless          | не ветка `test`        | Форматирование Google Java Style    |
| compile           | не ветка `test`        | Компиляция без тестов               |
| test              | не ветка `test`        | Unit + интеграционные тесты         |
| quality           | не ветка `test`        | SpotBugs + PMD                      |
| image             | `develop` / `workflow_dispatch` | Jib push образа в Gitea Registry |
| deploy            | `develop` / `test`     | Обновление тега в `helm-values`     |
| promote-to-master | ветка `test`           | Сдвиг `master` на релизный коммит   |

Прогоны CI — **[вкладка Actions репозитория](https://gitea.mentee-power.ru/mentee-power/demo-service/actions)**.

### Версионирование — SemVer (ADR-017)

`MAJOR.MINOR.PATCH` хранится в файле **`VERSION`** в корне репозитория; команда бампит
его вручную под релизы. CI строит тег образа от него:

| Ветка / событие                  | Тег образа                          | Пример                     |
|-----------------------------------|-------------------------------------|----------------------------|
| фича-ветка / `workflow_dispatch`  | `<VERSION>-<JIRA>.SNAPSHOT.<run>`    | `1.0.0-MCRM-5.SNAPSHOT.7`  |
| `develop`                         | `<VERSION>-rc.<run>` (кандидат)      | `1.0.0-rc.23`              |
| `test`                            | `<VERSION>` — релиз, `crane`-перетег rc-образа без пересборки | `1.0.0` |

Первый релиз — `1.0.0`; после релиза в `master` `VERSION` бампится на следующую
(`1.1.0` / `1.0.1`). Мутабельный `latest` не используется — ArgoCD реагирует
только на смену строки тега.

**GitOps:** стадия `deploy` обновляет `.services["demo-service"].tag` в репо
`mentee-power/helm-values`. ArgoCD видит изменение и раскатывает новый образ автоматически.

---

## Как создать свой сервис на основе эталона

1. В Gitea нажми **«Use this template»** — создастся новый репозиторий с той же структурой.

2. Переименуй пакет: `ru.mentee.power.crm.demo` → `ru.mentee.power.crm.<твой-сервис>`
   (Find & Replace в IDE).

3. Замени доменную модель `Person` на свою сущность.

4. Создай свой Liquibase changeset в `db/changelog/`.

5. В CI (`ci.yaml`) ничего менять не нужно — он параметризован через `github.repository`.

6. Добавь своему сервису конфигурацию в Consul KV. Namespace = название твоей
   команды (`<team>`), не `mcrm` — у каждой команды свой:
   ```
   config/<team>/dev/<имя-сервиса>/application.yml
   ```

7. Добавь секреты в Vault:
   ```
   secret/<team>/dev/<контекст>
   ```
