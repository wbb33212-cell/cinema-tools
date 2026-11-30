# ADR-0006：使用 Windows 原生进程运行，不引入 Docker/Kubernetes

- 状态：已被 [ADR-0007](0007-docker-compose-deployment.md) 取代（2026-11-10）
- 日期：2026-11-02

## 背景

开发机为 Windows 11，未安装 Docker Desktop/WSL；项目需要在没有容器环境的条件下完整跑通，
并能由他人在同一台机器上复现。

## 决策

- 基础设施使用本机安装的 MySQL 8、Redis 7、RabbitMQ 4 和 Nacos 2.3.2（Nacos 放在
  `tools/nacos/`，随项目目录管理）。
- 五个 Spring Boot 服务以 `java -jar` 方式启动，端口 8080–8084；前端使用 Vite 开发服务器 5173。
- 提供 PowerShell 启停脚本和 README 的手动步骤；服务日志写入 `logs/`，PID 写入 `logs/pids.txt`。
- Nacos 是可选依赖：不启动 Nacos 时，通过环境变量把网关路由和订单服务 Feign 地址改为固定 URL。

## 后果

- 无需 Docker，启动快，适合本机演示和答辩。
- 环境依赖宿主机路径和版本，换机器需要重新安装基础设施；没有容器化带来的可移植性。
- 没有 Kubernetes 编排、健康探针和滚动发布，不宣称具备云原生部署能力。
- 端口、数据库密码等默认值面向本地演示，生产环境必须通过环境变量覆盖。

## 备选方案

- Docker Compose：环境隔离更好，但目标机器无法安装 Docker，否决。
- Kubernetes：对单机演示过重，且没有集群，否决。
