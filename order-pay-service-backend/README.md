# 后端：订单与支付接口

Java 21 + Spring Boot 3.5 + MySQL 8.4 + Stripe Checkout（测试模式）。整个项目的介绍和快速开始见[根目录 README](../README.md)。

## 功能列表

### 用户与权限
- 邮箱注册、登录，密码用 BCrypt 哈希保存
- JWT 鉴权（HS256，有效期 30 分钟），服务端无状态
- 两种角色：普通用户（USER）和管理员（ADMIN）
- 启动时可以按配置自动创建管理员账号

### 商品
- 查询在售商品，不需要登录

### 订单
- 创建订单，一个订单可以包含多种商品
- 金额由服务端按数据库价格计算，不接受客户端传来的金额
- 保存下单时的商品名和单价，以后改价不影响旧订单
- 分页查询自己的订单，可以按状态筛选；访问别人的订单返回 404
- 修改待支付的订单，用版本号防止覆盖别人的修改（冲突返回 409）
- 取消待支付的订单，重复取消结果不变
- 修改或取消前，先让未完成的 Stripe 支付页失效

### 支付
- 创建 Stripe 支付页；支付页没过期时重复请求，返回同一个页面
- 重新创建支付页前先向 Stripe 核实，避免 Webhook 丢失时重复收款
- Webhook 校验 Stripe 签名
- 两层防重复：事件编号去重，订单只在"待支付"时才更新为已支付
- 启动时检查密钥，不是 `sk_test_` 开头就拒绝启动

### 管理员
- 查询所有订单，可以按状态、用户、订单号和时间范围筛选
- 查看任意订单的详情和支付记录

### 运维
- Flyway 管理数据库结构
- 错误统一返回 ProblemDetail 格式
- Swagger 接口文档
- Docker 镜像（非 root 用户运行）和 Compose 一键启动，带健康检查
- 容器内日志按日期和启动次数命名，文件过大时自动切分

## 接口

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 公开 | 注册 |
| POST | `/api/auth/login` | 公开 | 登录，返回 token |
| GET | `/api/users/me` | 登录 | 当前用户 |
| GET | `/api/products` | 公开 | 在售商品 |
| POST | `/api/orders` | 登录 | 创建订单 |
| GET | `/api/orders` | 登录 | 我的订单（分页） |
| GET | `/api/orders/{id}` | 登录 | 订单详情 |
| PUT | `/api/orders/{id}` | 登录 | 修改订单 |
| DELETE | `/api/orders/{id}` | 登录 | 取消订单（不删除数据） |
| POST | `/api/orders/{id}/checkout` | 登录 | 创建或返回支付页 |
| GET | `/api/admin/orders` | 管理员 | 查询所有订单 |
| GET | `/api/admin/orders/{id}` | 管理员 | 订单和支付详情 |
| POST | `/api/webhooks/stripe` | Stripe 签名 | 接收 Stripe 通知 |
| GET | `/actuator/health` | 公开 | 健康检查 |

启动后可以在 <http://localhost:8080/swagger-ui.html> 查看和调试。

## 配置

复制 `.env.example` 为 `.env` 再填写。`.env` 已被 git 忽略，不要提交。

| 变量 | 必填 | 说明 |
| --- | --- | --- |
| `MYSQL_PASSWORD` | 是 | 应用连接数据库的密码 |
| `MYSQL_ROOT_PASSWORD` | Compose 需要 | MySQL 的 root 密码，应用不使用 |
| `JWT_SECRET` | 是 | 至少 32 字节，可以用 `openssl rand -hex 32` 生成 |
| `STRIPE_SECRET_KEY` | 是 | 测试密钥，`sk_test_` 开头 |
| `STRIPE_WEBHOOK_SECRET` | 是 | 运行 `stripe listen` 时打印的 `whsec_...` |
| `ADMIN_EMAIL`、`ADMIN_PASSWORD` | 否 | 启动时自动创建的管理员 |
| `FRONTEND_URL` | 否 | 付款后跳回的前端地址，默认 `http://localhost:5173`；目前只在本地运行时生效，Compose 没有传入 |

## 运行

**Docker Compose（推荐）：** 同时启动 MySQL（宿主机端口 3307）和应用（端口 8080）。

```sh
mkdir -p logs
docker compose up --build -d
docker compose ps        # 两个服务都应显示 healthy
```

**本地运行：** 需要 Java 21，数据库用 Compose 里的 MySQL。

先在 `.env` 里加上：

```properties
MYSQL_PORT=3307
MYSQL_USER=orderpay
```

再执行：

```sh
docker compose up -d mysql
./mvnw spring-boot:run        # Windows：.\mvnw.cmd spring-boot:run
```

## 测试

```sh
./mvnw test      # 单元测试，不需要 Docker
./mvnw verify    # 另外运行集成测试，需要 Docker（Testcontainers）和已填写的 .env
```

自动化测试目前只覆盖 JWT 配置和注册登录，订单和支付流程是手动验证的。

## 代码结构

```
src/main/java/dev/orderpay/
├─ controller/   接口
├─ service/      业务逻辑
├─ gateway/      调用 Stripe
├─ dao/          数据库访问
├─ entity/       数据库实体
├─ request/      请求参数
├─ response/     返回数据
├─ exception/    异常和统一错误处理
├─ config/       安全、JWT、Stripe、接口文档配置
└─ runner/       启动时创建管理员
src/main/resources/db/migration/   Flyway 脚本
```
