-- M7: which warehouses a warehouse admin or staff member may write to.
-- Super admin and manager act on every warehouse and have no rows here.
CREATE TABLE m_user_warehouse (
    user_id      uuid NOT NULL REFERENCES m_user_account (id),
    warehouse_id uuid NOT NULL REFERENCES m_warehouse (id),
    PRIMARY KEY (user_id, warehouse_id)
);

-- Until now every operator could write everywhere; keep that for existing accounts.
INSERT INTO m_user_warehouse (user_id, warehouse_id)
SELECT u.id, w.id
FROM m_user_account u
         CROSS JOIN m_warehouse w
WHERE u.role IN ('ROLE_WAREHOUSE_ADMIN', 'ROLE_STAFF')
  AND u.deleted_at IS NULL
  AND w.deleted_at IS NULL;
