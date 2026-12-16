-- 已收到的 Stripe Webhook 事件，用于去重（第一层幂等）。
-- event_id 是主键：同一个事件无论推送多少次，表里只会有一行。
CREATE TABLE stripe_events (
                               event_id    VARCHAR(255) COLLATE utf8mb4_bin NOT NULL PRIMARY KEY,  -- evt_...，区分大小写
                               type        VARCHAR(100) NOT NULL,                                  -- 例如 checkout.session.completed
                               received_at DATETIME(6)  NOT NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

