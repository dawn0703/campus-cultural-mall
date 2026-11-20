-- 第一版数据库草案；MySQL 8.0.16+；执行前选择专用空库。
-- 不含 CREATE DATABASE / USE / DROP / 自动覆盖；已有表时失败，请使用迁移。
SET NAMES utf8mb4;

CREATE TABLE pickup_point (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(80) NOT NULL,
  address VARCHAR(255) NOT NULL,
  opening_note VARCHAR(255) NOT NULL DEFAULT '',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT ck_point_status CHECK (status IN ('ACTIVE','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自提点';

CREATE TABLE app_user (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL,
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt散列，不存明文',
  display_name VARCHAR(64) NOT NULL,
  role VARCHAR(16) NOT NULL DEFAULT 'MEMBER',
  assigned_pickup_point_id BIGINT UNSIGNED NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_username (username),
  CONSTRAINT fk_user_point FOREIGN KEY (assigned_pickup_point_id) REFERENCES pickup_point(id),
  CONSTRAINT ck_user_role CHECK (role IN ('MEMBER','STAFF','ADMIN')),
  CONSTRAINT ck_user_assignment CHECK ((role='STAFF' AND assigned_pickup_point_id IS NOT NULL) OR (role<>'STAFF' AND assigned_pickup_point_id IS NULL)),
  CONSTRAINT ck_user_status CHECK (status IN ('ACTIVE','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='普通用户、核销员及管理员';

CREATE TABLE category (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  parent_id BIGINT UNSIGNED NULL,
  code VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  name VARCHAR(50) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  UNIQUE KEY uk_category_code (code),
  KEY idx_category_parent_sort (parent_id,sort_order),
  CONSTRAINT fk_category_parent FOREIGN KEY (parent_id) REFERENCES category(id),
  CONSTRAINT ck_category_status CHECK (status IN ('ACTIVE','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='两级商品分类，叶子限制和无环由业务保证';

CREATE TABLE product_form (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  name VARCHAR(40) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_form_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='书签、徽章、帆布袋等商品形式';

CREATE TABLE product (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  category_id BIGINT UNSIGNED NOT NULL,
  form_id BIGINT UNSIGNED NOT NULL,
  name VARCHAR(120) NOT NULL,
  description TEXT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_product_category_status (category_id,status,id),
  KEY idx_product_form_status (form_id,status,id),
  KEY idx_product_status_created (status,created_at,id),
  CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category(id),
  CONSTRAINT fk_product_form FOREIGN KEY (form_id) REFERENCES product_form(id),
  CONSTRAINT ck_product_status CHECK (status IN ('DRAFT','ON_SALE','OFF_SALE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品；售价和库存来自SKU';

CREATE TABLE product_sku (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  sku_code VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  variant_code VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  spec_label VARCHAR(120) NOT NULL DEFAULT '默认款',
  color VARCHAR(40) NULL,
  size_label VARCHAR(40) NULL,
  capacity_ml SMALLINT UNSIGNED NULL,
  price DECIMAL(10,2) NOT NULL,
  stock INT NOT NULL DEFAULT 0 COMMENT '可售库存，提交订单时占用，取消时归还',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_sku_code (sku_code),
  UNIQUE KEY uk_sku_product_variant (product_id,variant_code),
  CONSTRAINT fk_sku_product FOREIGN KEY (product_id) REFERENCES product(id),
  CONSTRAINT ck_sku_price CHECK (price > 0),
  CONSTRAINT ck_sku_stock CHECK (stock >= 0),
  CONSTRAINT ck_sku_capacity CHECK (capacity_ml IS NULL OR capacity_ml > 0),
  CONSTRAINT ck_sku_status CHECK (status IN ('ACTIVE','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品款式和独立库存';

CREATE TABLE product_image (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  image_url VARCHAR(512) NOT NULL COMMENT '站点相对URL，不能是用户电脑的文件路径',
  alt_text VARCHAR(120) NOT NULL DEFAULT '',
  sort_order INT NOT NULL,
  UNIQUE KEY uk_image_product_sort (product_id,sort_order),
  CONSTRAINT fk_image_product FOREIGN KEY (product_id) REFERENCES product(id),
  CONSTRAINT ck_image_sort CHECK (sort_order >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品图片；最小排序号为封面';

CREATE TABLE cart_item (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  sku_id BIGINT UNSIGNED NOT NULL,
  quantity INT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_cart_user_sku (user_id,sku_id),
  CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES app_user(id),
  CONSTRAINT fk_cart_sku FOREIGN KEY (sku_id) REFERENCES product_sku(id),
  CONSTRAINT ck_cart_quantity CHECK (quantity BETWEEN 1 AND 99)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车不占用库存';

CREATE TABLE favorite (
  user_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id,product_id),
  KEY idx_favorite_user_created (user_id,created_at),
  CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES app_user(id),
  CONSTRAINT fk_favorite_product FOREIGN KEY (product_id) REFERENCES product(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户收藏';

CREATE TABLE mall_order (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  order_no VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  idempotency_key CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  request_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PLACED',
  total_amount DECIMAL(10,2) NOT NULL,
  contact_name VARCHAR(64) NOT NULL,
  contact_phone VARCHAR(32) NOT NULL,
  customer_note VARCHAR(300) NOT NULL DEFAULT '',
  payment_mode VARCHAR(20) NOT NULL DEFAULT 'PAY_AT_PICKUP',
  paid_amount DECIMAL(10,2) NULL,
  paid_at DATETIME NULL,
  paid_by BIGINT UNSIGNED NULL,
  completed_at DATETIME NULL,
  cancelled_at DATETIME NULL,
  cancel_reason VARCHAR(300) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_no (order_no),
  UNIQUE KEY uk_order_user_request (user_id,idempotency_key),
  KEY idx_order_user_status_time (user_id,status,created_at,id),
  KEY idx_order_status_time (status,created_at,id),
  CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES app_user(id),
  CONSTRAINT fk_order_paid_by FOREIGN KEY (paid_by) REFERENCES app_user(id),
  CONSTRAINT ck_order_status CHECK (status IN ('PLACED','READY','COMPLETED','CANCELLED')),
  CONSTRAINT ck_order_total CHECK (total_amount > 0),
  CONSTRAINT ck_order_payment_mode CHECK (payment_mode='PAY_AT_PICKUP'),
  CONSTRAINT ck_order_payment_state CHECK (
    (status='COMPLETED' AND paid_amount IS NOT NULL AND paid_amount=total_amount AND paid_at IS NOT NULL AND paid_by IS NOT NULL AND completed_at IS NOT NULL AND cancelled_at IS NULL)
    OR (status='CANCELLED' AND paid_amount IS NULL AND paid_at IS NULL AND paid_by IS NULL AND completed_at IS NULL AND cancelled_at IS NOT NULL)
    OR (status IN ('PLACED','READY') AND paid_amount IS NULL AND paid_at IS NULL AND paid_by IS NULL AND completed_at IS NULL AND cancelled_at IS NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单主表；总额由事务核对明细之和';

CREATE TABLE order_item (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  sku_id BIGINT UNSIGNED NOT NULL,
  product_name_snapshot VARCHAR(120) NOT NULL,
  sku_spec_snapshot VARCHAR(120) NOT NULL,
  image_url_snapshot VARCHAR(512) NULL,
  unit_price DECIMAL(10,2) NOT NULL,
  quantity INT NOT NULL,
  line_amount DECIMAL(12,2) GENERATED ALWAYS AS (unit_price * quantity) STORED,
  UNIQUE KEY uk_item_order_sku (order_id,sku_id),
  CONSTRAINT fk_item_order FOREIGN KEY (order_id) REFERENCES mall_order(id),
  CONSTRAINT fk_item_sku FOREIGN KEY (sku_id) REFERENCES product_sku(id),
  CONSTRAINT ck_item_price CHECK (unit_price > 0),
  CONSTRAINT ck_item_quantity CHECK (quantity BETWEEN 1 AND 99)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='历史成交快照，商品修改不回写';

CREATE TABLE pickup_slot (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  point_id BIGINT UNSIGNED NOT NULL,
  starts_at DATETIME NOT NULL,
  ends_at DATETIME NOT NULL,
  capacity INT NOT NULL,
  booked_count INT NOT NULL DEFAULT 0 COMMENT 'BOOKED及COLLECTED订单总数，取消/改出释放',
  status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
  UNIQUE KEY uk_slot_point_period (point_id,starts_at,ends_at),
  KEY idx_slot_point_status_start (point_id,status,starts_at),
  CONSTRAINT fk_slot_point FOREIGN KEY (point_id) REFERENCES pickup_point(id),
  CONSTRAINT ck_slot_period CHECK (ends_at > starts_at),
  CONSTRAINT ck_slot_capacity CHECK (capacity > 0 AND booked_count >= 0 AND booked_count <= capacity),
  CONSTRAINT ck_slot_status CHECK (status IN ('OPEN','CLOSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每日实际时段；时段重叠由服务锁自提点后检查';

CREATE TABLE pickup_reservation (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  slot_id BIGINT UNSIGNED NOT NULL,
  pickup_code VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'BOOKED',
  point_name_snapshot VARCHAR(80) NOT NULL,
  point_address_snapshot VARCHAR(255) NOT NULL,
  starts_at_snapshot DATETIME NOT NULL,
  ends_at_snapshot DATETIME NOT NULL,
  verified_by BIGINT UNSIGNED NULL,
  verified_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_reservation_order (order_id),
  UNIQUE KEY uk_reservation_code (pickup_code),
  KEY idx_reservation_slot_status (slot_id,status),
  CONSTRAINT fk_reservation_order FOREIGN KEY (order_id) REFERENCES mall_order(id),
  CONSTRAINT fk_reservation_slot FOREIGN KEY (slot_id) REFERENCES pickup_slot(id),
  CONSTRAINT fk_reservation_verifier FOREIGN KEY (verified_by) REFERENCES app_user(id),
  CONSTRAINT ck_reservation_status CHECK (status IN ('BOOKED','COLLECTED','CANCELLED')),
  CONSTRAINT ck_reservation_period CHECK (ends_at_snapshot > starts_at_snapshot),
  CONSTRAINT ck_reservation_verified CHECK (
    (status='COLLECTED' AND verified_by IS NOT NULL AND verified_at IS NOT NULL)
    OR (status<>'COLLECTED' AND verified_by IS NULL AND verified_at IS NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每订单一条当前预约，改约历史写入order_event';

CREATE TABLE order_event (
  id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  actor_id BIGINT UNSIGNED NULL COMMENT '系统事件允许为空',
  event_type VARCHAR(20) NOT NULL,
  from_status VARCHAR(16) NULL,
  to_status VARCHAR(16) NOT NULL,
  old_slot_id BIGINT UNSIGNED NULL,
  new_slot_id BIGINT UNSIGNED NULL,
  reason VARCHAR(300) NOT NULL DEFAULT '',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_event_order_time (order_id,created_at,id),
  CONSTRAINT fk_event_order FOREIGN KEY (order_id) REFERENCES mall_order(id),
  CONSTRAINT fk_event_actor FOREIGN KEY (actor_id) REFERENCES app_user(id),
  CONSTRAINT fk_event_old_slot FOREIGN KEY (old_slot_id) REFERENCES pickup_slot(id),
  CONSTRAINT fk_event_new_slot FOREIGN KEY (new_slot_id) REFERENCES pickup_slot(id),
  CONSTRAINT ck_event_type CHECK (event_type IN ('CREATE','READY','CANCEL','RESCHEDULE','COLLECT')),
  CONSTRAINT ck_event_from CHECK (from_status IS NULL OR from_status IN ('PLACED','READY','COMPLETED','CANCELLED')),
  CONSTRAINT ck_event_to CHECK (to_status IN ('PLACED','READY','COMPLETED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作审计，不写完整提货码或敏感凭据';
