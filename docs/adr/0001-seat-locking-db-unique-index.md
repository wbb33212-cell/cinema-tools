# ADR-0001：座位并发以数据库唯一索引为事实来源，Redis 只做前置锁

- 状态：已采纳
- 日期：2026-11-02

## 背景

同一场次同一座位在开售瞬间可能被大量并发请求争抢。项目只有一个 MySQL 实例，没有引入分布式锁中间件；
要求在任何一台 Redis 不可用时仍然不能超卖。

## 决策

- `cinema_order.seat_occupancy` 上的唯一索引 `uk_screening_seat(screening_id, seat_id)` 是最终裁决者。
  下单时在同一本地事务里写 `orders`、`order_item`、`seat_occupancy`；抢输的请求触发 `DuplicateKeyException`，
  返回 `409 / 20001`，并释放 Redis 预锁。
- Redis 只做前置锁：Lua 脚本对多个座位一次性加锁，value 为订单号，TTL 11 分钟；
  释放时校验 value，避免误删他人锁。
- Redis 不可用时 `SeatLockService` 记录告警后直接跳过预锁，由数据库唯一索引兜底。
- 支付成功把 occupancy 置为 `CONFIRMED`；取消/超时关单在同一事务内删除 occupancy。

## 后果

- 100 线程抢同一座位实测：1 成功、99 个 `409 / 20001`，无超卖（见 `docs/测试记录.md` G1）。
- Redis 停止时下单仍正确，只是并发请求全部压到数据库，吞吐下降。
- Redis 中的锁可能因进程崩溃残留，依赖 TTL 自动过期；数据库状态始终是准的。
- 唯一索引带来的重复键异常是正常业务分支，不是 500。

## 备选方案

- Redisson 分布式锁：仍需数据库唯一索引兜底，且多一个依赖，否决。
- `SELECT ... FOR UPDATE` 悲观锁：热门场次会形成行锁热点，连接池压力大，否决。
