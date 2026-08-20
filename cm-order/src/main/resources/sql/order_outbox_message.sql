CREATE TABLE IF NOT EXISTS order_outbox_message (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    exchange_name VARCHAR(128) NOT NULL,
    routing_key VARCHAR(128) NOT NULL,
    payload TEXT NOT NULL,
    payload_type VARCHAR(32) NOT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    max_retry_count INT NOT NULL DEFAULT 5,
    next_retry_time DATETIME NOT NULL,
    last_error VARCHAR(512) NULL,
    create_time DATETIME NOT NULL,
    update_time DATETIME NOT NULL,
    sent_time DATETIME NULL,
    KEY idx_order_outbox_status_next_retry (status, next_retry_time)
);
