-- 支付记录。一个订单可以有多条：支付页过期后再次发起支付，会生成新的一条。
CREATE TABLE payments (
                          id                BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
                          order_id          BIGINT        NOT NULL,
                          status            VARCHAR(20)   NOT NULL,             -- CREATED / OPEN / PAID / EXPIRED / FAILED
                          amount            BIGINT        NOT NULL,             -- 创建时的订单金额快照，单位：分
                          currency          VARCHAR(3)    NOT NULL,
    -- Stripe 的 id 区分大小写，用 utf8mb4_bin 按字节比较
                          stripe_session_id VARCHAR(255)  COLLATE utf8mb4_bin NULL,  -- cs_test_...，调用 Stripe 成功后填写
                          checkout_url      VARCHAR(2048) NULL,                 -- 支付页链接，比较长
                          expires_at        DATETIME(6)   NULL,                 -- 支付页过期时间
                          payment_intent_id VARCHAR(255)  COLLATE utf8mb4_bin NULL,  -- pi_...，付款成功后由 Webhook 填写
                          created_at        DATETIME(6)   NOT NULL,
                          updated_at        DATETIME(6)   NOT NULL,
                          CONSTRAINT ck_payments_amount  CHECK (amount > 0),
    -- 唯一约束允许多个 NULL：还没拿到 session id 的 CREATED 记录可以同时存在
                          CONSTRAINT uk_payments_session UNIQUE (stripe_session_id),
                          CONSTRAINT fk_payments_order   FOREIGN KEY (order_id) REFERENCES orders (id),
    -- 查询"某订单当前有效的支付"时使用；最左列是 order_id，外键也能用它，MySQL 不会再单独建索引
                          INDEX idx_payments_order_status (order_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;