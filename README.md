# 影院选座购票微服务系统

一个可完整运行的影院在线选座购票系统：Spring Boot 3 微服务后端 + Vue 3 前端。

项目重点不是 CRUD，而是把**座位并发、订单状态机、支付回调幂等、超时关单、退款补偿、事件通知**做成可验证的闭环；所有测试结果都来自实际执行（见 [docs/测试记录.md](docs/测试记录.md)）。

> 这是求职作品集项目，按单机演示规模设计，不是生产系统。刻意的范围取舍见 [docs/adr/](docs/adr/README.md)。

**在线演示**：<http://47.96.12.137>（阿里云 2 核 4 GB ECS，单机 Docker Compose，演示期至 2027-01，随时可能下线）

- 部署拓扑：`docker-compose.server.yml`，共 9 个容器；不含 Nacos、Caddy，web（Nginx）直接发布 80 端口，`/api` 反向代理到 gateway。
- 账号：可自行注册；管理端账号需按 [第 5 节](#5-管理员账号) 改数据库角色后重新登录。
- 当前为 IP + HTTP 明文访问，未配置域名与 HTTPS（见 [工程取舍](#工程取舍trade-offs)）。

## 项目描述

影院选座购票系统：5 个 Spring Boot 微服务 + Vue 3 前端，覆盖选座、下单、模拟支付、订单核销、退款补偿与站内通知的完整链路，已在 2 核 4 GB 云服务器上以 Docker Compose 单机运行。

- **技术栈**：Spring Boot、Spring Cloud Alibaba、MySQL、Redis、RabbitMQ、Nacos、Vue 3、Docker Compose。
- **座位并发**：MySQL 唯一索引兜底 + Redis Lua 预锁，100 线程抢同一座位仅 1 单成功。
- **订单支付**：6 状态条件更新，非法转移返回 409；Outbox + RabbitMQ 自动退款补偿。
- **全栈交付**：JWT/RBAC 与限流降级；Vue 3 前端联调；Docker Compose 部署，Playwright 17 项断言。

## 目录

- [项目描述](#项目描述)
- [1. 架构与模块](#1-架构与模块)
- [2. 技术栈](#2-技术栈)
- [工程取舍（Trade-offs）](#工程取舍trade-offs)
- [3. 前置条件](#3-前置条件)
- [4. 从零启动](#4-从零启动)
- [5. 管理员账号](#5-管理员账号)
- [6. 演示流程](#6-演示流程)
- [7. 测试与验证](#7-测试与验证)
- [8. 配置项](#8-配置项)
- [9. 端口与健康检查](#9-端口与健康检查)
- [10. 已知边界与文档](#10-已知边界与文档)

## 1. 架构与模块

```text
Vue 3 + Vite (127.0.0.1:5173)
        │  /api 代理
        ▼
cinema-gateway (8080)
  JWT 校验 / 剥离并注入身份头 / 管理员鉴权 / Redis 令牌桶限流 / CORS
        │
 ┌──────┼───────────────┬──────────────────┐
 ▼      ▼               ▼                  ▼
cinema-auth   cinema-movie      cinema-order        cinema-notification
   8081          8082              8083                    8084
    │             │                 │  │                    │
cinema_auth   cinema_movie     cinema_order Redis      cinema_notification
                                  │  │
                                  │  └── Feign ──► cinema-movie（场次/座位）
                                  └── RabbitMQ topic exchange cinema.events ──► notification

Nacos 8848（可选）：服务注册发现 + 共享配置 cinema-common.yaml
```

| 模块 | 职责 |
|---|---|
| `cinema-common` | 统一返回体 `Result`、错误码、业务异常、JWT 工具 |
| `cinema-gateway` | 路由、JWT 鉴权、身份头清洗、管理员角色校验、限流、CORS |
| `cinema-auth` | 注册、登录、签发 JWT（HS384）、`/me` |
| `cinema-movie` | 影片/影厅/场次/座位图；管理端影片、影厅、场次维护 |
| `cinema-order` | 座位图、下单、座位锁、模拟支付、回调、超时关单、退款、Outbox 投递 |
| `cinema-notification` | 消费订单事件、站内通知、未读数、已读、死信队列 |
| `cinema-web` | 5 个页面：登录、影片列表/场次、选座、我的订单、管理端 |

核心机制：

- **不超卖**：`seat_occupancy` 的 `uk_screening_seat` 唯一索引是事实来源；Redis Lua 只做 11 分钟预锁，Redis 不可用时自动落回数据库唯一索引。
- **状态机**：`PENDING_PAYMENT → PAID / CLOSED`，`PAID → REFUNDING / USED`，`CLOSED → REFUNDING`，`REFUNDING → REFUNDED`；全部使用带 `WHERE status=...` 的条件更新，非法转移返回 409。
- **支付幂等**：模拟支付回调使用 HMAC-SHA256 签名，`payment_record.uk_out_trade_no` + 条件更新保证重放只生效一次。
- **最终一致**：订单本地事务写 `outbox_event`，每 3 秒中继到 RabbitMQ；通知端以 `uk_event_user(event_id,user_id)` 去重，失败消息进入死信队列。
- **补偿**：关单后支付的订单自动进入 `REFUNDING`，退款补偿任务每 10 秒重试直至 `REFUNDED` 并释放座位。

## 工程取舍（Trade-offs）

每一行都是「选了 A，放弃了 B」，理由落在可验证的机制上；架构级决策另有 ADR 记录。

| 主题 | 选择 | 放弃 / 代价 | 理由 |
|---|---|---|---|
| 服务拆分 | 按业务边界拆 5 个服务 + 1 个公共模块，每服务独立库 | 跨服务查询要调接口或冗余字段，运维成本高于单体 | 目标是把分布式场景（并发、幂等、最终一致）做成可验证的闭环（[ADR-0004](docs/adr/0004-database-per-service.md)） |
| 分布式事务 | 本地事务 + Outbox（3 秒中继）+ 补偿任务 | 只保证最终一致，存在秒级延迟；需处理重复投递 | 不引入 Seata 类中间件，2C4G 单机扛不住额外组件（[ADR-0002](docs/adr/0002-no-seata-outbox-compensation.md)） |
| 座位锁 | `seat_occupancy.uk_screening_seat` 唯一索引为事实来源，Redis Lua 仅做 11 分钟预锁 | Redis 与数据库之间需要兜底与对账逻辑 | Redis 停机时下单自动落回数据库唯一索引，不超卖优先于性能（[ADR-0001](docs/adr/0001-seat-locking-db-unique-index.md)） |
| 支付 | 模拟渠道：HMAC-SHA256 签名 + 600 秒时间窗 + `uk_out_trade_no` 幂等 | 不接真实支付，不处理渠道对账与异步退款通知 | 演示重点在回调幂等与状态机，而非渠道接入（[ADR-0003](docs/adr/0003-mock-payment.md)） |
| 订单一致性 | 全部状态转移走 `WHERE status=...` 条件更新 | 非法转移直接 409，不做自动纠正 | 让并发与重放问题在数据库层暴露，而不是靠应用层 if 判断掩盖 |
| 部署 | 单机 Docker Compose（公网用 `docker-compose.server.yml`） | 无 K8s、无多实例、无滚动发布；镜像由宿主机 Maven 构建 | 2 核 4 GB 预算内跑完整链路，容器内存限额 + 2 GB swap（[ADR-0007](docs/adr/0007-docker-compose-deployment.md)） |
| 服务发现 | 公网部署关闭 Nacos（`NACOS_ENABLED=false`），改静态地址 | 扩缩容需改配置重启；失去配置中心 | 每省一个 JVM 约 300 MB 内存，2C4G 上 Nacos 的收益小于成本 |
| 入口与证书 | Nginx 直接发布 80 端口，IP 访问，不部署 Caddy | 无域名、无 HTTPS，浏览器会提示不安全 | 无域名场景下 Caddy 无法签发证书；演示不做账号体系以外的敏感数据 |
| 观测与测试 | 健康检查 + 结构化日志 + 脚本化验证（并发、E2E、UI 冒烟） | 无 Prometheus/Grafana/链路追踪，无 CI/CD | 单实例演示，脚本产出的数字可直接写进测试记录（[docs/测试记录.md](docs/测试记录.md)） |

## 2. 技术栈

| 类别 | 选型 |
|---|---|
| 后端 | JDK 17、Spring Boot 3.2.9、Spring Cloud 2023.0.3、Spring Cloud Alibaba 2023.0.3.2 |
| 数据访问 | MyBatis-Plus 3.5.7、MySQL 8.0 |
| 网关 | Spring Cloud Gateway（WebFlux） |
| 认证 | jjwt 0.12.6（HS384） |
| 服务调用 | OpenFeign（connect 2s / read 3s） |
| 消息 | RabbitMQ 4.x（topic exchange、手动 ack、DLQ） |
| 缓存 | Redis 7（Lua 令牌桶限流、座位预锁） |
| 注册/配置 | Nacos 2.3.2（可选；`tools/nacos` 已内置） |
| 前端 | Vue 3.5、Vite 5.4、Element Plus 2.9、vue-router 4、axios 1.7 |
| 测试 | Python 3 标准库脚本、playwright-core + 系统 Edge |
| 部署 | Docker Compose、Nginx、Ubuntu 26.04（阿里云 ECS 2C4G，5 Mbps 按流量） |

## 3. 前置条件

以下为实际验证过的环境（Windows 11）：

| 依赖 | 版本 | 默认地址 |
|---|---|---|
| JDK | 17 | `JAVA_HOME` 已配置 |
| Maven | 3.9+ | `mvn` 在 PATH |
| Node.js | 18+（实测 24.18.0） | `node` 在 PATH |
| MySQL | 8.0.39 | `127.0.0.1:3306`，默认 `root/123456` |
| Redis | 7.0.11 | `127.0.0.1:6379`，无密码 |
| RabbitMQ | 4.3.5 | `127.0.0.1:5672`，`guest/guest` |
| Nacos | 2.3.2 | `127.0.0.1:8848`，本项目 `tools/nacos` 自带 |
| Docker Desktop（可选） | 4.98.0（Engine 29.9.2 / Compose v5.6.1 / WSL 2.7.14） | 仅 Docker Compose 模式需要 |

数据库账号密码在各服务 `application.yml` 中默认为 `root/123456`。如本机不同，启动前设置环境变量
`SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD`（Spring Boot 会自动覆盖）。

## 4. 从零启动

启动方式二选一：**Windows 原生进程**（4.1–4.5）或 **Docker Compose**（4.6）。不要同时启动两套，
服务端口会冲突。

### 4.1 导入数据库

在项目根目录执行（`mysql` 不在 PATH 时用完整路径，例如
`"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"`）：

```bat
mysql -uroot -p < sql\V1__schema.sql
mysql -uroot -p < sql\V2__seed.sql
```

- `V1__schema.sql`：创建 `cinema_auth`、`cinema_movie`、`cinema_order`、`cinema_notification` 四个库及全部表、索引。
- `V2__seed.sql`：3 部影片、3 个影厅（80/48/30 座）、8 个场次（基于导入当天 `CURDATE()` 生成）。
- 种子数据**不包含管理员账号**，管理员创建见 [第 5 节](#5-管理员账号)。
- 示例场次会随日期推移过期；若全部场次已开场，请在管理端新建未来场次（或重新建库导入）。
  测试脚本会自动选择「6 分钟后开场且有可用座位」的场次。

### 4.2 启动外部依赖

1. **Redis**：本目录自带 `tools\redis`，执行 `tools\redis\redis-server.exe tools\redis\redis.conf`；
   `scripts\start-all.ps1` 会在 6379 未监听时自动启动它。也可用任意本机 Redis 7。
2. **RabbitMQ**：Windows 服务方式 `net start RabbitMQ`，或执行 `rabbitmq-server.bat`；管理台可选。
3. **Nacos（推荐）**：

   ```bat
   cd tools\nacos\bin
   startup.cmd -m standalone
   ```

   需要 `JAVA_HOME` 指向 JDK 17。控制台 <http://127.0.0.1:8848/nacos>（默认 `nacos/nacos`）。
   本目录自带的 standalone 数据已包含共享配置 `cinema-common.yaml`；若是全新 Nacos，请在
   `DEFAULT_GROUP` 下新建同名配置，内容：

   ```yaml
   app:
     rate-limit:
       enabled: true
       rate: 20
       capacity: 40
       ttl-seconds: 60
   cinema:
     shared:
       config-source: nacos
   ```

   不启动 Nacos 时使用静态 URL 模式：启动脚本加 `-NoNacos`（见 4.4），或手工设置 4.4 表中的静态地址变量。

### 4.3 构建后端

```bat
mvn clean package -DskipTests
```

产物：`cinema-*/target/cinema-*-1.0.0.jar`（父工程已包含 5 个可执行模块）。

### 4.4 启动 5 个服务

**方式 A（推荐，Nacos 模式）**——在项目根目录：

```powershell
powershell -ExecutionPolicy Bypass -File scripts\start-all.ps1
```

脚本会：检查端口与 jar → 需要时执行 `mvn package` → 未运行则启动 Redis 与 Nacos → 以 `NACOS_ENABLED=true`
依次启动 auth/movie/order/notification/gateway → 写入 `logs\pids.txt` → 轮询健康检查。

**方式 B（静态 URL，无 Nacos）**：

```powershell
powershell -ExecutionPolicy Bypass -File scripts\start-all.ps1 -NoNacos
```

静态模式会为网关设置 `AUTH_SERVICE_URI`、`MOVIE_SERVICE_URI`、`ORDER_SERVICE_URI`、
`NOTIFICATION_SERVICE_URI`，为订单服务设置 `MOVIE_SERVICE_URL`，均指向本机端口。
此时 `NACOS_ENABLED=false`，服务会关闭 `nacos-config` 健康指标，`/actuator/health` 仍为 `UP`；
Nacos 配置导入是 `optional:` 的，Nacos 不在线只记录日志，不阻断启动。

**方式 C（手工逐个启动）**——每个服务一个终端，以 Nacos 模式为例：

```bat
set NACOS_ENABLED=true
java -jar cinema-auth\target\cinema-auth-1.0.0.jar
```

```bat
set NACOS_ENABLED=true
java -jar cinema-movie\target\cinema-movie-1.0.0.jar
```

```bat
set NACOS_ENABLED=true
java -jar cinema-order\target\cinema-order-1.0.0.jar
```

```bat
set NACOS_ENABLED=true
java -jar cinema-notification\target\cinema-notification-1.0.0.jar
```

```bat
set NACOS_ENABLED=true
java -jar cinema-gateway\target\cinema-gateway-1.0.0.jar
```

不启用 Nacos 时，把 `NACOS_ENABLED` 改为 `false` 或删除，并按 4.4 表补充静态地址变量。
启动顺序建议 auth → movie → order → notification → gateway；网关最后启动便于健康检查一次通过。

| 变量 | 作用 |
|---|---|
| `AUTH_SERVICE_URI` | 网关 → 认证服务，静态模式例 `http://127.0.0.1:8081` |
| `MOVIE_SERVICE_URI` | 网关 → 影片服务，静态模式例 `http://127.0.0.1:8082` |
| `ORDER_SERVICE_URI` | 网关 → 订单服务，静态模式例 `http://127.0.0.1:8083` |
| `NOTIFICATION_SERVICE_URI` | 网关 → 通知服务，静态模式例 `http://127.0.0.1:8084` |
| `MOVIE_SERVICE_URL` | 订单服务 Feign → 影片服务，静态模式必填；留空则走服务发现 |

停止后端：

```powershell
powershell -ExecutionPolicy Bypass -File scripts\stop-all.ps1
```

加 `-IncludeNacos` 可同时停止 Nacos，加 `-IncludeRedis` 可同时停止 Redis。

### 4.5 启动前端

```bat
cd cinema-web
npm install
npm run dev
```

浏览器打开 <http://127.0.0.1:5173>。Vite 已把 `/api` 代理到 `http://127.0.0.1:8080`，无需额外跨域配置。

### 4.6 Docker Compose 模式（可选）

本地开发用默认 `docker-compose.yml`；公网单机演示用 `docker-compose.server.yml`（无 Nacos/Caddy，
web 发布 80 端口），完整步骤与两种部署方案对比见 [公网演示部署](docs/公网演示部署.md)。

前置：Docker Desktop 已启动；宿主机保留 JDK 17 + Maven 用于构建 jar（镜像内不执行 Maven）。
该模式已在本机实测通过（见 [测试记录](docs/测试记录.md)），定位仍是单机演示，不包含 Kubernetes / 多实例。

1. 构建后端 jar（镜像只复制 jar）：

   ```bat
   mvn clean package -DskipTests
   ```

2. 一键启动（检查 Docker、端口与 jar，执行 `docker compose up -d --build` 并轮询健康检查）：

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\docker-up.ps1
   ```

   也可手工执行 `docker compose up -d --build`。首次启动会自动创建 MySQL 数据卷并导入
   `sql/V1__schema.sql`、`V2__seed.sql`（镜像已配置 `utf8mb4`，中文正常）。

3. 创建管理员（首次）：

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\docker-init-admin.ps1
   ```

   脚本注册 `admin_demo/Admin12345`（已存在则跳过），并在容器内执行 SQL 把角色改为 `ADMIN`；
   之后重新登录即可看到管理端入口。

4. 访问地址：

   | 入口 | 地址 |
   |---|---|
   | 前端（Nginx） | <http://127.0.0.1:5173> |
   | 网关 | <http://127.0.0.1:8080> |
   | Nacos 控制台 | <http://127.0.0.1:8849/nacos>（`nacos/nacos`） |
   | RabbitMQ 管理台 | <http://127.0.0.1:15673>（`guest/guest`） |

5. 停止与清理：

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\docker-down.ps1
   ```

   加 `-Fresh` 会执行 `docker compose down -v`，**删除** MySQL/Redis/RabbitMQ/Nacos 数据卷；
   不加则保留数据卷，下次启动沿用已有数据。

容器端口映射（基础设施端口与原生安装错开，服务端口保持一致）：

| 容器 | 宿主机端口 |
|---|---|
| mysql / redis / rabbitmq / nacos | 3307 / 6380 / 5673、15673 / 8849、9850 |
| auth / movie / order / notification / gateway | 8081 / 8082 / 8083 / 8084 / 8080 |
| web（Nginx，`/api` 反代 gateway） | 5173 |

- Nacos 共享配置 `cinema-common.yaml` 由一次性容器 `nacos-config` 在 Nacos 就绪后自动发布，
  该容器正常退出（Exited 0）属预期。
- 测试脚本仍从宿主机运行，端口不变：`python scripts\seat_concurrency.py`、
  `python scripts\test_notification_flow.py`、`node cinema-web\scripts\ui-smoke.mjs`。
- 若拉取镜像缓慢，可在 `C:\Users\<用户>\.docker\daemon.json` 配置
  `"registry-mirrors": ["https://docker.m.daocloud.io"]` 后重启 Docker Desktop。

## 5. 管理员账号

注册接口和前端注册表单创建的账号都是 `USER`。管理员需要先注册，再改数据库角色并**重新登录**
（角色写入 JWT）：

1. 在登录页注册一个账号，例如 `admin_demo` / `Admin12345`。
2. 执行：

   ```bat
   mysql -uroot -p -e "UPDATE cinema_auth.app_user SET role='ADMIN' WHERE username='admin_demo';"
   ```

3. 退出并重新登录，页头会出现「管理端」入口（路由 `/admin`）。

普通用户直接访问 `/admin` 会被前端重定向到 `/movies`；即使绕过前端直接请求
`/api/admin/**`，网关也会返回 403。

## 6. 演示流程

1. 注册/登录 → 影片列表 → 点击影片查看场次。
2. 选择场次 → 选座（最多 6 座）→ 提交订单（座位进入 `LOCKED`，10 分钟内支付）。
3. 打开「我的订单」→ 支付 → 弹窗展示签名后的模拟支付参数 → 确认支付。
4. 订单变为「已支付」，通知中心出现「购票成功」，座位保持已售。
5. 管理端：影片/影厅/场次维护、订单查询与核销、退款列表与重试。

支付是**模拟**的：前端调用 prepay 拿到 `outTradeNo/amount/timestamp/sign`，再把同一组参数提交到
`/api/payments/mock/callback`；服务端按 HMAC-SHA256 校验签名与 600 秒时间窗，不接真实支付渠道。

## 7. 测试与验证

### 7.1 同座并发（100 线程恰好 1 单成功）

要求 8083 订单服务与 8082 影片服务已启动。脚本直连订单服务（会带 `X-User-Id`，
用于隔离网关限流），默认 100 线程、用户 2，并自动选择第一个「6 分钟后开场且有可用座位」的场次：

```bat
python scripts\seat_concurrency.py --threads 100 --keep
```

也可用 `--screening <id> --seat <id>` 指定场次和座位（两者都必须是未来可售）。

预期输出包含：

```text
success: 1  seat_taken: 99  other: 0
RESULT: PASS
```

`--keep` 保留中奖订单；去掉后脚本会自动取消，释放座位。也可用前端/管理端取消该订单。

### 7.2 通知链路端到端

经网关 8080 完整走「注册 → 登录 → 下单 → prepay → 回调 → 查通知 → 标记已读」：

```bat
python scripts\test_notification_flow.py
```

脚本每次注册新用户，自动选择未来场次与可用座位。

### 7.3 前端 5 页 UI 冒烟

前置：后端已启动（原生或 Docker 模式均可）、前端可从 <http://127.0.0.1:5173> 访问，并准备两个账号：

- 普通用户 `webtest_724` / `Webtest12345`（注册即可）
- 管理员 `admin_demo` / `Admin12345`（注册后按第 5 节改角色）

```bat
cd cinema-web
node scripts\ui-smoke.mjs
```

脚本使用本机 Edge（`channel: 'msedge'`），断言登录、影片、场次、选座、支付、通知、管理端、
核销、新增影片、权限重定向等 17 项，截图写入 `docs/screenshots/01-*.png` ~ `16-*.png`，
报告写入 `docs/screenshots/ui-smoke-report.json`。

### 7.4 其它已验证项目

- 支付回调重放只生效一次；超时关单不误杀已支付订单；非法状态转移返回 409。
- Redis 停机时下单回退数据库唯一索引；网关限流 fail-open。
- 影片服务停机时订单服务 503 / 50001，恢复后自动可用。
- Nacos 注册与共享配置加载；Outbox 四类事件全部 `SENT`；通知重复投递只落 1 行；非法消息进 DLQ。

完整数据、SQL 核对与时间见 [docs/测试记录.md](docs/测试记录.md)。

## 8. 配置项

常用环境变量（均有本地默认值）：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `NACOS_ENABLED` | `false` | 是否启用 Nacos 服务发现；`true` 时网关/Feign 使用 `lb://` |
| `NACOS_ADDR` | `127.0.0.1:8848` | Nacos 地址 |
| `JWT_SECRET` | 演示默认值 | 认证与网关必须一致；生产必须替换 |
| `MOCK_PAY_SECRET` | 演示默认值 | 模拟支付 HMAC 密钥 |
| `REDIS_HOST` / `REDIS_PORT` | `127.0.0.1` / `6379` | 网关与订单服务共用 |
| `RABBIT_HOST` / `RABBIT_PORT` | `127.0.0.1` / `5672` | 订单与通知服务 |
| `RABBIT_USER` / `RABBIT_PASSWORD` | `guest` / `guest` | RabbitMQ 账号 |

业务参数在 `cinema-order/src/main/resources/application.yml`：订单 10 分钟过期、座位锁 11 分钟、
单笔最多 6 座、回调时间窗 600 秒、Outbox 交换机 `cinema.events`。

> 注意：限流参数从 Nacos 共享配置读取，但 `RateLimitFilter` 使用 `@Value` 且未加 `@RefreshScope`，
> **修改后需重启网关**，不支持热刷新。

## 9. 端口与健康检查

| 服务 | 端口 | 健康检查 |
|---|---|---|
| gateway | 8080 | <http://127.0.0.1:8080/actuator/health> |
| auth | 8081 | <http://127.0.0.1:8081/actuator/health> |
| movie | 8082 | <http://127.0.0.1:8082/actuator/health> |
| order | 8083 | <http://127.0.0.1:8083/actuator/health> |
| notification | 8084 | <http://127.0.0.1:8084/actuator/health> |
| Nacos | 8848 | <http://127.0.0.1:8848/nacos> |
| 前端 | 5173 | <http://127.0.0.1:5173> |

两种启动模式下 5 个服务健康检查都应为 `UP`；order 服务额外包含 Redis/RabbitMQ 依赖，
依赖不可用时为 `DOWN`，恢复后自动回到 `UP`。Docker Compose 模式下服务与前端端口不变，
仅基础设施端口改为 3307 / 6380 / 5673、15673 / 8849、9850（见 4.6）。

## 10. 已知边界与文档

刻意不做的事（每条都有 ADR）：

- 不接真实支付渠道（[ADR-0003](docs/adr/0003-mock-payment.md)）。
- 不引入 Seata，采用本地事务 + Outbox + 补偿（[ADR-0002](docs/adr/0002-no-seata-outbox-compensation.md)）。
- 不做场次取消自动退款（[ADR-0005](docs/adr/0005-no-auto-refund-on-screening-cancel.md)）。
- 部署以 Windows 原生进程为默认，另提供 Docker Compose 单机模式；不引入 Kubernetes
  （[ADR-0006](docs/adr/0006-native-runtime-no-docker.md)、[ADR-0007](docs/adr/0007-docker-compose-deployment.md)）。
- 每个服务独立数据库，不做跨库 JOIN（[ADR-0004](docs/adr/0004-database-per-service.md)）。
- 座位锁以数据库唯一索引兜底（[ADR-0001](docs/adr/0001-seat-locking-db-unique-index.md)）。

其它已知限制：

- 各服务单实例运行，未做集群与压测容量结论；并发测试只证明同座不超卖。
- 限流按用户/IP 的 Redis 令牌桶，Redis 不可用时 fail-open；参数不支持热刷新。
- 原生模式前端为 Vite 开发服务器，Docker 模式为 Nginx 托管的构建产物。
- 公网演示实例为 IP + HTTP 明文（未配域名与 HTTPS）；2C4G 上通过 `docker-compose.server.yml`
  给每个容器设 `mem_limit` 并启用 2 GB swap，属于演示配置，不是容量结论。
- Docker 模式为单机 Compose，无 Kubernetes、多实例与滚动发布；镜像由宿主机 Maven 构建 jar。
- 未配置 CI/CD，测试均为本机脚本执行。
- 在线演示为临时实例（到期 2027-01），可能随时下线；本机按第 4 节可完整复现。

更多文档：

- [测试记录（实际执行结果）](docs/测试记录.md)
- [质量门禁验收](docs/质量门禁.md)
- [架构决策记录索引](docs/adr/README.md)
- 界面截图：[docs/screenshots/](docs/screenshots/)
