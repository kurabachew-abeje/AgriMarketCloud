CREATE DATABASE IF NOT EXISTS agrimarket
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE agrimarket;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(190) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  display_name VARCHAR(50) NOT NULL,
  role ENUM('admin','farmer','buyer') NOT NULL DEFAULT 'buyer',
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_sessions (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  token_hash CHAR(64) NOT NULL UNIQUE,
  expires_at DATETIME NOT NULL,
  revoked_at DATETIME NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_sessions_user_expiry (user_id, expires_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS categories (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(80) NOT NULL UNIQUE,
  description VARCHAR(255) NOT NULL DEFAULT '',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS products (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  seller_id BIGINT UNSIGNED NOT NULL,
  category_id BIGINT UNSIGNED NOT NULL,
  name VARCHAR(120) NOT NULL,
  description TEXT NOT NULL,
  quantity DECIMAL(12,2) NOT NULL DEFAULT 0,
  unit VARCHAR(30) NOT NULL,
  price_etb DECIMAL(12,2) NOT NULL,
  image_url VARCHAR(500) NOT NULL DEFAULT '',
  status ENUM('draft','published','unavailable') NOT NULL DEFAULT 'draft',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_products_seller FOREIGN KEY (seller_id) REFERENCES users(id),
  CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id),
  INDEX idx_products_status_category (status, category_id),
  INDEX idx_products_seller (seller_id),
  CHECK (quantity >= 0),
  CHECK (price_etb >= 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS orders (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  buyer_id BIGINT UNSIGNED NOT NULL,
  farmer_id BIGINT UNSIGNED NOT NULL,
  status ENUM('pending','accepted','rejected','completed') NOT NULL DEFAULT 'pending',
  total_etb DECIMAL(12,2) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_orders_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
  CONSTRAINT fk_orders_farmer FOREIGN KEY (farmer_id) REFERENCES users(id),
  INDEX idx_orders_buyer (buyer_id, created_at),
  INDEX idx_orders_farmer (farmer_id, status, created_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS order_items (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  quantity DECIMAL(12,2) NOT NULL,
  unit_price_etb DECIMAL(12,2) NOT NULL,
  CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
  CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products(id),
  INDEX idx_order_items_product (product_id),
  CHECK (quantity > 0),
  CHECK (unit_price_etb >= 0)
) ENGINE=InnoDB;

-- Checkout records support one Chapa payment for a cart containing products
-- from multiple farmers. Keep payment/order relations in a separate table so
-- existing coursework databases need no destructive changes.
CREATE TABLE IF NOT EXISTS payments (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  buyer_id BIGINT UNSIGNED NOT NULL,
  request_key VARCHAR(64) NOT NULL,
  request_hash CHAR(64) NOT NULL,
  amount_minor BIGINT UNSIGNED NOT NULL,
  currency CHAR(3) NOT NULL DEFAULT 'ETB',
  status ENUM('initializing','pending','success','failed','cancelled','incomplete','refunding','refunded') NOT NULL DEFAULT 'initializing',
  merchant_reference VARCHAR(20) NOT NULL UNIQUE,
  provider_reference VARCHAR(120) NULL,
  checkout_url VARCHAR(1000) NULL,
  checkout_expires_at DATETIME NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_payments_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
  UNIQUE KEY uq_payment_buyer_request (buyer_id, request_key),
  INDEX idx_payments_status (status, created_at),
  INDEX idx_payments_expiry (status, checkout_expires_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payment_orders (
  payment_id BIGINT UNSIGNED NOT NULL,
  order_id BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (payment_id, order_id),
  UNIQUE KEY uq_payment_order (order_id),
  CONSTRAINT fk_payment_orders_payment FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE CASCADE,
  CONSTRAINT fk_payment_orders_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS refunds (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  payment_id BIGINT UNSIGNED NOT NULL,
  order_id BIGINT UNSIGNED NOT NULL UNIQUE,
  amount_minor BIGINT UNSIGNED NOT NULL,
  merchant_reference VARCHAR(20) NOT NULL UNIQUE,
  provider_reference VARCHAR(120) NULL,
  status ENUM('pending','success','failed') NOT NULL DEFAULT 'pending',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_refunds_payment FOREIGN KEY (payment_id) REFERENCES payments(id),
  CONSTRAINT fk_refunds_order FOREIGN KEY (order_id) REFERENCES orders(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS conversations (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  product_id BIGINT UNSIGNED NOT NULL,
  buyer_id BIGINT UNSIGNED NOT NULL,
  farmer_id BIGINT UNSIGNED NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_message_at TIMESTAMP NULL,
  UNIQUE KEY uq_conversation_product_buyer (product_id, buyer_id),
  INDEX idx_conversation_buyer (buyer_id, last_message_at),
  INDEX idx_conversation_farmer (farmer_id, last_message_at),
  CONSTRAINT fk_conversations_product FOREIGN KEY (product_id) REFERENCES products(id),
  CONSTRAINT fk_conversations_buyer FOREIGN KEY (buyer_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_conversations_farmer FOREIGN KEY (farmer_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS messages (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT UNSIGNED NOT NULL,
  sender_id BIGINT UNSIGNED NOT NULL,
  body VARCHAR(2000) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at TIMESTAMP NULL,
  INDEX idx_messages_conversation (conversation_id, id),
  INDEX idx_messages_unread (conversation_id, sender_id, read_at),
  CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
  CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS fcm_tokens (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  token TEXT NOT NULL,
  token_hash CHAR(64) NOT NULL UNIQUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_fcm_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_fcm_tokens_user (user_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notifications (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  title VARCHAR(120) NOT NULL,
  body VARCHAR(500) NOT NULL,
  notification_type VARCHAR(40) NOT NULL,
  reference_id VARCHAR(80) NOT NULL DEFAULT '',
  read_at TIMESTAMP NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_notifications_user_read (user_id, read_at, created_at),
  CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS advisory_articles (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  author_id BIGINT UNSIGNED NOT NULL,
  title VARCHAR(160) NOT NULL,
  body TEXT NOT NULL,
  category VARCHAR(80) NOT NULL,
  is_published TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_articles_author FOREIGN KEY (author_id) REFERENCES users(id),
  INDEX idx_articles_published_category (is_published, category)
) ENGINE=InnoDB;

INSERT IGNORE INTO categories (name, description) VALUES
  ('Grains', 'Cereals and staple grains'),
  ('Vegetables', 'Fresh vegetables and produce'),
  ('Fruits', 'Fresh and seasonal fruits'),
  ('Seeds', 'Seeds and planting materials'),
  ('Fertilizers', 'Soil nutrients and fertilizers'),
  ('Livestock', 'Livestock and animal products');

-- Local sample farmer for seeded listings; password_hash is an unusable marker.
INSERT IGNORE INTO users (email, password_hash, display_name, role) VALUES
  ('farmer@example.com', '!disabled-demo-account-no-login!', 'Demo Farmer', 'farmer');

INSERT INTO products (seller_id, category_id, name, description, quantity, unit, price_etb, image_url, status)
SELECT u.id, c.id, 'Organic White Teff', 'Sample teff listing for local testing.', 500, 'kg', 8500, '', 'published'
FROM users u JOIN categories c ON c.name = 'Grains'
WHERE u.email = 'farmer@example.com'
  AND NOT EXISTS (SELECT 1 FROM products p WHERE p.name = 'Organic White Teff' AND p.seller_id = u.id);

INSERT INTO products (seller_id, category_id, name, description, quantity, unit, price_etb, image_url, status)
SELECT u.id, c.id, 'Fresh Red Onions', 'Sample fresh onion listing for local testing.', 1200, 'kg', 120, '', 'published'
FROM users u JOIN categories c ON c.name = 'Vegetables'
WHERE u.email = 'farmer@example.com'
  AND NOT EXISTS (SELECT 1 FROM products p WHERE p.name = 'Fresh Red Onions' AND p.seller_id = u.id);

INSERT INTO advisory_articles (author_id, title, body, category, is_published)
SELECT u.id, 'Plan irrigation around soil moisture',
  'Check soil moisture before watering. Water early in the day, direct water to the root zone, and adjust the schedule after rainfall to reduce waste.',
  'Water management', 1
FROM users u
WHERE u.email = 'farmer@example.com'
  AND NOT EXISTS (SELECT 1 FROM advisory_articles a WHERE a.title = 'Plan irrigation around soil moisture');

INSERT INTO advisory_articles (author_id, title, body, category, is_published)
SELECT u.id, 'Prepare grain stores before harvest',
  'Clean and dry storage areas before bringing in grain. Keep produce off the floor, protect it from moisture, and inspect it regularly for pests.',
  'Post-harvest', 1
FROM users u
WHERE u.email = 'farmer@example.com'
  AND NOT EXISTS (SELECT 1 FROM advisory_articles a WHERE a.title = 'Prepare grain stores before harvest');
