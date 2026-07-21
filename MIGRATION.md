# Migration: SpiderMySQL (`de.syranda.spidermysql`) → XForgeSQL (`com.xsoftwareforge.xforgesql`)

XForgeSQL is the continued, renamed version of SpiderMySQL. Since **2.1.0** the
only package is `com.xsoftwareforge.xforgesql`; the deprecated
`de.syranda.spidermysql` bridge that 1.13.0 and 2.0.0 still carried is gone.

The class names were **identical** in both packages, so migrating consumer code
is an import swap. Two library-internal details do differ, which matters only
for tests that assert on generated SQL: the canonical package quotes
identifiers in generated DDL (`` ALTER TABLE `users` … ``) and uses a different
internal NULL sentinel.

## How to migrate a consumer

Replace the import prefix in every Java file:

```
de.syranda.spidermysql   →   com.xsoftwareforge.xforgesql
```

No other code changes are required – method signatures and behaviour are the
same. After swapping imports, all deprecation warnings for that file disappear.

### Bulk replace (PowerShell, run from the plugins workspace root)

```powershell
Get-ChildItem -Recurse -Filter *.java |
  Where-Object { $_.FullName -notmatch 'req-libs\\spidersql' } |
  ForEach-Object {
    (Get-Content $_.FullName -Raw) `
      -replace 'de\.syranda\.spidermysql', 'com.xsoftwareforge.xforgesql' |
      Set-Content $_.FullName -NoNewline
  }
```

(The `Where-Object` guard skips the library itself so its deprecated bridge
classes stay intact.)

## Structured-API-only features

Some newer capabilities exist **only** in the structured `Map<String, Object>`
API and are not reachable from the legacy `"key:value;key:value"` string syntax:

- **Relative assignments** (`SET \`col\` = \`col\` + ?`) via `Assignment`.
- **Comparison conditions** (`WHERE \`col\` >= ?`) via `Condition`.

The legacy string syntax cannot gain these: it reserves `>` inside a key for
JSON sub-key access, so a comparison syntax would collide with an existing
feature. Callers that need a guarded update move to `updateValues(what, where)`
and read `InsertQuery.getAffectedRows()` — see the "Guarded updates" section in
[`README.md`](README.md).

## Roadmap

All four steps are done:

1. **Done – dual-API introduced.** New `com.xsoftwareforge.xforgesql` package
   added; legacy `de.syranda.spidermysql` package marked `@Deprecated`.
2. **Done – coordinates changed.** `2.0.0` moved to
   `com.xsoftwareforge:xforgesql`, which is the namespace verified for Maven
   Central publishing.
3. **Done – consumers migrated.** The Spacewar plugins workspace and the lobby
   server run on the canonical package.
4. **Done – legacy package removed** in `2.1.0`.

## License

XForgeSQL is a fork of SpiderMySQL and remains licensed under the **GNU GPL
v3.0** (see `LICENSE` and `NOTICE`). The license cannot be changed without the
consent of the original author. Note: GPLv3 copyleft obligations are only
triggered on **distribution** of binaries. Pure server-side / in-house use
does not require source disclosure.
