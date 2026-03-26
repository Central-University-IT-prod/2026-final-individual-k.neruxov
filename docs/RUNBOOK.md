# LOTTY A/B Platform — Runbook запуска и проверки

## 1. Предусловия

- Docker и Docker Compose
- Свободный порт **80**

### Переменные окружения

Создайте файл `.env` в корне проекта:

```env
POSTGRES_DB=abtest
POSTGRES_JDBC_URL=REDACTED
POSTGRES_PASSWORD=abtest
POSTGRES_USER=abtest
POSTGRES_USERNAME=abtest
SERVER_PORT=80
```

> `POSTGRES_JDBC_URL` использует хост `postgres` — имя сервиса внутри Docker. При проверке вне Docker используйте `localhost`.

### Администратор по умолчанию

При первом запуске автоматически создаётся аккаунт администратора:

| Параметр | Значение                |
|----------|-------------------------|
| Email    | `user@example.com` |
| Пароль   | `lotty_rules123`        |
| Роль     | `ADMIN`                 |

---

## 2. Запуск

```bash
docker compose up -d --build
```

Эта команда собирает образ, поднимает PostgreSQL, запускает приложение, применяет миграции Liquibase и создаёт аккаунт администратора.

### Проверка готовности

```bash
curl http://localhost:80/ready    # ожидаемый ответ: 200, при условии что миграции были выполнены успешно
curl http://localhost:80/health   # ожидаемый ответ: 200
```

### Остановка

```bash
docker compose down       # сохраняя данные
docker compose down -v    # с удалением данных
```

---

## 3. Наблюдаемость (B9)

### Метрики Prometheus

```bash
curl -s http://localhost:80/actuator/prometheus
```

Включает: счётчики HTTP-запросов и ошибок, продуктовые метрики (решения, события), JVM-метрики.

### Структурированные логи

Формат (стабильные поля):

```
2026-02-22T23:26:45.024+03:00 level=INFO logger=x.n.a.s.RetentionCleanupScheduler thread=scheduling-1 msg=retention_cleanup_completed events_cutoff="2025-01-18T20:26:45.018996Z" event_ingest_batch_stats_cutoff="2025-01-18T20:26:45.018996Z" notifications_cutoff="2025-11-24T20:26:45.018996Z" deleted_events="0" deleted_event_ingest_batch_stats="0" deleted_notifications="0" duration_ms="5"
```

```bash
docker compose logs -f app
```

---

## 4. Инженерная дисциплина (B10)

```bash
./gradlew lint      # spotlessCheck — проверка форматирования (ktlint)
./gradlew format    # spotlessApply — автоисправление форматирования
```

---

## 5. Тестирование (B8)

```bash
./gradlew test      # запуск тестов + отчёт о покрытии
```

Отчёт JaCoCo: `jacoco/index.html`

---

## 6. API-документация

Интерактивная документация доступна после запуска:

| Интерфейс    | URL                                            |
|--------------|------------------------------------------------|
| Swagger UI   | http://localhost:80/docs/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:80/docs/v3                    |
