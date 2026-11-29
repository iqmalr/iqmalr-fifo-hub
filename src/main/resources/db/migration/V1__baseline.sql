CREATE TABLE m_user_account (
    id          uuid PRIMARY KEY,
    username    varchar(50)  NOT NULL UNIQUE,
    password    varchar(255) NOT NULL,
    role        varchar(255) NOT NULL,
    created_at  timestamp(6),
    updated_at  timestamp(6),
    deleted_at  timestamp(6)
);

CREATE TABLE m_product (
    id              uuid PRIMARY KEY,
    name            varchar(255) NOT NULL,
    sku             varchar(255) NOT NULL UNIQUE,
    category        varchar(255) NOT NULL,
    unit            varchar(255) NOT NULL DEFAULT 'SLOP',
    slop_per_carton integer      NOT NULL CHECK (slop_per_carton > 0),
    created_at      timestamp(6),
    updated_at      timestamp(6),
    deleted_at      timestamp(6)
);

CREATE TABLE m_location (
    id          uuid PRIMARY KEY,
    code        varchar(255) NOT NULL UNIQUE,
    description varchar(255),
    capacity    integer,
    created_at  timestamp(6),
    updated_at  timestamp(6),
    deleted_at  timestamp(6)
);

CREATE TABLE m_customer (
    id          uuid PRIMARY KEY,
    code        varchar(255) NOT NULL UNIQUE,
    name        varchar(255) NOT NULL,
    address     varchar(255),
    phone       varchar(255),
    created_at  timestamp(6),
    updated_at  timestamp(6),
    deleted_at  timestamp(6)
);

CREATE TABLE t_stock_entry (
    id                 uuid PRIMARY KEY,
    product_id         uuid        NOT NULL REFERENCES m_product (id),
    location_id        uuid        NOT NULL REFERENCES m_location (id),
    quantity_received  integer     NOT NULL CHECK (quantity_received > 0),
    quantity_remaining integer     NOT NULL,
    received_at        timestamp(6) NOT NULL,
    excise_year        integer,
    reference          varchar(255),
    created_by         uuid        NOT NULL REFERENCES m_user_account (id),
    created_at         timestamp(6),
    updated_at         timestamp(6),
    -- last line of defence against negative stock if application code is wrong
    CONSTRAINT ck_stock_entry_remaining CHECK (quantity_remaining >= 0 AND quantity_remaining <= quantity_received)
);

CREATE INDEX idx_stock_entry_fifo ON t_stock_entry (product_id, received_at, created_at) WHERE quantity_remaining > 0;
CREATE INDEX idx_stock_entry_location ON t_stock_entry (location_id);

CREATE TABLE t_delivery_note (
    id          uuid PRIMARY KEY,
    number      varchar(255) NOT NULL UNIQUE,
    customer_id uuid         NOT NULL REFERENCES m_customer (id),
    issued_at   timestamp(6) NOT NULL,
    note        varchar(255),
    created_by  uuid         NOT NULL REFERENCES m_user_account (id)
);

CREATE INDEX idx_delivery_note_customer ON t_delivery_note (customer_id);
CREATE INDEX idx_delivery_note_issued ON t_delivery_note (issued_at);

CREATE TABLE t_stock_movement (
    id               uuid PRIMARY KEY,
    stock_entry_id   uuid         NOT NULL REFERENCES t_stock_entry (id),
    type             varchar(255) NOT NULL,
    direction        varchar(255),
    quantity         integer      NOT NULL CHECK (quantity > 0),
    delivery_note_id uuid REFERENCES t_delivery_note (id),
    reason           varchar(255),
    reference        varchar(255),
    created_by       uuid         NOT NULL REFERENCES m_user_account (id),
    created_at       timestamp(6)
);

CREATE INDEX idx_stock_movement_entry ON t_stock_movement (stock_entry_id);
CREATE INDEX idx_stock_movement_created ON t_stock_movement (created_at);
CREATE INDEX idx_stock_movement_note ON t_stock_movement (delivery_note_id);

CREATE TABLE t_sequence (
    key   varchar(255) PRIMARY KEY,
    value bigint NOT NULL
);

-- Legacy role names from the pre-M1 schema (no-op on an empty database).
UPDATE m_user_account SET role = 'ROLE_SUPER_ADMIN' WHERE role = 'ROLE_ADMIN';
UPDATE m_user_account SET role = 'ROLE_STAFF' WHERE role = 'ROLE_USER';
