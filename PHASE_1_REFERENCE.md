# SaleSync Phase 1 to Phase 4 Reference

This document is the shared reference for everything completed in Phase 1 through Phase 4.
Use it as the starting point before moving into later phases.

## Phase 1 Goal

Build a clean, working foundation with:

- separate `frontend` and `backend` repositories
- a Spring Boot backend skeleton
- a MySQL + Flyway database setup
- a React + TypeScript frontend skeleton
- one end-to-end health check flow between frontend and backend

## Phase 2 Goal

Add authentication and user-management foundations with:

- JWT-based stateless authentication
- refresh token rotation
- role-aware access control
- protected frontend routes
- user-management APIs for admins and branch managers

## Phase 3 Goal

Add inventory management foundations with:

- category and supplier management
- product catalog management
- per-branch stock tracking
- stock adjustment audit trail
- inter-branch transfer workflow
- purchase receiving workflow
- first inventory workspace in the frontend

## Phase 4 Goal

Add POS and billing foundations with:

- customer management
- sale transaction processing
- stock deduction during sale
- void workflow for managers
- return workflow
- first POS workspace in the frontend

## Workspace Layout

```text
SaleSync/
  backend/     -> Spring Boot multi-module repo
  frontend/    -> React/TypeScript repo
  PHASE_1_REFERENCE.md
  README.md
```

## Backend Summary

Backend repo path:

- `C:\Users\DanujanSivasundarali\Personal\SaleSync\backend`

Backend structure created:

```text
backend/
  common/
  auth-service/
  inventory-service/
  pos-service/
  reporting-service/
  api-gateway/
  docker-compose.yml
  pom.xml
```

### Implemented in backend

- Multi-module Maven parent project
- Shared `common` module
- Placeholder modules for:
  - auth
  - inventory
  - pos
  - reporting
- `api-gateway` Spring Boot application as the current runnable entry point
- `GET /health` endpoint returning:
  - status
  - service
  - timestamp
- Spring Security starter configuration with public access for `/health`
- CORS configuration for the frontend origin
- PostgreSQL datasource configuration
- MySQL datasource configuration
- Flyway migration support
- Initial Phase 1 migration for:
  - `branches`
  - `users`
- Phase 2 auth migration for:
  - `roles`
  - `user_roles`
  - `refresh_tokens`
- Phase 3 inventory migration for:
  - `categories`
  - `suppliers`
  - `products`
  - `product_stock`
  - `stock_movements`
  - `stock_transfers`
  - `stock_transfer_items`
  - `purchase_orders`
  - `purchase_order_items`
- Phase 4 POS migration for:
  - `customers`
  - `transactions`
  - `transaction_items`
- JWT access token generation and validation
- refresh token creation, rotation, and revocation
- Spring Security stateless configuration
- method-level authorization
- auth endpoints:
  - `POST /auth/login`
  - `POST /auth/refresh`
  - `POST /auth/logout`
  - `GET /auth/me`
- admin user endpoints:
  - `GET /admin/users`
  - `POST /admin/users`
  - `PUT /admin/users/{id}`
  - `DELETE /admin/users/{id}`
- branch listing endpoint:
  - `GET /branches`
- inventory endpoints:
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
- POS endpoints:
  - `GET /pos/customers`
  - `POST /pos/customers`
  - `GET /pos/transactions`
  - `POST /pos/transactions`
  - `GET /pos/transactions/{id}`
  - `PUT /pos/transactions/{id}/void`
  - `POST /pos/returns`
- branch-aware user scoping for branch managers
- default seeded super admin account
- hourly low-stock summary scheduler
- Local MySQL container setup with Docker Compose

### Important backend files

- [backend/pom.xml](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/pom.xml)
- [backend/api-gateway/src/main/java/com/salesync/apigateway/ApiGatewayApplication.java](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/api-gateway/src/main/java/com/salesync/apigateway/ApiGatewayApplication.java)
- [backend/api-gateway/src/main/java/com/salesync/apigateway/web/HealthController.java](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/api-gateway/src/main/java/com/salesync/apigateway/web/HealthController.java)
- [backend/api-gateway/src/main/java/com/salesync/apigateway/config/SecurityConfig.java](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/api-gateway/src/main/java/com/salesync/apigateway/config/SecurityConfig.java)
- [backend/api-gateway/src/main/java/com/salesync/apigateway/config/CorsConfig.java](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/api-gateway/src/main/java/com/salesync/apigateway/config/CorsConfig.java)
- [backend/api-gateway/src/main/resources/application.yml](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/api-gateway/src/main/resources/application.yml)
- [backend/api-gateway/src/main/resources/db/migration/V1__create_users_and_branches.sql](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/api-gateway/src/main/resources/db/migration/V1__create_users_and_branches.sql)
- [backend/api-gateway/src/main/resources/db/migration/V2__create_roles_and_refresh_tokens.sql](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/api-gateway/src/main/resources/db/migration/V2__create_roles_and_refresh_tokens.sql)
- [backend/api-gateway/src/main/resources/db/migration/V3__create_inventory_tables.sql](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/api-gateway/src/main/resources/db/migration/V3__create_inventory_tables.sql)
- [backend/api-gateway/src/main/resources/db/migration/V4__create_pos_tables.sql](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/api-gateway/src/main/resources/db/migration/V4__create_pos_tables.sql)
- [backend/docker-compose.yml](C:/Users/DanujanSivasundarali/Personal/SaleSync/backend/docker-compose.yml)

## Frontend Summary

Frontend repo path:

- `C:\Users\DanujanSivasundarali\Personal\SaleSync\frontend`

Frontend structure created:

```text
frontend/
  src/
    api/
    components/
    hooks/
    pages/
    store/
    styles/
    types/
  package.json
  vite.config.ts
  tailwind.config.js
```

### Implemented in frontend

- Vite-based React + TypeScript app
- React Router setup
- Axios API client
- Zustand auth store scaffold
- TanStack Query setup
- Tailwind CSS setup
- Base app shell layout
- login page
- protected route wrapper
- public-only route wrapper for login
- persisted auth store using localStorage
- Axios bearer token attachment
- Axios refresh-token retry flow on `401`
- authenticated home page that still checks the backend `/health` endpoint
- inventory workspace page with:
  - products
  - stock overview
  - suppliers
  - transfers
  - purchase receipts
- POS workspace page with:
  - product search
  - cart editing
  - customer linking
  - payment method selection
  - transaction completion
  - recent transactions
- frontend API layer for inventory and branches
- frontend API layer for POS
- Typed frontend health response model
- Typed auth response and user model
- Typed inventory models

### Important frontend files

- [frontend/package.json](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/package.json)
- [frontend/src/main.tsx](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/main.tsx)
- [frontend/src/router.tsx](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/router.tsx)
- [frontend/src/api/client.ts](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/api/client.ts)
- [frontend/src/api/health.ts](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/api/health.ts)
- [frontend/src/pages/HomePage.tsx](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/pages/HomePage.tsx)
- [frontend/src/pages/InventoryPage.tsx](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/pages/InventoryPage.tsx)
- [frontend/src/pages/LoginPage.tsx](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/pages/LoginPage.tsx)
- [frontend/src/pages/PosPage.tsx](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/pages/PosPage.tsx)
- [frontend/src/components/AppShell.tsx](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/components/AppShell.tsx)
- [frontend/src/components/ProtectedRoute.tsx](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/components/ProtectedRoute.tsx)
- [frontend/src/store/auth-store.ts](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/store/auth-store.ts)
- [frontend/src/api/auth.ts](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/api/auth.ts)
- [frontend/src/api/inventory.ts](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/api/inventory.ts)
- [frontend/src/api/pos.ts](C:/Users/DanujanSivasundarali/Personal/SaleSync/frontend/src/api/pos.ts)

## Database State After Phase 4

Tables created by Flyway:

- `branches`
- `users`
- `roles`
- `user_roles`
- `refresh_tokens`
- `categories`
- `suppliers`
- `products`
- `product_stock`
- `stock_movements`
- `stock_transfers`
- `stock_transfer_items`
- `purchase_orders`
- `purchase_order_items`
- `customers`
- `transactions`
- `transaction_items`

Seeded auth data:

- branch: `HQ`
- user: `admin`
- password: `Admin@123`
- role: `SUPER_ADMIN`

Database assumptions used in Phase 1:

- database name: `salesync`
- username: `root`
- password: `root`
- port: `3306`

These values are configurable through environment variables in the backend app.

## How To Run Current State

### 1. Start MySQL

From the backend repo:

```bash
docker compose up -d
```

### 2. Start backend

From the backend repo:

```bash
mvn -pl api-gateway spring-boot:run -Dspring-boot.run.profiles=dev
```

Backend URL:

- `http://localhost:8080/health`

### 3. Start frontend

From the frontend repo:

```bash
npm install
npm run dev
```

Frontend URL:

- `http://localhost:5173`

## Verification Completed

The following checks were completed during Phase 1:

- backend Maven packaging completed successfully
- frontend dependency install completed successfully
- frontend production build completed successfully

Additional checks completed during Phase 2:

- backend Maven packaging completed successfully after auth changes
- frontend production build completed successfully after auth changes

Additional checks completed during Phase 3:

- backend Maven packaging completed successfully after inventory changes
- frontend production build completed successfully after inventory changes

Additional checks completed during Phase 4:

- backend Maven packaging completed successfully after POS changes
- frontend production build completed successfully after POS changes

Note:

- full backend startup still depends on a running MySQL instance because Flyway and JPA validate against the database on startup

## What Was Intentionally Not Built Yet

Phase 1 to Phase 4 cover the foundation, auth, inventory, and first POS flow.
The following are not implemented yet:

- reporting
- Redis
- Dockerized full application deployment

## Recommended Next Step

Move into Phase 5 and build:

- reporting queries
- dashboard charts
- stock and sales analytics
- export functionality
