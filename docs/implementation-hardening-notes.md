# Implementation Hardening Notes

This document records the changes made after the audit of concurrency, branch isolation, audit consistency, and auth/session risks.

## What Changed

### 1. Overselling protection

Problem:

- two concurrent sales could read the same stock quantity and both succeed

Changes made:

- stock mutations now lock `product_stock` rows with a pessimistic write lock
- stock row creation now retries safely when two requests race to create the same branch stock row
- a database check constraint was added so `product_stock.quantity` cannot go below zero

Impact:

- concurrent sales against the same item are serialized at the stock-row level
- inventory cannot silently drift into negative values

### 2. Stronger stock movement audit trail

Problem:

- `stock_movements.reference_id` alone was too ambiguous for reliable audit and reporting

Changes made:

- added `reference_type` to `stock_movements`
- added `quantity_before` and `quantity_after` to `stock_movements`
- movement writes now use explicit reference semantics:
  - `PRODUCT_BOOTSTRAP`
  - `PURCHASE_ORDER_ITEM`
  - `STOCK_TRANSFER_ITEM`
  - `TRANSACTION_ITEM`
  - `MANUAL_ADJUSTMENT`

Impact:

- each movement now shows what object it points to and the exact inventory transition it caused

### 3. Return safety and inventory consistency

Problem:

- returns restored stock, but repeated returns on the same sale line could exceed the originally sold quantity
- voiding a transaction after partial returns could double-restock inventory

Changes made:

- added `returned_quantity` to `transaction_items`
- returns now validate against the remaining returnable quantity
- voiding a transaction only restores the outstanding, not-yet-returned quantity
- sale, return, and void movements now reference the exact `transaction_item`

Impact:

- return flows can no longer over-credit stock
- inventory stays consistent across sale, partial return, and void scenarios

### 4. Refresh token tightening

Problem:

- refresh token rotation existed, but multiple active refresh tokens could remain valid for one user

Changes made:

- login now revokes all active refresh tokens for the user before issuing a new one
- refresh now revokes all active refresh tokens for the user before issuing the rotated token

Impact:

- the system now enforces a simpler single-active-refresh-token model per user

### 5. JWT secret hardening and profile safety

Problem:

- the app had a default JWT secret in config
- `prod` inherited dev-like defaults too easily

Changes made:

- removed the default JWT secret fallback
- startup now fails if `APP_JWT_SECRET` is missing or shorter than 32 characters
- set default Spring profile to `dev`
- moved local DB defaults into the `dev` profile
- made `prod` require explicit environment configuration for DB and CORS

Impact:

- production startup is less likely to happen with insecure defaults
- missing secret configuration fails fast instead of weakening auth silently

## Risk Review Outcome

Addressed now:

- overselling under concurrency
- stock movement ambiguity
- returns causing inventory drift
- default JWT secret
- prod profile inheriting weak defaults
- refresh-token sprawl

Reviewed and kept under current business rules:

- branch isolation across inventory and POS query flows is enforced in the audited inventory and transaction services via `InventoryAccessService` or branch ownership checks

Still not fully addressed:

- customers are still global records rather than branch-scoped records
- receipt/PDF generation is still outside the currently implemented backend paths
- Redis/report caching is still not implemented

## Files Touched

- `backend/api-gateway/src/main/resources/application.yml`
- `backend/api-gateway/src/main/resources/db/migration/V5__harden_stock_and_audit.sql`
- `backend/auth-service/src/main/java/com/salesync/auth/repository/RefreshTokenRepository.java`
- `backend/auth-service/src/main/java/com/salesync/auth/security/JwtService.java`
- `backend/auth-service/src/main/java/com/salesync/auth/service/AuthService.java`
- `backend/auth-service/src/main/java/com/salesync/auth/service/RefreshTokenService.java`
- `backend/common/src/main/java/com/salesync/common/dto/TransactionItemResponse.java`
- `backend/inventory-service/src/main/java/com/salesync/inventory/domain/MovementReferenceType.java`
- `backend/inventory-service/src/main/java/com/salesync/inventory/domain/StockMovement.java`
- `backend/inventory-service/src/main/java/com/salesync/inventory/repository/ProductStockRepository.java`
- `backend/inventory-service/src/main/java/com/salesync/inventory/service/ProductService.java`
- `backend/inventory-service/src/main/java/com/salesync/inventory/service/PurchaseOrderService.java`
- `backend/inventory-service/src/main/java/com/salesync/inventory/service/StockMutationService.java`
- `backend/inventory-service/src/main/java/com/salesync/inventory/service/StockService.java`
- `backend/inventory-service/src/main/java/com/salesync/inventory/service/TransferService.java`
- `backend/pos-service/src/main/java/com/salesync/pos/domain/TransactionItem.java`
- `backend/pos-service/src/main/java/com/salesync/pos/service/PosMapper.java`
- `backend/pos-service/src/main/java/com/salesync/pos/service/PosService.java`
