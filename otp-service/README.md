# OTP Protection Service

Сервис защиты операций одноразовыми кодами. Пользователь запрашивает код под
конкретную операцию, сервис его генерирует, отправляет по выбранному каналу
(Email / SMS / Telegram / файл) и затем проверяет введённое значение.

Написан на Java 17 без веб-фреймворков: HTTP — на `com.sun.net.httpserver`,
доступ к данным — чистый JDBC (PostgreSQL), сборка — Maven.

## Стек

- HTTP: `com.sun.net.httpserver` (JDK)
- БД: PostgreSQL 17, JDBC + HikariCP
- Авторизация: JWT (jjwt), пароли через BCrypt
- Каналы: Jakarta Mail (SMTP), jsmpp (SMS/SMPP), Telegram Bot API
- Логи: SLF4J + Logback, тесты: JUnit 5

Зависимости тянет Maven, отдельно ставить ничего не нужно.

## Структура

Три слоя: `api` (HTTP-обработчики и JWT-фильтр) → `service` (бизнес-логика) →
`dao` (JDBC). Рядом `model`, `security` (JWT, BCrypt), `config` и каналы рассылки
в `service/notification`.

Поток запроса: `HTTP → JwtAuthFilter → Handler → Service → DAO → PostgreSQL`.

## Запуск

Нужны JDK 17, Maven, PostgreSQL 17.

```sql
CREATE DATABASE otp_service;
```

Таблицы создавать не надо — приложение само применит `schema.sql` при старте.
Доступ к БД задаётся в `src/main/resources/application.properties`
(`db.url`, `db.username`, `db.password`); любой ключ можно переопределить
переменной окружения (`db.url` → `DB_URL`, `jwt.secret` → `JWT_SECRET`).

```bash
mvn clean package
java -jar target/otp-protection-service.jar
```

Сервер поднимется на `:8080`, проверка живости — `GET /health`.

## API

Всё в JSON. Защищённые эндпоинты требуют заголовок `Authorization: Bearer <token>`.

Аутентификация:

- `POST /api/auth/register` — `{login, password, role?}`, по умолчанию роль `USER`.
  Второго `ADMIN` создать нельзя → `409`.
- `POST /api/auth/login` — `{login, password}`, в ответ JWT.

Администратор (только роль `ADMIN`):

- `GET /api/admin/config` — текущие настройки кодов
- `PUT /api/admin/config` — `{codeLength, ttlSeconds}`
- `GET /api/admin/users` - список пользователей (без админов)
- `DELETE /api/admin/users/{id}` — удалить пользователя вместе с его кодами

Коды (любой авторизованный пользователь):

- `POST /api/otp/generate` — `{operationId?, channel?, destination?}`, генерирует
  код и отправляет по каналу
- `POST /api/otp/validate` — `{operationId, code}`, проверяет код

Само значение кода в ответе не возвращается — его получают по каналу. Для `FILE`
код пишется в `otp-codes.txt`. Канал по умолчанию — `FILE` (работает без внешних
сервисов); EMAIL / SMS / TELEGRAM настраиваются в своих `*.properties`.

## Тестирование

```bash
mvn test
```

Юнит-тесты покрывают BCrypt и выпуск/разбор JWT. Полный сквозной сценарий через
curl (канал `FILE`, без внешних сервисов) описан в [TESTING.md](TESTING.md).
