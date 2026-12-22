CREATE TABLE restaurants (
    id text NOT NULL DEFAULT (lower(hex(randomblob(4))) || '-' || lower(hex(randomblob(2))) || '-4' || substr(lower(hex(randomblob(2))), 2) || '-' || substr('89ab', abs(random()) % 4 + 1, 1) || substr(lower(hex(randomblob(2))), 2) || '-' || lower(hex(randomblob(6)))),
    name text NOT NULL,
    address_city text NOT NULL,
    address_state text NOT NULL,
    max_capacity smallint NOT NULL,
    opened_at text,
    amenities text,
    created_at text DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT restaurants_pkey PRIMARY KEY (id)
);
CREATE TABLE customers (
    id text NOT NULL DEFAULT (lower(hex(randomblob(4))) || '-' || lower(hex(randomblob(2))) || '-4' || substr(lower(hex(randomblob(2))), 2) || '-' || substr('89ab', abs(random()) % 4 + 1, 1) || substr(lower(hex(randomblob(2))), 2) || '-' || lower(hex(randomblob(6)))),
    full_name text NOT NULL,
    email text,
    home_restaurant text NOT NULL,
    membership_tier text,
    favorite_restaurant text,
    created_at text DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT customers_pkey PRIMARY KEY (id),
    CONSTRAINT customers_membership_tier_check CHECK (membership_tier IN ('bronze', 'silver', 'gold')),
    CONSTRAINT customers_home_restaurant_fkey FOREIGN KEY (home_restaurant) REFERENCES restaurants (id) ON DELETE RESTRICT,
    CONSTRAINT customers_favorite_restaurant_fkey FOREIGN KEY (favorite_restaurant) REFERENCES restaurants (id) ON DELETE SET NULL
);
CREATE TABLE menus (
    id text NOT NULL DEFAULT (lower(hex(randomblob(4))) || '-' || lower(hex(randomblob(2))) || '-4' || substr(lower(hex(randomblob(2))), 2) || '-' || substr('89ab', abs(random()) % 4 + 1, 1) || substr(lower(hex(randomblob(2))), 2) || '-' || lower(hex(randomblob(6)))),
    restaurant text NOT NULL,
    name text NOT NULL,
    item_count integer NOT NULL,
    CONSTRAINT menus_pkey PRIMARY KEY (id),
    CONSTRAINT menus_restaurant_fkey FOREIGN KEY (restaurant) REFERENCES restaurants (id) ON DELETE RESTRICT
);
CREATE TABLE menu_items (
    id text NOT NULL DEFAULT (lower(hex(randomblob(4))) || '-' || lower(hex(randomblob(2))) || '-4' || substr(lower(hex(randomblob(2))), 2) || '-' || substr('89ab', abs(random()) % 4 + 1, 1) || substr(lower(hex(randomblob(2))), 2) || '-' || lower(hex(randomblob(6)))),
    menu text NOT NULL,
    available_from text NOT NULL,
    available_until text NOT NULL,
    CONSTRAINT menu_items_pkey PRIMARY KEY (id),
    CONSTRAINT menu_items_menu_fkey FOREIGN KEY (menu) REFERENCES menus (id) ON DELETE RESTRICT
);
CREATE TABLE orders (
    customer text NOT NULL,
    menu_item text NOT NULL,
    placed_at text NOT NULL,
    price_amount integer NOT NULL,
    price_currency text NOT NULL,
    status text DEFAULT 'pending',
    table_number integer,
    is_refundable integer DEFAULT true,
    CONSTRAINT orders_pkey PRIMARY KEY (customer, menu_item),
    CONSTRAINT orders_status_check CHECK (status IN ('pending', 'confirmed', 'cancelled')),
    CONSTRAINT orders_table_number_check CHECK (table_number IN (1, 2, 3)),
    CONSTRAINT orders_customer_fkey FOREIGN KEY (customer) REFERENCES customers (id) ON DELETE RESTRICT,
    CONSTRAINT orders_menu_item_fkey FOREIGN KEY (menu_item) REFERENCES menu_items (id) ON DELETE RESTRICT
);
CREATE UNIQUE INDEX restaurants_name_idx ON restaurants (name);
CREATE INDEX restaurants_opening_idx ON restaurants (opened_at);
CREATE UNIQUE INDEX customers_email_idx ON customers (email);
CREATE UNIQUE INDEX menus_restaurant_name_idx ON menus (restaurant, name);
