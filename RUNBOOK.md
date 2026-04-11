# SaleSync Runbook

This file is the quick operational guide for running the current SaleSync application locally.

## Current Stack

- Backend: Spring Boot multi-module Maven project
- Frontend: React + TypeScript + Vite
- Database: MySQL
- Auth: JWT access token + refresh token

## Project Structure

```text
SaleSync/
  backend/
  frontend/
  PHASE_1_REFERENCE.md
  RUNBOOK.md
```

## Prerequisites

Make sure these are installed on your machine:

- Java 21
- Maven 3.8+
- Node.js 22+
- npm 10+
- Docker Desktop

## Default Local Ports

- MySQL: `3306`
- Backend API: `8080`
- Frontend: `5173`

## Default Local Database Settings

- Database name: `salesync`
- Username: `root`
- Password: `root`

These can be overridden with environment variables if needed.

## Default Seeded Login

Flyway seeds one super admin user:

- Username: `admin`
- Password: `Admin@123`

## How To Run

### Fast local shortcuts

From the repository root:

```powershell
dev db
dev backend
dev frontend
dev all
```

What they do:

- `dev db` starts the MySQL Docker container
- `dev backend` starts the Spring Boot backend in dev mode
- `dev frontend` starts the Vite frontend
- `dev all` opens backend and frontend in separate PowerShell windows

Optional local overrides:

- create `.env.local` in the repo root if you want to override DB host, password, port, or JWT secret
- you can start with the values in `.env.example`

### 1. Start the database

Open a terminal in:

- `C:\Users\DanujanSivasundarali\Personal\SaleSync\backend`

Run:

```bash
docker compose up -d
```

This starts MySQL and creates the `salesync` database.

### 2. Start the backend

Open a terminal in:

- `C:\Users\DanujanSivasundarali\Personal\SaleSync\backend`

Run:

```bash
mvn -pl api-gateway spring-boot:run -Dspring-boot.run.profiles=dev
```

Backend health URL:

- [http://localhost:8080/health](http://localhost:8080/health)

### 3. Start the frontend

Open a terminal in:

- `C:\Users\DanujanSivasundarali\Personal\SaleSync\frontend`

Run:

```bash
npm install
npm run dev
```

Frontend URL:

- [http://localhost:5173](http://localhost:5173)

## Suggested Startup Order

Use this order every time:

1. Start Docker Desktop
2. Run MySQL with `docker compose up -d`
3. Start the backend
4. Start the frontend
5. Log in with the seeded admin account

## Main Available Features Right Now

### Backend

- `/health`
- Auth login, refresh, logout, current user
- Branch listing
- Admin user management
- Inventory categories
- Inventory suppliers
- Inventory products
- Barcode product lookup
- Stock overview and stock adjustment
- Stock transfers and approval
- Purchase order receiving

### Frontend

- Login page
- Authenticated dashboard
- Inventory workspace
- POS workspace
- Products view
- Stock view
- Suppliers view
- Transfers view
- Purchase receiving view
- Cart-based checkout flow

## Important Backend Endpoints

### Public

- `GET /health`
- `POST /auth/login`
- `POST /auth/refresh`

### Authenticated

- `GET /auth/me`
- `POST /auth/logout`
- `GET /branches`
- `GET /admin/users`
- `POST /admin/users`
- `PUT /admin/users/{id}`
- `DELETE /admin/users/{id}`
- `GET /inventory/categories`
- `POST /inventory/categories`
- `GET /inventory/products`
- `GET /inventory/products/barcode/{code}`
- `POST /inventory/products`
- `PUT /inventory/products/{id}`
- `DELETE /inventory/products/{id}`
- `GET /inventory/stock`
- `POST /inventory/stock/adjust`
- `GET /inventory/suppliers`
- `POST /inventory/suppliers`
- `GET /inventory/transfers`
- `POST /inventory/transfers`
- `PUT /inventory/transfers/{id}/approve`
- `GET /inventory/purchase-orders`
- `POST /inventory/purchase-orders`
- `GET /pos/customers`
- `POST /pos/customers`
- `GET /pos/transactions`
- `POST /pos/transactions`
- `GET /pos/transactions/{id}`
- `PUT /pos/transactions/{id}/void`
- `POST /pos/returns`

## Environment Variables

The backend currently supports these useful variables:

- `DB_HOST`
- `DB_PORT`
- `DB_NAME`
- `DB_USERNAME`
- `DB_PASSWORD`
- `SERVER_PORT`
- `APP_CORS_ALLOWED_ORIGINS`
- `APP_JWT_SECRET`
- `APP_JWT_ACCESS_TOKEN_EXPIRATION_MS`
- `APP_JWT_REFRESH_TOKEN_EXPIRATION_MS`

## Useful Local Commands

### Backend package check

```bash
mvn -pl api-gateway -am package -DskipTests
```

### Frontend production build

```bash
npm run build
```

### Stop database container

From `backend`:

```bash
docker compose down
```

### Reset database container and volume

Use this only if you want a clean local DB:

```bash
docker compose down -v
docker compose up -d
```

## Troubleshooting

### Backend fails to start

Check:

- MySQL is running
- port `3306` is not occupied by another service
- the configured DB username/password match the container values

### Flyway migration issues

If you changed SQL manually after a migration already ran, your local schema may be out of sync.
The simplest local reset is:

```bash
docker compose down -v
docker compose up -d
```

Then start the backend again.

### Frontend cannot log in

Check:

- backend is running on `http://localhost:8080`
- login credentials are correct
- browser console is not showing a CORS or network error

### Inventory requests fail with 401

Check:

- you are logged in
- the backend is running
- the token was not cleared from local storage after a refresh failure

If needed, log out and log in again.

## Notes For Future Development

- Current progress is implemented through Phase 3
- Current progress is implemented through Phase 4
- Database is MySQL, not PostgreSQL
- Inventory and a first POS flow are available, but reporting and deployment polish are still pending
- For architecture and phase history, see:

- [PHASE_1_REFERENCE.md](C:/Users/DanujanSivasundarali/Personal/SaleSync/PHASE_1_REFERENCE.md)
