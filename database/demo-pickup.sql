-- Only for a fresh, isolated trial database; run once after the catalog seed.
SET NAMES utf8mb4;
SET time_zone = '+08:00';
INSERT INTO pickup_point (name,address,opening_note)
VALUES ('校园演示自提点','仅用于远程演示，不提供现场取货','演示订单不收费、不发货，请用虚构联系人信息。');
SET @demo_point = LAST_INSERT_ID();
INSERT INTO pickup_slot (point_id, starts_at, ends_at, capacity)
SELECT @demo_point, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL n DAY), '10:00:00'),
       TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL n DAY), '17:00:00'), 30
FROM (SELECT 1 AS n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
      UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7) AS dates;
