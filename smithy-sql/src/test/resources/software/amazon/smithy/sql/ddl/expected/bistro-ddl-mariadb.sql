CREATE TABLE restaurants (
    id char(36) NOT NULL DEFAULT (UUID_v4()),
    name varchar(255) NOT NULL,
    address_city varchar(255) NOT NULL,
    address_state varchar(2) NOT NULL,
    max_capacity smallint NOT NULL,
    opened_at datetime,
    amenities json,
    created_at datetime DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT restaurants_pkey PRIMARY KEY (id)
);
CREATE TABLE customers (
    id char(36) NOT NULL DEFAULT (UUID_v4()),
    full_name varchar(255) NOT NULL,
    email varchar(255),
    home_restaurant char(36) NOT NULL,
    membership_tier varchar(255),
    favorite_restaurant char(36),
    created_at datetime DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT customers_pkey PRIMARY KEY (id),
    CONSTRAINT customers_membership_tier_check CHECK (membership_tier IN ('bronze', 'silver', 'gold')),
    CONSTRAINT customers_home_restaurant_fkey FOREIGN KEY (home_restaurant) REFERENCES restaurants (id) ON DELETE RESTRICT,
    CONSTRAINT customers_favorite_restaurant_fkey FOREIGN KEY (favorite_restaurant) REFERENCES restaurants (id) ON DELETE SET NULL
);
CREATE TABLE menus (
    id char(36) NOT NULL DEFAULT (UUID_v4()),
    restaurant char(36) NOT NULL,
    name varchar(255) NOT NULL,
    item_count int NOT NULL,
    CONSTRAINT menus_pkey PRIMARY KEY (id),
    CONSTRAINT menus_restaurant_fkey FOREIGN KEY (restaurant) REFERENCES restaurants (id) ON DELETE RESTRICT
);
CREATE TABLE menu_items (
    id char(36) NOT NULL DEFAULT (UUID_v4()),
    menu char(36) NOT NULL,
    available_from datetime NOT NULL,
    available_until datetime NOT NULL,
    CONSTRAINT menu_items_pkey PRIMARY KEY (id),
    CONSTRAINT menu_items_menu_fkey FOREIGN KEY (menu) REFERENCES menus (id) ON DELETE RESTRICT
);
CREATE TABLE orders (
    customer char(36) NOT NULL,
    menu_item char(36) NOT NULL,
    placed_at datetime NOT NULL,
    price_amount bigint NOT NULL,
    price_currency varchar(255) NOT NULL,
    status varchar(255) DEFAULT 'pending',
    table_number int,
    is_refundable boolean DEFAULT 1,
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
