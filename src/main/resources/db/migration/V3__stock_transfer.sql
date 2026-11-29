-- M6: two-step transfer between warehouses (ship, then receive).
-- Rows are never deleted; the only allowed change is SHIPPED -> RECEIVED with received_at/received_by.
CREATE TABLE t_stock_transfer (
    id                uuid PRIMARY KEY,
    number            varchar(255) NOT NULL UNIQUE,
    from_warehouse_id uuid         NOT NULL REFERENCES m_warehouse (id),
    to_warehouse_id   uuid         NOT NULL REFERENCES m_warehouse (id),
    status            varchar(255) NOT NULL,
    shipped_at        timestamp(6) NOT NULL,
    shipped_by        uuid         NOT NULL REFERENCES m_user_account (id),
    received_at       timestamp(6),
    received_by       uuid REFERENCES m_user_account (id),
    note              varchar(255),
    CONSTRAINT ck_stock_transfer_warehouses CHECK (from_warehouse_id <> to_warehouse_id)
);

CREATE INDEX idx_stock_transfer_status ON t_stock_transfer (status);
CREATE INDEX idx_stock_transfer_shipped ON t_stock_transfer (shipped_at);

ALTER TABLE t_stock_movement ADD COLUMN transfer_id uuid REFERENCES t_stock_transfer (id);
CREATE INDEX idx_stock_movement_transfer ON t_stock_movement (transfer_id);
