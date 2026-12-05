-- AI 辅助生成（S3）：依据 S1.2 V1.3 §5–6、S1.5 A01，首次初始化空库。
-- MySQL 8.4 LTS / InnoDB；标识采用精确比较；UTC DATETIME(6)。
-- 不包含 DROP、TRUNCATE 或覆盖已有数据库的逻辑。跨表一致性由业务事务负责。
CREATE DATABASE IF NOT EXISTS arcadia CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE arcadia;
SET SESSION time_zone = '+00:00';

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(50) COLLATE utf8mb4_0900_bin NOT NULL,
    email VARCHAR(254) COLLATE utf8mb4_0900_bin NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    nickname VARCHAR(50) NOT NULL,
    avatar_key VARCHAR(500) COLLATE utf8mb4_0900_bin NULL,
    role TINYINT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 1,
    auth_version INT NOT NULL DEFAULT 1,
    last_login_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_username (username),
    UNIQUE KEY uk_users_email (email),
    KEY idx_users_created (created_at, id),
    CHECK (role IN (0,1) AND status IN (0,1) AND auth_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE games (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(200) NOT NULL,
    short_description VARCHAR(500) NULL,
    description TEXT NULL,
    developer VARCHAR(150) NULL,
    publisher VARCHAR(150) NULL,
    release_date DATE NULL,
    original_price DECIMAL(12,2) NOT NULL,
    platforms VARCHAR(200) NULL,
    languages VARCHAR(500) NULL,
    minimum_requirements TEXT NULL,
    recommended_requirements TEXT NULL,
    featured_sort INT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_games_release (status, release_date, id),
    KEY idx_games_featured (status, featured_sort, id),
    CHECK (original_price >= 0 AND status IN (0,1,2,3) AND (featured_sort IS NULL OR featured_sort > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE taxonomy_terms (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(50) NOT NULL,
    type TINYINT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_terms_type_name (type, name),
    KEY idx_terms_sort (type, sort_order, id),
    CHECK (type IN (0,1) AND sort_order >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE game_terms (
    game_id BIGINT NOT NULL,
    term_id BIGINT NOT NULL,
    PRIMARY KEY (game_id, term_id),
    KEY idx_game_terms_reverse (term_id, game_id),
    FOREIGN KEY (game_id) REFERENCES games(id),
    FOREIGN KEY (term_id) REFERENCES taxonomy_terms(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE game_media (
    id BIGINT NOT NULL AUTO_INCREMENT,
    game_id BIGINT NOT NULL,
    media_type TINYINT NOT NULL,
    object_key VARCHAR(500) COLLATE utf8mb4_0900_bin NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_media_object (object_key),
    UNIQUE KEY uk_media_position (game_id, media_type, sort_order),
    FOREIGN KEY (game_id) REFERENCES games(id),
    CHECK (media_type IN (0,1,2) AND sort_order >= 0 AND (media_type = 2 OR sort_order = 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE promotions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    game_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    sale_price DECIMAL(12,2) NOT NULL,
    start_at DATETIME(6) NOT NULL,
    end_at DATETIME(6) NOT NULL,
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_promotions_active (game_id, enabled, start_at),
    FOREIGN KEY (game_id) REFERENCES games(id),
    CHECK (sale_price >= 0 AND start_at < end_at AND enabled IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE cart_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    game_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cart_user_game (user_id, game_id),
    KEY idx_cart_created (user_id, created_at, id),
    KEY idx_cart_game (game_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (game_id) REFERENCES games(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_no VARCHAR(40) COLLATE utf8mb4_0900_bin NOT NULL,
    user_id BIGINT NOT NULL,
    request_id VARCHAR(64) COLLATE utf8mb4_0900_bin NOT NULL,
    total_amount DECIMAL(12,2) NOT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6) NULL,
    cancelled_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_orders_no (order_no),
    UNIQUE KEY uk_orders_request (user_id, request_id),
    KEY idx_orders_user_created (user_id, created_at, id),
    KEY idx_orders_expiry (status, expires_at, id),
    KEY idx_orders_completed (status, completed_at, id),
    KEY idx_orders_created (created_at, id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK (total_amount >= 0 AND expires_at > created_at),
    CHECK ((status = 0 AND completed_at IS NULL AND cancelled_at IS NULL) OR (status = 1 AND completed_at IS NOT NULL AND cancelled_at IS NULL) OR (status = 2 AND completed_at IS NULL AND cancelled_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    game_id BIGINT NOT NULL,
    game_name VARCHAR(200) NOT NULL,
    original_price DECIMAL(12,2) NOT NULL,
    final_price DECIMAL(12,2) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_items_game (order_id, game_id),
    KEY idx_order_items_game (game_id, order_id),
    FOREIGN KEY (order_id) REFERENCES orders(id),
    FOREIGN KEY (game_id) REFERENCES games(id),
    CHECK (original_price >= 0 AND final_price >= 0 AND final_price <= original_price)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    payment_no VARCHAR(40) COLLATE utf8mb4_0900_bin NOT NULL,
    order_id BIGINT NOT NULL,
    payment_method TINYINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    paid_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_payments_no (payment_no),
    UNIQUE KEY uk_payments_order (order_id),
    FOREIGN KEY (order_id) REFERENCES orders(id),
    CHECK ((payment_method = 0 AND amount > 0) OR (payment_method = 1 AND amount = 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE game_entitlements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    game_id BIGINT NOT NULL,
    order_item_id BIGINT NOT NULL,
    acquired_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_entitlements_user_game (user_id, game_id),
    UNIQUE KEY uk_entitlements_item (order_item_id),
    KEY idx_entitlements_acquired (user_id, acquired_at, id),
    KEY idx_entitlements_game (game_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (game_id) REFERENCES games(id),
    FOREIGN KEY (order_item_id) REFERENCES order_items(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE wishlist_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    game_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wishlist_user_game (user_id, game_id),
    KEY idx_wishlist_created (user_id, created_at, id),
    KEY idx_wishlist_game (game_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (game_id) REFERENCES games(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE activity_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NULL,
    game_id BIGINT NOT NULL,
    action_type TINYINT NOT NULL,
    order_item_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_item (action_type, order_item_id),
    KEY idx_activity_user_time (user_id, created_at, id),
    KEY idx_activity_game_type (game_id, action_type, created_at),
    KEY idx_activity_item (order_item_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (game_id) REFERENCES games(id),
    FOREIGN KEY (order_item_id) REFERENCES order_items(id),
    CHECK ((action_type = 0 AND order_item_id IS NULL) OR (action_type = 1 AND user_id IS NOT NULL AND order_item_id IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE email_tasks (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    email_type TINYINT NOT NULL DEFAULT 0,
    recipient VARCHAR(254) NOT NULL,
    payload JSON NOT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    next_retry_at DATETIME(6) NULL,
    lease_until DATETIME(6) NULL,
    claim_token VARCHAR(64) COLLATE utf8mb4_0900_bin NULL,
    last_error VARCHAR(1000) NULL,
    sent_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_email_order_type (order_id, email_type),
    KEY idx_email_due (status, next_retry_at, id),
    KEY idx_email_lease (status, lease_until, id),
    FOREIGN KEY (order_id) REFERENCES orders(id),
    CHECK (email_type = 0 AND retry_count BETWEEN 0 AND 3),
    CHECK ((status = 0 AND next_retry_at IS NOT NULL AND lease_until IS NULL AND claim_token IS NULL AND sent_at IS NULL) OR (status = 1 AND next_retry_at IS NULL AND lease_until IS NOT NULL AND claim_token IS NOT NULL AND sent_at IS NULL) OR (status = 2 AND next_retry_at IS NULL AND lease_until IS NULL AND claim_token IS NULL AND sent_at IS NOT NULL) OR (status = 3 AND next_retry_at IS NULL AND lease_until IS NULL AND claim_token IS NULL AND sent_at IS NULL AND last_error IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
