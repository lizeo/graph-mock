# Graph Mock Server (WireMock-based)

## Cel
Implementacja lokalnego mock serwera HTTP (API podobne do Microsoft Graph) z: 
- GET/POST/DELETE endpointami dla kalendarza
- scenariuszami dt. `normal`, `pusty`, `OOF`
- in-memory / deterministic mode
- trigger błędów przez `X-Request-Id` (ERROR_429, ERROR_403, ...)

## Uruchomienie

1. Zbuduj:
   `mvn clean package`

2. Start (CI deterministyczny):
   `java -jar target/graph-mock-1.0-SNAPSHOT.jar --mode=ci --port=8080`

3. Start (DEV z mutacjami):
   `java -jar target/graph-mock-1.0-SNAPSHOT.jar --mode=dev --port=8080`

## Dostępne endpointy

- GET `/users/{id}/calendar/events`  (obsługa `$filter=start/dateTime ge "..." and end/dateTime gt "..."`)
- GET `/users/{id}/calendar`
- POST `/users/{id}/events`
- POST `/users/{id}/calendar/getSchedule`
- DELETE `/users/{id}/events/{eventId}`

## Error injection
Nagłówek `X-Request-Id` lub query param `requestId`:
- `ERROR_429` -> 429
- `ERROR_403` -> 403
- `ERROR_404` -> 404
- `ERROR_409` -> 409
- `ERROR_412` -> 412
- `ERROR_500` -> 500
- `ERROR_503` -> 503
- `ERROR_504` -> 504

## Mock users (predefiniowani)
- user1 (normalne eventy)
- user2 (puste eventy)
- user3 (OOF weekendowy)

## Przykłady
- `curl "http://localhost:8080/users/user1/calendar/events"`
- `curl -X POST "http://localhost:8080/users/user1/events" -H "Content-Type: application/json" -d '{"subject":"Test","start":{"dateTime":"2026-03-25T09:00:00+01:00","timeZone":"Europe/Warsaw"},"end":{"dateTime":"2026-03-25T10:00:00+01:00","timeZone":"Europe/Warsaw"}}'`
- `curl -X DELETE "http://localhost:8080/users/user1/events/{eventId}"`

## Uwagi
- API zwraca obiekty w stylu MS Graph (pola `value`, `error`, `@odata.context`, `workingHours`).
- tryb `ci` jest relatywnie deterministyczny, `dev` pozwala na POST/DELETE mutacje w pamięci.
