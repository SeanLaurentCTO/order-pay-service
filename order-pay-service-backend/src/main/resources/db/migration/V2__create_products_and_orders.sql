CREATE TABLE products (
                          id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
                          name       VARCHAR(100) NOT NULL,
                          price      BIGINT       NOT NULL,              -- 单位：分
                          currency   VARCHAR(3)   NOT NULL,              -- 例如 USD
                          active     BOOLEAN      NOT NULL DEFAULT TRUE, -- 下架的商品不能购买
                          created_at DATETIME(6)  NOT NULL,
                          CONSTRAINT ck_products_price CHECK (price > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE orders (
                        id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
                        order_no     VARCHAR(32)  NOT NULL,
                        user_id      BIGINT       NOT NULL,
                        status       VARCHAR(20)  NOT NULL,            -- PENDING / PAID / CANCELLED
                        total_amount BIGINT       NOT NULL,            -- 单位：分
                        currency     VARCHAR(3)   NOT NULL,
                        note         VARCHAR(500) NULL,
                        created_at   DATETIME(6)  NOT NULL,
                        updated_at   DATETIME(6)  NOT NULL,
                        paid_at      DATETIME(6)  NULL,                -- M3 支付成功时填写
                        version      BIGINT       NOT NULL DEFAULT 0,  -- 防止并发修改，第 7 步讲
                        CONSTRAINT uk_orders_order_no UNIQUE (order_no),
                        CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users (id),
                        INDEX idx_orders_user_created (user_id, created_at, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE order_items (
                             id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
                             order_id     BIGINT       NOT NULL,
                             product_id   BIGINT       NOT NULL,
                             product_name VARCHAR(100) NOT NULL,            -- 下单时的商品名快照
                             unit_price   BIGINT       NOT NULL,            -- 下单时的单价快照
                             quantity     INT          NOT NULL,
                             line_amount  BIGINT       NOT NULL,            -- unit_price × quantity
                             CONSTRAINT ck_order_items_quantity CHECK (quantity > 0),
                             CONSTRAINT uk_order_items_product UNIQUE (order_id, product_id),
                             CONSTRAINT fk_order_items_order   FOREIGN KEY (order_id)   REFERENCES orders (id),
                             CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

INSERT INTO products (name, price, currency, created_at) VALUES
                                                             ('Starter Plan (monthly)',  1900, 'USD', UTC_TIMESTAMP(6)),
                                                             ('Pro Plan (monthly)',      4900, 'USD', UTC_TIMESTAMP(6)),
                                                             ('Team Plan (monthly)',    19900, 'USD', UTC_TIMESTAMP(6)),
                                                             ('Onboarding Session',      9900, 'USD', UTC_TIMESTAMP(6));