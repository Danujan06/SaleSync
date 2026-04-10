# SaleSync Backend

Phase 2 foundation for the SaleSync backend.

## Modules

- `common` shared DTOs and utilities
- `auth-service` placeholder module for future auth logic
- `inventory-service` placeholder module for future inventory logic
- `pos-service` placeholder module for future POS logic
- `reporting-service` placeholder module for future reporting logic
- `api-gateway` Spring Boot entry point with health and auth endpoints

## Run MySQL

```bash
docker compose up -d
```

## Run the API

```bash
mvn -pl api-gateway spring-boot:run -Dspring-boot.run.profiles=dev
```

The health endpoint will be available at `http://localhost:8080/health`.

The app uses MySQL on `localhost:3306` by default.

## Default seeded login

Flyway seeds a default super admin account:

- username: `admin`
- password: `Admin@123`
