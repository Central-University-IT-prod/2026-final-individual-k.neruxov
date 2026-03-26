# Карта репозитория

## Точки входа

| Что               | Где                                                       |
|-------------------|-----------------------------------------------------------|
| Запуск приложения | `src/main/kotlin/xyz/neruxov/abtest/AbTestApplication.kt` |
| API-спецификация  | `src/main/resources/openapi/openapi.yml`                  |
| Миграции БД       | `src/main/resources/db/changelog/changes/`                |
| Конфигурация      | `src/main/resources/application.yml`                      |

## Структура кода

Всё лежит в `src/main/kotlin/xyz/neruxov/abtest/`.

| Пакет             | Что внутри                                                          |
|-------------------|---------------------------------------------------------------------|
| `web/controller/` | Контроллеры — реализуют сгенерированные из OpenAPI интерфейсы       |
| `web/security/`   | JWT авторизация, аннотации ролей (`@Authorized`, `@IsAdmin` и т.д.) |
| `web/exception/`  | Обработка ошибок, кастомные исключения                              |
| `service/`        | Вся бизнес-логика                                                   |
| `data/*/`         | Всё, связанное с моделями и базой данных                            |
| `config/`         | Настройки Spring'а                                                  |
| `scheduler/`      | Фоновые задачи (проверка гардрейлов, очистка старых данных)         |
| `notification/`   | Реализации каналов уведомлений                                      |
| `util/`           | Вспомогательные функции и расширения                                |

## Критичный поток: decide → event → report / guardrail

| Шаг                      | Контроллер           | Сервис                                                                                   |
|--------------------------|----------------------|------------------------------------------------------------------------------------------|
| Decide (выдача варианта) | `DecisionController` | `DecisionService`                                                                        |
| Event (приём событий)    | `EventController`    | `EventService`                                                                           |
| Report (отчёт)           | `ReportController`   | `ReportService`, `MetricComputationService`                                              |
| Guardrail (защита)       |                      | `GuardrailCheckScheduler` -> `GuardrailCheckService` -> `GuardrailActionExecutorService` |
