-- 影院选座购票：库表结构（MySQL 8.0）
-- 三个业务库 + 一个通知库

CREATE DATABASE IF NOT EXISTS cinema_auth
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS cinema_movie
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS cinema_order
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS cinema_notification
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------- auth
USE cinema_auth;

CREATE TABLE IF NOT EXISTS app_user (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username      VARCHAR(32)     NOT NULL,
    password_hash VARCHAR(100)    NOT NULL,
    nickname      VARCHAR(32)     NOT NULL DEFAULT '',
    role          ENUM('USER','ADMIN') NOT NULL DEFAULT 'USER',
    status        TINYINT         NOT NULL DEFAULT 1,
    created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE = InnoDB COMMENT ='用户';

-- ---------------------------------------------------------------- movie
USE cinema_movie;

CREATE TABLE IF NOT EXISTS movie (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    title        VARCHAR(100)    NOT NULL,
    poster_url   VARCHAR(500)    NOT NULL DEFAULT '',
    duration_min INT             NOT NULL,
    description  TEXT            NULL,
    release_date DATE            NULL,
    status       ENUM('ON_SHELF','OFF_SHELF') NOT NULL DEFAULT 'ON_SHELF',
    created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_status (status)
) ENGINE = InnoDB COMMENT ='影片';

CREATE TABLE IF NOT EXISTS hall (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    name       VARCHAR(32)     NOT NULL,
    row_count  INT             NOT NULL,
    col_count  INT             NOT NULL,
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name)
) ENGINE = InnoDB COMMENT ='影厅';

CREATE TABLE IF NOT EXISTS hall_seat (
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    hall_id          BIGINT UNSIGNED NOT NULL,
    row_no           INT             NOT NULL,
    col_no           INT             NOT NULL,
    seat_type        ENUM('NORMAL','COUPLE') NOT NULL DEFAULT 'NORMAL',
    price_multiplier DECIMAL(4, 2)  NOT NULL DEFAULT 1.00,
    enabled          TINYINT         NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_hall_row_col (hall_id, row_no, col_no)
) ENGINE = InnoDB COMMENT ='影厅座位模板';

CREATE TABLE IF NOT EXISTS screening (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    movie_id   BIGINT UNSIGNED NOT NULL,
    hall_id    BIGINT UNSIGNED NOT NULL,
    start_time DATETIME        NOT NULL,
    end_time   DATETIME        NOT NULL,
    base_price DECIMAL(10, 2)  NOT NULL,
    status     ENUM('SCHEDULED','CANCELLED') NOT NULL DEFAULT 'SCHEDULED',
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_hall_start (hall_id, start_time),
    KEY idx_movie_start (movie_id, start_time)
) ENGINE = InnoDB COMMENT ='场次';

-- ---------------------------------------------------------------- order
USE cinema_order;

CREATE TABLE IF NOT EXISTS orders (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    order_no     VARCHAR(32)     NOT NULL,
    user_id      BIGINT UNSIGNED NOT NULL,
    screening_id BIGINT UNSIGNED NOT NULL,
    movie_id     BIGINT UNSIGNED NOT NULL,
    movie_title  VARCHAR(100)    NOT NULL,
    hall_name    VARCHAR(32)     NOT NULL,
    start_time   DATETIME        NOT NULL,
    seat_count   INT             NOT NULL,
    total_amount DECIMAL(10, 2)  NOT NULL,
    status       ENUM('PENDING_PAYMENT','PAID','CLOSED','REFUNDING','REFUNDED','USED')
                                 NOT NULL DEFAULT 'PENDING_PAYMENT',
    close_reason ENUM('USER_CANCEL','TIMEOUT') NULL,
    expire_at    DATETIME        NOT NULL,
    paid_at      DATETIME        NULL,
    created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user (user_id, id),
    KEY idx_status_expire (status, expire_at)
) ENGINE = InnoDB COMMENT ='订单';

CREATE TABLE IF NOT EXISTS order_item (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    order_id   BIGINT UNSIGNED NOT NULL,
    seat_id    BIGINT UNSIGNED NOT NULL,
    row_no     INT             NOT NULL,
    col_no     INT             NOT NULL,
    seat_type  VARCHAR(16)     NOT NULL,
    unit_price DECIMAL(10, 2)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_seat (order_id, seat_id),
    KEY idx_order (order_id)
) ENGINE = InnoDB COMMENT ='订单座位快照';

-- 座位占用是防超卖的最终事实来源：唯一索引保证同一场次同一座位只有一条记录
CREATE TABLE IF NOT EXISTS seat_occupancy (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    screening_id BIGINT UNSIGNED NOT NULL,
    seat_id      BIGINT UNSIGNED NOT NULL,
    order_id     BIGINT UNSIGNED NOT NULL,
    status       ENUM('LOCKED','CONFIRMED') NOT NULL DEFAULT 'LOCKED',
    created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_screening_seat (screening_id, seat_id),
    KEY idx_order (order_id)
) ENGINE = InnoDB COMMENT ='座位占用（唯一索引防超卖）';

CREATE TABLE IF NOT EXISTS payment_record (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    order_no     VARCHAR(32)     NOT NULL,
    out_trade_no VARCHAR(64)     NOT NULL,
    amount       DECIMAL(10, 2)  NOT NULL,
    channel      VARCHAR(16)     NOT NULL DEFAULT 'MOCK',
    status       ENUM('CREATED','SUCCESS','FAILED') NOT NULL DEFAULT 'CREATED',
    paid_at      DATETIME        NULL,
    raw_callback TEXT            NULL,
    created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_out_trade_no (out_trade_no),
    KEY idx_order_no (order_no)
) ENGINE = InnoDB COMMENT ='支付流水（out_trade_no 唯一保证回调幂等）';

CREATE TABLE IF NOT EXISTS refund_record (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    order_no      VARCHAR(32)     NOT NULL,
    refund_no     VARCHAR(64)     NOT NULL,
    amount        DECIMAL(10, 2)  NOT NULL,
    reason        VARCHAR(128)    NOT NULL,
    status        ENUM('PENDING','SUCCESS','FAILED') NOT NULL DEFAULT 'PENDING',
    retry_count   INT             NOT NULL DEFAULT 0,
    next_retry_at DATETIME        NOT NULL,
    last_error    VARCHAR(255)    NULL,
    created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_refund_no (refund_no),
    KEY idx_order_no (order_no),
    KEY idx_status_retry (status, next_retry_at)
) ENGINE = InnoDB COMMENT ='退款单（补偿重试）';

CREATE TABLE IF NOT EXISTS outbox_event (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    event_id      CHAR(36)        NOT NULL,
    topic         VARCHAR(64)     NOT NULL,
    routing_key   VARCHAR(64)     NOT NULL,
    payload       JSON            NOT NULL,
    status        ENUM('NEW','SENT','FAILED') NOT NULL DEFAULT 'NEW',
    retry_count   INT             NOT NULL DEFAULT 0,
    next_retry_at DATETIME        NOT NULL,
    created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at       DATETIME        NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_id (event_id),
    KEY idx_status_retry (status, next_retry_at)
) ENGINE = InnoDB COMMENT ='事务性发件箱';

-- ---------------------------------------------------------------- notification
USE cinema_notification;

CREATE TABLE IF NOT EXISTS notification (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    event_id   CHAR(36)        NOT NULL,
    user_id    BIGINT UNSIGNED NOT NULL,
    type       VARCHAR(32)     NOT NULL,
    title      VARCHAR(64)     NOT NULL,
    content    VARCHAR(255)    NOT NULL,
    read_flag  TINYINT         NOT NULL DEFAULT 0,
    created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_user (event_id, user_id),
    KEY idx_user (user_id, id)
) ENGINE = InnoDB COMMENT ='站内通知（event_id 幂等）';
