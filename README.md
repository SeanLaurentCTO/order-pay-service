# Order Pay Service

订单与支付系统：用户选商品下单，通过 Stripe Checkout 付款，后端以 Stripe Webhook 确认付款结果。

> 演示项目，只支持 Stripe **测试模式**，不会产生真实扣款。

## 仓库结构

本仓库同时包含**前端**和**后端**代码：

| 目录 | 内容 | 技术栈 | 说明文档 |
| --- | --- | --- | --- |
| [`order-pay-service-backend`](order-pay-service-backend) | 后端接口 | Java 21、Spring Boot 3.5、MySQL 8.4、Stripe | [后端 README](order-pay-service-backend/README.md) |
| [`order-pay-service-frontend`](order-pay-service-frontend) | 网页前端 | Vue 3、TypeScript、Vite、Element Plus | [前端 README](order-pay-service-frontend/README.md) |

## 主要功能

- 注册、登录
- 浏览商品，一次购买多种商品
- 查看、修改、取消自己的订单
- Stripe 付款，付款结果由 Webhook 确认
- 管理员查询所有订单（目前只有后端接口）

完整的功能列表见两个子目录的 README。

## 支付流程

```mermaid
sequenceDiagram
    participant U as 浏览器（前端）
    participant B as 后端
    participant S as Stripe
    U->>B: 创建订单（金额由后端计算）
    U->>B: 去支付
    B->>S: 创建支付页
    B-->>U: 支付页地址
    U->>S: 在 Stripe 页面付款
    S-->>U: 跳回付款结果页
    S->>B: Webhook 通知（带签名）
    B->>B: 验签、去重，订单改为已支付
    U->>B: 定时查询订单，直到已支付
```

跳回结果页不代表付款成功，只有通过签名校验的 Webhook 才会把订单改为已支付。

## 快速开始

需要 Docker、Node.js（22.18+ 或 24.12+）、[Stripe CLI](https://docs.stripe.com/stripe-cli) 和一个 Stripe 测试账号。

**1. 启动 Webhook 转发**，保持运行，并记下它打印的 `whsec_...`：

```sh
stripe login
stripe listen --forward-to localhost:8080/api/webhooks/stripe
```

**2. 启动后端和数据库：**

```sh
cd order-pay-service-backend
cp .env.example .env      # 按文件里的说明填写，包括上一步的 whsec_...
mkdir -p logs
docker compose up --build -d
```

**3. 启动前端：**

```sh
cd order-pay-service-frontend
npm install
npm run dev
```

打开 <http://localhost:5173>，注册账号后即可下单。付款时使用 Stripe 测试卡 `4242 4242 4242 4242`，有效期填任意未来日期，CVC 任意。

## 尚未完成

- 管理后台页面（后端接口已完成）
- 前端的 Docker 部署
- GitHub Actions 持续集成
- 大数据量性能测试
