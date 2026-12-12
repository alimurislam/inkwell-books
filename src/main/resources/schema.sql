-- Schema for Inkwell Books.
-- This script runs on every startup (spring.sql.init.mode=always), so it must be
-- safe to run repeatedly: it only creates what is missing and never drops data.

-- Create Role table
CREATE TABLE IF NOT EXISTS role (
    name VARCHAR(255) PRIMARY KEY
);

-- Create User table
CREATE TABLE IF NOT EXISTS user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    password VARCHAR(255) NOT NULL
);

-- One-time cleanup: older versions stored every password in clear text in
-- user.plain_password. Drop that column if it still exists (works on MySQL and MariaDB).
SET @has_plain_password := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'user' AND column_name = 'plain_password');
SET @drop_plain_password := IF(@has_plain_password > 0,
    'ALTER TABLE user DROP COLUMN plain_password', 'SELECT 1');
PREPARE drop_plain_password_stmt FROM @drop_plain_password;
EXECUTE drop_plain_password_stmt;
DEALLOCATE PREPARE drop_plain_password_stmt;

-- Create User-Role junction table (Many-to-Many relationship)
CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT NOT NULL,
    role_name VARCHAR(255) NOT NULL,
    PRIMARY KEY (user_id, role_name),
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,
    FOREIGN KEY (role_name) REFERENCES role(name) ON DELETE CASCADE
);

-- Create Author Profile table (One-to-One with User)
CREATE TABLE IF NOT EXISTS author_profile (
    id BIGINT PRIMARY KEY,
    address TEXT,
    phone VARCHAR(20),
    FOREIGN KEY (id) REFERENCES user(id) ON DELETE CASCADE
);

-- Create Publisher Profile table (One-to-One with User)
CREATE TABLE IF NOT EXISTS publisher_profile (
    id BIGINT PRIMARY KEY,
    address TEXT,
    phone VARCHAR(20),
    company_name VARCHAR(150),
    FOREIGN KEY (id) REFERENCES user(id) ON DELETE CASCADE
);

-- Create Customer Profile table (One-to-One with User)
CREATE TABLE IF NOT EXISTS customer_profile (
    id BIGINT PRIMARY KEY,
    address TEXT,
    phone VARCHAR(20),
    FOREIGN KEY (id) REFERENCES user(id) ON DELETE CASCADE
);

-- Create Book table
CREATE TABLE IF NOT EXISTS book (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    price DECIMAL(10, 2) NOT NULL,
    quantity INT NOT NULL DEFAULT 0,
    published_date DATE,
    author_id BIGINT NOT NULL,
    publisher_id BIGINT NOT NULL,
    FOREIGN KEY (author_id) REFERENCES author_profile(id) ON DELETE RESTRICT,
    FOREIGN KEY (publisher_id) REFERENCES publisher_profile(id) ON DELETE RESTRICT
);

-- Create Cart Item table (Many-to-Many between Customer and Book with quantity)
CREATE TABLE IF NOT EXISTS cart_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    book_id BIGINT NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    FOREIGN KEY (customer_id) REFERENCES customer_profile(id) ON DELETE CASCADE,
    FOREIGN KEY (book_id) REFERENCES book(id) ON DELETE CASCADE,
    UNIQUE KEY unique_customer_book (customer_id, book_id)
);

-- Create My Book table (Customer's purchased books)
CREATE TABLE IF NOT EXISTS my_book (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    book_id BIGINT NOT NULL,
    price_paid DECIMAL(10, 2),
    FOREIGN KEY (customer_id) REFERENCES customer_profile(id) ON DELETE CASCADE,
    FOREIGN KEY (book_id) REFERENCES book(id) ON DELETE RESTRICT
);

-- Upgrade older databases: add my_book.price_paid if it is missing.
SET @has_price_paid := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'my_book' AND column_name = 'price_paid');
SET @add_price_paid := IF(@has_price_paid = 0,
    'ALTER TABLE my_book ADD COLUMN price_paid DECIMAL(10, 2)', 'SELECT 1');
PREPARE add_price_paid_stmt FROM @add_price_paid;
EXECUTE add_price_paid_stmt;
DEALLOCATE PREPARE add_price_paid_stmt;

-- Orders: one row per checkout, with a line per book. Title and unit price are copied
-- at checkout so receipts never change when a book is edited later.
CREATE TABLE IF NOT EXISTS book_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    placed_at DATETIME(6) NOT NULL,
    total DECIMAL(10, 2) NOT NULL,
    FOREIGN KEY (customer_id) REFERENCES customer_profile(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS order_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    book_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    FOREIGN KEY (order_id) REFERENCES book_order(id) ON DELETE CASCADE,
    FOREIGN KEY (book_id) REFERENCES book(id) ON DELETE RESTRICT
);

-- Reading progress: a bookmark (page) and status per customer and owned book.
CREATE TABLE IF NOT EXISTS reading_progress (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    book_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    current_page INT NOT NULL DEFAULT 0,
    updated_at DATETIME(6) NOT NULL,
    FOREIGN KEY (customer_id) REFERENCES customer_profile(id) ON DELETE CASCADE,
    FOREIGN KEY (book_id) REFERENCES book(id) ON DELETE CASCADE,
    UNIQUE KEY unique_progress (customer_id, book_id)
);

-- Forgotten passwords waiting for an admin (the store sends no email).
CREATE TABLE IF NOT EXISTS password_reset_request (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    requested_at DATETIME(6) NOT NULL,
    note VARCHAR(500),
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE
);

-- Upgrade older databases: author_profile.bio and book.pages were added later.
SET @has_bio := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'author_profile' AND column_name = 'bio');
SET @add_bio := IF(@has_bio = 0, 'ALTER TABLE author_profile ADD COLUMN bio TEXT', 'SELECT 1');
PREPARE add_bio_stmt FROM @add_bio;
EXECUTE add_bio_stmt;
DEALLOCATE PREPARE add_bio_stmt;

SET @has_pages := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'book' AND column_name = 'pages');
SET @add_pages := IF(@has_pages = 0, 'ALTER TABLE book ADD COLUMN pages INT', 'SELECT 1');
PREPARE add_pages_stmt FROM @add_pages;
EXECUTE add_pages_stmt;
DEALLOCATE PREPARE add_pages_stmt;
