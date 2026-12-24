# Rebuild specification

Demo application: one PC, one user at a time, Swing UI, PostgreSQL 18 in Docker.

## Decisions by the PO
- Swing desktop, not web or JavaFX.
- Customers and sales with real line items, not free text.
- PostgreSQL in Docker on this PC.
- First version includes stock quantity, staff login, reports and CSV export.
- Opening stock is random demo data.

## Layout
- Maven project through the Maven wrapper, standard `src/main/java`, `src/main/resources`, `src/test/java`.
- Base package `bookshop`: `bookshop.model` (records), `bookshop.db` (all SQL), `bookshop.ui` (Swing).
- `compose.yaml`: project name `bookshop`, image `postgres:18-alpine`, bound to `127.0.0.1:5540`, named volume.
- Connection settings come from `.env` (ignored). `.env.example` is committed with placeholders.

## Data model
| Table | Columns and rules |
|---|---|
| `category` | `id`, `name` unique |
| `book` | `id`, `isbn` unique and digits only, `title`, `author`, `category_id`, `publish_year`, `price numeric(10,2) >= 0`, `stock >= 0`, `active` |
| `customer` | `id`, `name`, `phone`, `notes`, `active` |
| `staff` | `id`, `username` unique, `password_hash` |
| `sale` | `id`, `customer_id`, `staff_id`, `sold_at`, `voided_at` nullable |
| `sale_item` | `sale_id`, `book_id`, `quantity > 0`, `unit_price`; one row per book per sale |

- Rules are enforced by database constraints; the UI repeats them only to give a good message.
- A sale total is always calculated from its items, never stored or typed.
- Saving a sale and reducing stock is one transaction. Reduce with
  `UPDATE book SET stock = stock - ? WHERE id = ? AND stock >= ?` and fail the sale if no row changes.
- Voiding a sale sets `voided_at` and returns the stock in one transaction. Voiding twice changes nothing.
- Books and customers are deactivated, not deleted. Inactive ones are hidden from lists and pickers but stay on old sales.

## Import
- Categories from `database/categories.txt`; books from `database/records.txt` (` | ` separated: ISBN, title, author, category, year, `RM x.xx`). Skip blank lines. Report any malformed line; never drop one silently.
- Runs once on an empty database. Running it again changes nothing.
- Each imported book gets a random stock from 5 to 50.

## Login
- Passwords hashed with the JDK's PBKDF2 (`PBKDF2WithHmacSHA256`), random salt per user, iteration count stored with the hash.
- No default password. With no staff in the database, the first start asks for a username and password and creates that account.
- A failed login never says which part was wrong.

## Screens
One window after login, with four tabs: Sales, Customers, Books, Reports.

- **Shared pattern:** search row on top, sortable table in the middle, form below. Selecting a row fills the form. Destructive actions ask first and act on the selected row, never on a typed ID.
- **Books:** add, edit, deactivate; search by ISBN, title or author with case-insensitive partial match. Dashes are stripped from ISBNs. Duplicates are refused with a clear message.
- **Customers:** add, edit, deactivate; search by name, phone or ID.
- **Sales:** follows the reference layout: search by customer name, customer ID or date; table with sale ID, customer ID, name, date, details, amount. New sale: choose a customer, pick books and quantities, see the running total, save. Void the selected sale. To correct a sale, void it and enter it again.
- **Reports:** sales totals for a date range (voided sales excluded), low stock list, CSV export of books, customers and sales.
- **CSV:** UTF-8 with BOM so Excel reads it, proper quoting, and cells that start with `=`, `+`, `-` or `@` made safe against formula injection.

## Phases
1. `P1 CORE`: project, database, import, login, main window with four empty tabs.
2. `P2 CATALOG`: Books and Customers.
3. `P3 SALES`: Sales and stock.
4. `P4 REPORTS`: Reports and CSV.
