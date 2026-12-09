USE cozu_db;

ALTER TABLE products
    ADD COLUMN country_origin VARCHAR(100) NULL AFTER care_instructions,
    ADD COLUMN manufactured_and_marketed_by VARCHAR(200) NULL AFTER country_origin,
    ADD COLUMN technology TEXT NULL AFTER manufactured_and_marketed_by,
    ADD COLUMN insole TEXT NULL AFTER technology,
    ADD COLUMN image_content_type VARCHAR(100) NULL AFTER monthly_capacity,
    ADD COLUMN image_data LONGBLOB NULL AFTER image_content_type;

UPDATE products SET country_origin = '' WHERE country_origin IS NULL;
UPDATE products SET manufactured_and_marketed_by = '' WHERE manufactured_and_marketed_by IS NULL;
UPDATE products SET technology = '' WHERE technology IS NULL;
UPDATE products SET insole = '' WHERE insole IS NULL;

ALTER TABLE products
    MODIFY COLUMN country_origin VARCHAR(100) NOT NULL,
    MODIFY COLUMN manufactured_and_marketed_by VARCHAR(200) NOT NULL,
    MODIFY COLUMN technology TEXT NOT NULL,
    MODIFY COLUMN insole TEXT NOT NULL;
