# ADR-0007：新增 Docker Compose 单机部署，仍不引入 Kubernetes

- 状态：已采纳
- 日期：2026-11-10

## 背景

项目最初按 Windows 原生进程运行（[ADR-0006](0006-native-runtime-no-docker.md)），前提是开发机没有
Docker。2026-11-10 本机完成 WSL2 与 Docker Desktop 安装后，需要验证项目能否以容器方式一键启动、
在同一台机器上复现完整链路，同时不改变“单机演示、非生产系统”的定位。

## 决策

- 新增 `Dockerfile.service`：以 `eclipse-temurin:17-jre-jammy` 为基础，只复制宿主机 Maven 构建好的
  jar，5 个后端服务共用一个 Dockerfile，通过 `JAR_FILE` 构建参数区分。
- 新增 `cinema-web/Dockerfile`：`node:20-alpine` 多阶段构建前端产物，`nginx:1.27-alpine` 托管，
  `/api/` 反向代理到 `gateway:8080`，history 路由回退 `index.html`。
- 新增 `docker-compose.yml`，编排 MySQL 8.0、Redis 7.0.11、RabbitMQ 3.13-management、
  Nacos 2.3.2（附一次性 `nacos-config` 发布共享配置）、5 个后端服务与前端。
- MySQL 使用自定义镜像 `docker/mysql/Dockerfile`：把 `charset.cnf` 复制进镜像并设为 644，
  避免 Windows bind mount 的世界可写权限导致配置被忽略、种子中文乱码。
- 基础设施端口映射到 3307 / 6380 / 5673、15673 / 8849、9850，避开宿主机原生安装；
  服务端口保持 8080–8084，前端 5173 → 80，测试脚本无需改地址。
- 数据卷持久化 MySQL / Redis / RabbitMQ / Nacos；`docker compose down` 保留数据卷，
  `-v` 才删除。
- 原生进程模式保留（README 4.1–4.5），两种模式二选一，不混用。

## 后果

收益：

- 一条命令启动全栈，环境隔离，换机器只需 Docker Desktop + JDK/Maven 构建 jar。
- 容器内已复跑健康检查、Nacos 注册与共享配置、端到端下单通知链路、100 线程同座并发与
  Playwright 17 项 UI 冒烟，结果见 [测试记录](../测试记录.md)。

代价：

- 镜像仍依赖宿主机先执行 `mvn package`，没有做容器内多阶段 Maven 构建，首次使用仍需 JDK/Maven。
- 镜像拉取依赖镜像加速器；首次启动需初始化 MySQL 并等待 Nacos/服务健康检查。
- 单机 Compose 没有编排调度、副本与故障转移，不宣称 Kubernetes、云原生或生产可用。
- 端口偏移（3307/6380 等）需要使用者按 README 连接外部工具。

## 备选方案

- 保持仅原生进程（ADR-0006）：可移植性差，且本机已具备 Docker 条件，否决。
- 容器内多阶段 Maven 构建：镜像更大、构建缓存更复杂，本项目以简单可复现为主，未采用。
- Kubernetes：单机演示规模过重，没有集群，否决。
