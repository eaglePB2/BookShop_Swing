# Bookshop Management System

Java 21 Swing desktop app on PostgreSQL 18 in Docker. Needs a JDK 21 and Docker Desktop.
Maven is not needed: `mvnw` downloads it on first use. Run all commands in this folder.

## Setup (once)
Copy `.env.example` to `.env` and replace `change-me` with a password of your own.
Use only letters, digits and `. _ - ~ @ = , : !`, without quotes, spaces or comments on the same line.

## Start
    docker compose up -d --wait
    ./mvnw -q compile exec:exec

The first start creates the tables, imports the sample books and asks you to create the staff account.
There is no default login.

## Build a runnable package
    ./mvnw package -DskipTests
    java -jar target/bookshop.jar

The jar reads `.env` from the project folder (the folder above `target`) or the current folder.

## Test
Tests use their own in-memory database on port 5541 and never touch the demo data.

    docker compose -f compose.test.yaml up -d --wait
    ./mvnw test
    docker compose -f compose.test.yaml down

`./mvnw package` without `-DskipTests` also runs the tests.

## Stop
Close the window, then:

    docker compose down

The data stays in the `bookshop_pgdata` volume.
**Deleting that volume (`docker compose down -v`) destroys all data: books, customers, sales and accounts.**

## Password problems
PostgreSQL stores the password when the volume is first created, so editing `.env` later does not change it.
To set the database password to the one now in `.env`, keeping all data:

    docker compose up -d --wait
    docker compose exec db psql -U bookshop -d bookshop -c "\password"

Type the `.env` password twice. This connects from inside the container, so the old password is not needed.
If you changed `POSTGRES_USER` or `POSTGRES_DB` in `.env`, put the original values back and use them above.
