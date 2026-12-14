-- Additive migration. Safe to run on fresh or existing SMBMS installations.
CREATE TABLE IF NOT EXISTS smbms_warehouse (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  warehouse_code VARCHAR(30) NOT NULL UNIQUE,
  warehouse_name VARCHAR(80) NOT NULL,
  location VARCHAR(150) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS smbms_product (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  sku VARCHAR(30) NOT NULL UNIQUE,
  product_name VARCHAR(80) NOT NULL,
  unit VARCHAR(16) NOT NULL,
  reorder_point DECIMAL(18,3) NOT NULL,
  CHECK (reorder_point >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS smbms_stock (
  warehouse_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  quantity DECIMAL(18,3) NOT NULL DEFAULT 0,
  PRIMARY KEY (warehouse_id, product_id),
  FOREIGN KEY (warehouse_id) REFERENCES smbms_warehouse(id),
  FOREIGN KEY (product_id) REFERENCES smbms_product(id),
  CHECK (quantity >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS smbms_stock_movement (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  request_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
  warehouse_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  direction ENUM('IN','OUT') NOT NULL,
  quantity DECIMAL(18,3) NOT NULL,
  balance_after DECIMAL(18,3) NOT NULL,
  unit VARCHAR(16) NOT NULL,
  note VARCHAR(200) NOT NULL,
  actor_code VARCHAR(15) NOT NULL,
  occurred_at DATETIME(6) NOT NULL,
  FOREIGN KEY (warehouse_id, product_id) REFERENCES smbms_stock(warehouse_id, product_id),
  INDEX idx_movement_product (product_id),
  INDEX idx_movement_warehouse (warehouse_id, id),
  CHECK (quantity > 0),
  CHECK (balance_after >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
