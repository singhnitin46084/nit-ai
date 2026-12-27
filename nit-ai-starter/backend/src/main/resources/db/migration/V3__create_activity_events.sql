CREATE TABLE activity_events (
  id BIGINT NOT NULL AUTO_INCREMENT,
  message_id BIGINT NULL,
  event_type VARCHAR(40) NOT NULL,
  outcome VARCHAR(16) NOT NULL,
  correlation_id VARCHAR(36) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);

CREATE INDEX idx_activity_events_created_at
  ON activity_events (created_at, id);

CREATE INDEX idx_activity_events_message_id
  ON activity_events (message_id);
