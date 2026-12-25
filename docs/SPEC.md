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
- Categories from `src/main/resources/data/categories.txt`; books from `records.txt` beside it (` | ` separated: ISBN, title, author, category, year, `RM x.xx`). Skip blank lines. Report any malformed line; never drop one silently.
- Runs once on an empty database. Running it again changes nothing.
- Each imported book gets a random stock from 5 to 50.

## Login
- Passwords hashed with the JDK's PBKDF2 (`PBKDF2WithHmacSHA256`), random salt per user, iteration count stored with the hash.
- No default password. With no staff in the database, the first start asks for a username and password and creates that account.
- A failed login never says which part was wrong.

## Screens
One window after login, with four tabs: Sales, Customers, Books, Reports.

- **Shared pattern:** search row on top, sortable table in the middle, form below. Selecting a row fills the form. Destructive actions ask first and act on the selected row, never on a typed ID.
- **Typing mistakes:** something the user typed or chose that is not acceptable, and that belongs to one box, is shown on the page, never in a pop-up: red text and a red line on the box (which keeps its size), with the cursor put there. The text has a place that always keeps its room, so nothing moves when it appears or goes: two wrapped lines on the Books and Customers heading line (to the right of the mode text, which gives up width for it) and in the New sale box (customer, book, quantity, lines, a wrong Qty in the lines table); one line under the Sales search row and under the Reports dates and limit box (the limit message shares its line with the "No books at or below N." note, which is hidden while a mistake shows). One message at a time per tab: a new mistake replaces the old one. It goes when the user changes that box, when the next try gets past the check, and when the form is left (New, Reset, another row); a search action (Find, Enter, Clear on Books, Customers, Sales) clears only a message about the search, never one about a form or the New sale box. A load the user did not ask for (a tab change) never removes it. Mistakes returned by the database (a duplicate ISBN) are shown the same way. A removed book's ISBN: while editing a book, typing the ISBN of a removed book gives a message on the ISBN box and offers no restore; while adding, a Yes/No question offers to restore that book with the values in the form. Pop-ups stay for yes/no questions, database and file failures, something that changed elsewhere (stock or price changed, a sale already voided, a customer removed from a sale being typed, a record not found, a Qty line that is no longer on the sale or has no stock left), a file name Windows cannot hold, and notices of a finished action. The old phone value note stays as it is.
- **Table alignment:** in every table a column's text lines up with its header. Amounts and counts (price, line total, stock, quantity) are right-aligned, header included; everything else, including number-shaped labels (IDs, ISBN, year), is left-aligned. Cells use the padding the header itself uses.
- **Matching tables:** the Books and Customers tables start at the same place and have the same height in every state (adding, editing, a customer with an old phone value). Their form areas share one height: the taller of the two forms, worked out from the components' sizes at the current scale, with room always kept for the red old-phone note. Spare height goes to the Notes box; the Books fields stay together at the top.
- **Books:** add, edit, deactivate; search by ISBN, title or author with case-insensitive partial match. Dashes are stripped from ISBNs. Duplicates are refused with a message on the page (see "Typing mistakes").
- **Customers:** add, edit, deactivate; search by name, phone or ID. Phone numbers follow "Customer phone numbers" below.
- **Sales:** follows the reference layout: search by customer name, customer ID or date (typed day first; `1/12/2026` and `01/12/2026` both work, the year has 4 digits); table with sale ID, customer ID, name, date, details, amount. New sale: choose a customer, pick books and quantities, see the running total, save. Void the selected sale. To correct a sale, void it and enter it again.
- **Reports:** sales totals for a date range (voided sales excluded), low stock list, CSV export of books, customers and sales. Details in "Reports (P4)" below.
- **CSV:** UTF-8 with BOM so Excel reads it, proper quoting, and cells that start with `=`, `+`, `-` or `@` made safe against formula injection.

## Customer phone numbers (P3B)
- A country dropdown sits beside the phone box, shown as `Malaysia (+60)`, no flags. A new customer starts on Malaysia. List, in this order: Malaysia 60, Singapore 65, Brunei 673, Indonesia 62, Thailand 66, Philippines 63, Vietnam 84, China 86, Hong Kong 852, Taiwan 886, Japan 81, South Korea 82, India 91, Australia 61, New Zealand 64, United Kingdom 44, US/Canada 1. No library.
- The box takes digits only. A typed letter or symbol is ignored. A pasted number keeps its digits (`012-345 6789` becomes `0123456789`); pasted symbols only (`---`) change nothing, not even a selection. Pasted text with a letter is refused with a message on the page and the box is not changed. A pasted number starting with `+` picks the country by its code and fills the box with the rest; a code not in the list is refused with a message on the page.
- Stored in the existing `phone` column as `+60 123456789`: `+`, the code, one space, the digits with one leading 0 dropped. An empty phone is allowed and stored as empty. No schema change; the database does not check the format, but `CustomerInput` refuses any phone that is not empty or in this stored form (a listed code, one space, 7 digits up to 15 with the code), so only a number made by the picker can be saved. Old values can only come from earlier data.
- Only the length is checked, on Save: at least 7 digits after the country code and at most 15 digits including the code. The message (on the page) starts with `Phone:`, names the limits, and keeps what was typed.
- An old value is any non-empty `phone` that is not in the stored form: free text, a code not in the list (`+99 123456789`) or a bad length (the demo database has such values). It is never lost or rewritten silently: selecting that customer shows the old value in red beside the phone box with a request to correct it, and the box is empty. Save then needs a valid number, or a Yes to "Remove the old phone value". Loading, searching and selling to that customer work as before.
- Search: a text with a letter searches as before. Otherwise its digits are looked for inside every stored number without the country code, so `012-345 6789`, `123456789` and `3456` all find `+60 123456789`; one leading 0 is ignored. A text starting with `+` and a listed code only looks at numbers of that country (`+60 12-345 6789`, `+60`). Old values are found by what was typed and by their digits; the part before the space counts as a country code only for a listed code, so `+99 123456789` is found by `+99 123456789`, by `99` and by `123456789`. Seven or more digits starting with a listed code, without `+`, also find a stored number from the start of code plus number (`60123456789`, `60 12-345 6789` and `600123456789` find `+60 123456789`); shorter ones such as `60`, `6` or `1` only look inside the number, so they never find a whole country. The country code is not searched as text, and `0` or `-` match only numbers that really contain them, never everyone. An ID still finds its customer.

## Reports (P4)
- **Sales totals:** From and To are typed day first as `dd/MM/yyyy`; day and month may have 1 or 2 digits (`1/12/2026`, `01/12/2026`), the year must have 4 digits (`1/12/26` is refused); both days included. Dates the app fills in stay `dd/MM/yyyy` and typed text is never rewritten. They are local days on this PC, by the same rule as the Sales date search (`Days`). Defaults: the 1st of this month to today. Show, or Enter in either field, loads the figures: sales count, books sold, total (RM, two decimals). Voided sales are not counted and the screen says so. A bad date or From after To gets a message on the page, under the dates, that names the field (`From date`, `To date`); the typed text stays and the old figures stay.
- **Quick buttons:** `Today`, `This month`, `Last month` (own row under the dates). Each fills From and To and loads the figures at once, the same way as Show: Today = today to today; This month = the 1st to today; Last month = the 1st to the last day of the previous month (January gives December of the year before). "Today" is read at the click, so a tab left open overnight still gets the right day. Disabled while anything runs; a bad limit gets its usual message, the new dates stay filled and the old figures stay.
- **Low stock:** active books with stock at or below the limit (a whole number, 0 or more, default 5), lowest stock first, then title. Columns ISBN, Title, Author, Category, Stock (sortable). A bad limit gets a message on the page, under the limit box, naming the limit; the typed text and the old list stay. With no rows the screen says "No books at or below N." The same Show button, and Enter in the limit box, reload totals and list together.
- **Reload on tab select** reads what is typed now, not the defaults. If the text is not valid it keeps the old figures and shows no message; only Show, Enter and the exports explain bad text.
- **Busy:** while anything runs (an export counts from the click until its message), the buttons are disabled and the boxes stay enabled; Enter does nothing while busy; only the newest load is shown.
- **CSV export:** three buttons, "Export books...", "Export customers...", "Export sales...".
  - Books and customers: active ones only. Books: ISBN, Title, Author, Category, Year, Price (RM), Stock. Customers: Customer ID, Name, Phone, Notes. Sales: one row per book sold, for the chosen From/To days (checked first, same messages as Show), voided sales included with Status `Voided` or `Completed`: Sale ID, Date and time, Customer ID, Customer name, ISBN, Title, Quantity, Unit price (RM), Line total (RM), Status, Staff.
  - The save dialog suggests `books-yyyy-MM-dd.csv`, `customers-yyyy-MM-dd.csv` or `sales-<from>-to-<to>.csv`; `.csv` is added when missing. If the file exists the user is asked "<name> already exists. Replace it?"; No writes nothing. Cancelling does nothing and shows no message.
  - Success: "Saved N rows to <full path>." ("Saved 1 row" for one; N excludes the header). No rows: a message "There are no ... to export." and no file dialog and no file.
  - The file is written to a temporary file in the same folder, then moved over the target, so a failure never damages an existing file; a file that cannot be replaced gives a plain message (open in Excel, read-only, or a folder that cannot be written). The existing-file check runs off the event thread, and a file that appears after the question was skipped is never replaced. A file name Windows cannot hold gets the pop-up "That file name is not allowed. Choose another name." and nothing is written.
  - Format: UTF-8 with BOM, CRLF line ends, cells quoted when they hold a comma, quote or line break. Prices as `1234.50`, dates as `yyyy-MM-dd HH:mm` (local time). A text cell starting with `=`, `+`, `-`, `@`, TAB or CR gets a leading apostrophe, except a stored phone number (`+60 123456789`, recognised by `Phone.parse`), which is written as it is. ISBNs are written as they are.

## Phases
1. `P1 CORE`: project, database, import, login, main window with four empty tabs.
2. `P2 CATALOG`: Books and Customers.
3. `P3 SALES`: Sales and stock.
4. `P4 REPORTS`: Reports and CSV.
3B. `P3B PHONE`: Customer phone numbers (country picker, digits only, search), done between P3 and P4.
5. `P5 LAYOUT`: matching tables and shared panel code.
6. `P6 DATES`: quick date buttons and short dates.
7. `P7 MESSAGES`: typing mistakes shown on the page instead of in pop-ups.
8. `P8 TABLES`: table text lined up with its headers.
