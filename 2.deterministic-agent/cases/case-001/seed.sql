INSERT INTO users (email)
SELECT 'user' || generate_series(1, 1000) || '@example.com';
INSERT INTO orders (user_id, total)
SELECT floor(random() * 1000) + 1,
    random() * 100
FROM generate_series(1, 10000);