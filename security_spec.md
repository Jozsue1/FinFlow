# Security Specification (Phase 0 — Payload-First Security TDD)

## 1. Data Invariants
1. **Strict Tenant Isolation**: Every document under `/users/{userId}/{collection}/{docId}` must belong exclusively to `request.auth.uid == userId` and carry `data.userId == request.auth.uid`.
2. **Valid Document IDs**: All document IDs (`transactionId`, `categoryId`, `posId`, `productId`, `planId`, `contributionId`, `accountId`, `transferId`) must match `^[a-zA-Z0-9_\-]+$` and be 1..128 characters.
3. **Timestamps**: All `createdAt` and `updatedAt` fields must be server timestamps (`is timestamp && <= request.time`), with `createdAt` immutable on updates (`incoming().createdAt == existing().createdAt`).
4. **Measurement Units (Bilingual Support)**: `InvestmentProduct.unit` must accept both Spanish and English measurement units (`kg`, `litros`, `paquetes`, `unidades`, `liters`, `packages`, `units`, `unidad`, `litro`, `paquete`, `gramos`, `piezas`, `cajas`, `bolsas`) so localized UI writes never fail with `PERMISSION_DENIED`.
5. **Flexible Expense Status Transitions**: `LedgerTransaction.paymentStatus` can transition between `'PENDING'` and `'PAID'` in either direction by the authenticated owner, including via partial status-only updates.
6. **Payment Plan Lifecycle (`ACTIVE`, `COMPLETED`, `PAID`)**: `PaymentPlan.status` supports `'ACTIVE'`, `'COMPLETED'` (all contributions recorded), and `'PAID'` (marked as paid and moved to Completed Payments).
7. **Interconnected Financial Accounts & Transfers**:
   - `FinancialAccount` documents under `/users/{userId}/accounts/{accountId}` enforce valid `accountType` (`CASH`, `WALLET`, `PETTY_CASH`, `BANK`, `DIGITAL`, `CUSTOM`) and bounded `initialBalance`.
   - `AccountTransfer` documents under `/users/{userId}/account_transfers/{transferId}` require `amount > 0` and `fromAccountId != toAccountId` so self-transfers cannot corrupt or duplicate balances.

## 2. The "Dirty Dozen" Adversarial Payloads
1. **Unauthenticated Read/List**: Unauthenticated client attempts to list `/users/alice_123/transactions` -> REJECTED.
2. **Cross-Tenant Read**: `bob_456` attempts `get` on `/users/alice_123/transactions/tx_1` -> REJECTED.
3. **Identity Spoofing on Create**: `alice_123` writes a transaction in `/users/alice_123/transactions/tx_1` with `userId: "bob_456"` -> REJECTED.
4. **Shadow/Ghost Field Injection**: `alice_123` writes `{ ..., isVerified: true }` on `/users/alice_123/transactions/tx_shadow` -> REJECTED via `keys().hasOnly()`.
5. **Unfiltered Collection List**: `alice_123` queries `/users/alice_123/transactions` without `.where("userId", "==", "alice_123")` when a mismatched doc exists -> REJECTED.
6. **Negative Selling Price on POS**: `alice_123` creates a `PointOfSale` with `sellingPrice: -5` -> REJECTED.
7. **Invalid Measurement Unit**: `alice_123` creates an `InvestmentProduct` with `unit: "barrels_invalid"` -> REJECTED.
8. **Future Timestamp Spoofing**: `alice_123` writes `createdAt` set to `now + 1 day` -> REJECTED (`createdAt <= request.time`).
9. **Immutable Field Mutation**: `alice_123` attempts to mutate `createdAt` or `userId` during an `update` -> REJECTED.
10. **Self-Transfer Attack**: `alice_123` creates an `AccountTransfer` with `fromAccountId: "acc_bbva"` and `toAccountId: "acc_bbva"` -> REJECTED (`fromAccountId != toAccountId`).
11. **Zero/Negative Transfer Amount**: `alice_123` creates an `AccountTransfer` with `amount: 0` or `amount: -100` -> REJECTED (`amount > 0`).
12. **Invalid PaymentPlan Status**: `alice_123` updates a `PaymentPlan` with `status: "CANCELLED_HACK"` -> REJECTED.
