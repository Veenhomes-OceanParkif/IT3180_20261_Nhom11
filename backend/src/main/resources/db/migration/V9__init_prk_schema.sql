-- PRK schema: vehicle management plus existing mapped registration/card entities.
-- MySQL 8 / Flyway. V1-V8 remain unchanged.
CREATE TABLE prk_vehicles (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    unit_id BIGINT NOT NULL,
    plate_number VARCHAR(20) NOT NULL,
    vehicle_type_code VARCHAR(30) NOT NULL,
    brand VARCHAR(100),
    color VARCHAR(50),
    status VARCHAR(20) NOT NULL,
    active_plate_key VARCHAR(20),
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_prk_active_plate UNIQUE (active_plate_key),
    CONSTRAINT chk_prk_vehicle_status CHECK (status IN ('ACTIVE','INACTIVE')),
    CONSTRAINT chk_prk_active_plate CHECK (
       (status = 'ACTIVE' AND active_plate_key IS NOT NULL AND active_plate_key = UPPER(plate_number))
       OR (status = 'INACTIVE' AND active_plate_key IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_prk_vehicle_unit ON prk_vehicles(unit_id);
CREATE INDEX idx_prk_vehicle_plate ON prk_vehicles(plate_number);
CREATE INDEX idx_prk_vehicle_status ON prk_vehicles(status);

CREATE TABLE prk_vehicle_details_histories (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    vehicle_id BIGINT NOT NULL,
    unit_id BIGINT NOT NULL,
    plate_number VARCHAR(20) NOT NULL,
    vehicle_type_code VARCHAR(30) NOT NULL,
    brand VARCHAR(100),
    color VARCHAR(50),
    effective_on DATE NOT NULL,
    changed_by BIGINT NOT NULL,
    changed_by_username VARCHAR(50) NOT NULL,
    reason VARCHAR(500),
    recorded_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_prk_details_vehicle FOREIGN KEY (vehicle_id) REFERENCES prk_vehicles(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_prk_vehicle_details_as_of ON prk_vehicle_details_histories(vehicle_id,effective_on,id);

CREATE TABLE prk_status_histories (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    target_type VARCHAR(30) NOT NULL,
    target_id BIGINT NOT NULL,
    vehicle_id BIGINT NOT NULL,
    previous_status VARCHAR(20),
    new_status VARCHAR(20) NOT NULL,
    effective_on DATE NOT NULL,
    reason VARCHAR(500),
    changed_by BIGINT NOT NULL,
    changed_by_username VARCHAR(50) NOT NULL,
    recorded_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_prk_status_vehicle FOREIGN KEY (vehicle_id) REFERENCES prk_vehicles(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_prk_history_target ON prk_status_histories(target_type,target_id,effective_on);
CREATE INDEX idx_prk_history_vehicle ON prk_status_histories(vehicle_id,effective_on);

-- Already-mapped entities need tables even before Phase 2/3,
-- because the production Spring profile validates all entities at startup.
CREATE TABLE prk_vehicle_registrations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    vehicle_id BIGINT NOT NULL,
    unit_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    submitted_by BIGINT NOT NULL,
    reviewed_by BIGINT,
    reviewed_at DATETIME(6),
    rejection_reason VARCHAR(500),
    effective_from DATE,
    effective_to DATE,
    cancelled_by BIGINT,
    cancelled_at DATETIME(6),
    cancellation_reason VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_prk_reg_vehicle FOREIGN KEY (vehicle_id) REFERENCES prk_vehicles(id) ON DELETE RESTRICT,
    CONSTRAINT chk_prk_reg_status CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_prk_registration_vehicle ON prk_vehicle_registrations(vehicle_id);
CREATE INDEX idx_prk_registration_status ON prk_vehicle_registrations(status);

CREATE TABLE prk_parking_cards (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    card_number VARCHAR(50) NOT NULL UNIQUE,
    vehicle_id BIGINT NOT NULL,
    registration_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    issued_at DATETIME(6) NOT NULL,
    issued_by BIGINT NOT NULL,
    replaces_card_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_prk_card_vehicle FOREIGN KEY (vehicle_id) REFERENCES prk_vehicles(id) ON DELETE RESTRICT,
    CONSTRAINT fk_prk_card_reg FOREIGN KEY (registration_id) REFERENCES prk_vehicle_registrations(id) ON DELETE RESTRICT,
    CONSTRAINT fk_prk_card_previous FOREIGN KEY (replaces_card_id) REFERENCES prk_parking_cards(id) ON DELETE RESTRICT,
    CONSTRAINT chk_prk_card_status CHECK (status IN ('ISSUED','REVOKED','LOST','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_prk_card_vehicle ON prk_parking_cards(vehicle_id);
CREATE INDEX idx_prk_card_registration ON prk_parking_cards(registration_id);
