CREATE TABLE outbound_actions (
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
  CONSTRAINT uq_outbound_actions_owner_channel_key
    UNIQUE (requesting_owner, channel, idempotency_key)
);

CREATE INDEX idx_outbound_actions_message_id
  ON outbound_actions (message_id);

CREATE INDEX idx_outbound_actions_state_created_at
  ON outbound_actions (state, created_at);
