-- M5: more than one warehouse. Existing racks and delivery notes move to one default warehouse,
-- so a single-warehouse installation behaves exactly as before.
CREATE TABLE m_warehouse (
    id          uuid PRIMARY KEY,
    code        varchar(20)  NOT NULL UNIQUE,
    name        varchar(255) NOT NULL,
    address     varchar(255),
    created_at  timestamp(6),
    updated_at  timestamp(6),
    deleted_at  timestamp(6)
);

INSERT INTO m_warehouse (id, code, name, created_at, updated_at)
VALUES (gen_random_uuid(), 'GDG-01', 'Gudang Utama', now(), now());

ALTER TABLE m_location ADD COLUMN warehouse_id uuid REFERENCES m_warehouse (id);
UPDATE m_location SET warehouse_id = (SELECT id FROM m_warehouse WHERE code = 'GDG-01');
ALTER TABLE m_location ALTER COLUMN warehouse_id SET NOT NULL;

-- Rack codes become unique per warehouse: two warehouses may both have rack A-01-01-1.
ALTER TABLE m_location DROP CONSTRAINT m_location_code_key;
ALTER TABLE m_location ADD CONSTRAINT uq_location_warehouse_code UNIQUE (warehouse_id, code);

-- The only UPDATE ever run on the append-only delivery note table.
ALTER TABLE t_delivery_note ADD COLUMN warehouse_id uuid REFERENCES m_warehouse (id);
UPDATE t_delivery_note SET warehouse_id = (SELECT id FROM m_warehouse WHERE code = 'GDG-01');
ALTER TABLE t_delivery_note ALTER COLUMN warehouse_id SET NOT NULL;

CREATE INDEX idx_delivery_note_warehouse ON t_delivery_note (warehouse_id);
