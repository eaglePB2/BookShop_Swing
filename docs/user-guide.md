# User guide

To install and start the app, see [Run it locally](../README.md#run-it-locally). Run all commands in the project folder.

## Using the app
Log in, then use the four tabs.

- **Sales:** search sales by customer name, customer ID or date. To enter a sale, choose a customer, add books and quantities, check the total and save. Select a sale and choose Void to cancel it; the books go back into stock. To correct a sale, void it and enter it again.
- **Customers:** add, edit or remove customers (removed ones are hidden, their old sales stay). Phone numbers use a country picker and digits only.
- **Books:** add, edit or remove books; search by ISBN, title or author.
- **Reports:** sales totals for a range of dates (both days included, voided sales not counted; type dates day first, short ones such as 1/12/2026 work, or press Today, This month or Last month) and a list of books that are low on stock. Press Show or Enter to update both.

## Export to CSV
On Reports, "Export books...", "Export customers..." and "Export sales..." save a CSV file you can open in Excel.

- Books and customers: the active ones. Sales: every book sold in the chosen From and To dates, voided sales included (see the Status column).
- The file is UTF-8 with a BOM, so Excel shows Chinese correctly.
- A cell starting with `=`, `+`, `-` or `@` gets a leading apostrophe so Excel does not run it as a formula. Stored phone numbers are left as they are.
- Excel may show long ISBNs in short form such as 9.78E+12 until the column is formatted as a number or text. The file itself holds the ISBN as it is.
- A file that is open in Excel cannot be replaced: close it first.

## Build a runnable package

```powershell
.\mvnw.cmd package -DskipTests
java -jar target/bookshop.jar
```

The jar reads `.env` from the project folder (the folder above `target`) or the current folder.
`package` without `-DskipTests` also runs the tests, which need the [test database](../README.md#run-the-tests).

## Your data
The data stays in the `bookshop_pgdata` volume when you run `docker compose down`.
**Deleting that volume (`docker compose down -v`) destroys all data: books, customers, sales and accounts.**

## Password problems
The database password in `.env` may use only letters, digits and `. _ - ~ @ = , : !`, without quotes, spaces or comments on the same line.

PostgreSQL stores the password when the volume is first created, so editing `.env` later does not change it.
To set the database password to the one now in `.env`, keeping all data:

```powershell
docker compose up -d --wait
docker compose exec db psql -U bookshop -d bookshop -c "\password"
```

Type the `.env` password twice. This connects from inside the container, so the old password is not needed.
If you changed `POSTGRES_USER` or `POSTGRES_DB` in `.env`, put the original values back and use them above.
