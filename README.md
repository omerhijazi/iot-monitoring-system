# IoT Monitoring System

A platform for operating connected vending machines: register devices, monitor online/offline status, ingest telemetry, track sales and stock, and view reports on a live dashboard. Devices are simulated, so the whole system runs on a laptop.

**Live demo:** http://13.50.235.113 (read-only)

![Dashboard](docs/dashboard.png)

## Features

- Device registry with online/offline detection (heartbeat timeout, checked by a scheduled job)
- Telemetry ingestion (heartbeats, errors) stored as JSONB
- Sales transactions with server-side pricing, idempotent retries and atomic stock decrements
- Per-device inventory with low-stock alerts
- Reports: summary, sales per device, daily sales (time-zone aware), top products, uptime
- Live dashboard (Vue 3 + Vuetify): status, charts, per-device inventory, transactions and telemetry
- Device simulator: virtual machines that send heartbeats, sell products, report errors, lose connectivity and get refilled
- Telemetry retention job (batched deletes, tiered by event type)

## Architecture

```mermaid
flowchart LR
    SIM["Device simulator<br/>Java 21"] -->|"HTTP: heartbeats, sales"| API
    DASH["Dashboard<br/>Vue 3 + Vuetify + nginx"] -->|"GET /api"| API
    API["Spring Boot API"] --> DB[("PostgreSQL")]
```

## Tech stack

Java 21 · Spring Boot 4 · Spring Data JPA · Flyway · PostgreSQL 16 · Vue 3 · Vuetify · Chart.js · JUnit 5 · Mockito · Testcontainers · Docker Compose · nginx

## Quick start

Requires Docker.

```
git clone https://github.com/omerhijazi/iot-monitoring-system.git
cd iot-monitoring-system
cp .env.example .env
docker compose up --build
```

Open http://localhost:8081. The simulator registers 5 machines and starts generating data immediately.

Reset all data with `docker compose down -v`.

## API overview

| Endpoint | Purpose |
|---|---|
| `POST /api/devices`, `GET /api/devices`, `GET /api/devices/{id}` | Register and list devices |
| `POST/GET /api/devices/{id}/telemetry` | Send and read telemetry events |
| `POST/GET /api/devices/{id}/transactions` | Record and list sales |
| `PUT/GET /api/devices/{id}/inventory[/{productId}]` | Set and read stock |
| `GET /api/inventory/low-stock` | Items at or below their threshold |
| `POST/GET /api/products` | Manage the product catalog |
| `GET /api/reports/{summary, sales-by-device, daily-sales, top-products, uptime}` | Reports (`from`/`to` dates, default last 7 days) |

```
curl -s -X POST localhost:8080/api/devices -H "Content-Type: application/json" -d '{"serialNumber":"VM-1","name":"Lobby","location":"Riyadh"}'
curl -s localhost:8080/api/reports/summary
```

## Design decisions

- **Idempotent sales.** The device generates the transaction ID. The server inserts with `INSERT ... ON CONFLICT DO NOTHING`, so retries and concurrent duplicates are counted once. A concurrency test originally caught a race in a simpler read-then-insert version, which I fixed this way.
- **No overselling.** Stock is decremented with a single conditional `UPDATE ... WHERE quantity >= :qty`, so the database arbitrates concurrent purchases. A test fires 20 simultaneous buyers at 5 items and asserts exactly 5 succeed.
- **Status history for uptime.** A status column can't answer "how long was it online?", so every ONLINE/OFFLINE transition is recorded. Offline events are stamped with the last time the device was actually seen.
- **Time-zone aware reporting.** Days are bucketed in `Asia/Riyadh`, not UTC, and a test checks that 00:30 local time lands on the new day.
- **Server-side pricing.** Devices send product and quantity, never the price.
- **Read-only public entry point.** nginx only forwards GET requests to the API. The simulator uses the internal network.
- **Real PostgreSQL in tests** (Testcontainers) rather than H2, since the code relies on Flyway, JSONB and `FILTER`.

## Tests

```
cd backend && mvn test
```

62 tests: unit tests across every backend package (`common`, `device`, `inventory`, `product`, `report`, `telemetry`, `transaction`), plus integration tests against a throwaway PostgreSQL container covering the API, idempotency, concurrency, reports and retention. Docker must be running.

## Known limitations and next steps

- No authentication or multi-tenancy (writes are blocked at the public proxy instead).
- Devices report over HTTP. MQTT would be the realistic transport for real hardware.
- The dashboard polls every 5 seconds. Server-Sent Events or WebSockets would push updates.
- A heartbeat arriving at the exact moment the monitor marks a device offline can briefly desync status and history. Optimistic locking (`@Version`) would close it.
- At large scale, telemetry should use time-partitioned tables instead of row deletes.
- Real payment gateways are out of scope. Payment outcomes are simulated.

## Project structure

```
backend/     Spring Boot API (device, telemetry, product, inventory, transaction, report packages)
simulator/   Virtual machines that call the API
dashboard/   Vue 3 + Vuetify frontend, served by nginx
```