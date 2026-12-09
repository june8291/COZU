USE cozu_db;

ALTER TABLE products
    ADD COLUMN featured TINYINT(1) NOT NULL DEFAULT 0 AFTER image_data,
    ADD KEY idx_products_featured (status, featured);
