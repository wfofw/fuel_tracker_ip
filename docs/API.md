# REST API

Базовый адрес локального сервера: `http://localhost:8000`. Swagger UI доступен по `/docs`.

## Проверка

`GET /health`

Ответ:

```json
{"status":"ok","service":"fuel-tracker-api"}
```

## Регистрация и вход

`POST /auth/register` и `POST /auth/login`

Тело:

```json
{"email":"driver@example.com","password":"password123"}
```

Ответ:

```json
{"access_token":"<JWT>","token_type":"bearer"}
```

Для защищённых методов передавайте заголовок `Authorization: Bearer <JWT>`.

## Поездки

`POST /trips`

```json
{
  "distance_km": 120,
  "consumption": 7.2,
  "fuel_price": 60,
  "passengers": 2,
  "total_cost": 518.4,
  "created_at": 1796800000000
}
```

- `GET /trips` — список поездок текущего пользователя.
- `DELETE /trips/{trip_id}` — удалить поездку текущего пользователя.

## Заправки

`POST /receipts`

```json
{
  "station": "АЗС",
  "liters": 35.5,
  "price_per_liter": 60,
  "odometer": 12500,
  "total_cost": 2130,
  "created_at": 1796800000000
}
```

- `GET /receipts` — список заправок текущего пользователя.
- `DELETE /receipts/{receipt_id}` — удалить заправку текущего пользователя.

Все числовые поля проверяются Pydantic-схемами. Поездки и заправки принадлежат конкретному пользователю; запрос не может прочитать чужие записи.
