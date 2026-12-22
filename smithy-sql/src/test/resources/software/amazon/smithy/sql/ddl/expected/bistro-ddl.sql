CREATE TABLE restaurants (
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    name text NOT NULL,
    address_city text NOT NULL,
    address_state varchar(2) NOT NULL,
    max_capacity smallint NOT NULL,
    opened_at timestamptz,
    amenities jsonb,
    created_at timestamptz DEFAULT now(),
    CONSTRAINT restaurants_pkey PRIMARY KEY (id)
);
CREATE TABLE customers (
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    full_name text NOT NULL,
    email text,
    home_restaurant uuid NOT NULL,
    membership_tier text,
    favorite_restaurant uuid,
    created_at timestamptz DEFAULT now(),
    CONSTRAINT customers_pkey PRIMARY KEY (id),
    CONSTRAINT customers_membership_tier_check CHECK (membership_tier IN ('bronze', 'silver', 'gold')),
    CONSTRAINT customers_home_restaurant_fkey FOREIGN KEY (home_restaurant) REFERENCES restaurants (id) ON DELETE RESTRICT,
    CONSTRAINT customers_favorite_restaurant_fkey FOREIGN KEY (favorite_restaurant) REFERENCES restaurants (id) ON DELETE SET NULL
);
CREATE TABLE menus (
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    restaurant uuid NOT NULL,
    name text NOT NULL,
    item_count integer NOT NULL,
    CONSTRAINT menus_pkey PRIMARY KEY (id),
    CONSTRAINT menus_restaurant_fkey FOREIGN KEY (restaurant) REFERENCES restaurants (id) ON DELETE RESTRICT
);
CREATE TABLE menu_items (
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    menu uuid NOT NULL,
    available_from timestamptz NOT NULL,
    available_until timestamptz NOT NULL,
    CONSTRAINT menu_items_pkey PRIMARY KEY (id),
    CONSTRAINT menu_items_menu_fkey FOREIGN KEY (menu) REFERENCES menus (id) ON DELETE RESTRICT
);
CREATE TABLE orders (
    customer uuid NOT NULL,
    menu_item uuid NOT NULL,
    placed_at timestamptz NOT NULL,
    price_amount bigint NOT NULL,
    price_currency text NOT NULL,
    status text DEFAULT 'pending',
    table_number integer,
    is_refundable boolean DEFAULT true,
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
