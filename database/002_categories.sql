-- 仅用于001_schema.sql创建的空库；不删除、覆盖既有分类。
SET NAMES utf8mb4;
START TRANSACTION;
INSERT INTO category (id,parent_id,code,name,sort_order) VALUES
(1,NULL,'CAMPUS','校园文创',10),
(2,NULL,'QINGHAI','青海本地特色文创',20),
(11,1,'CAMPUS_STATIONERY','文具纸品',10),
(12,1,'CAMPUS_ACCESSORY','徽章挂件',20),
(13,1,'CAMPUS_DAILY','日常用品',30),
(14,1,'CAMPUS_COLLECTIBLE','收藏摆件',40),
(15,1,'CAMPUS_CLOTHING','服饰配件',50),
(16,1,'CAMPUS_GIFT','纪念礼盒',60),
(21,2,'QH_ANIMAL','高原动物',10),
(22,2,'QH_PLANT','高原植物',20),
(23,2,'QH_LANDSCAPE','江源山水',30),
(24,2,'QH_HERITAGE','民俗非遗',40),
(25,2,'QH_FOOD_CRAFT','高原美食',50),
(26,2,'QH_GREEN_COMPUTING','绿色算力',60);
INSERT INTO product_form (id,code,name,sort_order) VALUES
(1,'BOOKMARK','书签',10),
(2,'BADGE','徽章',20),
(3,'KEYCHAIN','钥匙扣与挂件',30),
(4,'TOTE_BAG','帆布袋',40),
(5,'CUP','杯具',50),
(6,'MAGNET','冰箱贴',60),
(7,'PLUSH','毛绒玩偶',70),
(8,'CLOTHING','服饰',80),
(9,'GIFT_SET','礼盒',90),
(10,'OTHER','其他',100);
COMMIT;
