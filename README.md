# XForgeSQL

A lightweight Java ORM / query library for MySQL.

XForgeSQL is the continued development of **SpiderMySQL**, originally created by
Boris (Syranda) and unmaintained since 2018. It provides a fluent table API,
HikariCP-based connection pooling, a table/column/key builder, object
mapping/serialization, events and triggers.

> **Forked from** [SpiderMySQL](https://gitlab.com/Syranda/SpiderMySQL) ·
> Licensed under **GPLv3** (see [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE)).

## Package layout

| Package | Status |
|---|---|
| `com.xsoftwareforge.xforgesql.*` | **canonical** – use for all new code |
| `de.syranda.spidermysql.*` | **deprecated** compatibility bridge, will be removed |

Both packages expose identical class names; only the prefix differs. See
[`MIGRATION.md`](MIGRATION.md) for how to move existing code over.

## Quick start

```java
import com.xsoftwareforge.xforgesql.ConnectionManager;
import com.xsoftwareforge.xforgesql.builder.ColumnType;
import com.xsoftwareforge.xforgesql.helper.PrimaryKey;
import com.xsoftwareforge.xforgesql.table.MySQLField;
import com.xsoftwareforge.xforgesql.table.MySQLTable;
import com.xsoftwareforge.xforgesql.table.RecordResult;

ConnectionManager.addConnection("localhost", 3306, "mydb", "user", "pass");

MySQLTable people = new MySQLTable("people");
people.builder()
      .addField(new MySQLField("forename", ColumnType.STRING))
      .addField(new MySQLField("surname",  ColumnType.STRING))
      .addKey(new PrimaryKey("forename", "surname"))
      .build();

people.insertUpdate("forename:Ada;surname:Lovelace").sync();

RecordResult result = people.get("surname:Lovelace").sync();
```

A fuller example lives in
`src/main/java/com/xsoftwareforge/xforgesql/samples/Sample1.java`.

## Guarded updates (compare-and-swap)

The structured API (`insertValues`, `updateValues`, `getWhere`, `deleteWhere` —
the `Map<String, Object>` overloads) can express an assignment relative to the
stored value and a comparison condition. Together with the affected-row count
that is the database-level equivalent of a compare-and-swap, so a debit does not
need a JVM lock:

```java
import static java.util.Map.of;
import com.xsoftwareforge.xforgesql.table.Assignment;
import com.xsoftwareforge.xforgesql.table.Condition;

MySQLTable wallets = new MySQLTable("wallets");

InsertQuery debit = wallets.updateValues(
        of("balance", Assignment.decrement(amount)),   // SET `balance` = `balance` - ?
        of("id", walletId, "balance", Condition.atLeast(amount))); // WHERE `id`=? AND `balance` >= ?
debit.sync();

Integer changed = debit.getAffectedRows();
if (changed == null) {
    // Unknown: never ran, failed, was queued for a later retry, or was dispatched
    // via async(). Do NOT read this as a rejection — the write may still apply.
} else if (changed == 0) {
    // The guard rejected it: the balance did not cover the amount.
} else {
    // Applied.
}
```

Operators: `Assignment.increment` / `decrement`; `Condition.atLeast`, `atMost`,
`greaterThan`, `lessThan`, `notEqual`. Column names are always backtick-quoted
and every operand is a bound parameter. An `Assignment` in a `where` map (or a
`Condition` in a `what` map) throws — as does either in `insertValues` /
`insertUpdateValues`, whose values are bound as literals.

## Maven coordinates

Currently still published as the legacy artifact for backward compatibility:

```xml
<dependency>
    <groupId>de.syranda</groupId>
    <artifactId>spidermysql</artifactId>
    <version>1.13.0</version>
</dependency>
```

The coordinates will change to `com.xsoftwareforge:xforgesql` in a future
release (see the roadmap in [`MIGRATION.md`](MIGRATION.md)).

## License

GNU General Public License v3.0. As a fork of a GPLv3 work, XForgeSQL stays
GPLv3. Copyleft obligations apply only when distributing binaries; in-house /
server-side use does not require source disclosure.
