# CloudCart — Product Search & Inventory Management Service

A Spring Boot REST API that owns product data and stock levels for a
larger e-commerce system, so every other service (a storefront, an order
service, etc.) reads and writes inventory through one consistent API
instead of duplicating that logic.

## What it does

- CRUD + search over products (`name`, `category` filters, pagination).
- Stock-safe inventory adjustments: `PATCH /api/products/{id}/inventory`
  applies a signed delta (negative to reserve stock, positive to release/
  restock it) and can never push quantity below zero, even under
  concurrent requests.
- An availability check endpoint other services can call before trying to
  reserve stock.

## Handling concurrent updates safely

Two requests could try to buy the last unit of the same product at the
same instant. `Product.version` is a JPA `@Version` column (optimistic
locking): every update includes a check against the version it last read,
and the database rejects (via `OptimisticLockingFailureException`) any
update whose version is stale — i.e. someone else updated that row first.

`ProductService.adjustInventory()` catches that conflict and retries (up
to 3 times) against the freshly-read row, so a temporary race doesn't
surface as an error to the caller — it only fails permanently if there's
truly not enough stock (`InsufficientStockException`, HTTP 409).

See `ProductServiceTest.adjustInventory_survivesConcurrentDecrements` for
a test that fires 20 concurrent "buy 1 unit" requests at a product with
only 10 in stock and asserts exactly 10 succeed, 10 are rejected, and the
final stock is exactly 0 — never negative, never miscounted.

## Running it locally

Requires Docker, or a local MySQL 8 instance.

```bash
# from the repo root (starts MySQL + this service)
docker compose up cloudcart-db cloudcart

# or, running just the app against your own MySQL:
export DB_URL=jdbc:mysql://localhost:3306/cloudcart
export DB_USERNAME=cloudcart
export DB_PASSWORD=cloudcart
./mvnw spring-boot:run
```

The service listens on `:8081` by default (`SERVER_PORT` to override).

## Running the tests

```bash
./mvnw test
```

Tests run against an in-memory H2 database (`application-test.yml`), so
no Docker/MySQL is needed to run them.

## API quick reference

| Method | Path                          | Purpose                              |
|--------|-------------------------------|---------------------------------------|
| POST   | `/api/products`               | Create a product                      |
| GET    | `/api/products/{id}`          | Get one product                       |
| GET    | `/api/products?name=&category=` | Search/list products (paginated)    |
| PUT    | `/api/products/{id}`          | Update a product                      |
| GET    | `/api/products/{id}/availability?quantity=` | Check if N units are in stock |
| PATCH  | `/api/products/{id}/inventory` | Adjust stock by a signed delta       |

## AWS mode (optional)

By default everything above runs with zero AWS dependency. To point this
at real infrastructure:

- **RDS**: set `DB_URL` to your RDS endpoint's JDBC URL and provide
  `DB_USERNAME`/`DB_PASSWORD` (or better, wire up IAM auth / Secrets
  Manager — left as an exercise, this project keeps it to env vars).
- **CloudWatch**: the `software.amazon.awssdk:cloudwatchlogs` dependency
  is already on the classpath. The simplest path is to run the container
  under ECS/EC2 with the CloudWatch Logs agent (or the `awslogs` Docker
  logging driver) pointed at stdout — no code changes needed since this
  app already logs to the console. A custom Logback appender is the
  alternative if you want the app to push logs directly.
