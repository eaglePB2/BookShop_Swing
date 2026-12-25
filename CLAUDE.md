# Bookshop Management System

Java 21 Swing desktop app on PostgreSQL 18 (Docker, this PC only). It replaces a text-file mockup.
The contract for the rebuild is `docs/SPEC.md`; read it before changing anything.

## Rules
- Swing screens never contain SQL. SQL lives only in the `db` package, always with `PreparedStatement`.
- Database calls run off the Swing event thread (`SwingWorker`). Errors are shown to the user, never swallowed.
- Money is `BigDecimal` / `numeric(10,2)`, never `double`. Currency is RM.
- Runtime dependencies: the PostgreSQL driver only. Anything else needs the PO's approval.
- `src/main/resources/data/*.txt` fills an empty database. Keep `categories.txt`: the app has no screen for adding categories.
- `IMG_7667.JPG` shows a real customer's data. Never commit it, copy from it, or use its names in test data.
- Tests use their own database, never the demo one.

## QA codes
- `builder_code`: `BS`
- Reports go under `docs/qa/` (git-ignored).

| Phase | Module | Title |
|---|---|---|
| `P1` | `CORE` | Foundation: database, import, login |
| `P2` | `CATALOG` | Books and Customers tabs |
| `P3` | `SALES` | Sales tab and stock |
| `P3B` | `PHONE` | Customer phone numbers |
| `P4` | `REPORTS` | Reports and CSV export |
| `P5` | `LAYOUT` | Matching tables and shared panel code |
| `P6` | `DATES` | Quick date buttons and short dates |
| `P7` | `MESSAGES` | Typing mistakes shown on the page |
| `P8` | `TABLES` | Table text lined up with its headers |

The 4-parameter limit does not apply to data records, or to methods whose signature Java or Swing fixes (the PO accepted both).
