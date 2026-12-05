DROP DATABASE IF EXISTS book_mgt;

-- 一次性初始化脚本，适用于空的 MySQL 8 数据库。
CREATE DATABASE IF NOT EXISTS book_mgt
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE book_mgt;
SET NAMES utf8mb4;

CREATE TABLE `user` (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL,
    password VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    email VARCHAR(100) NULL,
    avatar VARCHAR(500) NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    violation_count INT NOT NULL DEFAULT 0,
    create_user BIGINT NULL,
    create_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_user BIGINT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    UNIQUE KEY uk_user_phone (phone)
) ENGINE=InnoDB;

CREATE TABLE role (
    id BIGINT NOT NULL AUTO_INCREMENT,
    role_name VARCHAR(50) NOT NULL,
    description VARCHAR(200) NULL,
    create_user BIGINT NULL,
    create_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_user BIGINT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_name (role_name)
) ENGINE=InnoDB;

CREATE TABLE menu (
    id BIGINT NOT NULL AUTO_INCREMENT,
    menu_name VARCHAR(50) NOT NULL,
    path VARCHAR(150) NOT NULL,
    perm_code VARCHAR(80) NOT NULL,
    parent_id BIGINT NOT NULL DEFAULT 0,
    sort INT NOT NULL DEFAULT 0,
    icon VARCHAR(80) NOT NULL,
    visible TINYINT(1) NOT NULL DEFAULT 1,
    create_user BIGINT NULL,
    create_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_user BIGINT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_menu_permission (perm_code)
) ENGINE=InnoDB;

CREATE TABLE user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES `user` (id),
    FOREIGN KEY (role_id) REFERENCES role (id)
) ENGINE=InnoDB;

CREATE TABLE role_menu (
    role_id BIGINT NOT NULL,
    menu_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, menu_id),
    FOREIGN KEY (role_id) REFERENCES role (id),
    FOREIGN KEY (menu_id) REFERENCES menu (id)
) ENGINE=InnoDB;

CREATE TABLE category (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(50) NOT NULL,
    sort INT NOT NULL DEFAULT 0,
    description VARCHAR(200) NULL,
    create_user BIGINT NULL,
    create_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_user BIGINT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    active_name VARCHAR(50) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN name END) VIRTUAL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_active_name (active_name)
) ENGINE=InnoDB;

CREATE TABLE book (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(100) NOT NULL,
    author VARCHAR(100) NULL,
    category_id BIGINT NOT NULL,
    condition_level TINYINT NOT NULL,
    cover_url VARCHAR(500) NOT NULL,
    description VARCHAR(1000) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    owner_id BIGINT NOT NULL,
    create_user BIGINT NULL,
    create_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_user BIGINT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_book_status_deleted (status, deleted),
    KEY idx_book_owner (owner_id),
    KEY idx_book_category (category_id),
    FOREIGN KEY (owner_id) REFERENCES `user` (id),
    FOREIGN KEY (category_id) REFERENCES category (id),
    CHECK (condition_level BETWEEN 1 AND 5)
) ENGINE=InnoDB;

CREATE TABLE book_exchange (
    id BIGINT NOT NULL AUTO_INCREMENT,
    applicant_id BIGINT NOT NULL,
    applicant_book_id BIGINT NOT NULL,
    owner_id BIGINT NOT NULL,
    target_book_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    applicant_confirmed TINYINT(1) NOT NULL DEFAULT 0,
    owner_confirmed TINYINT(1) NOT NULL DEFAULT 0,
    remark VARCHAR(255) NULL,
    expire_at DATETIME NULL,
    completed_at DATETIME NULL,
    cancel_reason VARCHAR(255) NULL,
    create_user BIGINT NULL,
    create_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_user BIGINT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_exchange_target_status (target_book_id, status),
    KEY idx_exchange_offered_status (applicant_book_id, status),
    KEY idx_exchange_applicant (applicant_id),
    KEY idx_exchange_owner (owner_id),
    KEY idx_exchange_expiry (status, expire_at),
    FOREIGN KEY (applicant_id) REFERENCES `user` (id),
    FOREIGN KEY (owner_id) REFERENCES `user` (id),
    FOREIGN KEY (applicant_book_id) REFERENCES book (id),
    FOREIGN KEY (target_book_id) REFERENCES book (id)
) ENGINE=InnoDB;

CREATE TABLE violation_report (
    id BIGINT NOT NULL AUTO_INCREMENT,
    reporter_id BIGINT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id BIGINT NOT NULL,
    violation_type VARCHAR(30) NOT NULL,
    description VARCHAR(500) NOT NULL,
    evidence_url VARCHAR(500) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    handler_id BIGINT NULL,
    handle_result VARCHAR(500) NULL,
    reject_reason VARCHAR(255) NULL,
    handle_at DATETIME NULL,
    create_user BIGINT NULL,
    create_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_user BIGINT NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_report_target_status (target_type, target_id, status),
    KEY idx_report_status (status, deleted),
    FOREIGN KEY (reporter_id) REFERENCES `user` (id),
    FOREIGN KEY (handler_id) REFERENCES `user` (id)
) ENGINE=InnoDB;

START TRANSACTION;

INSERT INTO role (id, role_name, description) VALUES
(1, 'ROLE_USER', '普通书友'),
(2, 'ROLE_ADMIN', '系统管理员');

-- 以下演示账号密码均为 123456，分别用 BCryptPasswordEncoder 生成。
INSERT INTO `user` (id, username, password, phone, email) VALUES
(1, 'admin', '$2a$10$BCnUroK36xyuuUhchxI9T.Y8pWI55kFjKaer.kxdXtnPawS9tPMRq', '13800000001', 'admin@example.com'),
(2, 'zhangsan', '$2a$10$6dpSbi6hWtSY8qvikFX9yOV0/nlwForxW6pGVQea2yjiCRHLNkQHu', '13800000002', NULL),
(3, 'lisi', '$2a$10$Qpp1v11dYNe6LJ.NIG/p/.Q9kbOGXlOqoGACpmKEtUIdQC60GeOpS', '13800000003', NULL);

INSERT INTO user_role (user_id, role_id) VALUES (1, 1), (1, 2), (2, 1), (3, 1);

INSERT INTO menu (id, menu_name, path, perm_code, sort, icon) VALUES
(1, '书籍广场', '/', 'hall', 10, 'bi-grid'),
(2, '我的书架', '/my/books', 'book.shelf', 20, 'bi-bookshelf'),
(3, '交换中心', '/exchanges', 'exchange.list', 30, 'bi-arrow-left-right'),
(4, '个人中心', '/profile', 'user.profile', 40, 'bi-person-circle'),
(5, '系统管理', '/admin', 'admin', 50, 'bi-shield-lock');

INSERT INTO role_menu (role_id, menu_id) VALUES
(1,1),(1,2),(1,3),(1,4),(2,1),(2,2),(2,3),(2,4),(2,5);

INSERT INTO category (id, name, sort, description) VALUES
(1, '计算机科学', 10, '编程、算法与软件工程'),
(2, '文学小说', 20, '中外小说与文学作品'),
(3, '经济管理', 30, '经济、商业与管理'),
(4, '考研教辅', 40, '考试辅导与学习资料'),
(5, '艺术设计', 50, '绘画、设计与审美');

INSERT INTO book (id, title, author, category_id, condition_level, cover_url, description, status, owner_id, create_user) VALUES
(1, '春日来信', '林青', 2, 4, '/images/demo/cover-1.png', '关于旅行与旧时光的短篇合集。想换一本小说。', 'AVAILABLE', 3, 3),
(2, '算法从这里开始', '许言', 1, 5, '/images/demo/cover-2.png', '适合刚开始学编程的同学。没有划线笔记。', 'AVAILABLE', 2, 2),
(3, '日常审美课', '陈澄', 5, 3, '/images/demo/cover-3.png', '从字体、色彩和留白出发的设计笔记。', 'OFF_SHELF', 2, 2),
(4, '读懂第一张财报', '梁川', 3, 4, '/images/demo/cover-4.png', '用几则真实案例讲解资产负债表。', 'EXCHANGING', 3, 3),
(5, '线性代数速查', '沈宁', 4, 3, '/images/demo/cover-5.png', '考试复习用书，附习题和答案。', 'EXCHANGING', 1, 1),
(6, '城市与树', '徐禾', 2, 4, '/images/demo/cover-6.png', '一本写给步行者的城市散文集。', 'EXCHANGING', 2, 2);

INSERT INTO book_exchange (id, applicant_id, applicant_book_id, owner_id, target_book_id, status, remark, expire_at, create_user) VALUES
(1, 3, 4, 2, 2, 'PENDING', '想用财报入门书交换，可以在图书馆附近碰面。', NOW() + INTERVAL 7 DAY, 3),
(2, 1, 5, 2, 6, 'HANDOVER', '周三下午可在教学楼一层交接。', NOW() + INTERVAL 7 DAY, 1);

COMMIT;
