-- Inkwell Books demo data
-- Runs on every startup; INSERT IGNORE keeps existing rows untouched.

-- Insert default roles
INSERT IGNORE INTO role (name) VALUES 
('ROLE_ADMIN'),
('ROLE_AUTHOR'),
('ROLE_PUBLISHER'),
('ROLE_CUSTOMER');

-- Insert minimal users (passwords: admin123, author123, publisher123, customer123)
INSERT IGNORE INTO user (id, username, name, password) VALUES 
(1, 'admin', 'System Administrator', '$2y$10$dXrykPjS8y3gpSJQPWNmau7ygOTJSesXP2azwz3JYA233nJYHvRV.'),
(2, 'author', 'Alice Author', '$2y$10$ZOL7MPTI/uukwWmb5zSvpubCXvn9bOQOCTl0K.9cbAWa960nRblJO'),
(3, 'publisher', 'Bob Publisher', '$2y$10$6rLHjK4GCa4t3pBBaZOnyOPPu7VXq.7y7/6NMYGkzJhPGCza.k4UG'),
(4, 'customer', 'Carol Customer', '$2y$10$PvpVkP.Z0U/H5mTBQ.2sPuLfOkKfmqu6MQ5dji8U03hTM06brmy02');

-- Assign roles to users
INSERT IGNORE INTO user_roles (user_id, role_name) VALUES 
(1, 'ROLE_ADMIN'),
(2, 'ROLE_AUTHOR'),
(3, 'ROLE_PUBLISHER'),
(4, 'ROLE_CUSTOMER');

-- Insert author profile
INSERT IGNORE INTO author_profile (id, address, phone) VALUES 
(2, '123 Writer Street, Author City', '+1-555-0101');

-- Insert publisher profile
INSERT IGNORE INTO publisher_profile (id, address, phone, company_name) VALUES 
(3, '789 Publisher Plaza, Book City', '+1-555-0201', 'ABC Publishing House');

-- Insert customer profile
INSERT IGNORE INTO customer_profile (id, address, phone) VALUES 
(4, '111 Reader Road, Customer City', '+1-555-0301');

-- Insert a couple of books
INSERT IGNORE INTO book (id, title, description, price, quantity, published_date, author_id, publisher_id) VALUES 
(1, 'The Great Adventure', 'An epic tale of courage and discovery.', 19.99, 10, '2023-01-15', 2, 3),
(2, 'Mystery of the Lost Key', 'A thrilling mystery that will keep you guessing.', 15.99, 5, '2023-03-20', 2, 3);
