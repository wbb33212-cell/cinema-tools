USE cinema_movie;

INSERT INTO movie (id, title, poster_url, duration_min, description, release_date, status)
VALUES (1, '星海归途', '', 122, '远航舰队穿越虫洞后失联，一名工程师必须在氧气耗尽前找回导航核心。', '2026-10-01', 'ON_SHELF'),
       (2, '雾都侦探', '', 108, '连续失踪案指向一座废弃剧院，侦探在雨夜中拼起最后一块拼图。', '2026-10-12', 'ON_SHELF'),
       (3, '夏日回声', '', 96, '海边小镇的夏天，一支旧录音带让两代人重新理解彼此。', '2026-09-20', 'ON_SHELF');

INSERT INTO hall (id, name, row_count, col_count)
VALUES (1, '1号厅·巨幕', 8, 10),
       (2, '2号厅·激光', 6, 8),
       (3, '3号厅·小厅', 5, 6);

DROP PROCEDURE IF EXISTS seed_hall_seats;
DELIMITER $$
CREATE PROCEDURE seed_hall_seats(IN p_hall BIGINT, IN p_rows INT, IN p_cols INT)
BEGIN
    DECLARE r INT DEFAULT 1;
    DECLARE c INT DEFAULT 1;
    WHILE r <= p_rows DO
        SET c = 1;
        WHILE c <= p_cols DO
            INSERT INTO hall_seat (hall_id, row_no, col_no, seat_type, price_multiplier)
            VALUES (p_hall, r, c, 'NORMAL', 1.00);
            SET c = c + 1;
        END WHILE;
        SET r = r + 1;
    END WHILE;
END$$
DELIMITER ;

CALL seed_hall_seats(1, 8, 10);
CALL seed_hall_seats(2, 6, 8);
CALL seed_hall_seats(3, 5, 6);
DROP PROCEDURE seed_hall_seats;

INSERT INTO screening (movie_id, hall_id, start_time, end_time, base_price, status)
VALUES (1, 1, DATE_ADD(CURDATE(), INTERVAL 1 DAY) + INTERVAL 10 HOUR,
        DATE_ADD(CURDATE(), INTERVAL 1 DAY) + INTERVAL 12 HOUR + INTERVAL 2 MINUTE, 45.00, 'SCHEDULED'),
       (2, 2, DATE_ADD(CURDATE(), INTERVAL 1 DAY) + INTERVAL 11 HOUR,
        DATE_ADD(CURDATE(), INTERVAL 1 DAY) + INTERVAL 12 HOUR + INTERVAL 48 MINUTE, 38.00, 'SCHEDULED'),
       (3, 3, DATE_ADD(CURDATE(), INTERVAL 1 DAY) + INTERVAL 13 HOUR + INTERVAL 30 MINUTE,
        DATE_ADD(CURDATE(), INTERVAL 1 DAY) + INTERVAL 15 HOUR + INTERVAL 6 MINUTE, 42.00, 'SCHEDULED'),
       (1, 1, DATE_ADD(CURDATE(), INTERVAL 1 DAY) + INTERVAL 19 HOUR,
        DATE_ADD(CURDATE(), INTERVAL 1 DAY) + INTERVAL 21 HOUR + INTERVAL 2 MINUTE, 45.00, 'SCHEDULED'),
       (2, 2, DATE_ADD(CURDATE(), INTERVAL 2 DAY) + INTERVAL 14 HOUR,
        DATE_ADD(CURDATE(), INTERVAL 2 DAY) + INTERVAL 15 HOUR + INTERVAL 48 MINUTE, 38.00, 'SCHEDULED'),
       (3, 3, DATE_ADD(CURDATE(), INTERVAL 2 DAY) + INTERVAL 16 HOUR + INTERVAL 20 MINUTE,
        DATE_ADD(CURDATE(), INTERVAL 2 DAY) + INTERVAL 17 HOUR + INTERVAL 56 MINUTE, 42.00, 'SCHEDULED'),
       (1, 1, DATE_ADD(CURDATE(), INTERVAL 2 DAY) + INTERVAL 20 HOUR,
        DATE_ADD(CURDATE(), INTERVAL 2 DAY) + INTERVAL 22 HOUR + INTERVAL 2 MINUTE, 45.00, 'SCHEDULED'),
       (3, 1, DATE_ADD(CURDATE(), INTERVAL 3 DAY) + INTERVAL 18 HOUR + INTERVAL 30 MINUTE,
        DATE_ADD(CURDATE(), INTERVAL 3 DAY) + INTERVAL 20 HOUR + INTERVAL 6 MINUTE, 42.00, 'SCHEDULED');
