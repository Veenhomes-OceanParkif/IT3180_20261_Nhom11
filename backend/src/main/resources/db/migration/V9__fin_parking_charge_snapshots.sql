-- FIN-owned price scope and immutable-at-business-level vehicle charge snapshots.
-- Preserve all V1..V8 migrations and existing financial records.
ALTER TABLE fee_policies ADD COLUMN vehicle_type_code VARCHAR(30) NULL;
ALTER TABLE fee_policies ADD CONSTRAINT chk_fee_policy_vehicle_type
    CHECK (vehicle_type_code IS NULL OR
           (vehicle_type_code IN ('MOTORBIKE', 'CAR') AND calculation_method = 'PER_VEHICLE'));

CREATE TABLE parking_charge_items (
    charge_id BIGINT NOT NULL,
    vehicle_id BIGINT NOT NULL,
    registration_id BIGINT NOT NULL,
    plate_number VARCHAR(20) NOT NULL,
    vehicle_type_code VARCHAR(30) NOT NULL,
    fee_policy_id BIGINT NOT NULL,
    unit_price_snapshot DECIMAL(15,2) NOT NULL,
    amount_due DECIMAL(15,2) NOT NULL,
    PRIMARY KEY (charge_id, vehicle_id),
    CONSTRAINT fk_parking_item_charge FOREIGN KEY (charge_id) REFERENCES household_charges(id) ON DELETE RESTRICT,
    CONSTRAINT fk_parking_item_policy FOREIGN KEY (fee_policy_id) REFERENCES fee_policies(id) ON DELETE RESTRICT,
    CONSTRAINT chk_parking_item_amount CHECK (unit_price_snapshot >= 0 AND amount_due = unit_price_snapshot)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
