CREATE TABLE IF NOT EXISTS stock_reservation (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    dish_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    status TINYINT NOT NULL,
    create_time DATETIME NOT NULL,
    update_time DATETIME NOT NULL,
    UNIQUE KEY uk_stock_reservation_order_dish (order_id, dish_id),
    KEY idx_stock_reservation_order_status (order_id, status)
);
