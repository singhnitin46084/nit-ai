CREATE DATABASE IF NOT EXISTS nit_ai
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE nit_ai;

CREATE TABLE IF NOT EXISTS messages (
  id BIGINT NOT NULL AUTO_INCREMENT,
  sender VARCHAR(100) NOT NULL,
  channel VARCHAR(50) NOT NULL,
  message_text TEXT NOT NULL,
  draft TEXT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS activity_events (
  id BIGINT NOT NULL AUTO_INCREMENT,
  message_id BIGINT NULL,
  event_type VARCHAR(40) NOT NULL,
  outcome VARCHAR(16) NOT NULL,
  correlation_id VARCHAR(36) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  INDEX idx_activity_events_created_at (created_at, id),
  INDEX idx_activity_events_message_id (message_id)
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS outbound_actions (
  id BIGINT NOT NULL AUTO_INCREMENT,
  message_id BIGINT NOT NULL,
  channel VARCHAR(16) NOT NULL,
  requesting_owner VARCHAR(255) NOT NULL,
  idempotency_key VARCHAR(128) NOT NULL,
  state VARCHAR(16) NOT NULL,
  provider_reference VARCHAR(64) NULL,
  failure_code VARCHAR(40) NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  reconciled_at DATETIME NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_outbound_actions_owner_channel_key
    (requesting_owner, channel, idempotency_key),
  INDEX idx_outbound_actions_message_id (message_id),
  INDEX idx_outbound_actions_state_created_at (state, created_at)
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS local_accounts (
  id BIGINT NOT NULL AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL,
  display_name VARCHAR(120) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_local_accounts_username (username)
) ENGINE=InnoDB
  DEFAULT CHARACTER SET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;
