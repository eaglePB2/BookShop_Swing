# Bookshop Management System

A desktop app for running a small bookshop: staff log in, look after books and customers, record sales, watch stock, and export reports to CSV.

**Contents:**
- [Screenshots](#screenshots)
- [What I built](#what-i-built)
- [Tech stack](#tech-stack)
- [Test evidence](#test-evidence)
- [Run it locally](#run-it-locally)
- [Run the tests](#run-the-tests)
- [Documentation](#documentation)
- [Original project history](#original-project-history)
- [About this repo](#about-this-repo)

## Screenshots

| Sales | Books |
|---|---|
| ![Sales tab with a new sale being entered](docs/images/sales.png) | ![Books tab with a book being edited](docs/images/books.png) |

| Customers | Reports |
|---|---|
| ![Customers tab with the phone country picker](docs/images/customers.png) | ![Reports tab with sales totals and low stock](docs/images/reports.png) |

All names, phone numbers, books and sales in the screenshots are made up.

## What I built

- Rebuilt my school project, a Java Swing mockup that kept its data in text files, as a working app on a real database (see [original project history](#original-project-history)).
- **Sales:** pick a customer, add books, check the running total and save. Saving a sale and reducing the stock happen in one transaction, so a sale can never take more books than there are.
- **Voiding instead of deleting:** a voided sale stays on record and its books go back into stock.
- **Books and customers:** add, edit, search and remove. Removed ones are hidden, but stay on their old sales.
- **Phone numbers:** a country picker with digits only, stored in one format. `012-345 6789` still finds `+60 123456789`.
- **Reports:** sales totals for any dates, a low-stock list, and CSV export that opens in Excel, with formula injection blocked.
- **Staff login:** passwords are hashed with PBKDF2. There is no default account.
- **Typing mistakes** are shown in red beside the form, not in a pop-up.

## Tech stack

Versions are read from the files in this repo.

| Part | Stack |
|---|---|
| App | Java 21, Swing |
| Database | PostgreSQL 18 (`postgres:18-alpine`, `compose.yaml`) |
| Database access | Plain JDBC with prepared statements; PostgreSQL driver 42.7.15, the only runtime dependency (`pom.xml`) |
| Build | Maven through the included wrapper |
| Runtime | Docker Compose for the database; the app runs on the desktop |
| Tests | JUnit 6.1.3 against a real, throwaway PostgreSQL (`compose.test.yaml`) |

## Test evidence

| Tests | Result | Date | Command |
|---|---|---|---|
| Database, CSV, input rules and screens | 248 passed, 0 failed, 0 skipped | 2026-12-25 | `.\mvnw.cmd test` |

This is the count from a recorded run on that date. The repo has no CI, so it is not re-run automatically.

## Run it locally

Prerequisites: JDK 21 and Docker Desktop. Maven is not needed; the wrapper downloads it on first use.

1. Copy `.env.example` to `.env` and replace `change-me` with your own password. The allowed characters are listed in that file.

   ```powershell
   Copy-Item .env.example .env
   ```

2. Start the database, then the app:

   ```powershell
   docker compose up -d --wait
   .\mvnw.cmd -q compile exec:exec
   ```

The first start creates the tables, imports a few sample books with random stock, and asks you to create the staff account.

To stop, close the window and run `docker compose down`. Your data is kept.
**Do not add `-v`: it deletes all books, customers, sales and accounts.**

The database listens on `127.0.0.1:5540` only, so other computers cannot reach it.

## Run the tests

The tests use their own in-memory database on port 5541 and never touch your data.

```powershell
docker compose -f compose.test.yaml up -d --wait
.\mvnw.cmd test
docker compose -f compose.test.yaml down
```

## Documentation

- [User guide](docs/user-guide.md): the four tabs, CSV export, building a runnable jar and password problems
- [Specification](docs/SPEC.md): data model, rules and how each screen behaves
- [CLAUDE.md](CLAUDE.md): coding rules for this project

## Original project history

The old app was a school project that kept its data in text files. It was removed once the rebuild replaced it, but it is still in the git history. Browse it with `git checkout ef274cc`, then return with `git checkout main`.

## About this repo

School project, rebuilt: the code is public to read, but it is not licensed for reuse (no licence file, so all rights are reserved), and pull requests are not accepted.
