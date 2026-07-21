# Migration: SpiderMySQL (`de.syranda.spidermysql`) → XForgeSQL (`com.xsoftwareforge.xforgesql`)

XForgeSQL is the continued, renamed version of SpiderMySQL. The library now
ships **two parallel packages** inside the same artifact:

| Package | Status |
|---|---|
| `com.xsoftwareforge.xforgesql.*` | **canonical** – use this for all new code |
| `de.syranda.spidermysql.*` | **deprecated** – kept as a compatibility bridge, slated for removal |

The class names are **identical** in both packages. Only the package prefix
differs. Migrating consumer code is therefore a pure import swap.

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

1. **Done – dual-API introduced.** New `com.xsoftwareforge.xforgesql` package
   added; legacy `de.syranda.spidermysql` package marked `@Deprecated`.
   Maven coordinates are still `de.syranda:spidermysql:1.13.0` so existing
   consumer POMs keep resolving.
2. **Next – migrate consumers.** Apply the import swap above across the
   plugins workspace (~278 files). Verify the build.
3. **Later – change Maven coordinates.** Switch to
   `com.xsoftwareforge:xforgesql` (new version, e.g. `2.0.0`) and update the
   22 consumer POMs. This is the step that enables publishing to Maven Central
   under the verified `com.xsoftwareforge` namespace.
4. **Finally – remove the legacy package** `de.syranda.spidermysql` once no
   consumer references it anymore.

## License

XForgeSQL is a fork of SpiderMySQL and remains licensed under the **GNU GPL
v3.0** (see `LICENSE` and `NOTICE`). The license cannot be changed without the
consent of the original author. Note: GPLv3 copyleft obligations are only
triggered on **distribution** of binaries. Pure server-side / in-house use
does not require source disclosure.
