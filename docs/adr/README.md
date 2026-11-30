# 架构决策记录（ADR）

本目录记录项目中的关键取舍，尤其是**刻意不做**的能力。每条 ADR 都写明背景、决策、代价与备选方案，避免把演示项目包装成生产系统。

| 编号 | 决策 | 主要代价 | 状态 |
|---|---|---|---|
| [0001](0001-seat-locking-db-unique-index.md) | 座位并发以数据库唯一索引为事实来源，Redis 只做前置锁 | 每次下单多一次数据库唯一键冲突处理 | 已采纳 |
| [0002](0002-no-seata-outbox-compensation.md) | 不引入 Seata，使用本地事务 + Outbox + 幂等与补偿 | 业务上需接受最终一致与补偿延迟 | 已采纳 |
| [0003](0003-mock-payment.md) | 使用模拟支付，不接入真实支付渠道 | 无真实资金流与对账 | 已采纳 |
| [0004](0004-database-per-service.md) | 每个服务独立数据库，通知库单独部署 | 无法跨库 JOIN，需保存订单快照 | 已采纳 |
| [0005](0005-no-auto-refund-on-screening-cancel.md) | 场次取消不自动退款 | 取消场次需人工处理存量订单 | 已采纳 |
| [0006](0006-native-runtime-no-docker.md) | Windows 原生进程运行，不引入 Docker/Kubernetes（历史决策） | 部署脚本与运行环境绑定 Windows | 已被 0007 取代 |
| [0007](0007-docker-compose-deployment.md) | 新增 Docker Compose 单机部署，仍不引入 Kubernetes | jar 仍需宿主机 Maven 构建；单机无编排 | 已采纳 |

## 新增 ADR

复制任一现有文件的结构：标题、状态、日期、背景、决策、后果（收益/代价）、备选方案与拒绝理由。
