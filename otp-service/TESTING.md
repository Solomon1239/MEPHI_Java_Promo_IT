# Тестирование

Юнит-тесты плюс ручной сквозной сценарий. Всё ключевое проверяется офлайн через
канал `FILE`; почта, SMS и Telegram — опционально.

## Юнит-тесты

```bash
mvn test
```

Покрывают хеширование паролей (BCrypt) и выпуск/разбор JWT.

## Подготовка

PostgreSQL запущен, база создана, доступ прописан в `application.properties`.
`jwt.secret` — не короче 32 символов, иначе приложение не стартует.

```bash
createdb otp_service
mvn clean package
java -jar target/otp-protection-service.jar
```

## Сквозной сценарий (канал FILE)

```bash
# регистрируем админа
curl -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"login":"admin","password":"admin123","role":"ADMIN"}'

# логинимся, забираем токен
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"login":"admin","password":"admin123"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')

# настраиваем коды
curl -X PUT localhost:8080/api/admin/config -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"codeLength":6,"ttlSeconds":300}'

# генерируем код
curl -X POST localhost:8080/api/otp/generate -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"operationId":"op-1","channel":"FILE"}'

# код лежит в файле
cat otp-codes.txt

# проверяем (подставить значение из файла)
curl -X POST localhost:8080/api/otp/validate -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"operationId":"op-1","code":"КОД_ИЗ_ФАЙЛА"}'
```

Заодно стоит убедиться, что граничные случаи отрабатывают: второй `ADMIN` не
создаётся (`409`), запрос к `/api/admin/*` без нужной роли — `403`, без токена —
`401`, повторная или просроченная проверка кода — `400`.

## Внешние каналы

- **Email** — поднять Mailpit (`docker run -d -p 1025:1025 -p 8025:8025 axllent/mailpit`
  или `brew install mailpit`), в `email.properties` указать `host=localhost`,
  `port=1025`, `auth=false`, `starttls=false`. Сгенерировать код с `"channel":"EMAIL"`
  и `"destination":"<email>"` — письмо появится на `http://localhost:8025`.
- **SMS** — запустить SMPPSim, `system_id`/`password` из его `smppsim.props`
  прописать в `sms.properties`, канал `"SMS"`, `destination` — номер.
- **Telegram** — создать бота у `@BotFather`, токен в `telegram.properties`,
  написать боту и взять `chat_id` из `getUpdates`. Канал `"TELEGRAM"`,
  `destination` — это `chat_id`.
