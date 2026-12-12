# SaleSync – Automated Testing & Known Defects

## How to run

### Backend (Spring Boot, end-to-end API tests)

The tests boot the **whole application** (all modules, real JWT filter chain, real Flyway
migrations) and drive it over HTTP with MockMvc against a **dedicated MySQL schema**,
`salesync_test`. The schema is wiped and re-migrated at the start of every run; a guard refuses
to clean any schema whose name does not end in `_test`, so your `salesync` data is never touched.

Requirements: MySQL 8 running locally (the same one `dev db` / the MySQL80 service provides).

```powershell
# from backend/ — loads DB_USERNAME / DB_PASSWORD from ../.env.local first if you use it
mvn -pl api-gateway -am test               # default suite: must be green
mvn -pl api-gateway -am test -Pknown-bugs  # only the @KnownBug tests: fail until the bug is fixed
```

Connection overrides (all optional): `SALESYNC_TEST_DB_HOST`, `SALESYNC_TEST_DB_PORT`,
`SALESYNC_TEST_DB_NAME` (must end in `_test`), `SALESYNC_TEST_DB_USERNAME`,
`SALESYNC_TEST_DB_PASSWORD` (falls back to `DB_USERNAME` / `DB_PASSWORD`, then `root`/`root`).

> H2 was tried first and rejected: the migrations use MySQL-only syntax (multi-clause
> `ALTER TABLE`, inline `INDEX`), and maintaining H2 copies would let tests pass on a schema
> production never runs.

### Frontend (Vitest)

```powershell
cd frontend
npm test
```

### CI/CD (GitHub Actions)

| Workflow | Trigger | What it does |
|---|---|---|
| `.github/workflows/ci.yml` | every PR; pushes to `main`/`development` | **backend**: MySQL 8.4 service + `mvn -pl api-gateway -am verify` (all API tests, uploads surefire reports on failure) · **frontend**: `npm ci`, `npm test`, `npm run build` |
| `.github/workflows/cd.yml` | CI passed on `main`; tags `v*`; manual | Builds `salesync-api.jar` + `salesync-frontend.tar.gz` from the tested commit and uploads them as artifacts; a `v*` tag also publishes a GitHub Release with both attached |

To cut a release: `git tag v1.0.0 && git push origin v1.0.0`.
Set the repository variable `VITE_API_BASE_URL` to the production API URL before relying on the frontend bundle.
Deploying to a server is not wired yet; add a job after `package` once the hosting target is chosen.

### Layout

| Location | What it covers |
|---|---|
| `backend/api-gateway/src/test/.../support/IntegrationTestBase.java` | Boots the app, login helpers, fixture builders (branches, users per role, categories, products, sales) |
| `.../auth/AuthSecurityApiTest.java` | Login, refresh rotation, logout, role & branch isolation, privilege escalation |
| `.../ErrorHandlingApiTest.java` | Client errors must be 4xx, never 500 |
| `.../inventory/InventoryApiTest.java` | Product bootstrap stock, SKU uniqueness, adjustments, purchase orders, transfer lifecycle & atomicity |
| `.../inventory/ProductImportApiTest.java` | Excel template, preview validation, commit, branch scope, tampered payloads |
| `.../pos/PosApiTest.java` | Sales, overselling, split cart lines, void, partial/full returns, branch isolation |
| `.../reporting/ReportingApiTest.java` | KPIs, voided exclusion, report access control, financial figures |
| `.../security/JwtServiceTest.java` | Plain unit test for token issue / tamper / expiry |
| `frontend/src/__tests__/*.test.ts` | Auth store persistence, axios bearer + refresh-on-401 interceptor |

### `@KnownBug`

A test tagged `@KnownBug("BUG-xx")` asserts the **correct** behaviour and currently fails.
These tests are excluded from the default run so the build stays green. When you fix a bug,
delete its annotation, and the test keeps it from coming back.

Status: **all defects below are fixed**. Backend **71/71 pass** (including two concurrency
tests), frontend **9/9 pass**, `tsc` clean. No test is tagged `@KnownBug` right now; the tag stays
available for the next bug you find: write the failing test first, tag it, fix it, then untag it.

---

## Defects found and fixed

Every row has a regression test that failed before the fix and passes now.

| ID | Sev | Defect | Fix |
|---|---|---|---|
| BUG-01 | Critical | POS stored client-supplied prices/totals (a 500.00 item was sold for 0.01) | Server prices every line from the catalogue, computes subtotal, discount, tax (branch `tax_rate`) and total; rejects a changed price or a total off by more than 0.01 |
| BUG-15 | Critical | `GET /pos/transactions` and `/{id}` returned 500 once a sale existed (lazy `items` outside a session) | Read-only Spring transactions on both read paths |
| BUG-18 | Critical | **Any sale, void, return, adjustment or transfer reset the product's reorder level to 0** (`ensureStock(..., 0)` overwrote it), so low-stock alerts silently stopped | `ensureStock(product, branch)` never touches the level; `ensureStockWithReorderLevel` is used only for explicit edits; product update keeps the level when it's omitted |
| BUG-02 | High | Financial revenue was multiplied by lines per sale (240 → 480) | Revenue/average come from one row per sale; cost from a separate subquery |
| BUG-04 | High | Deactivated users kept access via refresh and live access tokens | Refresh rejects inactive users; JWT filter checks `isEnabled()`; deactivation revokes refresh tokens |
| BUG-05 | High | Missing/expired token gave 403, so the frontend never refreshed and sessions died after 15 min | JSON 401 entry point; 403 only for authenticated-but-forbidden |
| BUG-17 | High | Feature flags (discounts, credit, customer selection, transfers, purchase orders) were enforced only in the UI | Enforced in `PosService`, `TransferService`, `PurchaseOrderService` |
| BUG-03 | Medium | Receiving a purchase order reset the reorder level (same root cause as BUG-18) | Covered by the BUG-18 fix |
| BUG-10 | Medium | Excel import rejected `#,##0.00` numbers and turned 13-digit barcodes into `4.79123E+12` | Numeric cells read by raw value, not display format |
| BUG-13 | Medium | Returns didn't reduce revenue | All revenue KPIs use net-of-returns totals (returned value apportioned over the sale's tax/discount); top products and units sold are net too |
| BUG-06 | Medium | Login by a deactivated user returned 500 | `AccountStatusException` → 401 with a readable message |
| BUG-07 | Medium | Malformed JSON, unknown route, wrong method, bad path id, oversized upload → 500 | Mapped to 400/404/405/400/413; unique-key races → 409 |
| BUG-08 | Medium | Missing `quantity` → NPE 500; unknown payment method leaked class names | `@NotNull` on all quantity fields; clean payment-method message |
| BUG-09 | Medium | Return with no items → 500; returns allowed on voided sales (status flipped to RETURNED) | `@NotEmpty` items; voided sales can't be returned |
| BUG-11 | Medium | Double-click approve/void could move or restock stock twice | `SELECT ... FOR UPDATE` on the transfer/sale row; concurrency tests prove one 200 + one 400 |
| BUG-16 | Medium | `npm run build` failed on a type error in `FeatureFlagsPage.tsx` | Fixed the type |
| BUG-19 | Medium | POS page swallowed failed sales/voids silently | Error message from the API shown under the button |
| BUG-12 | Low | Per-unit discount could exceed unit price | Rejected server-side |
| BUG-14 | Low | Repeated transfer lines bypassed the stock check | Quantities aggregated per product at create and approve |
| — | Low | Tax rate had no bound (15 meant 1500%) | `taxRate` must be 0–1; settings field explains "0.15 = 15%" |

> **Behaviour change to know about:** if a product's price changes while a cashier has it in the
> cart, the sale is now refused with "price has changed, refresh". Before, it went through at the old price.

## Recommended improvements (not bugs today, but risky)

**Security**
- `spring.profiles.default: dev` plus a hard-coded fallback JWT secret: if prod forgets to set a profile, it runs with a public secret. Make `prod` explicit and fail fast with no secret.
- No rate limiting or lockout on `/auth/login`. Every failure also logs a full stack trace at ERROR level.
- Refresh tokens are stored in plain text in the DB; store a hash. Tokens sit in `localStorage` (readable by any XSS); consider an httpOnly refresh cookie.
- Login revokes **all** of a user's refresh tokens, so signing in on a second till logs out the first.

**Correctness & data**
- The frontend still computes the displayed cart total with JS floats; the server is authoritative now, but a shared decimal helper would avoid rare 0.01 mismatches.
- Branch `defaultPaymentMethod` is free text and isn't validated against `PaymentMethod`.
- Gross profit uses the **current** `cost_price`, not the cost at the time of sale.
- Standardise on Spring's `@Transactional` (several services use `jakarta.transaction.Transactional`, which has no `readOnly`).
- Existing data: if any branch already stored a tax rate above 1 (e.g. `15`), fix it in Branch Settings; the API now rejects saving such values.

**Scalability**
- Transactions, products, users and stock-level lists are unpaginated and loaded fully into memory (`findAll`, then filter/sort in Java).
- `StockService.logLowStockSummary` loads every stock row hourly and prints with `System.out`.
- Import has no row cap; the default 1 MB multipart limit now returns a clean 413 but may be too small for large catalogues.

**Engineering**
- Turn on branch protection for `main` requiring the two CI checks (`Backend tests`, `Frontend tests + build`).
- `README.md` is stale (it says the repo contains only build output and lists reporting as missing).
