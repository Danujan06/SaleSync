# SaleSync

SaleSync is a branch-aware POS and inventory management system for retail shops, built around a Spring Boot backend and a React + TypeScript frontend. The target product includes authentication, inventory control, purchasing, transfers, POS billing, reporting, and multi-branch operations.

This README reflects two things:

- the full product direction based on the current roadmap
- the implementation that is verifiably present in this repository today

## Current Status

The project has already moved beyond a simple Phase 1 skeleton.

What is implemented now:

- JWT-based authentication with access token and refresh token flow
- seeded roles: `SUPER_ADMIN`, `BRANCH_MANAGER`, `CASHIER`, `INVENTORY_STAFF`, `VIEWER`
- branch records and branch lookup
- user administration APIs
- inventory foundations:
  - categories
  - suppliers
  - products
  - branch stock
  - stock adjustments
  - stock transfers with approval
  - purchase orders / receiving goods
- POS foundations:
  - customers
  - transactions
  - transaction items
  - void transaction action
- frontend application shell with:
  - login page
  - protected routes
  - overview dashboard
  - inventory workspace
  - POS workspace
- API health check integration from frontend to backend

## Target Product Scope

The long-term system is planned in 7 phases:

1. Project setup and end-to-end foundation
2. Authentication and user management
3. Inventory management
4. POS and billing
5. Reporting and analytics
6. Multi-branch features
7. Testing, hardening, and deployment

The intended final architecture includes:

- `backend/common`
- `backend/auth-service`
- `backend/inventory-service`
- `backend/pos-service`
- `backend/reporting-service`
- `backend/api-gateway`
- `frontend/`

## Verified Backend Implementation

The backend artifacts currently show the following modules:

- `backend/common`
- `backend/auth-service`
- `backend/inventory-service`
- `backend/pos-service`
- `backend/api-gateway`

### Auth and Access

Implemented backend capabilities include:

- `POST /auth/login`
- `POST /auth/refresh`
- `POST /auth/logout`
- admin user management under `/admin/users`
- branch endpoints under `/branches`
- JWT authentication filter and Spring Security configuration

Seed data currently includes:

- default branch: `HQ`
- default admin user: `admin`

### Inventory

Verified inventory endpoints and workflows include:

- `GET/POST /inventory/categories`
- `GET/POST /inventory/suppliers`
- `GET/POST /inventory/products`
- `GET /inventory/stock`
- `POST /inventory/stock/adjust`
- `GET/POST /inventory/transfers`
- `PUT /inventory/transfers/{id}/approve`
- `GET/POST /inventory/purchase-orders`

### POS

Verified POS endpoints and workflows include:

- `GET/POST /pos/customers`
- `GET /pos/transactions`
- `POST /pos/transactions`
- `PUT /pos/transactions/{id}/void`

### Health

- `GET /health`

## Verified Database Schema

Flyway migrations currently create the following core tables:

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

## Current Frontend Capabilities

The built frontend shows these implemented areas:

- login page with auth state persistence
- Axios clients for public and authenticated API calls
- automatic bearer token attachment
- automatic token refresh on `401`
- protected route handling
- overview screen with authenticated session summary and backend health status
- inventory workspace with tabs for:
  - products
  - stock
  - suppliers
  - transfers
  - purchases
- POS workspace with:
  - product search by name / SKU / barcode text input
  - cart management
  - customer selection / quick customer creation
  - payment method selection
  - transaction completion
  - recent transaction listing
  - transaction void action for authorized roles

## Current Tech Stack In Repo

Verified from the current implementation:

- Backend: Spring Boot
- Security: Spring Security + JWT
- Database migrations: Flyway
- Frontend: React + TypeScript + Vite
- Routing: React Router
- HTTP: Axios
- Client state: Zustand
- Server state: TanStack Query
- Styling: Tailwind CSS

Important note:

- The current backend runtime configuration in `backend/api-gateway/target/classes/application.yml` is using MySQL, not PostgreSQL.
- The roadmap still targets PostgreSQL for the long-term production architecture.

## Repository State

At the moment, this repository primarily contains generated/build output for the implemented application:

- backend modules currently expose compiled artifacts under `target/`
- frontend currently includes built assets under `dist/`
- frontend dependencies are present under `node_modules/`

That means the README is based on verifiable compiled classes, migration files, runtime config, and frontend build output currently available in the workspace.

## Recommended Next Steps

The next practical steps to align implementation with the roadmap are:

1. restore or commit the backend and frontend source trees if they exist elsewhere
2. add a root-level setup guide for local development and environment variables
3. decide whether the active database target is MySQL or PostgreSQL and align config, migrations, and docs
4. add `reporting-service` once reporting APIs are started
5. add test coverage for auth, stock mutation, and POS transaction flows

## Planned Feature Roadmap

Still planned or not yet verified in this repository:

- reporting and analytics dashboards
- Redis-backed report caching
- Excel export
- PDF receipt generation
- branch-level settings
- reporting service module
- Docker, Nginx, backup automation, and deployment packaging
- automated test suites and Testcontainers-based integration coverage

## Summary

SaleSync already has a solid application base for auth, inventory, stock control, purchasing, and POS workflows. The next big milestones are source recovery/cleanup, database direction alignment, reporting, and deployment readiness.
