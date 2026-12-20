-- Справочные данные (демонстрационные): поставщики, продукты, меню
create table suppliers (
    id   bigint primary key,
    name varchar(200) not null
);

create table products (
    id   bigint primary key,
    name varchar(200) not null,
    unit varchar(20)  not null
);

create table menu_dishes (
    id        bigint primary key,
    name      varchar(200)  not null,
    price     numeric(10, 2) not null check (price >= 0),
    available boolean       not null default true
);

-- ===== Purchasing =====
create sequence supply_order_seq;

create table supply_orders (
    id          bigint primary key,
    supplier_id bigint      not null references suppliers (id),
    status      varchar(20) not null,
    created_at  timestamptz not null
);

create table supply_order_lines (
    supply_order_id bigint         not null references supply_orders (id) on delete cascade,
    product_id      bigint         not null references products (id),
    product_name    varchar(200)   not null,
    quantity        numeric(12, 3) not null check (quantity > 0),
    unit            varchar(20)    not null,
    primary key (supply_order_id, product_id)
);

create sequence delivery_seq;

create table deliveries (
    id              bigint primary key,
    supply_order_id bigint      not null unique references supply_orders (id),
    status          varchar(20) not null,
    check_passed    boolean,
    check_comment   varchar(500)
);

create table delivery_lines (
    delivery_id  bigint         not null references deliveries (id) on delete cascade,
    line_no      int            not null,
    product_id   bigint         not null references products (id),
    product_name varchar(200)   not null,
    quantity     numeric(12, 3) not null check (quantity > 0),
    unit         varchar(20)    not null,
    expiry_date  date,
    primary key (delivery_id, line_no)
);

-- ===== Inventory =====
create table stock_items (
    product_id     bigint primary key references products (id),
    critical_level numeric(12, 3) not null check (critical_level >= 0),
    version        bigint         not null default 0,
    below_critical boolean        not null default false
);

create table stock_batches (
    product_id       bigint         not null references stock_items (product_id),
    batch_no         int            not null,
    source_key       varchar(100) unique, -- строка поставки, защищает от повторного оприходования
    initial_quantity numeric(12, 3) not null,
    quantity         numeric(12, 3) not null check (quantity >= 0),
    expiry_date      date           not null,
    received_date    date           not null,
    primary key (product_id, batch_no)
);

create sequence inventory_count_seq;

create table inventory_counts (
    id            bigint primary key,
    product_id    bigint      not null references stock_items (product_id),
    stock_version bigint      not null,
    applied       boolean     not null default false,
    created_at    timestamptz not null
);

create table inventory_count_lines (
    count_id bigint         not null references inventory_counts (id) on delete cascade,
    batch_no int            not null,
    counted  numeric(12, 3) not null check (counted >= 0),
    primary key (count_id, batch_no)
);

create table stock_journal (
    id         bigserial primary key,
    product_id bigint      not null references products (id),
    operation  varchar(50) not null,
    quantity   numeric(12, 3),
    details    varchar(500),
    created_at timestamptz not null default now()
);

-- ===== Orders =====
create sequence customer_order_seq;

create table customer_orders (
    id           bigint primary key,
    status       varchar(20) not null,
    created_at   timestamptz not null,
    completed_at timestamptz
);

create table customer_order_items (
    order_id  bigint         not null references customer_orders (id) on delete cascade,
    line_no   int            not null,
    dish_id   bigint         not null,
    dish_name varchar(200)   not null,
    price     numeric(10, 2) not null,
    quantity  int            not null check (quantity > 0),
    prepared  boolean        not null default false,
    primary key (order_id, line_no)
);

create table order_history (
    id          bigserial primary key,
    order_id    bigint       not null references customer_orders (id),
    status      varchar(20)  not null,
    description varchar(500) not null,
    created_at  timestamptz  not null default now()
);

-- ===== Transactional Outbox =====
create table outbox_events (
    id           bigserial primary key,
    event_type   varchar(100) not null,
    aggregate_id varchar(100) not null,
    payload      text         not null,
    created_at   timestamptz  not null default now(),
    processed_at timestamptz,
    attempts     int          not null default 0,
    last_error   text
);

create index outbox_pending_idx on outbox_events (id) where processed_at is null;
