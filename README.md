# Bookshop Management System

Java 21 Swing desktop app on PostgreSQL 18 in Docker. Needs a JDK 21 and Docker Desktop.
Maven is not needed: `mvnw` downloads it on first use. Run all commands in this folder.

## Setup (once)
Copy `.env.example` to `.env` and replace `change-me` with a password of your own.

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

The data stays in the `bookshop_pgdata` volume. `docker compose down -v` deletes it.

## Password problems
PostgreSQL stores the password when the volume is first created, so editing `.env` later does not change it.
Put the old password back, or delete the data with `docker compose down -v` and start again.
