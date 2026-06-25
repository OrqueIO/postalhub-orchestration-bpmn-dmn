CREATE TABLE IF NOT EXISTS processed_messages (
    id BIGSERIAL PRIMARY KEY,
    message_id VARCHAR(36) NOT NULL UNIQUE,
    shipment_id VARCHAR(50) NOT NULL,
    action VARCHAR(20) NOT NULL,
    success BOOLEAN NOT NULL,
    result VARCHAR(500),
    processed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_shipment_id ON processed_messages(shipment_id);
