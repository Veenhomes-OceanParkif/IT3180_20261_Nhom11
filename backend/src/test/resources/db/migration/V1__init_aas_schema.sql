-- ============================================================
-- V1__init_aas_schema.sql (H2 compatible for testing)
-- Uses MODE=MySQL in H2 connection string
-- ============================================================

CREATE TABLE IF NOT EXISTS user_accounts (
    id                   BIGINT          NOT NULL AUTO_INCREMENT,
    username             VARCHAR(50)     NOT NULL,
    password_hash        VARCHAR(255)    NOT NULL,
    full_name            VARCHAR(150)    NOT NULL,
    phone                VARCHAR(20),
    email                VARCHAR(150),
    role                 VARCHAR(30)     NOT NULL,
    status               VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',
    must_change_password BOOLEAN         NOT NULL DEFAULT TRUE,
    failed_login_count   INT             NOT NULL DEFAULT 0,
    locked_until         TIMESTAMP(6),
    last_login_at        TIMESTAMP(6),
    employee_id          BIGINT,
    created_at           TIMESTAMP(6)    NOT NULL,
    updated_at           TIMESTAMP(6)    NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (username),
    UNIQUE (employee_id)
);

CREATE INDEX IF NOT EXISTS idx_user_accounts_role ON user_accounts (role);
CREATE INDEX IF NOT EXISTS idx_user_accounts_status ON user_accounts (status);

CREATE TABLE IF NOT EXISTS audit_logs (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    actor_id        BIGINT,
    actor_username  VARCHAR(50)     NOT NULL,
    actor_role      VARCHAR(30),
    action_type     VARCHAR(50)     NOT NULL,
    target_type     VARCHAR(50),
    target_id       VARCHAR(100),
    details         CLOB,
    client_ip       VARCHAR(45),
    created_at      TIMESTAMP(6)    NOT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_created_at ON audit_logs (created_at);
CREATE INDEX IF NOT EXISTS idx_audit_logs_actor_username ON audit_logs (actor_username);
CREATE INDEX IF NOT EXISTS idx_audit_logs_action_type ON audit_logs (action_type);
