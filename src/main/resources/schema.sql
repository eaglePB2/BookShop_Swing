-- Applied at every start; every statement must be safe to repeat.
CREATE TABLE IF NOT EXISTS category (
    id   integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name text NOT NULL UNIQUE CHECK (btrim(name) <> '')
);

CREATE TABLE IF NOT EXISTS book (
    id           integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    isbn         text NOT NULL UNIQUE CHECK (isbn ~ '^[0-9]+$'),
    title        text NOT NULL CHECK (btrim(title) <> ''),
    author       text NOT NULL CHECK (btrim(author) <> ''),
    category_id  integer NOT NULL REFERENCES category (id),
    publish_year integer NOT NULL CHECK (publish_year BETWEEN 1 AND 9999),
    price        numeric(10,2) NOT NULL CHECK (price >= 0),
    stock        integer NOT NULL DEFAULT 0 CHECK (stock >= 0),
    active       boolean NOT NULL DEFAULT true
);
CREATE INDEX IF NOT EXISTS book_category_idx ON book (category_id);

CREATE TABLE IF NOT EXISTS customer (
    id     integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name   text NOT NULL CHECK (btrim(name) <> ''),
    phone  text NOT NULL DEFAULT '',
    notes  text NOT NULL DEFAULT '',
    active boolean NOT NULL DEFAULT true
);

CREATE TABLE IF NOT EXISTS staff (
    id            integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      text NOT NULL UNIQUE CHECK (btrim(username) <> ''),
    password_hash text NOT NULL
);

CREATE TABLE IF NOT EXISTS sale (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id integer NOT NULL REFERENCES customer (id),
    staff_id    integer NOT NULL REFERENCES staff (id),
    sold_at     timestamptz NOT NULL DEFAULT now(),
    voided_at   timestamptz
);
CREATE INDEX IF NOT EXISTS sale_customer_idx ON sale (customer_id);
CREATE INDEX IF NOT EXISTS sale_staff_idx ON sale (staff_id);
CREATE INDEX IF NOT EXISTS sale_sold_at_idx ON sale (sold_at);

CREATE TABLE IF NOT EXISTS sale_item (
    sale_id    integer NOT NULL REFERENCES sale (id),
    book_id    integer NOT NULL REFERENCES book (id),
    quantity   integer NOT NULL CHECK (quantity > 0),
    unit_price numeric(10,2) NOT NULL CHECK (unit_price >= 0),
    PRIMARY KEY (sale_id, book_id)
);
CREATE INDEX IF NOT EXISTS sale_item_book_idx ON sale_item (book_id);
