-- FIN-owned price scope and immutable-at-business-level vehicle charge snapshots.
-- Preserve all V1..V9 migrations and existing financial records.
ALTER TABLE fee_policies ADD COLUMN vehicle_type_code VARCHAR(30) NULL;
ALTER TABLE fee_policies ADD CONSTRAINT chk_fee_policy_vehicle_type
    CHECK (vehicle_type_code IS NULL OR
           (vehicle_type_code IN ('MOTORBIKE', 'CAR') AND calculation_method = 'PER_VEHICLE'));

-- Extend the canonical FIN table (main's V8); existing FIN snapshots remain valid.
ALTER TABLE charge_items ADD COLUMN fee_policy_id BIGINT NULL;
ALTER TABLE charge_items ADD CONSTRAINT fk_charge_item_fee_policy
    FOREIGN KEY (fee_policy_id) REFERENCES fee_policies(id) ON DELETE RESTRICT;
