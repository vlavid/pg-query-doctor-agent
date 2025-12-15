-- Initial schema for pg-query-doctor-agent
-- Created: 2025-12-15
-- Users table (example)
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
-- Orders table (example for demo queries)
CREATE TABLE orders (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    total_amount DECIMAL(10, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (user_id) REFERENCES users(id)
);
-- Products table
CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    category VARCHAR(100),
    price DECIMAL(10, 2) NOT NULL,
    stock INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
-- Order items table
CREATE TABLE order_items (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INTEGER NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    FOREIGN KEY (order_id) REFERENCES orders(id),
    FOREIGN KEY (product_id) REFERENCES products(id)
);
-- Insert sample data for demo purposes
INSERT INTO users (username, email, created_at)
VALUES (
        'john_doe',
        'john@example.com',
        NOW() - INTERVAL '30 days'
    ),
    (
        'jane_smith',
        'jane@example.com',
        NOW() - INTERVAL '25 days'
    ),
    (
        'bob_wilson',
        'bob@example.com',
        NOW() - INTERVAL '20 days'
    );
INSERT INTO products (name, category, price, stock)
VALUES ('Laptop Pro', 'Electronics', 1299.99, 50),
    ('Wireless Mouse', 'Electronics', 29.99, 200),
    ('USB-C Cable', 'Accessories', 12.99, 500),
    ('Office Chair', 'Furniture', 299.99, 30),
    ('Desk Lamp', 'Furniture', 49.99, 100);
INSERT INTO orders (user_id, status, total_amount, created_at)
VALUES (
        1,
        'completed',
        1329.98,
        NOW() - INTERVAL '15 days'
    ),
    (
        1,
        'completed',
        62.98,
        NOW() - INTERVAL '10 days'
    ),
    (2, 'pending', 299.99, NOW() - INTERVAL '5 days'),
    (
        3,
        'completed',
        349.98,
        NOW() - INTERVAL '3 days'
    ),
    (1, 'completed', 29.99, NOW() - INTERVAL '1 day');
INSERT INTO order_items (order_id, product_id, quantity, unit_price)
VALUES (1, 1, 1, 1299.99),
    (1, 2, 1, 29.99),
    (2, 3, 2, 12.99),
    (2, 2, 1, 29.99),
    (3, 4, 1, 299.99),
    (4, 4, 1, 299.99),
    (4, 5, 1, 49.99),
    (5, 2, 1, 29.99);
-- Nota: Intencionalmente NO creamos índices aquí
-- para que el agente pueda detectar los Seq Scans
-- y proponer índices útiles