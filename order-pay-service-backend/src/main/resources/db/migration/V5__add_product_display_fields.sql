-- 套餐展示字段（前端 HANDOFF 6.1 方案 A）：展示文案只存在后端一处，前端不再另写一份。
--
-- kind       PLAN（套餐档位）或 ADDON（附加服务，不进档位对比表）
-- tier       档位 1 / 2 / 3，前端的档位样式只跟着它走；附加服务为 NULL
-- tagline    一句话定位
-- quota_text 用量说明，用人能理解的说法，不写 token 数；附加服务可为 NULL
-- features   功能清单，JSON 字符串数组，按显示顺序排列
--
-- 新列先带默认值，保证已有的任何商品行都能满足约束；默认是 ADDON，所以没对应上的商品不会混进档位表。
ALTER TABLE products
    ADD COLUMN kind       VARCHAR(20)  NOT NULL DEFAULT 'ADDON' AFTER currency,
    ADD COLUMN tier       INT          NULL                     AFTER kind,
    ADD COLUMN tagline    VARCHAR(200) NOT NULL DEFAULT ''      AFTER tier,
    ADD COLUMN quota_text VARCHAR(100) NULL                     AFTER tagline,
    ADD COLUMN features   JSON         NOT NULL DEFAULT (JSON_ARRAY()) AFTER quota_text,
    ADD CONSTRAINT ck_products_kind CHECK (kind IN ('PLAN', 'ADDON')),
    -- 套餐必须有档位，附加服务不能有档位
    ADD CONSTRAINT ck_products_tier CHECK (
        (kind = 'PLAN' AND tier BETWEEN 1 AND 3) OR (kind = 'ADDON' AND tier IS NULL)
    );

-- 按名称更新种子数据：id 取决于插入顺序，不可靠
UPDATE products
SET kind       = 'PLAN',
    tier       = 1,
    tagline    = '个人日常使用，先从轻量的问答开始',
    quota_text = '每天约 50 次对话',
    features   = JSON_ARRAY('标准模型', '单次对话约 8,000 字', '对话记录保留 30 天')
WHERE name = 'Starter Plan (monthly)';

UPDATE products
SET kind       = 'PLAN',
    tier       = 2,
    tagline    = '每天都离不开 AI 的个人用户',
    quota_text = '每天约 300 次对话',
    features   = JSON_ARRAY('标准模型和高级模型', '单次对话约 50,000 字', '上传文件和图片', '对话记录永久保留')
WHERE name = 'Pro Plan (monthly)';

UPDATE products
SET kind       = 'PLAN',
    tier       = 3,
    tagline    = '小团队共用一个账户',
    quota_text = '每人每天约 300 次对话',
    features   = JSON_ARRAY('包含 Pro 的全部功能', '团队共享项目空间', '统一账单', '优先处理工单')
WHERE name = 'Team Plan (monthly)';

UPDATE products
SET kind       = 'ADDON',
    tier       = NULL,
    tagline    = '一次视频会议，帮你把 AI 接进现有工作流程',
    quota_text = NULL,
    features   = JSON_ARRAY('1 对 1 视频会议，约 60 分钟', '按你的场景配置提示词和工作流', '会后提供书面总结')
WHERE name = 'Onboarding Session';
