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
- **Customers:** add, edit, deactivate; search by name, phone or ID. Phone numbers follow "Customer phone numbers" below.
- **Sales:** follows the reference layout: search by customer name, customer ID or date; table with sale ID, customer ID, name, date, details, amount. New sale: choose a customer, pick books and quantities, see the running total, save. Void the selected sale. To correct a sale, void it and enter it again.
- **Reports:** sales totals for a date range (voided sales excluded), low stock list, CSV export of books, customers and sales.
- **CSV:** UTF-8 with BOM so Excel reads it, proper quoting, and cells that start with `=`, `+`, `-` or `@` made safe against formula injection.

## Customer phone numbers (P3B)
- A country dropdown sits beside the phone box, shown as `Malaysia (+60)`, no flags. A new customer starts on Malaysia. List, in this order: Malaysia 60, Singapore 65, Brunei 673, Indonesia 62, Thailand 66, Philippines 63, Vietnam 84, China 86, Hong Kong 852, Taiwan 886, Japan 81, South Korea 82, India 91, Australia 61, New Zealand 64, United Kingdom 44, US/Canada 1. No library.
- The box takes digits only. A typed letter or symbol is ignored. A pasted number keeps its digits (`012-345 6789` becomes `0123456789`); pasted symbols only (`---`) change nothing, not even a selection. Pasted text with a letter is refused with a message and the box is not changed. A pasted number starting with `+` picks the country by its code and fills the box with the rest; a code not in the list is refused with a message.
- Stored in the existing `phone` column as `+60 123456789`: `+`, the code, one space, the digits with one leading 0 dropped. An empty phone is allowed and stored as empty. No schema change; the database does not check the format, but `CustomerInput` refuses any phone that is not empty or in this stored form (a listed code, one space, 7 digits up to 15 with the code), so only a number made by the picker can be saved. Old values can only come from earlier data.
- Only the length is checked, on Save: at least 7 digits after the country code and at most 15 digits including the code. The message starts with `Phone:`, names the limits, and keeps what was typed.
- An old value is any non-empty `phone` that is not in the stored form: free text, a code not in the list (`+99 123456789`) or a bad length (the demo database has such values). It is never lost or rewritten silently: selecting that customer shows the old value in red beside the phone box with a request to correct it, and the box is empty. Save then needs a valid number, or a Yes to "Remove the old phone value". Loading, searching and selling to that customer work as before.
- Search: a text with a letter searches as before. Otherwise its digits are looked for inside every stored number without the country code, so `012-345 6789`, `123456789` and `3456` all find `+60 123456789`; one leading 0 is ignored. A text starting with `+` and a listed code only looks at numbers of that country (`+60 12-345 6789`, `+60`). Old values are found by what was typed and by their digits; the part before the space counts as a country code only for a listed code, so `+99 123456789` is found by `+99 123456789`, by `99` and by `123456789`. Seven or more digits starting with a listed code, without `+`, also find a stored number from the start of code plus number (`60123456789`, `60 12-345 6789` and `600123456789` find `+60 123456789`); shorter ones such as `60`, `6` or `1` only look inside the number, so they never find a whole country. The country code is not searched as text, and `0` or `-` match only numbers that really contain them, never everyone. An ID still finds its customer.

## Phases
1. `P1 CORE`: project, database, import, login, main window with four empty tabs.
2. `P2 CATALOG`: Books and Customers.
3. `P3 SALES`: Sales and stock.
4. `P4 REPORTS`: Reports and CSV.
3B. `P3B PHONE`: Customer phone numbers (country picker, digits only, search), done between P3 and P4.
