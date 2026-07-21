---
title: "feat: Relative assignments, comparison conditions and affected-row counts"
type: feat
date: 2026-07-21
---

# feat: Relative assignments, comparison conditions and affected-row counts

## Summary

Three additions to the structured API that together make a compare-and-swap possible in SQL: assignments relative to the stored value (`points = points + ?`), comparison operators in conditions (`points >= ?`), and the affected-row count that `executeUpdate` already returns but currently discards. Legacy `de.syranda` string syntax stays untouched.

---

## Problem Frame

A caller cannot express "subtract this amount, but only if the balance covers it, and tell me whether it applied". The structured API renders every assignment and every condition as `column=?`, so both the relative subtraction and the `>=` guard are unavailable; and `InsertQuery.sync()` returns `void`, so even a guarded update could not report whether it matched a row.

The consequence shows up in consumers. The Spacewar alliance-diplomacy feature needed an atomic alliance-point transfer between two treasuries and settled for a JVM-level lock plus a fresh read inside it — correct only while a gameserver stays a single process, and documented as such in the code. The same gap forced the treaty status machine onto locks instead of a database guard. Other read-modify-write paths in that codebase (treasury deposits, module purchases) still carry an unguarded lost-update race for the same reason.

The limitation is self-imposed: this is our fork, and the SQL is built in one place.

---

## Requirements

**Assignments and conditions**

- R1. An assignment can reference the column's stored value, producing `column = column + ?` with the operand bound as a parameter.
- R2. A condition can use a comparison operator, at minimum `>=`, `<=`, `>`, `<` and `!=`, with the operand bound as a parameter.
- R3. Column identifiers keep going through `MySQLTableSyntax.quoteIdentifier`; no caller-supplied text ever reaches the SQL string unquoted.
- R4. Existing `Map<String, Object>` call sites keep compiling and keep producing byte-identical SQL. A plain value still renders `column=?`.

**Affected rows**

- R5. After a synchronous execution, the caller can read how many rows the statement changed.
- R6. The count is distinguishable from "not executed", "failed" and "queued for later retry" — a caller must never read a queued write as "matched zero rows".

**Compatibility**

- R7. The legacy `de.syranda` string syntax (`key:value;key:value`) is unchanged, including its reserved `>` for JSON sub-keys.

---

## Key Technical Decisions

- **Extend by value type, not by new method signatures.** `updateValues(Map<String, Object> what, Map<String, Object> where)` and its siblings keep their signatures; the renderer inspects each value and falls back to `column=?` for anything it does not recognise. That satisfies R4 for free and keeps one code path per statement kind.
- **Operands stay bound parameters.** The new types carry an operator (or an arithmetic sign) plus a value. The operator comes from a closed enum, never from caller text, so the only strings that reach the SQL are the quoted identifier and a fixed symbol. This is what keeps R3 true without a validation layer.
- **The legacy string parser is not extended.** `getEscapedKeyValueList` already reserves `>` in the key for JSON sub-key access, so a comparison syntax would collide with an existing feature. Callers that need the new behaviour move to the structured API; that path is already the documented direction in `MIGRATION.md`.
- **The affected-row count is optional, not an int.** `sync()` can end in four states: executed, not executed, failed, or failed-and-queued for a later retry. Returning `0` for the last three would read as "no row matched" and silently invert a guard's meaning. An absent value forces the caller to handle it.
- **`sync()` keeps returning void.** Changing its return type would break every existing call site for a value most of them ignore. The count is read from the query object afterwards, next to the existing `isSuccess()` and `isExecuted()`.
- **Async execution reports no count.** `async()` hands the work to a thread pool and returns immediately; there is no point at which the caller could read a meaningful value. It stays absent there.

---

## Implementation Units

### U1. Capture the affected-row count

**Goal:** Make the number of changed rows readable after a synchronous execution.
**Requirements:** R5, R6.
**Files:** `src/main/java/com/xsoftwareforge/xforgesql/table/InsertQuery.java`; test `src/test/java/com/xsoftwareforge/xforgesql/table/InsertQueryTest.java`.
**Approach:** `syncOperation` currently calls `ps.executeUpdate()` and drops the returned int. Store it in a field and expose it alongside `isSuccess()` / `isExecuted()`, as an `OptionalInt` (or a nullable `Integer`, matching whichever the codebase already prefers — `isSuccess()` returns a boxed `Boolean`, so nullable is the closer neighbour). Set it only on a completed execution; leave it absent when the query never ran, when it threw, and when `enqueuePendingWrite` parked it for a later retry. With `executeWithRetry`, the value is the one from the attempt that succeeded.
**Test scenarios:**
- A statement that changed rows reports that number; one that matched nothing reports zero, and the two are distinguishable from absent.
- An unexecuted query reports absent, not zero.
- A failed and a queued execution both report absent.
- `async()` leaves the value absent.
**Verification:** The four states are distinguishable from the public API without inspecting internals.

### U2. Relative assignments

**Goal:** Express `SET column = column + ?` through the structured API.
**Requirements:** R1, R3, R4.
**Files:** new value type under `src/main/java/com/xsoftwareforge/xforgesql/table/` (e.g. `Assignment.java` plus a small factory); `src/main/java/com/xsoftwareforge/xforgesql/table/MySQLTable.java` (`assignmentList`, `valuesArray`); test `src/test/java/com/xsoftwareforge/xforgesql/table/MySQLTableStructuredApiTest.java`.
**Approach:** A value type holding a sign and an operand. `assignmentList` renders a recognised value as `quoted = quoted <sign> ?` and everything else as `quoted=?`; `valuesArray` unwraps the operand so the parameter order still matches the rendered fragment. Note that `insertUpdateValues` passes its value array twice (`concat(base, base)`) — both halves must stay consistent if a relative assignment is used there, so either support it there too or reject it explicitly rather than silently mis-binding.
**Test scenarios:**
- A relative assignment renders `SET \`col\` = \`col\` + ?` with the operand bound once.
- Negative operands subtract, rendered either as `+ ?` with a negative parameter or `- ?` — assert whichever the implementation commits to, and that the arithmetic result is the same.
- Mixing a relative and a plain assignment in one map renders both correctly, with parameters in the rendered order.
- Covers R4: a map of plain values produces exactly the SQL it produces today.
- The identifier is backtick-quoted; a column name containing a backtick does not break out of the quoting.
- `insertUpdateValues` with a relative assignment either renders correctly for both halves or fails loudly.
**Verification:** Generated SQL and parameter arrays are asserted as strings; no database needed.

### U3. Comparison conditions

**Goal:** Express `WHERE column >= ?` through the structured API.
**Requirements:** R2, R3, R4.
**Dependencies:** U2 (shares the render-by-value-type mechanism; keep the two types separate but symmetric).
**Files:** new value type (e.g. `Condition.java` plus factories for `atLeast`, `atMost`, `greaterThan`, `lessThan`, `notEqual`); `MySQLTable.java` (`assignmentList` where it builds WHERE fragments, plus `getWhere` and `deleteWhere`); test `MySQLTableStructuredApiTest.java`.
**Approach:** Same shape as U2: recognised values render `quoted <op> ?`, everything else `quoted=?`. The operator comes from an enum. Note `assignmentList` is currently shared between SET and WHERE; either split it into two renderers or make it operator-aware, but do not let an `Assignment` be accepted where a `Condition` belongs.
**Test scenarios:**
- Each operator renders its symbol with the operand bound.
- Conditions AND-join in map order with correct parameter order.
- Plain values in the same map still render `=?` (R4).
- The same condition types work in `getWhere` and `deleteWhere`, not only in `updateValues`.
- An `Assignment` passed as a condition (or vice versa) is rejected rather than rendering nonsense.
**Verification:** String-level assertions on generated SQL and parameters.

### U4. Document the guarded-update pattern

**Goal:** Make the compare-and-swap the three pieces enable discoverable, so callers stop reaching for process-level locks.
**Requirements:** R1, R2, R5.
**Dependencies:** U1, U2, U3.
**Files:** `README.md`; `MIGRATION.md` (legacy callers need to know this is structured-API only).
**Approach:** One worked example: debit a balance only when it covers the amount, then read the affected-row count to decide whether it applied — the transfer case that motivated this plan. State plainly that a zero count means the guard rejected the write, and that an absent count means the outcome is unknown and must not be read as rejection.
**Test expectation:** none — documentation. The example's SQL is already covered by the U2 and U3 tests.

---

## Scope Boundaries

- The legacy `de.syranda` string syntax gains nothing (R7). Its `>` is taken.
- No `IN`, `LIKE`, `BETWEEN`, `OR` grouping or nested conditions. This plan covers exactly what a guarded write needs; a general condition tree is a separate design.
- No transaction API changes. `runTransaction` and `transSync` already exist and are orthogonal.
- No migration of existing consumers inside this repo — none use these paths yet.

### Deferred to Follow-Up Work

- Adopting the guarded update in the Spacewar plugins: the alliance treasury transfer and the diplomacy treaty status guard both currently rely on a JVM lock and could drop it. That work lives in the plugins repo and depends on a released version of this library.
- The unguarded treasury deposit and module-purchase races in the plugins repo, which this makes fixable without a lock.

---

## Risks

- **A zero count read as rejection when the write was merely queued.** The failure mode is silent and expensive: a caller concludes the guard rejected a debit and reports insufficient funds, while the write later applies from the retry queue. R6 and the absent-value design exist for this; the U1 tests are the ones that must not be softened.
- **Parameter order drift.** Rendering and value collection are two separate passes over the same map (`assignmentList` and `valuesArray`). Any value type that contributes a parameter must be unwrapped in both, or the bindings shift silently. The mixed-map test cases in U2 and U3 are the guard.
- **`insertUpdateValues` binds its values twice.** A relative assignment there is a real trap; decide deliberately whether to support or reject it.

---

## Sources

- `src/main/java/com/xsoftwareforge/xforgesql/table/MySQLTable.java` — `updateValues`, `getWhere`, `deleteWhere`, and the `assignmentList` / `columnList` / `placeholders` / `valuesArray` helpers that render every structured statement.
- `src/main/java/com/xsoftwareforge/xforgesql/table/InsertQuery.java` — `sync` / `transSync` / `async`, `executeWithRetry`, `enqueuePendingWrite`, and the `ps.executeUpdate()` call whose return value is currently discarded.
- `src/main/java/com/xsoftwareforge/xforgesql/syntax/MySQLTableSyntax.java` — `quoteIdentifier`, and the legacy `getEscapedKeyValueList` that renders `col=?` and reserves `>` for JSON sub-keys.
- Existing string-level tests (`MySQLTableStructuredApiTest`, `MySQLTableSyntaxQuotingTest`, `InsertQueryTest`) establish that generated SQL is asserted without a database — which is why this work is cheap to verify.
