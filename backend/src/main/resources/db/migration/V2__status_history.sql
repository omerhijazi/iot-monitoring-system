CREATE TABLE device_status_history (
    id          BIGSERIAL PRIMARY KEY,
    device_id   UUID NOT NULL REFERENCES devices(id),
    status      VARCHAR(16) NOT NULL,
    changed_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_status_history_device_time ON device_status_history (device_id, changed_at);

-- Give existing devices a starting point
INSERT INTO device_status_history (device_id, status, changed_at)
SELECT id, status, COALESCE(last_seen_at, created_at) FROM devices;